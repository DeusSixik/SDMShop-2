package dev.sixik.sdmshop2.libs.sdmeconomy;

import dev.sixik.sdmshop2.libs.platform.utils.repository.LegacyJsonRepositoryManager;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.RegistrySnapshot;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.TestStoredCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.ExternalItemCurrency;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.id;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Серверный сервис аккаунтов поверх {@link LegacyJsonRepositoryManager} во временной папке.
 * Пути и конфиг платформы подменяются через {@link EconomyTestSupport#mockPlatform}.
 */
class SDMEconomyServiceTest {

    private static final TestStoredCurrency GOLD = new TestStoredCurrency("gold");

    @TempDir
    Path tempDir;

    private RegistrySnapshot snapshot;
    private SDMEconomyService previousInstance;
    private MockedStatic<SDMEconomyPlatform> platform;
    private final List<SDMEconomyService> services = new ArrayList<>();

    @BeforeAll
    static void init() {
        EconomyTestSupport.bootstrap();
    }

    @BeforeEach
    void setUp() {
        snapshot = EconomyTestSupport.snapshot();
        previousInstance = SDMEconomyService.getInstance();
        platform = EconomyTestSupport.mockPlatform(tempDir.resolve("currencies"), tempDir.resolve("world").resolve("players"));
    }

    @AfterEach
    void tearDown() {
        for (SDMEconomyService service : services) {
            service.shutdown();
        }
        platform.close();
        SDMEconomyService.init(previousInstance);
        snapshot.restore();
    }

    private SDMEconomyService newService() {
        SDMEconomyService service = new SDMEconomyService(null, new LegacyJsonRepositoryManager(tempDir.resolve("unused")));
        services.add(service);
        return service;
    }

    private void drain(SDMEconomyService service) throws Exception {
        service.ioExecutor.submit(() -> {}).get(10, TimeUnit.SECONDS);
    }

    @Test
    void dataFolderIsInsidePlayersDataDir() {
        SDMEconomyService service = newService();
        assertEquals(SDMEconomyPlatform.getPlayersDataDir().resolve("accounts"), service.getDataFolder());
        assertTrue(Files.isDirectory(service.getDataFolder()));
    }

    @Test
    void getAccountCachesAndPersistsNewAccounts() throws Exception {
        SDMEconomyService service = newService();
        UUID player = UUID.randomUUID();

        BankAccount first = service.getAccount(player);
        assertSame(first, service.getAccount(player));
        assertEquals(player, first.getGameProfileOwnerId());

        drain(service);
        assertTrue(Files.isRegularFile(service.getDataFolder().resolve(player + ".json")));
    }

    @Test
    void balanceChangesArePersistedAndReloadedByNewService() throws Exception {
        SDMEconomyService service = newService();
        UUID player = UUID.randomUUID();
        service.getAccount(player).modify(GOLD, new BigDecimal("1234567890.123456789"));
        drain(service);

        service.unloadPlayer(player);

        SDMEconomyService restarted = newService();
        BankAccount reloaded = restarted.getAccount(player);
        assertEquals(new BigDecimal("1234567890.123456789"), reloaded.getBalance(GOLD));

        // аккаунт, загруженный с диска, тоже сохраняет изменения автоматически
        reloaded.modify(GOLD, BigDecimal.ONE);
        drain(restarted);
        restarted.unloadPlayer(player);
        assertEquals(new BigDecimal("1234567891.123456789"), newService().getAccount(player).getBalance(GOLD));
    }

    @Test
    void unloadPlayerSavesDirtyAccountAndEvictsIt() throws Exception {
        SDMEconomyService service = newService();
        UUID player = UUID.randomUUID();
        BankAccount account = service.getAccount(player);
        drain(service);
        account.setOnUpdate(() -> {}); // проверяем именно путь unloadPlayer, без авто-сохранения
        account.setBalance(GOLD, new BigDecimal("42"));

        service.unloadPlayer(player);

        assertFalse(account.isDirty());
        BankAccount fresh = service.getAccount(player);
        assertNotSame(account, fresh, "после выгрузки аккаунт читается заново");
        assertEquals(new BigDecimal("42"), fresh.getBalance(GOLD));
    }

    @Test
    void unloadUnknownPlayerIsNoop() {
        assertDoesNotThrow(() -> newService().unloadPlayer(UUID.randomUUID()));
    }

    @Test
    void saveAllDirtyNowCleansAllDirtyAccounts() {
        SDMEconomyService service = newService();
        BankAccount a = service.getAccount(UUID.randomUUID());
        BankAccount b = service.getAccount(UUID.randomUUID());
        a.setOnUpdate(() -> {});
        b.setOnUpdate(() -> {});
        a.setBalance(GOLD, BigDecimal.ONE);
        b.setBalance(GOLD, BigDecimal.TEN);

        service.saveAllDirtyNow();

        assertFalse(a.isDirty());
        assertFalse(b.isDirty());
    }

    @Test
    void shutdownFlushesAndClearsInstance() throws Exception {
        SDMEconomyService service = SDMEconomyService.init(newService());
        UUID player = UUID.randomUUID();
        BankAccount account = service.getAccount(player);
        account.setOnUpdate(() -> {});
        account.setBalance(GOLD, new BigDecimal("7"));

        service.shutdown();

        assertNull(SDMEconomyService.getInstance());
        assertTrue(service.ioExecutor.isShutdown());
        assertEquals(new BigDecimal("7"), newService().getAccount(player).getBalance(GOLD));
    }

    @Test
    void serviceWithoutManagerIsInert() {
        SDMEconomyService service = new SDMEconomyService();
        services.add(service);
        assertNull(service.getDataFolder());
        assertDoesNotThrow(service::saveAllDirtyNow);
    }

    // ---- клиентский сервис ----

    @Test
    void clientServiceAlwaysReturnsItsOwnAccount() {
        BankAccount own = new BankAccount(UUID.randomUUID());
        SDMEconomyServiceClient client = new SDMEconomyServiceClient(own);
        services.add(client);

        assertSame(own, client.getAccount(UUID.randomUUID()));
        assertDoesNotThrow(() -> client.unloadPlayer(UUID.randomUUID()));
        assertDoesNotThrow(client::saveAllDirty);
        assertEquals(new UUID(0, 0), new SDMEconomyServiceClient().getBankAccount().getGameProfileOwnerId());
    }

    @Test
    void clientBalanceHandlesNullsAndKinds() {
        assertEquals(BigDecimal.ZERO, SDMEconomyServiceClient.getBalance(null, null));

        IExternalCurrency external = Mockito.mock(IExternalCurrency.class);
        assertEquals(BigDecimal.ZERO, SDMEconomyServiceClient.getBalance(external, null));
        Player player = Mockito.mock(Player.class);
        Mockito.when(external.getBalance(player)).thenReturn(new BigDecimal("9"));
        assertEquals(new BigDecimal("9"), SDMEconomyServiceClient.getBalance(external, player));

        TestStoredCurrency stored = new TestStoredCurrency("client_only");
        BankAccount clientAccount = SDMEconomyServiceClient.getInstanceClient().getBankAccount();
        clientAccount.setBalance(stored, new BigDecimal("3.25"));
        try {
            assertEquals(new BigDecimal("3.25"), SDMEconomyServiceClient.getBalance(stored, null));
        } finally {
            clientAccount.removeBalance(stored);
        }
    }

    @Test
    void clientMergesSyncedCurrenciesOnlyWhenNotIntegratedServer() {
        Object2ObjectOpenHashMap<ResourceLocation, IExternalCurrency> previousExternal = SDMEconomyServiceClient.CURRENCIES;
        Object2ObjectOpenHashMap<ResourceLocation, IStoredCurrency> previousStored = SDMEconomyServiceClient.STORED_CURRENCIES;
        MinecraftServer previousServer = SDMEconomyPlatform.server;
        try {
            EconomyTestSupport.isolateCurrencies(tempDir.resolve("cfg"));
            SDMEconomyServiceClient.CURRENCIES = new Object2ObjectOpenHashMap<>();
            SDMEconomyServiceClient.STORED_CURRENCIES = new Object2ObjectOpenHashMap<>();
            SDMEconomyServiceClient.CURRENCIES.put(id("synced_item"), new ExternalItemCurrency(id("synced_item"), new ItemStack(Items.DIAMOND)));
            SDMEconomyServiceClient.STORED_CURRENCIES.put(id("synced_text"), new TestStoredCurrency("synced_text"));

            SDMEconomyPlatform.server = null;
            assertNotNull(SDMEconomyServiceClient.getCurrency(id("synced_item")));
            assertNotNull(SDMEconomyServiceClient.getCurrency(id("synced_text")));
            assertTrue(SDMEconomyServiceClient.getAllExternalCurrencies().containsKey(id("synced_item")));
            assertTrue(SDMEconomyServiceClient.getAllStoredCurrencies().containsKey(id("synced_text")));

            SDMEconomyPlatform.server = Mockito.mock(MinecraftServer.class);
            assertNull(SDMEconomyServiceClient.getCurrency(id("synced_item")), "во встроенном сервере используется серверный реестр");
            assertFalse(SDMEconomyServiceClient.getAllStoredCurrencies().containsKey(id("synced_text")));
        } finally {
            SDMEconomyServiceClient.CURRENCIES = previousExternal;
            SDMEconomyServiceClient.STORED_CURRENCIES = previousStored;
            SDMEconomyPlatform.server = previousServer;
        }
    }
}
