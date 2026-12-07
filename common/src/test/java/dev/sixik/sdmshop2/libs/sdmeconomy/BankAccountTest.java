package dev.sixik.sdmshop2.libs.sdmeconomy;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sixik.sdmshop2.libs.sdmeconomy.EconomyTestSupport.TestStoredCurrency;
import dev.sixik.sdmshop2.utils.exceptions.NbtKeyNotFoundException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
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

class BankAccountTest {

    private static final TestStoredCurrency GOLD = new TestStoredCurrency("gold");
    private static final TestStoredCurrency SILVER = new TestStoredCurrency("silver");

    @BeforeAll
    static void init() {
        EconomyTestSupport.bootstrap();
    }

    private static BankAccount account() {
        return new BankAccount(UUID.randomUUID());
    }

    // ---- арифметика ----

    @Test
    void missingBalanceReturnsCurrencyDefault() {
        BankAccount account = account();
        TestStoredCurrency rich = new TestStoredCurrency(id("rich"), new BigDecimal("100"));

        assertEquals(BigDecimal.ZERO, account.getBalance(GOLD));
        assertEquals(new BigDecimal("100"), account.getBalance(rich));
        assertFalse(account.hasMoney(rich));
    }

    @Test
    void modifyAddsAndSubtractsExactly() {
        BankAccount account = account();
        account.modify(GOLD, new BigDecimal("0.1"));
        account.modify(GOLD, new BigDecimal("0.2"));
        assertEquals(0, new BigDecimal("0.3").compareTo(account.getBalance(GOLD)), "BigDecimal не должен терять точность как double");

        account.modify(GOLD, new BigDecimal("-0.3"));
        assertEquals(0, BigDecimal.ZERO.compareTo(account.getBalance(GOLD)));
    }

    /**
     * Регрессия: modify() на отсутствующей записи игнорировал getDefaultBalance()
     * и записывал просто amount, хотя getBalance() до этого возвращал стартовый баланс.
     */
    @Test
    void modifyStartsFromDefaultBalanceWhenEntryMissing() {
        BankAccount account = account();
        TestStoredCurrency rich = new TestStoredCurrency(id("rich"), new BigDecimal("100"));

        assertEquals(new BigDecimal("100"), account.getBalance(rich));
        account.modify(rich, new BigDecimal("5"));

        assertEquals(new BigDecimal("105"), account.getBalance(rich));
    }

    @Test
    void modifyKeepsHugeAndHighPrecisionValues() {
        BankAccount account = account();
        BigDecimal huge = new BigDecimal("123456789012345678901234567890.123456789012345678901234567890");
        account.modify(GOLD, huge);
        account.modify(GOLD, huge);

        assertEquals(huge.multiply(BigDecimal.valueOf(2)), account.getBalance(GOLD));
    }

    @Test
    void negativeBalancesAreAllowedByAccountLevelApi() {
        // BankAccount не проверяет "недостаточно средств": это ответственность вызывающего кода
        // (команда pay, FTB Quests, магазин). Тест фиксирует это поведение.
        BankAccount account = account();
        account.modify(GOLD, new BigDecimal("-15.5"));
        assertEquals(new BigDecimal("-15.5"), account.getBalance(GOLD));

        account.setBalance(SILVER, new BigDecimal("-1"));
        assertEquals(new BigDecimal("-1"), account.getBalance(SILVER));
    }

    @Test
    void setBalanceOverwritesAndKeepsScale() {
        BankAccount account = account();
        account.modify(GOLD, BigDecimal.TEN);
        account.setBalance(GOLD, new BigDecimal("1.50"));

        assertEquals(new BigDecimal("1.50"), account.getBalance(GOLD));
        assertTrue(account.hasMoney(GOLD));
        assertTrue(account.hasMoney(GOLD.getId()));
    }

    @Test
    void nullArgumentsAreRejectedWithoutChangingState() {
        BankAccount account = account();
        account.setBalance(GOLD, BigDecimal.ONE);
        AtomicInteger updates = new AtomicInteger();
        account.setOnUpdate(updates::incrementAndGet);

        assertThrows(NullPointerException.class, () -> account.setBalance(GOLD, null));
        assertThrows(NullPointerException.class, () -> account.modify(GOLD, null));
        assertThrows(NullPointerException.class, () -> account.modify(null, BigDecimal.ONE));

        assertEquals(BigDecimal.ONE, account.getBalance(GOLD));
        assertEquals(0, updates.get(), "отклонённые вызовы не должны запускать сохранение");
    }

    @Test
    void removeBalanceReturnsRemovedValueAndFallsBackToDefault() {
        BankAccount account = account();
        account.setBalance(GOLD, new BigDecimal("7"));
        account.markClean();

        assertEquals(new BigDecimal("7"), account.removeBalance(GOLD));
        assertTrue(account.isDirty());
        assertFalse(account.hasMoney(GOLD));
        assertEquals(BigDecimal.ZERO, account.getBalance(GOLD));

        account.markClean();
        assertNull(account.removeBalance(GOLD));
        assertFalse(account.isDirty(), "удаление отсутствующей валюты не делает аккаунт грязным");
    }

