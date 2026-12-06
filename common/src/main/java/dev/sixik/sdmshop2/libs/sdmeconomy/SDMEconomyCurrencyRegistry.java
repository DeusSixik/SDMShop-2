package dev.sixik.sdmshop2.libs.sdmeconomy;

import dev.sixik.sdmshop2.utils.NbtExtern;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sixik.sdmal.api.repository.ChangeAwareRepository;
import dev.sixik.sdmal.api.repository.Repository;
import dev.sixik.sdmal.api.repository.RepositoryChange;
import dev.sixik.sdmal.api.repository.RepositoryManager;
import dev.sixik.sdmal.api.repository.RepositorySubscription;
import dev.sixik.sdmshop2.libs.platform.utils.repository.JsonObjectCodec;
import dev.sixik.sdmshop2.libs.platform.utils.repository.ModRepositories;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.SimpleTextCurrency;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.apache.commons.io.FilenameUtils;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

public class SDMEconomyCurrencyRegistry {

    private static final Logger LOGGER = LoggerFactory.getLogger(SDMEconomyCurrencyRegistry.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final String ID_FIELD = "id";
    private static final String TYPE_FIELD = "type";
    private static final String LEGACY_OWNER_FIELD = "owner";
    private static final ResourceLocation TEXT_TYPE_ID = ResourceLocation.tryBuild("sdm", "text");
    private static final String DISPLAY_NAME_FIELD = "display_name";
    private static final String ICON_TEXT_FIELD = "icon_text";

    private static final Map<ResourceLocation, ICurrencyType<?>> TYPES = new ConcurrentHashMap<>();
    private static final Map<Class<?>, ICurrencyType<?>> TYPES_BY_CLASS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, ResourceLocation> TYPE_IDS_BY_CLASS = new ConcurrentHashMap<>();

    private static final Map<ResourceLocation, IExternalCurrency> CURRENCIES = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, IStoredCurrency> STORED_CURRENCIES = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, IStoredCurrency> CUSTOM_STORED_CURRENCIES = new ConcurrentHashMap<>();

    /**
     * Хранилище пользовательских валют (JSON-папка или MongoDB). Хранит оба вида:
     * внешние валюты ({@link IExternalCurrency}) и текстовые ({@link SimpleTextCurrency}),
     * чтобы при MongoDB все сервера сети видели одинаковый набор валют.
     */
    @Nullable
    private static volatile Repository<ResourceLocation, ICurrency> repository;
    private static volatile boolean repositoryFileBacked;
    @Nullable
    private static volatile RepositorySubscription repositorySubscription;

    private static final String MIGRATED_SUFFIX = ".migrated";

    public static void registerType(ResourceLocation id, ICurrencyType<?> type) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        TYPES.put(id, type);
        TYPES_BY_CLASS.put(type.getOwnerClass(), type);
        TYPE_IDS_BY_CLASS.put(type.getOwnerClass(), id);
    }

    public static <T extends IStoredCurrency> T registerStoredCurrency(T currency) {
        Objects.requireNonNull(currency, "currency");
        STORED_CURRENCIES.put(currency.getId(), currency);
        return currency;
    }

    public static void initRepository(RepositoryManager manager) {
        Objects.requireNonNull(manager, "manager");
        shutdownRepository();

        Repository<ResourceLocation, ICurrency> repo = ModRepositories.open(
                manager,
                SDMEconomyPlatform.getCurrenciesDir(),
                currenciesCollectionName(),
                JsonObjectCodec.definition(
                        SDMEconomyCurrencyRegistry::currencyStorageKey,
                        SDMEconomyCurrencyRegistry::currencyStorageId,
                        ICurrency::getId,
                        SDMEconomyCurrencyRegistry::serializeRepositoryCurrency,
                        SDMEconomyCurrencyRegistry::deserializeRepositoryCurrency
                )
        );
        // JSON-репозиторий пишет в ту же папку, что и старые файлы валют: их не нужно переносить.
        repository = repo;
        repositoryFileBacked = ModRepositories.isFileBacked(repo);

        if (repo instanceof ChangeAwareRepository<ResourceLocation, ICurrency> changeAware) {
            repositorySubscription = changeAware.subscribe(SDMEconomyCurrencyRegistry::onRemoteCurrencyChange);
        }

        reload();
    }

