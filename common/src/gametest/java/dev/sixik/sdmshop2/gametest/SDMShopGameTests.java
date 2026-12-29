package dev.sixik.sdmshop2.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mongodb.MongoClientSettings;
import dev.sixik.sdmshop2.SDMShop2;
import dev.sixik.sdmshop2.libs.platform.SDMPlatform;
import dev.sixik.sdmshop2.libs.platform.ServerOperation;
import dev.sixik.sdmshop2.libs.platform.loader.PlatformEvents;
import dev.sixik.sdmshop2.libs.sdmeconomy.BankAccount;
import dev.sixik.sdmshop2.libs.sdmeconomy.IStoredCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyCurrencyRegistry;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyPlatform;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyService;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.BasicCoinCurrency;
import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopTable;
import dev.sixik.sdmshop2.libs.shop.network.ShopNetworkManager;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
import dev.sixik.sdmshop2.utils.RegistryContext;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bson.Document;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Stream;

//? if <26.1 {
import net.minecraft.gametest.framework.TestFunction;
//?}
//? if <1.20.2 {
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
//?}

/**
 * Игровые тесты SDMShop2, общие для всех лоадеров и версий Minecraft.
 * <p>
 * Тесты проверяют то, что юнит-тесты не видят: применение миксинов, события лоадера, запуск
 * серверных сервисов и сериализацию с реестрами живого сервера. Лоадерный тестовый мод
 * {@code sdmshop2_gametest} вызывает {@link #bootstrap()} при инициализации и регистрирует
 * {@link #tests()} способом, который принят в его версии (генератор {@code TestFunction} до 26.1,
 * реестр {@code test_function} и JSON {@code test_instance} начиная с 26.1).
 */
public final class SDMShopGameTests {

    /** Пространство имён тестового мода, его тестов и структур. */
    public static final String NAMESPACE = "sdmshop2_gametest";

    /** Лимит тиков одного теста: тестам с ожиданием событий хватает с запасом. */
    public static final int MAX_TICKS = 100;

    private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    /** Число вызовов {@link SDMPlatform#onReload()} — их делает {@code MixinReloadableServerResources}. */
    private static final AtomicInteger RELOADS = new AtomicInteger();
    /** Ошибки создания предмета во время {@link SDMPlatform#onReload()} (хук сработал слишком рано). */
    private static final List<String> RELOAD_ERRORS = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Игроки, для которых пришло событие входа ({@code PlayerLoggedIn}/{@code JOIN} лоадера). */
    private static final Set<UUID> JOINED = ConcurrentHashMap.newKeySet();
    /** Игроки, для которых пришло событие выхода ({@code MixinPlayerList}). */
    private static final Set<UUID> QUIT = ConcurrentHashMap.newKeySet();
    private static final AtomicBoolean BOOTSTRAPPED = new AtomicBoolean();

    static {
        register("mixin_targets_exist", SDMShopGameTests::mixinTargetsExist);
        register("server_services_started", SDMShopGameTests::serverServicesStarted);
        register("reload_hook_fired", SDMShopGameTests::reloadHookFired);
        register("player_join_event_fired", SDMShopGameTests::playerJoinEventFired);
        register("player_quit_event_fired", SDMShopGameTests::playerQuitEventFired);
        register("currency_files_loaded", SDMShopGameTests::currencyFilesLoaded);
        register("bank_account_operations", SDMShopGameTests::bankAccountOperations);
        register("shop_round_trip", SDMShopGameTests::shopRoundTrip);
        register("sends_skip_players_without_mod", SDMShopGameTests::sendsSkipPlayersWithoutMod);
    }

    private SDMShopGameTests() {
    }

    /** Регистрирует тест; исключение пишется в лог со стеком (отчёт GameTest показывает только сообщение). */
    private static void register(String name, Consumer<GameTestHelper> test) {
        TESTS.put(name, helper -> {
            try {
                test.accept(helper);
            } catch (RuntimeException | Error exception) {
                SDMShop2.LOGGER.error("Game test {}:{} threw", NAMESPACE, name, exception);
                throw exception;
            }
        });
    }

    /**
     * Подписывает счётчики на события мода. Вызывается тестовым модом при инициализации, то есть
     * до запуска сервера и первой загрузки ресурсов.
     */
    public static void bootstrap() {
        if (!BOOTSTRAPPED.compareAndSet(false, true)) return;
        SDMPlatform.addOperation(new ServerOperation() {
            @Override
            public void onReload() {
                RELOADS.incrementAndGet();
                // В момент перезагрузки мод читает валюты-предметы: предметы уже должны быть пригодны.
                try {
                    Items.DIAMOND.getDefaultInstance();
                } catch (RuntimeException exception) {
                    RELOAD_ERRORS.add(exception.toString());
                }
            }
        });
        PlatformEvents.onPlayerJoin(player -> JOINED.add(player.getUUID()));
        PlatformEvents.onPlayerQuit(player -> QUIT.add(player.getUUID()));
    }