    @Test
    void mutationsMarkDirtyAndNotifyListener() {
        BankAccount account = account();
        AtomicInteger updates = new AtomicInteger();
        account.setOnUpdate(updates::incrementAndGet);

        assertFalse(account.isDirty());
        account.setBalance(GOLD, BigDecimal.ONE);
        account.modify(GOLD, BigDecimal.ONE);
        account.removeBalance(GOLD);

        assertTrue(account.isDirty());
        assertEquals(3, updates.get());
        account.markClean();
        assertFalse(account.isDirty());
    }

    @Test
    void currenciesIdsIsDefensiveCopy() {
        BankAccount account = account();
        account.setBalance(GOLD, BigDecimal.ONE);
        List<ResourceLocation> ids = account.getCurrenciesIds();
        ids.clear();

        assertEquals(List.of(GOLD.getId()), account.getCurrenciesIds());
    }

    // ---- конкурентный доступ ----

    @Test
    void concurrentModifyIsAtomic() throws Exception {
        BankAccount account = account();
        TestStoredCurrency rich = new TestStoredCurrency(id("rich_concurrent"), new BigDecimal("1000"));
        int threads = 8;
        int perThread = 2_000;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                final boolean add = t % 2 == 0;
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < perThread; i++) {
                        account.modify(GOLD, new BigDecimal("0.01"));
                        account.modify(rich, add ? BigDecimal.ONE : BigDecimal.ONE.negate());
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

        assertEquals(0, new BigDecimal("160.00").compareTo(account.getBalance(GOLD)));
        assertEquals(0, new BigDecimal("1000").compareTo(account.getBalance(rich)),
                "стартовый баланс учитывается ровно один раз даже при гонке на первой записи");
    }

    // ---- атомарное списание ----

    @Test
    void tryWithdrawRespectsBalanceAndDefault() {
        BankAccount account = account();
        TestStoredCurrency rich = new TestStoredCurrency(id("rich_withdraw"), new BigDecimal("10"));
        AtomicInteger updates = new AtomicInteger();
        account.setOnUpdate(updates::incrementAndGet);

        assertFalse(account.tryWithdraw(rich, new BigDecimal("10.01")));
        assertFalse(account.hasMoney(rich), "неудачное списание не создаёт запись");
        assertFalse(account.isDirty());
        assertEquals(0, updates.get());

        assertTrue(account.tryWithdraw(rich, new BigDecimal("2.5")));
        assertEquals(new BigDecimal("7.5"), account.getBalance(rich));
        assertTrue(account.tryWithdraw(rich, new BigDecimal("7.5")));
        assertEquals(0, BigDecimal.ZERO.compareTo(account.getBalance(rich)));
        assertTrue(account.tryWithdraw(rich, BigDecimal.ZERO));
        assertEquals(3, updates.get());

        assertThrows(IllegalArgumentException.class, () -> account.tryWithdraw(rich, BigDecimal.ONE.negate()));
        assertThrows(NullPointerException.class, () -> account.tryWithdraw(rich, null));
    }