    public static void shutdownRepository() {
        RepositorySubscription subscription = repositorySubscription;
        repositorySubscription = null;
        if (subscription != null) {
            subscription.close();
        }
        repository = null;
        repositoryFileBacked = false;
    }

    @SuppressWarnings("unchecked")
    public static <T extends IExternalCurrency> boolean registerAndSaveCurrency(T currency) {
        Objects.requireNonNull(currency, "currency");
        ResourceLocation id = currency.getId();

        ICurrencyType<T> type = (ICurrencyType<T>) TYPES_BY_CLASS.get(currency.getClass());
        if (type == null) {
            LOGGER.error("Cannot save currency {}: No ICurrencyType registered for class {}", id, currency.getClass().getName());
            return false;
        }

        try {
            // Не сохраняем то, что потом не сможем загрузить (например, валюту-предмет с пустым предметом):
            // иначе после перезапуска валюта молча пропадёт.
            if (type.deserialize(id, type.serialize(currency)) == null) {
                throw new IllegalArgumentException("Currency type returned null while validating " + id);
            }
        } catch (Exception e) {
            LOGGER.error("Cannot save currency {}: it does not survive a serialization round-trip", id, e);
            return false;
        }

        try {
            // Запись с тем же ID (файл или документ MongoDB) перезаписывается целиком,
            // поэтому смена вида валюты (текст -> предмет) не оставляет старых данных.
            Repository<ResourceLocation, ICurrency> repo = repository;
            if (repo != null) {
                repo.upsert(id, currency);
            } else {
                saveCurrencyToFile(currency, type);
            }

            CUSTOM_STORED_CURRENCIES.remove(id);
            CURRENCIES.put(id, currency);
            SDMEconomyPlatform.broadcastCurrencies();
            LOGGER.info("Registered new currency with id: '{}'", id);
            return true;
        } catch (Exception e) {
            LOGGER.error("Failed to save currency {}", id, e);
            return false;
        }
    }

    public static boolean registerAndSaveStoredCurrency(IStoredCurrency currency) {
        Objects.requireNonNull(currency, "currency");
        ResourceLocation id = currency.getId();
        SimpleTextCurrency textCurrency = toSimpleTextCurrency(currency);

        try {
            // Текстовые валюты хранятся там же, где внешние: при MongoDB они общие для всех серверов.
            Repository<ResourceLocation, ICurrency> repo = repository;
            if (repo != null) {
                repo.upsert(id, textCurrency);
            } else {
                saveStoredCurrencyToFile(textCurrency);
            }

            CURRENCIES.remove(id);
            CUSTOM_STORED_CURRENCIES.put(id, textCurrency);
            SDMEconomyPlatform.broadcastCurrencies();
            LOGGER.info("Registered stored currency with id: '{}'", id);
            return true;
        } catch (Exception e) {
            LOGGER.error("Failed to save stored currency {}", id, e);
            return false;
        }
    }

    /**
     * Удаляет пользовательскую валюту (внешнюю или текстовую) с диска/из репозитория и из реестра.
     *
     * <p>Встроенные валюты из {@link #registerStoredCurrency(IStoredCurrency)} (например {@code sdm:coin})
     * удалить нельзя, но можно удалить пользовательскую валюту с тем же ID, которая их перекрывает.</p>
     *
     * @return {@code true}, если что-то было удалено
     */
    public static boolean deleteCurrency(ResourceLocation id) {
        if (id == null) {
            return false;
        }

        if (STORED_CURRENCIES.containsKey(id) && !CURRENCIES.containsKey(id) && !CUSTOM_STORED_CURRENCIES.containsKey(id)) {
            return false;
        }

        try {
            Repository<ResourceLocation, ICurrency> repo = repository;
            if (repo != null) {
                repo.delete(id);
            }

            // Для MongoDB заодно убираем возможный устаревший локальный файл.
            deleteCurrencyFile(id);
            boolean removed = CURRENCIES.remove(id) != null;
            removed |= CUSTOM_STORED_CURRENCIES.remove(id) != null;
            SDMEconomyPlatform.broadcastCurrencies();
            LOGGER.info("Deleted currency with id: '{}'", id);
            return removed;
        } catch (Exception e) {
            LOGGER.error("Failed to delete currency {}", id, e);
            return false;
        }
    }