    /**
     * @return тесты в порядке регистрации: короткое имя → тело теста.
     */
    public static Map<String, Consumer<GameTestHelper>> tests() {
        return Collections.unmodifiableMap(TESTS);
    }

    //? if <26.1 {
    /**
     * Тесты в виде {@link TestFunction} для генераторов ({@code @GameTestGenerator}) до 26.1.
     *
     * @return по одной функции на тест, в пустой структуре {@code sdmshop2_gametest:empty}.
     */
    public static Collection<TestFunction> testFunctions() {
        List<TestFunction> functions = new ArrayList<>();
        TESTS.forEach((name, test) -> functions.add(new TestFunction(
                NAMESPACE, NAMESPACE + "." + name, NAMESPACE + ":empty", MAX_TICKS, 0L, true, test)));
        return functions;
    }
    //?}

    // ------------------------------------------------------------------ tests

    /** Все цели миксинов мода (включая клиентские) существуют в этой версии Minecraft. */
    private static void mixinTargetsExist(GameTestHelper helper) {
        List<String> problems = MixinTargetValidator.validate(SDMShop2.MODID + ".mixins.json");
        check(helper, problems.isEmpty(), "Mixin targets are missing:\n  " + String.join("\n  ", problems));
        helper.succeed();
    }

    /** Серверные сервисы мода запущены событием лоадера «сервер запускается». */
    private static void serverServicesStarted(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        check(helper, RegistryContext.server() == server, "RegistryContext does not hold the running server");
        check(helper, SDMEconomyPlatform.server == server, "SDMEconomyPlatform.server is not the running server");
        check(helper, SDMEconomyService.getInstance() != null, "SDMEconomyService was not started");
        check(helper, ShopTable.Instance != null, "ShopTable was not loaded");
        check(helper, SDMShop2.getConfig() != null, "Shop config was not loaded");
        check(helper, MongoClientSettings.getDefaultCodecRegistry().get(Document.class).getEncoderClass() == Document.class,
                "The MongoDB driver bundled by SDMAL cannot load its BSON codec");
        helper.succeed();
    }

    /** {@code MixinReloadableServerResources} вызывает перезагрузку мода при загрузке ресурсов сервера. */
    private static void reloadHookFired(GameTestHelper helper) {
        check(helper, RELOADS.get() > 0, "SDMPlatform.onReload was never called: MixinReloadableServerResources did not fire");
        check(helper, RELOAD_ERRORS.isEmpty(), "SDMPlatform.onReload ran before items were usable: " + RELOAD_ERRORS);
        helper.succeed();
    }

    /** Лоадер сообщает о входе игрока в {@code PlatformEvents}. */
    private static void playerJoinEventFired(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        UUID id = player.getUUID();
        helper.succeedWhen(() -> check(helper, JOINED.contains(id), "PlatformEvents.firePlayerJoin was not called for a joined player"));
    }

    /** {@code MixinPlayerList} сообщает о выходе игрока в {@code PlatformEvents}. */
    private static void playerQuitEventFired(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        UUID id = player.getUUID();
        helper.getLevel().getServer().getPlayerList().remove(player);
        check(helper, QUIT.contains(id), "PlatformEvents.firePlayerQuit was not called: MixinPlayerList did not fire");
        helper.succeed();
    }

