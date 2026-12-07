package dev.sixik.sdmshop2.libs.sdmeconomy;

import dev.sixik.sdmshop2.utils.Ids;
import com.google.gson.JsonObject;
import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.model.Filters;
import dev.sixik.sdmal.api.repository.Repository;
import dev.sixik.sdmshop2.libs.platform.utils.repository.JsonObjectCodec;
import dev.sixik.sdmshop2.libs.platform.utils.repository.LegacyMongoRepositoryManager;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.RegistrySnapshot;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.TestStoredCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.ExternalItemCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.SimpleTextCurrency;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.id;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Экономика поверх настоящей MongoDB: "сервер A" — реестр/сервис этого теста,
 * "сервер B" — второй {@link LegacyMongoRepositoryManager} с другим именем сервера в той же базе.
 *
 * <p>Нужен replica set (change streams). URI задаётся системным свойством
 * {@code sdmshop2.test.mongodb.uri}; без доступной MongoDB тесты пропускаются.</p>
 */
class SDMEconomyMongoIntegrationTest {

    private static final String RAW_URI = System.getProperty("sdmshop2.test.mongodb.uri", "mongodb://127.0.0.1:27017/?replicaSet=rs0");
    private static final String URI = RAW_URI + (RAW_URI.contains("?") ? "&" : "?") + "serverSelectionTimeoutMS=2000";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private static boolean changeStreams;
    private static String skipReason;

    @TempDir
    Path tempDir;

    private String database;
    private RegistrySnapshot snapshot;
    private MockedStatic<SDMEconomyPlatform> platform;
    private final List<LegacyMongoRepositoryManager> managers = new ArrayList<>();
    private final List<SDMEconomyService> services = new ArrayList<>();
    private Path currenciesDir;

    @BeforeAll
    static void checkMongo() {
        EconomyTestSupport.bootstrap();
        try (MongoClient client = MongoClients.create(settings())) {
            Document hello = client.getDatabase("admin").runCommand(new Document("hello", 1));
            changeStreams = hello.containsKey("setName") || "isdbgrid".equals(hello.getString("msg"));
            skipReason = changeStreams ? null : "MongoDB без replica set: change streams недоступны (" + RAW_URI + ")";
        } catch (Exception e) {
            changeStreams = false;
            skipReason = "MongoDB недоступна по " + RAW_URI + ": " + e.getMessage();
        }
    }

    @BeforeEach
    void setUp() {
        assumeTrue(changeStreams, skipReason);
        database = "sdmeconomy_test_" + UUID.randomUUID().toString().replace("-", "");
        snapshot = EconomyTestSupport.snapshot();
        currenciesDir = EconomyTestSupport.isolateCurrencies(tempDir);
        SDMEconomyCurrencyRegistry.registerType(Ids.of("minecraft", "item"), ExternalItemCurrency.TYPE);
        platform = EconomyTestSupport.mockPlatform(currenciesDir, tempDir.resolve("players"));
    }

    @AfterEach
    void tearDown() {
        if (snapshot == null) {
            return;
        }
        for (SDMEconomyService service : services) {
            service.shutdown();
        }
        SDMEconomyCurrencyRegistry.shutdownRepository();
        for (LegacyMongoRepositoryManager manager : managers) {
            manager.close();
        }
        platform.close();
        snapshot.restore();
        try (MongoClient client = MongoClients.create(settings())) {
            client.getDatabase(database).drop();
        }
    }

    private LegacyMongoRepositoryManager manager(String serverName) {
        LegacyMongoRepositoryManager manager = new LegacyMongoRepositoryManager(URI, database, serverName);
        manager.init();
        managers.add(manager);
        // поток change stream стартует асинхронно; события до открытия курсора не доставляются
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return manager;
    }

    /** Сырые документы "сервера B" в коллекции валют. */
    private Repository<String, JsonObject> rawCurrencies(LegacyMongoRepositoryManager manager) {
        return manager.open("currencies", JsonObjectCodec.definition(
                key -> key, key -> key, json -> json.get("id").getAsString(), json -> json, json -> json));
    }