    /**
     * Ищет внешнюю валюту по строковому ID.
     *
     * @param id ID валюты; без пространства имён используется {@code sdm}, не {@code null}
     * @return валюта или {@code null}, если ID некорректен либо отсутствует в реестре
     * @throws NullPointerException если {@code id} равен {@code null}
     */
    @Nullable
    public static IExternalCurrency getCurrency(String id) {
        Objects.requireNonNull(id, "id");
        ResourceLocation currencyId = id.contains(":")
                ? ResourceLocation.tryParse(id)
                : ResourceLocation.tryBuild("sdm", id);
        return currencyId == null ? null : getCurrency(currencyId);
    }

    @Nullable
    public static IExternalCurrency getCurrency(@Nullable ResourceLocation id) {
        return id == null ? null : CURRENCIES.get(id);
    }

    @Nullable
    public static IStoredCurrency getStoredCurrency(@Nullable ResourceLocation id) {
        if (id == null) {
            return null;
        }
        IStoredCurrency custom = CUSTOM_STORED_CURRENCIES.get(id);
        return custom == null ? STORED_CURRENCIES.get(id) : custom;
    }

    @Nullable
    public static ICurrency getAnyCurrency(@Nullable ResourceLocation id) {
        IExternalCurrency external = getCurrency(id);
        if (external != null) {
            return external;
        }

        return getStoredCurrency(id);
    }

    public static Map<ResourceLocation, IExternalCurrency> getCurrenciesMap() {
        return new Object2ObjectOpenHashMap<>(CURRENCIES);
    }

    public static Map<ResourceLocation, IStoredCurrency> getStoredCurrenciesMap() {
        Object2ObjectOpenHashMap<ResourceLocation, IStoredCurrency> currencies = new Object2ObjectOpenHashMap<>(STORED_CURRENCIES);
        currencies.putAll(CUSTOM_STORED_CURRENCIES);
        return currencies;
    }

    public static Map<ResourceLocation, ICurrency> getAllCurrenciesMap() {
        Object2ObjectOpenHashMap<ResourceLocation, ICurrency> currencies = new Object2ObjectOpenHashMap<>();
        currencies.putAll(STORED_CURRENCIES);
        currencies.putAll(CUSTOM_STORED_CURRENCIES);
        currencies.putAll(CURRENCIES);
        return currencies;
    }

    public static Collection<IExternalCurrency> getCurrencies() {
        return new ArrayList<>(CURRENCIES.values());
    }

    public static void forEachCurrencies(BiConsumer<ResourceLocation, IExternalCurrency> iterator) {
        getCurrenciesMap().forEach(iterator);
    }

    public static void reload() {
        Repository<ResourceLocation, ICurrency> repo = repository;
        CURRENCIES.clear();
        CUSTOM_STORED_CURRENCIES.clear();

        if (repo != null) {
            repo.findAll().values().forEach(SDMEconomyCurrencyRegistry::putLoaded);
            migrateCurrencyFiles(repo);
        } else {
            readCurrencyFiles(SDMEconomyPlatform.getCurrenciesDir(), false)
                    .forEach(file -> putLoaded(file.currency()));
        }
    }

    public static void reload(Path configDir) {
        CURRENCIES.clear();
        CUSTOM_STORED_CURRENCIES.clear();
        readCurrencyFiles(configDir, false).forEach(file -> putLoaded(file.currency()));
    }