    @Test
    void concurrentTryWithdrawNeverOverdraws() throws Exception {
        BankAccount account = account();
        account.setBalance(GOLD, new BigDecimal("100"));
        AtomicInteger succeeded = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < 8; t++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < 50; i++) {
                        if (account.tryWithdraw(GOLD, new BigDecimal("0.5"))) {
                            succeeded.incrementAndGet();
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

        assertEquals(200, succeeded.get());
        assertEquals(0, BigDecimal.ZERO.compareTo(account.getBalance(GOLD)));
    }

    @Test
    void replaceBalancesFromKeepsObjectAndMarksClean() {
        BankAccount local = account();
        local.setBalance(GOLD, BigDecimal.ONE);
        local.setBalance(new TestStoredCurrency("stale"), BigDecimal.TEN);
        AtomicInteger updates = new AtomicInteger();
        local.setOnUpdate(updates::incrementAndGet);

        BankAccount remote = new BankAccount(local.getGameProfileOwnerId());
        remote.setBalance(GOLD, new BigDecimal("5"));
        remote.setBalance(SILVER, new BigDecimal("2"));

        local.replaceBalancesFrom(remote);

        assertEquals(new BigDecimal("5"), local.getBalance(GOLD));
        assertEquals(new BigDecimal("2"), local.getBalance(SILVER));
        assertFalse(local.hasMoney(id("stale")));
        assertFalse(local.isDirty());
        assertEquals(0, updates.get(), "данные из базы не должны сохраняться обратно");
    }

    // ---- JSON ----

    @Test
    void jsonRoundTripPreservesOwnerAndExactValues() {
        UUID owner = UUID.randomUUID();
        BankAccount account = new BankAccount(owner);
        account.setBalance(GOLD, new BigDecimal("123456789012345678901234567890.000000000000000001"));
        account.setBalance(SILVER, new BigDecimal("-0.50"));
        account.setBalance(new TestStoredCurrency("tiny"), new BigDecimal("1E-30"));

        JsonObject json = account.serializeJson();
        // проходим через строку, как при записи на диск
        BankAccount restored = BankAccount.deserializeJson(JsonParser.parseString(json.toString()).getAsJsonObject());

        assertEquals(owner, restored.getGameProfileOwnerId());
        assertEquals(new BigDecimal("123456789012345678901234567890.000000000000000001"), restored.getBalance(GOLD));
        assertEquals(new BigDecimal("-0.50"), restored.getBalance(SILVER));
        assertEquals(new BigDecimal("1E-30"), restored.getBalance(new TestStoredCurrency("tiny")));
        assertFalse(restored.isDirty());
        // BIG_DECIMAL пишет plain-строки, без экспоненты
        assertEquals("0.000000000000000000000000000001",
                json.getAsJsonObject("balances").get(id("tiny").toString()).getAsString());
    }

    @Test
    void jsonWithoutBalancesProducesEmptyAccount() {
        JsonObject json = new JsonObject();
        UUID owner = UUID.randomUUID();
        json.addProperty("owner", owner.toString());

        BankAccount restored = BankAccount.deserializeJson(json);
        assertEquals(owner, restored.getGameProfileOwnerId());
        assertTrue(restored.getCurrenciesIds().isEmpty());
    }

    @Test
    void jsonSkipsInvalidEntriesAndTreatsNullAsZero() {
        JsonObject balances = new JsonObject();
        balances.addProperty("sdm_test:gold", "10.5");
        balances.addProperty("Bad Id!", "1");
        balances.addProperty("sdm_test:silver", "not-a-number");
        balances.add("sdm_test:copper", com.google.gson.JsonNull.INSTANCE);
        JsonObject json = new JsonObject();
        json.addProperty("owner", UUID.randomUUID().toString());
        json.add("balances", balances);

        BankAccount restored = BankAccount.deserializeJson(json);

        assertEquals(new BigDecimal("10.5"), restored.getBalance(GOLD));
        assertFalse(restored.hasMoney(SILVER));
        assertEquals(BigDecimal.ZERO, restored.getBalance(new TestStoredCurrency("copper")));
        assertEquals(2, restored.getCurrenciesIds().size());
    }

    @Test
    void jsonWithNonObjectBalancesFallsBackToEmpty() {
        JsonObject json = new JsonObject();
        json.addProperty("owner", UUID.randomUUID().toString());
        json.addProperty("balances", "oops");

        assertTrue(BankAccount.deserializeJson(json).getCurrenciesIds().isEmpty());
    }

    // ---- NBT (синхронизация с клиентом) ----

    @Test
    void nbtRoundTripReplacesPreviousBalances() {
        BankAccount server = account();
        server.setBalance(GOLD, new BigDecimal("99999999999999999999.99"));
        server.setBalance(SILVER, new BigDecimal("-3"));

        BankAccount client = account();
        client.setBalance(new TestStoredCurrency("stale"), BigDecimal.ONE);
        client.deserializeNbt(server.serializeNbt());

        assertEquals(new BigDecimal("99999999999999999999.99"), client.getBalance(GOLD));
        assertEquals(new BigDecimal("-3"), client.getBalance(SILVER));
        assertFalse(client.hasMoney(id("stale")), "устаревшие валюты должны быть удалены");
    }

    /**
     * Регрессия: одна запись с битым ID или числом бросала NPE/NumberFormatException,
     * синхронизация аккаунта на клиенте прерывалась на полпути (после clear()).
     */
    @Test
    void nbtSkipsCorruptEntriesInsteadOfFailing() {
        ListTag list = new ListTag();
        list.add(entry("sdm_test:gold", "5"));
        list.add(entry("Bad Id!", "1"));
        list.add(entry("sdm_test:silver", "NaN?"));
        CompoundTag nbt = new CompoundTag();
        nbt.put("balances", list);

        BankAccount client = account();
        client.setBalance(GOLD, BigDecimal.ONE);
        assertDoesNotThrow(() -> client.deserializeNbt(nbt));

        assertEquals(new BigDecimal("5"), client.getBalance(GOLD));
        assertEquals(List.of(GOLD.getId()), client.getCurrenciesIds());
    }

    @Test
    void nbtWithoutBalancesKeyThrows() {
        assertThrows(NbtKeyNotFoundException.class, () -> account().deserializeNbt(new CompoundTag()));
    }

    private static CompoundTag entry(String id, String value) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putString("val", value);
        return tag;
    }
}
