package dev.sixik.sdmshop2.libs.shop.components.money;

import com.mojang.authlib.GameProfile;
import dev.sixik.sdmshop2.libs.sdmeconomy.BankAccount;
import dev.sixik.sdmshop2.libs.sdmeconomy.DynamicStoredCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.RegistrySnapshot;
import dev.sixik.sdmshop2.libs.sdmeconomy.IExternalCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.IStoredCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyService;
import dev.sixik.sdmshop2.libs.sdmeconomy.custom_currency.SimpleTextCurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyCurrencyRegistry;
import dev.sixik.sdmshop2.libs.shop.register.ShopRegister;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.id;
import static org.junit.jupiter.api.Assertions.*;

class MoneyComponentsTest {

    private static final ResourceLocation TOKENS = id("tokens");

    @TempDir
    Path tempDir;

    private RegistrySnapshot snapshot;
    private SDMEconomyService previousService;
    private BankAccount account;
    private ServerPlayer player;

    @BeforeAll
    static void init() {
        EconomyTestSupport.bootstrap();
        ShopRegister.init();
    }

    @BeforeEach
    void setUp() {
        snapshot = EconomyTestSupport.snapshot();
        previousService = SDMEconomyService.getInstance();
        EconomyTestSupport.isolateCurrencies(tempDir);
        SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(new SimpleTextCurrency(TOKENS, "Tokens", "T"));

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
        SDMEconomyService.init(previousService);
        snapshot.restore();
    }

    private IStoredCurrency tokens() {
        return SDMEconomyCurrencyRegistry.getStoredCurrency(TOKENS);
    }

    // ---- перевод цены ----

    @Test
    void toPriceRejectsInvalidAndRemovesDoubleNoise() {
        assertNull(MoneyCostComponent.toPrice(-0.01));
        assertNull(MoneyCostComponent.toPrice(Double.NaN));
        assertNull(MoneyCostComponent.toPrice(Double.POSITIVE_INFINITY));
        assertEquals(BigDecimal.ZERO, MoneyCostComponent.toPrice(0));
        assertEquals(new BigDecimal("0.3"), MoneyCostComponent.toPrice(0.1 + 0.2));
        assertEquals(new BigDecimal("4.5"), MoneyCostComponent.toPrice(5 * 0.9));
        assertEquals(new BigDecimal("1E+15"), MoneyCostComponent.toPrice(1e15));
    }

    // ---- canPay ----

    /**
     * Регрессия: canPay сравнивал balance.doubleValue() — баланс 0.29999999999999999
     * округлялся до 0.3 и разрешал покупку за 0.3, после чего баланс уходил в минус.
     */
    @Test
    void canPayDoesNotRoundBalanceUp() {
        account.setBalance(tokens(), new BigDecimal("0.29999999999999999"));
        MoneyCostComponent cost = new MoneyCostComponent(TOKENS, 0.3);

        assertFalse(cost.canPay(player, 0.3));
        assertFalse(cost.tryPay(player, 0.3));
        assertEquals(new BigDecimal("0.29999999999999999"), account.getBalance(tokens()));
    }

    /**
     * Регрессия: цена после скидок, посчитанная в double (0.1 + 0.2 = 0.30000000000000004),
     * не проходила при балансе ровно 0.3.
     */
    @Test
    void canPayToleratesDoubleNoiseInComputedPrice() {
        account.setBalance(tokens(), new BigDecimal("0.3"));
        MoneyCostComponent cost = new MoneyCostComponent(TOKENS, 0.3);

        assertTrue(cost.canPay(player, 0.1 + 0.2));
        assertTrue(cost.tryPay(player, 0.1 + 0.2));
        assertEquals(0, BigDecimal.ZERO.compareTo(account.getBalance(tokens())));
    }

    @Test
    void canPayRejectsInvalidInput() {
        account.setBalance(tokens(), BigDecimal.TEN);
        MoneyCostComponent cost = new MoneyCostComponent(TOKENS, 1);

        assertFalse(cost.canPay(null, 1));
        assertFalse(cost.canPay(player, -1));
        assertFalse(cost.canPay(player, Double.NaN));
        assertTrue(cost.canPay(player, 0));
        assertTrue(cost.canPay(player, 10));
        assertFalse(cost.canPay(player, 10.000001));
    }

    // ---- tryPay / refund ----

    @Test
    void tryPayWithdrawsExactAmountAndRefundReturnsIt() {
        account.setBalance(tokens(), new BigDecimal("100"));
        MoneyCostComponent cost = new MoneyCostComponent(TOKENS, 12.34);

        assertTrue(cost.tryPay(player, 12.34));
        assertEquals(new BigDecimal("87.66"), account.getBalance(tokens()));

        cost.refund(player, 12.34);
        assertEquals(0, new BigDecimal("100").compareTo(account.getBalance(tokens())));

        cost.refund(player, -5);
        cost.refund(player, Double.NaN);
        assertEquals(0, new BigDecimal("100").compareTo(account.getBalance(tokens())));
    }