    /**
     * Кладёт валюту в нужную карту и убирает её из другой: один ID — один вид валюты.
     */
    private static void putLoaded(@Nullable ICurrency currency) {
        if (currency == null || currency.getId() == null) {
            return;
        }

        ResourceLocation id = currency.getId();
        if (currency instanceof IExternalCurrency external) {
            CUSTOM_STORED_CURRENCIES.remove(id);
            CURRENCIES.put(id, external);
        } else if (currency instanceof IStoredCurrency stored) {
            CURRENCIES.remove(id);
            CUSTOM_STORED_CURRENCIES.put(id, stored);
        }
    }

    private static void onRemoteCurrencyChange(RepositoryChange<ResourceLocation> change) {
        if (change.kind() == RepositoryChange.Kind.DELETE) {
            deleteRemoteCurrency(change.key());
        } else {
            reloadRemoteCurrency(change.key());
        }
    }

    /**
     * Вызывается при изменении валюты другим сервером (MongoDB change stream).
     */
    private static void reloadRemoteCurrency(ResourceLocation id) {
        Repository<ResourceLocation, ICurrency> repo = repository;
        if (repo == null || id == null) return;

        ICurrency currency = repo.find(id).orElse(null);
        if (currency == null) {
            CURRENCIES.remove(id);
            CUSTOM_STORED_CURRENCIES.remove(id);
        } else {
            putLoaded(currency);
        }

        SDMEconomyPlatform.broadcastCurrencies();
    }

    private static void deleteRemoteCurrency(ResourceLocation id) {
        if (id == null) return;
        CURRENCIES.remove(id);
        CUSTOM_STORED_CURRENCIES.remove(id);
        SDMEconomyPlatform.broadcastCurrencies();
    }

