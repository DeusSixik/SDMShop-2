package dev.sixik.sdmshop2.libs.sdmeconomy;

import dev.sixik.sdmshop2.utils.Ids;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sixik.sdmal.api.repository.ChangeAwareRepository;
import dev.sixik.sdmal.api.repository.RepositoryChange;
import dev.sixik.sdmal.api.repository.RepositoryDefinition;
import dev.sixik.sdmal.api.repository.RepositoryManager;
import dev.sixik.sdmal.api.repository.RepositorySubscription;
import dev.sixik.sdmshop2.libs.platform.utils.repository.JsonObjectCodec;
import dev.sixik.sdmshop2.libs.platform.utils.repository.LegacyJsonRepositoryManager;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.RegistrySnapshot;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.TestStoredCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.BasicCoinCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.ExternalItemCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.SimpleTextCurrency;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import static dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.id;
import static org.junit.jupiter.api.Assertions.*;

class SDMEconomyCurrencyRegistryTest {

    private static final ResourceLocation ITEM_TYPE_ID = Ids.of("minecraft", "item");

    @TempDir
    Path tempDir;

    private RegistrySnapshot snapshot;
    private Path currenciesDir;

    @BeforeAll
    static void init() {
        EconomyTestSupport.bootstrap();
    }

    @BeforeEach
    void isolate() {
        snapshot = EconomyTestSupport.snapshot();
        currenciesDir = EconomyTestSupport.isolateCurrencies(tempDir);
        SDMEconomyCurrencyRegistry.registerType(ITEM_TYPE_ID, ExternalItemCurrency.TYPE);
    }

    @AfterEach
    void restore() {
        snapshot.restore();
    }

    private static ExternalItemCurrency diamonds(ResourceLocation id) {
        return new ExternalItemCurrency(id, new ItemStack(Items.DIAMOND));
    }

    // ---- регистрация и поиск ----

    @Test
    void builtInCoinIsAvailable() {
        assertSame(BasicCoinCurrency.CURRENCY, SDMEconomyCurrencyRegistry.getStoredCurrency(BasicCoinCurrency.ID));
        assertSame(BasicCoinCurrency.CURRENCY, SDMEconomyCurrencyRegistry.getAnyCurrency(BasicCoinCurrency.ID));
        assertTrue(SDMEconomyCurrencyRegistry.getAllCurrenciesMap().containsKey(BasicCoinCurrency.ID));
    }

    @Test
    void registerAndSaveExternalCurrencyWritesFileAndRegisters() throws Exception {
        assertTrue(SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(id("gems"))));

        assertNotNull(SDMEconomyCurrencyRegistry.getCurrency(id("gems")));
        assertSame(SDMEconomyCurrencyRegistry.getCurrency(id("gems")), SDMEconomyCurrencyRegistry.getAnyCurrency(id("gems")));
        assertEquals(1, SDMEconomyCurrencyRegistry.getCurrencies().size());

