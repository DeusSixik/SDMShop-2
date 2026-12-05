package dev.sixik.sdmshop2.libs.sdmeconomy.integration.ftbquests;

import com.mojang.authlib.GameProfile;
import dev.sixik.sdmshop2.libs.sdmeconomy.BankAccount;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.RegistrySnapshot;
import dev.sixik.sdmshop2.libs.sdmeconomy.IExternalCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyCurrencyRegistry;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyPlatform;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyService;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.BasicCoinCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.SimpleTextCurrency;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.UUID;

import static dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.id;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Логика списания/начисления для FTB Quests. Сами Task/Reward не тестируются:
 * FTB Quests есть только в compileOnly и отсутствует на тестовом classpath.
 */
class SDMEconomyFTBQuestCurrencySupportTest {

    @TempDir
    Path tempDir;

    private RegistrySnapshot snapshot;
    private SDMEconomyService previousService;
    private MinecraftServer previousServer;
    private BankAccount account;
    private ServerPlayer player;
    private MockedStatic<SDMEconomyPlatform> platform;

    @BeforeAll
    static void init() {
        EconomyTestSupport.bootstrap();
    }

    @BeforeEach
    void setUp() {
        snapshot = EconomyTestSupport.snapshot();
        previousService = SDMEconomyService.getInstance();
        previousServer = SDMEconomyPlatform.server;
        EconomyTestSupport.isolateCurrencies(tempDir);
        SDMEconomyPlatform.server = null;
        // syncPlayerAccount() отправляет пакет через сеть Architectury — без соединения глушим его.
        platform = Mockito.mockStatic(SDMEconomyPlatform.class, Mockito.CALLS_REAL_METHODS);
        platform.when(() -> SDMEconomyPlatform.syncPlayerAccount(Mockito.any(ServerPlayer.class))).thenAnswer(invocation -> null);

        UUID owner = UUID.randomUUID();
        account = new BankAccount(owner);
        SDMEconomyService service = Mockito.mock(SDMEconomyService.class);
        Mockito.when(service.getAccount(owner)).thenReturn(account);
        SDMEconomyService.init(service);

        player = Mockito.mock(ServerPlayer.class);
        Mockito.when(player.getGameProfile()).thenReturn(new GameProfile(owner, "tester"));
    }

    @AfterEach
    void tearDown() {
        platform.close();
        SDMEconomyService.init(previousService);
        SDMEconomyPlatform.server = previousServer;
        snapshot.restore();
    }

    @Test
    void currencyIdDefaultsToCoin() {
        assertEquals(BasicCoinCurrency.ID, SDMEconomyFTBQuestCurrencySupport.normalizeCurrencyId(null));
        assertSame(BasicCoinCurrency.CURRENCY, SDMEconomyFTBQuestCurrencySupport.getCurrency(null));
        assertNull(SDMEconomyFTBQuestCurrencySupport.getCurrency(id("missing")));
    }

    @Test
    void amountClampsNegativeToZero() {
        assertEquals(BigDecimal.ZERO, SDMEconomyFTBQuestCurrencySupport.amount(-5));
        assertEquals(BigDecimal.valueOf(Long.MAX_VALUE), SDMEconomyFTBQuestCurrencySupport.amount(Long.MAX_VALUE));
    }

    @Test
    void formatAmountFallsBackToIdForUnknownCurrency() {
        assertEquals("5 sdm_test:missing", SDMEconomyFTBQuestCurrencySupport.formatAmount(id("missing"), 5));
        SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(id("t"), "T", "$"));
        assertEquals("2.5", SDMEconomyFTBQuestCurrencySupport.formatAmount(id("t"), new BigDecimal("2.50")));
        assertEquals("sdm_test:missing", SDMEconomyFTBQuestCurrencySupport.currencyDisplayName(id("missing")).getString());
    }

    @Test
    void invalidArgumentsAreRejected() {
        assertFalse(SDMEconomyFTBQuestCurrencySupport.deposit(null, null, BigDecimal.ONE));
        assertFalse(SDMEconomyFTBQuestCurrencySupport.deposit(player, null, null));
        assertFalse(SDMEconomyFTBQuestCurrencySupport.deposit(player, null, BigDecimal.ZERO));
        assertFalse(SDMEconomyFTBQuestCurrencySupport.withdraw(player, null, new BigDecimal("-1")));
        assertEquals(BigDecimal.ZERO, SDMEconomyFTBQuestCurrencySupport.getBalance(null, null));
    }

    @Test
    void storedCurrencyDepositAndWithdraw() {
        assertTrue(SDMEconomyFTBQuestCurrencySupport.deposit(player, null, new BigDecimal("10.5")));
        assertEquals(new BigDecimal("10.5"), SDMEconomyFTBQuestCurrencySupport.getBalance(player, null));

        assertFalse(SDMEconomyFTBQuestCurrencySupport.withdraw(player, null, new BigDecimal("11")), "недостаточно средств");
        assertEquals(new BigDecimal("10.5"), account.getBalance(BasicCoinCurrency.CURRENCY));

        assertTrue(SDMEconomyFTBQuestCurrencySupport.withdraw(player, null, new BigDecimal("10.5")));
        assertEquals(0, BigDecimal.ZERO.compareTo(account.getBalance(BasicCoinCurrency.CURRENCY)));
    }

    @Test
    void unknownCurrencyIsReportedToPlayer() {
        assertFalse(SDMEconomyFTBQuestCurrencySupport.deposit(player, id("missing"), BigDecimal.ONE));
        assertFalse(SDMEconomyFTBQuestCurrencySupport.withdraw(player, id("missing"), BigDecimal.ONE));
        Mockito.verify(player, Mockito.times(2)).sendSystemMessage(Mockito.any());
    }

    @Test
    void payableWholeAmountRoundsDownAndCaps() {
        account.setBalance(BasicCoinCurrency.CURRENCY, new BigDecimal("7.99"));
        assertEquals(7L, SDMEconomyFTBQuestCurrencySupport.payableWholeAmount(player, null, 100));
        assertEquals(3L, SDMEconomyFTBQuestCurrencySupport.payableWholeAmount(player, null, 3));
        assertEquals(0L, SDMEconomyFTBQuestCurrencySupport.payableWholeAmount(player, null, 0));

        account.setBalance(BasicCoinCurrency.CURRENCY, new BigDecimal("1E+40"));
        assertEquals(Long.MAX_VALUE, SDMEconomyFTBQuestCurrencySupport.payableWholeAmount(player, null, Long.MAX_VALUE));

        account.setBalance(BasicCoinCurrency.CURRENCY, new BigDecimal("-5"));
        assertEquals(0L, SDMEconomyFTBQuestCurrencySupport.payableWholeAmount(player, null, 10));
    }

    @Test
    void externalCurrencyDelegates() {
        IExternalCurrency external = Mockito.mock(IExternalCurrency.class);
        Mockito.when(external.getId()).thenReturn(id("ext"));
        Mockito.when(external.getBalance(player)).thenReturn(null);
        Mockito.when(external.withdraw(player, BigDecimal.ONE, false)).thenReturn(true);
        EconomyTestSupport.registryMap("CURRENCIES").put(id("ext"), external);

        assertEquals(BigDecimal.ZERO, SDMEconomyFTBQuestCurrencySupport.getBalance(player, id("ext")), "null-баланс превращается в 0");
        assertTrue(SDMEconomyFTBQuestCurrencySupport.withdraw(player, id("ext"), BigDecimal.ONE));
    }
}