    /**
     * Переносит валюты из файлов папки {@code currencies} в репозиторий.
     *
     * <ul>
     *     <li>JSON-репозиторий работает с той же папкой, поэтому переносятся только legacy-файлы без поля
     *     {@code id} (они перезаписываются уже с ID).</li>
     *     <li>Для MongoDB (и других внешних хранилищ) переносятся все файлы, которых ещё нет в базе.
     *     После переноса файл переименовывается в {@code *.json.migrated}: база становится единственным
     *     источником, и удалённая на другом сервере валюта не "воскреснет" из локального файла.</li>
     * </ul>
     */
    private static void migrateCurrencyFiles(Repository<ResourceLocation, ICurrency> repo) {
        Path dir = SDMEconomyPlatform.getCurrenciesDir();
        boolean fileBacked = repositoryFileBacked;

        for (FileCurrency file : readCurrencyFiles(dir, fileBacked)) {
            ResourceLocation id = file.currency().getId();
            boolean known = CURRENCIES.containsKey(id) || CUSTOM_STORED_CURRENCIES.containsKey(id);
            try {
                if (!known) {
                    repo.upsert(id, file.currency());
                    putLoaded(file.currency());
                    LOGGER.info("Migrated currency '{}' from file {} to repository", id, file.path());
                }

                if (!fileBacked) {
                    Files.move(file.path(), file.path().resolveSibling(file.path().getFileName() + MIGRATED_SUFFIX),
                            StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (Exception e) {
                LOGGER.error("Failed to migrate currency '{}' from file {}", id, file.path(), e);
            }
        }
    }

    private static String currenciesCollectionName() {
        return SDMEconomyPlatform.getDataStorageConfig().mongodb.currenciesCollection;
    }

    private static String currencyStorageKey(ResourceLocation id) {
        if ("sdm".equals(id.getNamespace())) {
            return id.getPath();
        }

        return id.toString();
    }

    private static ResourceLocation currencyStorageId(String id) {
        if (id.contains(":")) {
            return ResourceLocation.tryParse(id);
        }

        return ResourceLocation.tryBuild("sdm", id);
    }

    private record FileCurrency(Path path, ICurrency currency) { }

    private static List<FileCurrency> readCurrencyFiles(Path configDir, boolean legacyOnly) {
        List<FileCurrency> out = new ArrayList<>();

        if(!Files.exists(configDir)) {
            LOGGER.error("Can't reload currencies because, currencies folder not exists!");
            return out;
        }

        try (Stream<Path> files = Files.walk(configDir)) {
            files
                    .filter(Files::isRegularFile)
                    .filter(path -> FilenameUtils.getExtension(path.getFileName().toString()).equals("json"))
                    .sorted()
                    .forEach(path -> {
                        ICurrency currency = readCurrencyFile(configDir, path, legacyOnly);
                        if (currency != null) {
                            out.add(new FileCurrency(path, currency));
                        }
                    });
        } catch (IOException e) {
            LOGGER.error("Can't reload currencies from {}", configDir, e);
        }

        return out;
    }

    @Nullable
    private static ICurrency readCurrencyFile(Path root, Path file, boolean legacyOnly) {
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            final JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            if (legacyOnly && json.has(ID_FIELD)) {
                return null;
            }

            ICurrency currency = isTextCurrencyJson(json)
                    ? deserializeTextCurrency(root, file, json)
                    : deserializeCurrency(root, file, json);
            if (currency != null) {
                LOGGER.info("Loaded currency: {}", currency.getId());
            }
            return currency;
        } catch (Exception e) {
            LOGGER.error("Error loading currency from file '{}'", file.getFileName(), e);
            return null;
        }
    }

    public static CompoundTag serializeCurrencies() {
        CompoundTag nbt = new CompoundTag();

        ListTag nbtCurrencies = new ListTag();
        for (Map.Entry<ResourceLocation, IExternalCurrency> entry : CURRENCIES.entrySet()) {
            ResourceLocation key = entry.getKey();
            IExternalCurrency value = entry.getValue();
            final ICurrencyType<?> type = TYPES_BY_CLASS.get(value.getClass());
            if (type == null) continue;
            final ResourceLocation typeId = TYPE_IDS_BY_CLASS.get(type.getOwnerClass());
            if (typeId == null) continue;

            CompoundTag data = new CompoundTag();
            data.putString("key", key.toString());
            data.putString(TYPE_FIELD, typeId.toString());
            data.put("data", serializeNbtUnchecked(type, value));
            nbtCurrencies.add(data);
        }

        for (Map.Entry<ResourceLocation, IStoredCurrency> entry : CUSTOM_STORED_CURRENCIES.entrySet()) {
            CompoundTag data = new CompoundTag();
            data.putString("key", entry.getKey().toString());
            data.putString(TYPE_FIELD, TEXT_TYPE_ID.toString());
            data.put("data", serializeTextCurrency(entry.getValue()));
            nbtCurrencies.add(data);
        }

        nbt.put("currencies", nbtCurrencies);
        return nbt;
    }

    public static Object2ObjectOpenHashMap<ResourceLocation, IExternalCurrency> deserializeCurrencies(CompoundTag nbt) {
        if(!nbt.contains("currencies")) return new Object2ObjectOpenHashMap<>();

        Object2ObjectOpenHashMap<ResourceLocation, IExternalCurrency> out = new Object2ObjectOpenHashMap<>();

        ListTag nbtCurrencies = (ListTag) nbt.get("currencies");
        for (Tag nbtCurrency : nbtCurrencies) {
            CompoundTag data = (CompoundTag) nbtCurrency;

            ResourceLocation id = ResourceLocation.tryParse(NbtExtern.getString(data, "key"));
            if (id == null) {
                LOGGER.error("Invalid currency id in network data: {}", NbtExtern.getString(data, "key"));
                continue;
            }

            if (isTextCurrencyType(data)) {
                continue;
            }

            ICurrencyType<?> type = readNetworkCurrencyType(data);
            if(type == null) {
                continue;
            }

            // Одна битая валюта не должна ломать синхронизацию всех остальных.
            try {
                IExternalCurrency obj = deserializeNbtUnchecked(type, id, data.get("data"));
                if (obj != null) {
                    out.put(id, obj);
                }
            } catch (Exception e) {
                LOGGER.error("Failed to deserialize currency {} from network data", id, e);
            }
        }

        return out;
    }

    public static Object2ObjectOpenHashMap<ResourceLocation, IStoredCurrency> deserializeStoredCurrencies(CompoundTag nbt) {
        if(!nbt.contains("currencies")) return new Object2ObjectOpenHashMap<>();

        Object2ObjectOpenHashMap<ResourceLocation, IStoredCurrency> out = new Object2ObjectOpenHashMap<>();

        ListTag nbtCurrencies = (ListTag) nbt.get("currencies");
        for (Tag nbtCurrency : nbtCurrencies) {
            CompoundTag data = (CompoundTag) nbtCurrency;
            if (!isTextCurrencyType(data)) {
                continue;
            }

            ResourceLocation id = ResourceLocation.tryParse(NbtExtern.getString(data, "key"));
            if (id == null) {
                LOGGER.error("Invalid stored currency id in network data: {}", NbtExtern.getString(data, "key"));
                continue;
            }

            IStoredCurrency currency = deserializeTextCurrency(id, NbtExtern.getCompound(data, "data"));
            if (currency != null) {
                out.put(id, currency);
            }
        }

        return out;
    }

    private static JsonObject serializeRepositoryCurrency(ICurrency currency) {
        if (currency instanceof IExternalCurrency external) {
            return serializeExternalCurrency(external);
        }

        if (currency instanceof IStoredCurrency stored) {
            JsonObject json = serializeTextCurrencyJson(stored);
            json.addProperty(ID_FIELD, stored.getId().toString());
            return json;
        }

        throw new IllegalStateException("Unsupported currency class " + currency.getClass().getName());
    }

    @SuppressWarnings("unchecked")
    private static <T extends IExternalCurrency> JsonObject serializeExternalCurrency(T currency) {
        ICurrencyType<T> type = (ICurrencyType<T>) TYPES_BY_CLASS.get(currency.getClass());
        if (type == null) {
            throw new IllegalStateException("No ICurrencyType registered for class " + currency.getClass().getName());
        }

        JsonObject json = type.serialize(currency);
        json.addProperty(ID_FIELD, currency.getId().toString());
        return json;
    }

    @Nullable
    private static ICurrency deserializeRepositoryCurrency(JsonObject json) {
        if (isTextCurrencyJson(json)) {
            return deserializeTextCurrency(null, null, json);
        }
        return deserializeCurrency(null, null, json);
    }

    @Nullable
    private static IExternalCurrency deserializeCurrency(@Nullable Path root, @Nullable Path file, JsonObject json) {
        ResourceLocation currencyId = readCurrencyId(root, file, json);
        if (currencyId == null) {
            LOGGER.error("Failed to load currency: invalid or missing currency id");
            return null;
        }

        if (!json.has(TYPE_FIELD)) {
            LOGGER.error("Failed to load currency '{}': missing '{}' field", currencyId, TYPE_FIELD);
            return null;
        }

        ResourceLocation typeId = ResourceLocation.tryParse(json.get(TYPE_FIELD).getAsString());
        ICurrencyType<?> typeFactory = typeId == null ? null : TYPES.get(typeId);
        if (typeFactory == null) {
            LOGGER.error("Unknown currency type '{}' for currency '{}'", typeId, currencyId);
            return null;
        }

        return typeFactory.deserialize(currencyId, json);
    }

    private static Path currencyFile(Path root, ResourceLocation id) {
        if ("sdm".equals(id.getNamespace())) {
            return root.resolve(id.getPath() + ".json");
        }

        return root.resolve(id.getNamespace()).resolve(id.getPath() + ".json");
    }

    @SuppressWarnings("unchecked")
    private static <T extends IExternalCurrency> void saveCurrencyToFile(T currency, ICurrencyType<T> type) throws IOException {
        ResourceLocation id = currency.getId();
        JsonObject json = type.serialize(currency);
        json.addProperty(ID_FIELD, id.toString());

        File file = currencyFile(SDMEconomyPlatform.getCurrenciesDir(), id).toFile();
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Failed to create currency directory: " + parent);
        }

        try (Writer writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            GSON.toJson(json, writer);
        }
    }

    private static void saveStoredCurrencyToFile(SimpleTextCurrency currency) throws IOException {
        ResourceLocation id = currency.getId();
        JsonObject json = serializeTextCurrencyJson(currency);
        json.addProperty(ID_FIELD, id.toString());

        File file = currencyFile(SDMEconomyPlatform.getCurrenciesDir(), id).toFile();
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Failed to create currency directory: " + parent);
        }

        try (Writer writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            GSON.toJson(json, writer);
        }
    }