    /**
     * Каждый файл валюты с {@code id} загружен в реестр. Валюты-предметы читаются при загрузке ресурсов
     * и требуют уже привязанных компонентов предметов (1.21.2+).
     */
    private static void currencyFilesLoaded(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SDMEconomyPlatform.getCurrenciesDir())) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                if (!json.has("id")) continue;
                String id = json.get("id").getAsString();
                if (SDMEconomyCurrencyRegistry.getAnyCurrency(ResourceLocation.tryParse(id)) == null) {
                    missing.add(id + " (" + file.getFileName() + ")");
                }
            }
        } catch (IOException exception) {
            helper.fail("Cannot read currency files: " + exception);
        }
        check(helper, missing.isEmpty(), "Currencies were not loaded from files: " + missing);
        helper.succeed();
    }

    /** Операции со счётом и сохранение счёта на живом сервере. */
    private static void bankAccountOperations(GameTestHelper helper) {
        SDMEconomyService service = SDMEconomyService.getInstance();
        check(helper, service != null, "SDMEconomyService was not started");

        UUID id = UUID.randomUUID();
        IStoredCurrency coin = BasicCoinCurrency.CURRENCY;
        try {
            BankAccount account = service.getAccount(id);
            check(helper, account != null, "No account for a new player");

            account.setBalance(coin, BigDecimal.valueOf(100));
            check(helper, account.tryWithdraw(coin, BigDecimal.valueOf(30)), "Withdrawing 30 of 100 failed");
            assertAmount(helper, account.getBalance(coin), 70, "Balance after withdrawal");
            check(helper, !account.tryWithdraw(coin, BigDecimal.valueOf(1000)), "Withdrawing more than the balance succeeded");
            assertAmount(helper, account.getBalance(coin), 70, "Balance after a rejected withdrawal");

            BankAccount copy = new BankAccount(id);
            copy.deserializeNbt(account.serializeNbt());
            assertAmount(helper, copy.getBalance(coin), 70, "Balance after NBT round trip");
        } finally {
            service.unloadPlayer(id);
        }
        helper.succeed();
    }

    /** Магазин с предметом-иконкой переживает JSON и сетевую сериализацию с реестрами сервера. */
    /**
     * Рассылки сервер → клиент не падают на игроке без мода (mock-игрок, ванильный клиент на Fabric):
     * иначе одно исключение SDMAL обрывает рассылку всем следующим игрокам.
     */
    private static void sendsSkipPlayersWithoutMod(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        try {
            SDMEconomyPlatform.onPlayerJoin(player);
            SDMEconomyPlatform.broadcastCurrencies();
            SDMEconomyPlatform.syncPlayerAccount(player);
            ShopInstance shop = ShopInstance.createManager(ResourceLocation.tryBuild(NAMESPACE, "network_skip"), true);
            ShopNetworkManager.sendShopData(shop, player);
            ShopNetworkManager.sendLimiterData(player);
        } catch (RuntimeException exception) {
            SDMShop2.LOGGER.error("Sending to a player without the mod threw", exception);
            check(helper, false, "Sending to a player without the mod threw " + exception);
        }
        helper.succeed();
    }

    private static void shopRoundTrip(GameTestHelper helper) {
        ItemStack icon = new ItemStack(Items.IRON_SWORD);
        icon.setDamageValue(5);

        ShopInstance shop = ShopInstance.createManager(ResourceLocation.tryBuild(NAMESPACE, "round_trip"), true);
        CatalogComponent category = new CatalogComponent("weapons");
        category.setIconType(CatalogComponent.IconType.ITEM);
        category.setIconItem(icon);
        shop.getCategories().addCategory(category);

        JsonElement json = shop.serialize();
        assertCategoryIcon(helper, ShopInstance.fromJson(json), icon, "JSON");

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            shop.serializeNetwork(buf);
            assertCategoryIcon(helper, ShopInstance.fromNetwork(buf), icon, "network");
        } finally {
            buf.release();
        }

        // Магазины, загруженные с диска, тоже должны пересохраняться без потерь.
        if (ShopTable.Instance != null) {
            for (ShopInstance loaded : ShopTable.Instance.getAllShops()) {
                JsonElement first = loaded.serialize();
                JsonElement second = ShopInstance.fromJson(first).serialize();
                check(helper, first.equals(second), "Shop " + loaded.getId() + " changed after a JSON round trip");
            }
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Игрок с фейковым соединением, вошедший на сервер.
     * <p>
     * В 1.20.1 vanilla {@code makeMockServerPlayerInLevel} создаёт соединение без netty-канала, а Forge
     * обращается к каналу в {@code placeNewPlayer} — поэтому там соединение получает {@link EmbeddedChannel}.
     */
    private static ServerPlayer mockPlayer(GameTestHelper helper) {
        //? if <1.20.2 {
        MinecraftServer server = helper.getLevel().getServer();
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-mock-player"));
        server.getPlayerList().placeNewPlayer(connection, player);
        return player;
        //?} else {
        /*return helper.makeMockServerPlayerInLevel();
        *///?}
    }

    // ------------------------------------------------------------------ assertions

    private static void assertCategoryIcon(GameTestHelper helper, ShopInstance shop, ItemStack expected, String format) {
        CatalogComponent category = shop.getCategories().getCatalogsComponents().stream()
                .filter(value -> "weapons".equals(value.getId()))
                .findFirst()
                .orElse(null);
        check(helper, category != null, "Category is lost after the " + format + " round trip");
        check(helper, ItemStack.matches(expected, category.getIconItem()),
                "Category icon changed after the " + format + " round trip: " + category.getIconItem());
    }

    private static void assertAmount(GameTestHelper helper, BigDecimal actual, long expected, String what) {
        check(helper, actual != null && actual.compareTo(BigDecimal.valueOf(expected)) == 0,
                what + ": expected " + expected + ", got " + actual);
    }

    /** Проваливает тест с сообщением, если условие ложно ({@code fail(String)} есть во всех версиях). */
    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }
}