    @Test
    void currenciesAreSharedThroughMongo() throws Exception {
        LegacyMongoRepositoryManager serverA = manager("server-a");
        SDMEconomyCurrencyRegistry.initRepository(serverA);

        assertTrue(SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("tokens"), "Жетоны", "Ж")));
        assertTrue(SDMEconomyCurrencyRegistry.registerAndSaveCurrency(new ExternalItemCurrency(id("gems"), new ItemStack(Items.DIAMOND))));

        try (MongoClient client = MongoClients.create(settings())) {
            Document tokens = client.getDatabase(database).getCollection("currencies").find(Filters.eq("_id", "sdm_test:tokens")).first();
            assertNotNull(tokens, "текстовая валюта хранится в MongoDB");
            assertEquals("sdm:text", tokens.getString("type"));
            assertEquals("Жетоны", tokens.getString("display_name"));
            assertNotNull(client.getDatabase(database).getCollection("currencies").find(Filters.eq("_id", "sdm_test:gems")).first());
        }
        assertFalse(Files.exists(currenciesDir.resolve("sdm_test").resolve("tokens.json")));

        // "сервер B" добавляет текстовую валюту
        LegacyMongoRepositoryManager serverB = manager("server-b");
        Repository<String, JsonObject> remote = rawCurrencies(serverB);
        JsonObject remoteText = new JsonObject();
        remoteText.addProperty("type", "sdm:text");
        remoteText.addProperty("id", "sdm_test:remote");
        remoteText.addProperty("display_name", "Remote");
        remoteText.addProperty("icon_text", "R");
        remote.upsert("sdm_test:remote", remoteText);

        assertEventually(() -> SDMEconomyCurrencyRegistry.getStoredCurrency(id("remote")) != null,
                "сервер A не получил новую текстовую валюту");

        // "сервер B" меняет вид валюты tokens на предмет
        JsonObject switched = new JsonObject();
        switched.addProperty("type", "minecraft:item");
        switched.addProperty("id", "sdm_test:tokens");
        switched.addProperty("item", "minecraft:emerald");
        remote.upsert("sdm_test:tokens", switched);

        assertEventually(() -> SDMEconomyCurrencyRegistry.getCurrency(id("tokens")) instanceof ExternalItemCurrency
                        && SDMEconomyCurrencyRegistry.getStoredCurrency(id("tokens")) == null,
                "смена вида валюты на другом сервере не применилась");

        // "сервер B" удаляет валюту
        remote.delete("sdm_test:remote");
        assertEventually(() -> SDMEconomyCurrencyRegistry.getStoredCurrency(id("remote")) == null,
                "удаление на другом сервере не применилось");

        // перезапуск "сервера A": всё читается из базы
        EconomyTestSupport.registryMap("CURRENCIES").clear();
        EconomyTestSupport.registryMap("CUSTOM_STORED_CURRENCIES").clear();
        SDMEconomyCurrencyRegistry.reload();
        assertInstanceOf(ExternalItemCurrency.class, SDMEconomyCurrencyRegistry.getCurrency(id("tokens")));
        assertNotNull(SDMEconomyCurrencyRegistry.getCurrency(id("gems")));
        assertNull(SDMEconomyCurrencyRegistry.getAnyCurrency(id("remote")));
    }

    @Test
    void localCurrencyFilesAreMigratedToMongoOnce() throws Exception {
        Files.writeString(Files.createDirectories(currenciesDir.resolve("sdm_test")).resolve("old.json"),
                "{\"type\":\"sdm:text\",\"id\":\"sdm_test:old\",\"display_name\":\"Old\"}");

        SDMEconomyCurrencyRegistry.initRepository(manager("server-a"));

        assertNotNull(SDMEconomyCurrencyRegistry.getStoredCurrency(id("old")));
        assertTrue(Files.exists(currenciesDir.resolve("sdm_test").resolve("old.json.migrated")));
        try (MongoClient client = MongoClients.create(settings())) {
            assertNotNull(client.getDatabase(database).getCollection("currencies").find(Filters.eq("_id", "sdm_test:old")).first());
        }
    }

    @Test
    void remoteAccountChangesUpdateCachedAccountInPlace() throws Exception {
        TestStoredCurrency gold = new TestStoredCurrency("gold");
        UUID player = UUID.randomUUID();

        SDMEconomyService serverA = new SDMEconomyService(null, manager("server-a"));
        services.add(serverA);
        BankAccount accountA = serverA.getAccount(player);
        accountA.modify(gold, new BigDecimal("10"));
        serverA.ioExecutor.submit(() -> {}).get(10, TimeUnit.SECONDS);

        SDMEconomyService serverB = new SDMEconomyService(null, manager("server-b"));
        services.add(serverB);
        BankAccount accountB = serverB.getAccount(player);
        assertEquals(new BigDecimal("10"), accountB.getBalance(gold), "сервер B читает аккаунт из базы");

        accountB.modify(gold, new BigDecimal("-3.25"));

        assertEventually(() -> new BigDecimal("6.75").equals(accountA.getBalance(gold)),
                "изменение со второго сервера не применилось к кэшированному аккаунту");
        assertSame(accountA, serverA.getAccount(player), "объект аккаунта в кэше не подменяется");
        assertFalse(accountA.isDirty());

        // изменения через старую ссылку продолжают сохраняться
        accountA.modify(gold, BigDecimal.ONE);
        assertEventually(() -> new BigDecimal("7.75").equals(accountB.getBalance(gold)),
                "сервер B не получил изменение, сделанное через ту же ссылку на сервере A");
    }

    private static void assertEventually(BooleanSupplier condition, String message) throws InterruptedException {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(50);
        }
        fail(message);
    }

    private static MongoClientSettings settings() {
        return MongoClientSettings.builder()
                .applyConnectionString(new ConnectionString(URI))
                .applyToClusterSettings(builder -> builder.serverSelectionTimeout(2, TimeUnit.SECONDS))
                .build();
    }
}