    private static void deleteCurrencyFile(ResourceLocation id) throws IOException {
        Files.deleteIfExists(currencyFile(SDMEconomyPlatform.getCurrenciesDir(), id));
    }

    @Nullable
    private static ResourceLocation readCurrencyId(@Nullable Path root, @Nullable Path file, JsonObject json) {
        if (json.has(ID_FIELD)) {
            return ResourceLocation.tryParse(json.get(ID_FIELD).getAsString());
        }

        if (root == null || file == null) {
            return null;
        }

        Path relative = root.relativize(file);
        int nameCount = relative.getNameCount();
        if (nameCount <= 1) {
            return ResourceLocation.tryBuild("sdm", FilenameUtils.removeExtension(file.getFileName().toString()));
        }

        String namespace = relative.getName(0).toString();
        StringBuilder path = new StringBuilder();
        for (int i = 1; i < nameCount; i++) {
            if (path.length() > 0) {
                path.append('/');
            }
            path.append(relative.getName(i));
        }

        return ResourceLocation.tryBuild(namespace, FilenameUtils.removeExtension(path.toString()).replace('\\', '/'));
    }

    private static boolean isTextCurrencyJson(JsonObject json) {
        if (json == null || !json.has(TYPE_FIELD)) {
            return false;
        }

        ResourceLocation typeId = ResourceLocation.tryParse(json.get(TYPE_FIELD).getAsString());
        return TEXT_TYPE_ID.equals(typeId);
    }