        Path file = currenciesDir.resolve("sdm_test").resolve("gems.json");
        assertTrue(Files.isRegularFile(file), "не-sdm namespace кладётся в подпапку");
        JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        assertEquals("minecraft:item", json.get("type").getAsString());
        assertEquals("sdm_test:gems", json.get("id").getAsString());
    }

    @Test
    void sdmNamespaceCurrencyIsSavedAtRoot() {
        assertTrue(SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(Ids.of("sdm", "gems_root"))));
        assertTrue(Files.isRegularFile(currenciesDir.resolve("gems_root.json")));
        assertNotNull(SDMEconomyCurrencyRegistry.getCurrency("gems_root"), "строковый ID без namespace = sdm");
        assertNotNull(SDMEconomyCurrencyRegistry.getCurrency("sdm:gems_root"));
    }

    @Test
    void currencyWithoutRegisteredTypeIsRejected() {
        IExternalCurrency mock = Mockito.mock(IExternalCurrency.class);
        Mockito.when(mock.getId()).thenReturn(id("mocked"));

        assertFalse(SDMEconomyCurrencyRegistry.registerAndSaveCurrency(mock));
        assertNull(SDMEconomyCurrencyRegistry.getCurrency(id("mocked")));
    }

    /**
     * Регрессия: валюта-предмет с пустым предметом успешно сохранялась,
     * но после перезагрузки молча пропадала (тип бросал исключение при чтении).
     */
    @Test
    void currencyThatCannotBeLoadedBackIsNotSaved() {
        ExternalItemCurrency broken = new ExternalItemCurrency(id("air"), ItemStack.EMPTY);

        assertFalse(SDMEconomyCurrencyRegistry.registerAndSaveCurrency(broken));
        assertNull(SDMEconomyCurrencyRegistry.getCurrency(id("air")));
        assertFalse(Files.exists(currenciesDir.resolve("sdm_test").resolve("air.json")));
    }

    @Test
    void registerAndSaveStoredCurrencyConvertsToSimpleText() {
        TestStoredCurrency custom = new TestStoredCurrency("custom");

        assertTrue(SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(custom));

        SimpleTextCurrency stored = assertInstanceOf(SimpleTextCurrency.class, SDMEconomyCurrencyRegistry.getStoredCurrency(id("custom")));
        assertEquals("Test custom", stored.getDisplayNameValue());
        assertEquals("T", stored.getIconText());
        assertTrue(SDMEconomyCurrencyRegistry.getStoredCurrenciesMap().containsKey(id("custom")));
    }

    @Test
    void nullLookupsReturnNull() {
        assertNull(SDMEconomyCurrencyRegistry.getCurrency((ResourceLocation) null));
        assertNull(SDMEconomyCurrencyRegistry.getStoredCurrency(null));
        assertNull(SDMEconomyCurrencyRegistry.getAnyCurrency(null));
        assertThrows(NullPointerException.class, () -> SDMEconomyCurrencyRegistry.getCurrency((String) null));
        assertNull(SDMEconomyCurrencyRegistry.getCurrency("Bad Id!:x"));
        assertFalse(SDMEconomyCurrencyRegistry.deleteCurrency(null));
    }

    @Test
    void returnedMapsAreCopies() {
        SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(id("gems")));
        SDMEconomyCurrencyRegistry.getCurrenciesMap().clear();
        SDMEconomyCurrencyRegistry.getAllCurrenciesMap().clear();
        SDMEconomyCurrencyRegistry.getStoredCurrenciesMap().clear();

        assertNotNull(SDMEconomyCurrencyRegistry.getCurrency(id("gems")));
        assertNotNull(SDMEconomyCurrencyRegistry.getStoredCurrency(BasicCoinCurrency.ID));
    }

    // ---- удаление ----

    @Test
    void deleteRemovesExternalAndStoredCurrencies() {
        SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(id("gems")));
        SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new TestStoredCurrency("custom"));

        assertTrue(SDMEconomyCurrencyRegistry.deleteCurrency(id("gems")));
        assertTrue(SDMEconomyCurrencyRegistry.deleteCurrency(id("custom")));

        assertNull(SDMEconomyCurrencyRegistry.getAnyCurrency(id("gems")));
        assertNull(SDMEconomyCurrencyRegistry.getAnyCurrency(id("custom")));
        assertFalse(Files.exists(currenciesDir.resolve("sdm_test").resolve("gems.json")));
        assertFalse(Files.exists(currenciesDir.resolve("sdm_test").resolve("custom.json")));
        assertFalse(SDMEconomyCurrencyRegistry.deleteCurrency(id("gems")), "повторное удаление ничего не удаляет");
    }

    @Test
    void builtInCoinCannotBeDeleted() {
        assertFalse(SDMEconomyCurrencyRegistry.deleteCurrency(BasicCoinCurrency.ID));
        assertSame(BasicCoinCurrency.CURRENCY, SDMEconomyCurrencyRegistry.getStoredCurrency(BasicCoinCurrency.ID));
    }

    /**
     * Регрессия: через API можно было сохранить свою валюту с ID {@code sdm:coin}, которая
     * перекрывала встроенную, но deleteCurrency(sdm:coin) всегда возвращал false — переопределение
     * нельзя было убрать без ручного удаления файла.
     */
    @Test
    void overrideOfBuiltInCoinCanBeDeletedButBuiltInRemains() {
        SimpleTextCurrency override = new SimpleTextCurrency(BasicCoinCurrency.ID, "Gold coins", "G");
        assertTrue(SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(override));
        assertSame(override, SDMEconomyCurrencyRegistry.getStoredCurrency(BasicCoinCurrency.ID));

        assertTrue(SDMEconomyCurrencyRegistry.deleteCurrency(BasicCoinCurrency.ID));

        assertSame(BasicCoinCurrency.CURRENCY, SDMEconomyCurrencyRegistry.getStoredCurrency(BasicCoinCurrency.ID));
        assertFalse(Files.exists(currenciesDir.resolve("coin.json")));
    }

    // ---- смена вида валюты ----

    /**
     * Регрессия: смена валюты с ITEM на TEXT в редакторе оставляла старую валюту-предмет
     * в CURRENCIES, и getAnyCurrency() продолжал возвращать её.
     */
    @Test
    void switchingItemToTextReplacesCurrency() throws Exception {
        SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(id("switch")));

        assertTrue(SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("switch"), "Switch", "S")));

        assertInstanceOf(SimpleTextCurrency.class, SDMEconomyCurrencyRegistry.getAnyCurrency(id("switch")));
        assertNull(SDMEconomyCurrencyRegistry.getCurrency(id("switch")));

        SDMEconomyCurrencyRegistry.reload(currenciesDir);
        assertInstanceOf(SimpleTextCurrency.class, SDMEconomyCurrencyRegistry.getAnyCurrency(id("switch")));
    }

    @Test
    void switchingTextToItemReplacesCurrency() {
        SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("switch"), "Switch", "S"));

        assertTrue(SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(id("switch"))));

        assertInstanceOf(ExternalItemCurrency.class, SDMEconomyCurrencyRegistry.getAnyCurrency(id("switch")));
        assertFalse(SDMEconomyCurrencyRegistry.getStoredCurrenciesMap().containsKey(id("switch")));

        SDMEconomyCurrencyRegistry.reload(currenciesDir);
        assertInstanceOf(ExternalItemCurrency.class, SDMEconomyCurrencyRegistry.getAnyCurrency(id("switch")));
        assertNull(SDMEconomyCurrencyRegistry.getStoredCurrency(id("switch")));
    }

    // ---- загрузка из файлов ----

    @Test
    void reloadReadsSavedAndLegacyFiles() throws Exception {
        SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(id("gems")));
        SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("tokens"), "Tokens", "T", id("icons/t.png")));

        // legacy-файлы: без поля id, ID берётся из пути
        Files.writeString(currenciesDir.resolve("legacy_emerald.json"),
                "{\"type\":\"minecraft:item\",\"item\":\"minecraft:emerald\"}");
        Path nested = Files.createDirectories(currenciesDir.resolve("other_mod").resolve("sub"));
        Files.writeString(nested.resolve("deep.json"), "{\"type\":\"sdm:text\",\"display_name\":\"Deep\"}");
        // мусор не должен ломать загрузку остальных
        Files.writeString(currenciesDir.resolve("broken.json"), "{ not json");
        Files.writeString(currenciesDir.resolve("unknown_type.json"), "{\"type\":\"sdm_test:nope\"}");
        Files.writeString(currenciesDir.resolve("bad_type.json"), "{\"type\":\"Bad Type!\"}");
        Files.writeString(currenciesDir.resolve("no_type.json"), "{\"id\":\"sdm_test:no_type\"}");
        Files.writeString(currenciesDir.resolve("readme.txt"), "ignored");

        SDMEconomyCurrencyRegistry.reload(currenciesDir);

        assertInstanceOf(ExternalItemCurrency.class, SDMEconomyCurrencyRegistry.getCurrency(id("gems")));
        ExternalItemCurrency emerald = assertInstanceOf(ExternalItemCurrency.class,
                SDMEconomyCurrencyRegistry.getCurrency(Ids.of("sdm", "legacy_emerald")));
        assertEquals(Items.EMERALD, emerald.getItemType().getItem());
        SimpleTextCurrency tokens = assertInstanceOf(SimpleTextCurrency.class, SDMEconomyCurrencyRegistry.getStoredCurrency(id("tokens")));
        assertEquals(id("icons/t.png"), tokens.getIconTexture());
        SimpleTextCurrency deep = assertInstanceOf(SimpleTextCurrency.class,
                SDMEconomyCurrencyRegistry.getStoredCurrency(Ids.of("other_mod", "sub/deep")));
        assertEquals("Deep", deep.getDisplayNameValue());
        assertEquals(2, SDMEconomyCurrencyRegistry.getCurrencies().size());
    }

    @Test
    void reloadOfMissingDirectoryClearsCustomCurrencies() {
        SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new TestStoredCurrency("custom"));
        SDMEconomyCurrencyRegistry.reload(tempDir.resolve("does-not-exist"));

        assertNull(SDMEconomyCurrencyRegistry.getStoredCurrency(id("custom")));
        assertNotNull(SDMEconomyCurrencyRegistry.getStoredCurrency(BasicCoinCurrency.ID));
    }

    /**
     * Регрессия: файлы валют писались FileWriter/FileReader в кодировке системы
     * (на Windows + Java 17 — cp1251), а репозиторий читает их в UTF-8 — кириллица ломалась.
     */
    @Test
    void currencyFilesAreUtf8() throws Exception {
        SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("rub"), "Рубли", "₽"));

        String raw = new String(Files.readAllBytes(currenciesDir.resolve("sdm_test").resolve("rub.json")), StandardCharsets.UTF_8);
        assertTrue(raw.contains("Рубли"));
        assertTrue(raw.contains("₽"));

        SDMEconomyCurrencyRegistry.reload(currenciesDir);
        SimpleTextCurrency rub = (SimpleTextCurrency) SDMEconomyCurrencyRegistry.getStoredCurrency(id("rub"));
        assertEquals("Рубли", rub.getDisplayNameValue());
        assertEquals("₽", rub.getIconText());
    }

    // ---- сетевая синхронизация ----

    @Test
    void networkNbtRoundTripSplitsExternalAndStored() {
        SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(id("gems")));
        SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("tokens"), "Tokens", "T"));
        SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("tex"), "Tex", "", id("icons/x.png")));

        CompoundTag nbt = SDMEconomyCurrencyRegistry.serializeCurrencies();
        Map<ResourceLocation, IExternalCurrency> external = SDMEconomyCurrencyRegistry.deserializeCurrencies(nbt);
        Map<ResourceLocation, IStoredCurrency> stored = SDMEconomyCurrencyRegistry.deserializeStoredCurrencies(nbt);

        assertEquals(1, external.size());
        assertEquals(Items.DIAMOND, ((ExternalItemCurrency) external.get(id("gems"))).getItemType().getItem());
        assertEquals(2, stored.size());
        assertEquals("Tokens", ((SimpleTextCurrency) stored.get(id("tokens"))).getDisplayNameValue());
        assertEquals(id("icons/x.png"), ((SimpleTextCurrency) stored.get(id("tex"))).getIconTexture());
    }

    @Test
    void deserializeWithoutCurrenciesKeyIsEmpty() {
        assertTrue(SDMEconomyCurrencyRegistry.deserializeCurrencies(new CompoundTag()).isEmpty());
        assertTrue(SDMEconomyCurrencyRegistry.deserializeStoredCurrencies(new CompoundTag()).isEmpty());
    }

    /**
     * Регрессия: одна битая запись (некорректный тип или предмет, который не читается)
     * роняла обработку всего пакета SendDynamicCurrencyS2C, и клиент оставался без валют.
     */
    @Test
    void corruptNetworkEntriesAreSkipped() {
        SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(id("gems")));
        CompoundTag nbt = SDMEconomyCurrencyRegistry.serializeCurrencies();
        ListTag list = (ListTag) nbt.get("currencies");

        CompoundTag badType = new CompoundTag();
        badType.putString("key", "sdm_test:bad_type");
        badType.putString("type", "Bad Type!");
        badType.put("data", new CompoundTag());
        list.add(badType);

        CompoundTag emptyItem = new CompoundTag();
        emptyItem.putString("key", "sdm_test:empty_item");
        emptyItem.putString("type", "minecraft:item");
        emptyItem.put("data", new CompoundTag());
        list.add(emptyItem);

        CompoundTag badKey = new CompoundTag();
        badKey.putString("key", "Bad Key!");
        badKey.putString("type", "minecraft:item");
        list.add(badKey);

        CompoundTag legacyUnknownOwner = new CompoundTag();
        legacyUnknownOwner.putString("key", "sdm_test:legacy");
        legacyUnknownOwner.putString("owner", "com.example.Missing");
        list.add(legacyUnknownOwner);

        Map<ResourceLocation, IExternalCurrency> external = assertDoesNotThrow(() -> SDMEconomyCurrencyRegistry.deserializeCurrencies(nbt));
        assertEquals(Map.of(id("gems"), external.get(id("gems"))), external);
    }

    @Test
    void legacyOwnerFieldIsResolvedByClass() {
        SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(id("gems")));
        CompoundTag nbt = SDMEconomyCurrencyRegistry.serializeCurrencies();
        CompoundTag entry = (CompoundTag) ((ListTag) nbt.get("currencies")).get(0);
        entry.remove("type");
        entry.putString("owner", ExternalItemCurrency.class.getName());

        assertNotNull(SDMEconomyCurrencyRegistry.deserializeCurrencies(nbt).get(id("gems")));
    }

    // ---- режим репозитория (JSON/MongoDB) ----

    /**
     * Регрессия: текстовые валюты писались только в локальные файлы, а не в репозиторий.
     * При MongoDB они терялись после рестарта и не были видны другим серверам.
     */
    @Test
    void textCurrenciesAreStoredInRemoteRepository() {
        InMemoryRepositoryManager manager = new InMemoryRepositoryManager();
        try (MockedStatic<SDMEconomyPlatform> platform = EconomyTestSupport.mockPlatform(currenciesDir, tempDir.resolve("players"))) {
            SDMEconomyCurrencyRegistry.initRepository(manager);

            assertTrue(SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(id("gems"))));
            assertTrue(SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("tokens"), "Жетоны", "Ж")));

            assertInstanceOf(ExternalItemCurrency.class, manager.repo.data.get(id("gems")));
            SimpleTextCurrency stored = assertInstanceOf(SimpleTextCurrency.class, manager.repo.data.get(id("tokens")),
                    "текстовая валюта уходит в репозиторий");
            assertEquals("Жетоны", stored.getDisplayNameValue());
            assertFalse(Files.exists(currenciesDir.resolve("sdm_test").resolve("tokens.json")), "без локального файла");

            SDMEconomyCurrencyRegistry.reload();

            assertNotNull(SDMEconomyCurrencyRegistry.getCurrency(id("gems")));
            assertEquals("Жетоны", ((SimpleTextCurrency) SDMEconomyCurrencyRegistry.getStoredCurrency(id("tokens"))).getDisplayNameValue());

            assertTrue(SDMEconomyCurrencyRegistry.deleteCurrency(id("tokens")));
            assertFalse(manager.repo.data.containsKey(id("tokens")));
        }
    }

    @Test
    void remoteRepositoryMigratesAllFilesOnceAndRenamesThem() throws Exception {
        Files.writeString(currenciesDir.resolve("legacy.json"), "{\"type\":\"minecraft:item\",\"item\":\"minecraft:gold_ingot\"}");
        Path textFile = Files.createDirectories(currenciesDir.resolve("sdm_test")).resolve("old_text.json");
        Files.writeString(textFile, "{\"type\":\"sdm:text\",\"id\":\"sdm_test:old_text\",\"display_name\":\"Old\"}");
        Files.writeString(currenciesDir.resolve("sdm_test").resolve("already.json"),
                "{\"type\":\"sdm:text\",\"id\":\"sdm_test:already\",\"display_name\":\"Local stale\"}");

        InMemoryRepositoryManager manager = new InMemoryRepositoryManager();
        manager.preload.put(id("already"), new SimpleTextCurrency(id("already"), "From DB", "$"));
        try (MockedStatic<SDMEconomyPlatform> platform = EconomyTestSupport.mockPlatform(currenciesDir, tempDir.resolve("players"))) {
            SDMEconomyCurrencyRegistry.initRepository(manager);

            ResourceLocation legacy = Ids.of("sdm", "legacy");
            assertInstanceOf(ExternalItemCurrency.class, manager.repo.data.get(legacy));
            assertInstanceOf(SimpleTextCurrency.class, manager.repo.data.get(id("old_text")));
            assertEquals("From DB", ((SimpleTextCurrency) SDMEconomyCurrencyRegistry.getStoredCurrency(id("already"))).getDisplayNameValue(),
                    "база важнее локального файла");
            assertEquals("currencies", manager.lastCollection);

            assertFalse(Files.exists(currenciesDir.resolve("legacy.json")));
            assertTrue(Files.exists(currenciesDir.resolve("legacy.json.migrated")));
            assertTrue(Files.exists(textFile.resolveSibling("old_text.json.migrated")));
            assertTrue(Files.exists(currenciesDir.resolve("sdm_test").resolve("already.json.migrated")));

            // удалённое удаление больше не "воскрешается" из локального файла при reload
            manager.repo.data.remove(legacy);
            manager.repo.onDelete.accept(legacy);
            SDMEconomyCurrencyRegistry.reload();
            assertNull(SDMEconomyCurrencyRegistry.getCurrency(legacy));
        }
    }

    @Test
    void remoteChangesUpdateBothCurrencyKinds() {
        InMemoryRepositoryManager manager = new InMemoryRepositoryManager();
        try (MockedStatic<SDMEconomyPlatform> platform = EconomyTestSupport.mockPlatform(currenciesDir, tempDir.resolve("players"))) {
            SDMEconomyCurrencyRegistry.initRepository(manager);

            manager.repo.data.put(id("remote"), diamonds(id("remote")));
            manager.repo.onReload.accept(id("remote"));
            assertNotNull(SDMEconomyCurrencyRegistry.getCurrency(id("remote")));

            // другой сервер сменил вид валюты на текстовую
            manager.repo.data.put(id("remote"), new SimpleTextCurrency(id("remote"), "Remote", "R"));
            manager.repo.onReload.accept(id("remote"));
            assertNull(SDMEconomyCurrencyRegistry.getCurrency(id("remote")));
            assertInstanceOf(SimpleTextCurrency.class, SDMEconomyCurrencyRegistry.getStoredCurrency(id("remote")));

            // событие обновления, но документа уже нет
            manager.repo.data.remove(id("remote"));
            manager.repo.onReload.accept(id("remote"));
            assertNull(SDMEconomyCurrencyRegistry.getAnyCurrency(id("remote")));

            SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("gone"), "Gone", "G"));
            manager.repo.onDelete.accept(id("gone"));
            assertNull(SDMEconomyCurrencyRegistry.getStoredCurrency(id("gone")));
        }
    }

    @Test
    void switchingKindsOverwritesRepositoryEntry() {
        InMemoryRepositoryManager manager = new InMemoryRepositoryManager();
        try (MockedStatic<SDMEconomyPlatform> platform = EconomyTestSupport.mockPlatform(currenciesDir, tempDir.resolve("players"))) {
            SDMEconomyCurrencyRegistry.initRepository(manager);
            SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(id("switch")));

            SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("switch"), "Switch", "S"));
            assertInstanceOf(SimpleTextCurrency.class, manager.repo.data.get(id("switch")));

            SDMEconomyCurrencyRegistry.reload();
            assertInstanceOf(SimpleTextCurrency.class, SDMEconomyCurrencyRegistry.getAnyCurrency(id("switch")));

            SDMEconomyCurrencyRegistry.registerAndSaveCurrency(diamonds(id("switch")));
            assertInstanceOf(ExternalItemCurrency.class, manager.repo.data.get(id("switch")));
            SDMEconomyCurrencyRegistry.reload();
            assertInstanceOf(ExternalItemCurrency.class, SDMEconomyCurrencyRegistry.getAnyCurrency(id("switch")));
            assertNull(SDMEconomyCurrencyRegistry.getStoredCurrency(id("switch")));
        }
    }

    /**
     * JSON-хранилище: та же папка, что и файлы валют — файлы не переименовываются,
     * текстовые валюты читаются как раньше.
     */
    @Test
    void jsonRepositoryKeepsFilesInPlace() throws Exception {
        Files.writeString(currenciesDir.resolve("legacy.json"), "{\"type\":\"minecraft:item\",\"item\":\"minecraft:gold_ingot\"}");
        try (MockedStatic<SDMEconomyPlatform> platform = EconomyTestSupport.mockPlatform(currenciesDir, tempDir.resolve("players"))) {
            SDMEconomyCurrencyRegistry.initRepository(
                    new LegacyJsonRepositoryManager(tempDir.resolve("unused")));

            assertTrue(SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("tokens"), "Жетоны", "Ж")));
            Path tokens = currenciesDir.resolve("sdm_test").resolve("tokens.json");
            assertTrue(Files.isRegularFile(tokens));
            assertTrue(Files.readString(tokens, StandardCharsets.UTF_8).contains("Жетоны"));

            JsonObject legacy = JsonParser.parseString(Files.readString(currenciesDir.resolve("legacy.json"))).getAsJsonObject();
            assertEquals("sdm:legacy", legacy.get("id").getAsString(), "legacy-файл перезаписан с id");
            assertFalse(Files.exists(currenciesDir.resolve("legacy.json.migrated")));

            SDMEconomyCurrencyRegistry.reload();
            assertNotNull(SDMEconomyCurrencyRegistry.getStoredCurrency(id("tokens")));
            assertNotNull(SDMEconomyCurrencyRegistry.getCurrency(Ids.of("sdm", "legacy")));
        }
    }

    /**
     * Репозиторий в памяти, ведёт себя как MongoDB: ничего не пишет в папку валют.
     */
    private static final class InMemoryRepositoryManager implements RepositoryManager {
        InMemoryRepository<ResourceLocation, ICurrency> repo;
        final Map<ResourceLocation, ICurrency> preload = new HashMap<>();
        String lastCollection;

        @Override
        public void close() {
        }

        @Override
        @SuppressWarnings("unchecked")
        public <K, V> ChangeAwareRepository<K, V> open(String name, RepositoryDefinition<K, V> def) {
            lastCollection = name;
            InMemoryRepository<K, V> created = new InMemoryRepository<>(def);
            repo = (InMemoryRepository<ResourceLocation, ICurrency>) created;
            repo.data.putAll(preload);
            return created;
        }
    }

    private static final class InMemoryRepository<K, V> implements ChangeAwareRepository<K, V> {
        final Map<K, V> data = new ConcurrentHashMap<>();
        final RepositoryDefinition<K, V> def;
        Consumer<RepositoryChange<K>> listener = change -> {};
        final Consumer<K> onReload = key -> listener.accept(new RepositoryChange<>(RepositoryChange.Kind.UPSERT, key));
        final Consumer<K> onDelete = key -> listener.accept(new RepositoryChange<>(RepositoryChange.Kind.DELETE, key));

        InMemoryRepository(RepositoryDefinition<K, V> def) {
            this.def = def;
        }

        @Override
        public void upsert(K id, V entity) {
            // как настоящий репозиторий: через сериализацию
            JsonObject json = JsonObjectCodec.toJsonObject(def.codec(), entity);
            V restored = JsonObjectCodec.fromJsonObject(def.codec(), JsonParser.parseString(json.toString()).getAsJsonObject());
            data.put(id, restored);
        }

        @Override
        public Optional<V> find(K id) {
            return Optional.ofNullable(data.get(id));
        }

        @Override
        public Map<K, V> findAll() {
            return new HashMap<>(data);
        }

        @Override
        public boolean delete(K id) {
            return data.remove(id) != null;
        }

        @Override
        public RepositorySubscription subscribe(Consumer<RepositoryChange<K>> listener, Consumer<Throwable> onFailure) {
            this.listener = listener;
            return () -> this.listener = change -> {};
        }
    }
}