    @Test
    void tryPayFailsWithoutChangingBalanceWhenInsufficient() {
        account.setBalance(tokens(), new BigDecimal("5"));
        MoneyCostComponent cost = new MoneyCostComponent(TOKENS, 6);

        assertFalse(cost.tryPay(player, 6));
        assertEquals(new BigDecimal("5"), account.getBalance(tokens()));
        assertTrue(cost.tryPay(player, 0), "бесплатная покупка проходит");
        assertFalse(cost.tryPay(player, -1));
    }

    /**
     * Регрессия: tryPay делал canPay() и потом modify(-price) — параллельные покупки
     * проходили проверку одновременно и уводили баланс в минус.
     */
    @Test
    void concurrentPurchasesNeverOverdraw() throws Exception {
        account.setBalance(tokens(), new BigDecimal("10"));
        MoneyCostComponent cost = new MoneyCostComponent(TOKENS, 1);
        AtomicInteger bought = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < 8; t++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < 20; i++) {
                        if (cost.tryPay(player, 1)) {
                            bought.incrementAndGet();
                        }
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(10, bought.get());
        assertEquals(0, BigDecimal.ZERO.compareTo(account.getBalance(tokens())));
    }

    @Test
    void localPlayerCannotPay() {
        ServerPlayer local = Mockito.mock(ServerPlayer.class);
        Mockito.when(local.isLocalPlayer()).thenReturn(true);
        assertFalse(new MoneyCostComponent(TOKENS, 1).tryPay(local, 1));
    }

    // ---- внешняя валюта ----

    @Test
    void externalCurrencyDelegatesAndHandlesNullBalance() {
        IExternalCurrency external = Mockito.mock(IExternalCurrency.class);
        Mockito.when(external.getId()).thenReturn(id("items"));
        EconomyTestSupport.registryMap("CURRENCIES").put(id("items"), external);
        MoneyCostComponent cost = new MoneyCostComponent(id("items"), 3);

        Mockito.when(external.getBalance(player)).thenReturn(null);
        assertFalse(cost.canPay(player, 3), "null-баланс внешней валюты не даёт NPE");

        Mockito.when(external.getBalance(player)).thenReturn(new BigDecimal("3"));
        assertTrue(cost.canPay(player, 3));
        Mockito.when(external.withdraw(player, new BigDecimal("3"))).thenReturn(true);
        assertTrue(cost.tryPay(player, 3));

        cost.refund(player, 3);
        Mockito.verify(external).deposit(player, new BigDecimal("3"));
    }

    // ---- storedCurrency ----

    /**
     * Регрессия: storedCurrency() для незарегистрированных ID возвращал один общий объект
     * из ThreadLocal и менял его ID — ранее полученная ссылка начинала указывать на другую валюту.
     */
    @Test
    void storedCurrencyReturnsIndependentInstancesForUnknownIds() {
        IStoredCurrency first = MoneyCostComponent.storedCurrency(id("unknown_a"));
        IStoredCurrency second = MoneyCostComponent.storedCurrency(id("unknown_b"));

        assertInstanceOf(DynamicStoredCurrency.class, first);
        assertNotSame(first, second);
        assertEquals(id("unknown_a"), first.getId());
        assertEquals(id("unknown_b"), second.getId());
        assertSame(tokens(), MoneyCostComponent.storedCurrency(TOKENS));
        assertNotNull(MoneyCostComponent.storedCurrency(null).getId());
    }

    // ---- MoneyRewardComponent ----

    /**
     * Регрессия: награда считалась как amount * count в double (0.1 * 3 = 0.30000000000000004).
     */
    @Test
    void rewardMultipliesExactly() {
        new MoneyRewardComponent(TOKENS, 0.1).reward(player, 3);
        assertEquals(0, new BigDecimal("0.3").compareTo(account.getBalance(tokens())));
        assertEquals(new BigDecimal("0.3"), account.getBalance(tokens()).stripTrailingZeros());

        new MoneyRewardComponent(TOKENS, 1).reward(player, 0);
        new MoneyRewardComponent(TOKENS, -1).reward(player, 5);
        assertEquals(new BigDecimal("0.3"), account.getBalance(tokens()).stripTrailingZeros());
    }

    @Test
    void rewardWithNullMoneyIdDoesNotCrash() {
        MoneyRewardComponent reward = new MoneyRewardComponent(null, 2);
        assertNotNull(reward.getMoneyId());
        assertDoesNotThrow(() -> reward.reward(player, 1));
    }
}