    private static boolean isTextCurrencyType(CompoundTag data) {
        if (data == null || !data.contains(TYPE_FIELD)) {
            return false;
        }

        return TEXT_TYPE_ID.equals(ResourceLocation.tryParse(NbtExtern.getString(data, TYPE_FIELD)));
    }

    @Nullable
    private static IStoredCurrency deserializeTextCurrency(@Nullable Path root, @Nullable Path file, JsonObject json) {
        ResourceLocation id = readCurrencyId(root, file, json);
        if (id == null) {
            LOGGER.error("Failed to load stored currency: invalid or missing currency id");
            return null;
        }

        String displayName = json.has(DISPLAY_NAME_FIELD) ? json.get(DISPLAY_NAME_FIELD).getAsString() : id.toString();
        String iconText = json.has(ICON_TEXT_FIELD) ? json.get(ICON_TEXT_FIELD).getAsString() : "$";
        ResourceLocation iconTexture = json.has("icon_texture") ? ResourceLocation.tryParse(json.get("icon_texture").getAsString()) : null;
        return new SimpleTextCurrency(id, displayName, iconText, iconTexture);
    }

    @Nullable
    private static IStoredCurrency deserializeTextCurrency(ResourceLocation id, CompoundTag tag) {
        if (id == null) {
            return null;
        }

        String displayName = tag == null || !tag.contains(DISPLAY_NAME_FIELD) ? id.toString() : NbtExtern.getString(tag, DISPLAY_NAME_FIELD);
        String iconText = tag == null || !tag.contains(ICON_TEXT_FIELD) ? "$" : NbtExtern.getString(tag, ICON_TEXT_FIELD);
        ResourceLocation iconTexture = tag != null && tag.contains("icon_texture") ? ResourceLocation.tryParse(NbtExtern.getString(tag, "icon_texture")) : null;
        return new SimpleTextCurrency(id, displayName, iconText, iconTexture);
    }

    private static JsonObject serializeTextCurrencyJson(IStoredCurrency currency) {
        SimpleTextCurrency textCurrency = toSimpleTextCurrency(currency);
        JsonObject json = new JsonObject();
        json.addProperty(TYPE_FIELD, TEXT_TYPE_ID.toString());
        json.addProperty(DISPLAY_NAME_FIELD, textCurrency.getDisplayNameValue());
        json.addProperty(ICON_TEXT_FIELD, textCurrency.getIconText());
        if (textCurrency.getIconTexture() != null) {
            json.addProperty("icon_texture", textCurrency.getIconTexture().toString());
        }
        return json;
    }

    private static CompoundTag serializeTextCurrency(IStoredCurrency currency) {
        SimpleTextCurrency textCurrency = toSimpleTextCurrency(currency);
        CompoundTag tag = new CompoundTag();
        tag.putString(DISPLAY_NAME_FIELD, textCurrency.getDisplayNameValue());
        tag.putString(ICON_TEXT_FIELD, textCurrency.getIconText());
        if (textCurrency.getIconTexture() != null) {
            tag.putString("icon_texture", textCurrency.getIconTexture().toString());
        }
        return tag;
    }

    private static SimpleTextCurrency toSimpleTextCurrency(IStoredCurrency currency) {
        if (currency instanceof SimpleTextCurrency textCurrency) {
            return textCurrency;
        }

        String displayName = currency.getDisplayName() == null
                ? currency.getId().toString()
                : currency.getDisplayName().getString();
        String iconText = "$";
        ResourceLocation iconTexture = null;
        if (currency.getIcon() != null) {
            if (currency.getIcon().type() == dev.sixik.sdmshop2.libs.sdmeconomy.icons.IconType.TEXTURE) {
                if (currency.getIcon().icon() instanceof ResourceLocation loc) {
                    iconTexture = loc;
                } else if (currency.getIcon().icon() instanceof String text) {
                    if (text.contains(":") || text.contains("/") || text.endsWith(".png")) {
                        iconTexture = ResourceLocation.tryParse(text);
                    } else {
                        iconText = text;
                    }
                }
            } else if (currency.getIcon().type() == dev.sixik.sdmshop2.libs.sdmeconomy.icons.IconType.TEXT
                    && currency.getIcon().icon() instanceof String text) {
                iconText = text;
            }
        }
        return new SimpleTextCurrency(currency.getId(), displayName, iconText, iconTexture);
    }

    @Nullable
    private static ICurrencyType<?> readNetworkCurrencyType(CompoundTag data) {
        if (data.contains(TYPE_FIELD)) {
            ResourceLocation typeId = ResourceLocation.tryParse(NbtExtern.getString(data, TYPE_FIELD));
            ICurrencyType<?> type = typeId == null ? null : TYPES.get(typeId);
            if (type == null) {
                LOGGER.error("Unknown currency type: {}", typeId);
            }
            return type;
        }

        if (data.contains(LEGACY_OWNER_FIELD)) {
            try {
                Class<?> clz = Class.forName(NbtExtern.getString(data, LEGACY_OWNER_FIELD));
                ICurrencyType<?> type = TYPES_BY_CLASS.get(clz);
                if (type == null) {
                    LOGGER.error("Unknown legacy currency owner type: {}", clz.getName());
                }
                return type;
            } catch (ClassNotFoundException e) {
                LOGGER.error("Unknown legacy currency owner type: {}", NbtExtern.getString(data, LEGACY_OWNER_FIELD));
            }
        }

        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Tag serializeNbtUnchecked(ICurrencyType type, IExternalCurrency currency) {
        return type.serializeNbt(currency);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static IExternalCurrency deserializeNbtUnchecked(ICurrencyType type, ResourceLocation id, Tag tag) {
        return (IExternalCurrency) type.deserializeNbt(id, tag);
    }
}
