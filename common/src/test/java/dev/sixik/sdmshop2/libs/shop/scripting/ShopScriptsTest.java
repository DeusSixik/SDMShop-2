package dev.sixik.sdmshop2.libs.shop.scripting;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.components.api.ConditionComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.RewardComponent;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ScriptRegistration;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ScriptSource;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ShopScripts;
import dev.sixik.sdmshop2.libs.shop.scripting.events.ShopScriptEvents.PurchaseFailureReason;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Реестр скриптовых обработчиков {@link ShopScripts}: привязка к id, порядок, ошибки, снятие по источнику.
 */
class ShopScriptsTest {

    private final ServerPlayer player = mock(ServerPlayer.class);
    private final ConditionComponent condition = mock(ConditionComponent.class);
    private final RewardComponent reward = mock(RewardComponent.class);

    @AfterEach
    void clear() {
        for (ScriptSource source : ScriptSource.values()) {
            ShopScripts.clear(source);
        }
    }

    @Test
    void conditionWithoutHandlersIsUnknown() {
        assertNull(ShopScripts.testCondition(player, condition, "missing"));
        assertFalse(ShopScripts.hasCondition("missing"));
    }

    @Test
    void conditionIsBoundToScriptIdAndTrimmed() {
        ShopScripts.condition(ScriptSource.JAVA, " vip ", ctx -> ctx.getScriptId().equals("vip"));

        assertTrue(ShopScripts.hasCondition("vip"));
        assertEquals(Boolean.TRUE, ShopScripts.testCondition(player, condition, "vip"));
        assertNull(ShopScripts.testCondition(player, condition, "other"));
    }

    @Test
    void allConditionHandlersMustPass() {
        ShopScripts.condition(ScriptSource.JAVA, "id", ctx -> true);
        ShopScripts.condition(ScriptSource.KUBEJS, "id", ctx -> false);

        assertEquals(Boolean.FALSE, ShopScripts.testCondition(player, condition, "id"));
    }

    @Test
    void failingConditionIsFalse() {
        ShopScripts.condition(ScriptSource.JAVA, "id", ctx -> {
            throw new IllegalStateException("script error");
        });

        assertEquals(Boolean.FALSE, ShopScripts.testCondition(player, condition, "id"));
    }

    @Test
    void blankIdOrNullHandlerIsIgnored() {
        assertSame(ScriptRegistration.NONE, ShopScripts.condition(ScriptSource.JAVA, "  ", ctx -> true));
        assertSame(ScriptRegistration.NONE, ShopScripts.reward(ScriptSource.JAVA, "id", null));
        assertFalse(ShopScripts.hasReward("id"));
    }

    @Test
    void rewardsRunInOrderWithAmount() {
        List<String> calls = new ArrayList<>();
        ShopScripts.reward(ScriptSource.JAVA, "gift", ctx -> calls.add("a" + ctx.getAmount()));
        ShopScripts.reward(ScriptSource.CRAFTTWEAKER, "gift", ctx -> calls.add("b" + ctx.getAmount()));

        assertTrue(ShopScripts.giveReward(player, 3, reward, "gift"));
        assertEquals(List.of("a3", "b3"), calls);
        assertFalse(ShopScripts.giveReward(player, 1, reward, "unknown"));
    }

    @Test
    void failingRewardIsRethrownSoPurchaseIsRolledBack() {
        ShopScripts.reward(ScriptSource.JAVA, "gift", ctx -> {
            throw new IllegalStateException("inventory full");
        });

        assertThrows(IllegalStateException.class, () -> ShopScripts.giveReward(player, 1, reward, "gift"));
    }

    @Test
    void clearRemovesOnlyThatSource() {
        ShopScripts.condition(ScriptSource.KUBEJS, "id", ctx -> false);
        ShopScripts.condition(ScriptSource.JAVA, "id", ctx -> true);

        ShopScripts.clear(ScriptSource.KUBEJS);

        assertEquals(Boolean.TRUE, ShopScripts.testCondition(player, condition, "id"));
    }

    @Test
    void registrationRemoveIsIdempotent() {
        ScriptRegistration registration = ShopScripts.condition(ScriptSource.CRAFTTWEAKER, "id", ctx -> true);

        registration.remove();
        registration.remove();

        assertFalse(ShopScripts.hasCondition("id"));
    }

    @Test
    void beforePurchaseCanCancel() {
        ShopOffer offer = offer();
        ShopScripts.beforePurchase(ScriptSource.JAVA, ctx -> {
            if (ctx.getAmount() > 64) ctx.cancel();
        });

        assertTrue(ShopScripts.fireBeforePurchase(offer, player, "", 64));
        assertFalse(ShopScripts.fireBeforePurchase(offer, player, "", 65));
    }

    @Test
    void failingBeforePurchaseCancels() {
        ShopScripts.beforePurchase(ScriptSource.JAVA, ctx -> {
            throw new RuntimeException("boom");
        });

        assertFalse(ShopScripts.fireBeforePurchase(offer(), player, "", 1));
    }

    @Test
    void cancelOutsideBeforePurchaseIsIgnoredAndReasonIsPassed() {
        AtomicInteger calls = new AtomicInteger();
        ShopScripts.purchaseFailed(ScriptSource.JAVA, ctx -> {
            ctx.cancel();
            assertFalse(ctx.isCancelled());
            assertEquals("CANNOT_PAY", ctx.getReason());
            calls.incrementAndGet();
        });
        ShopScripts.afterPurchase(ScriptSource.JAVA, ctx -> {
            assertEquals("", ctx.getReason());
            calls.incrementAndGet();
        });

        ShopScripts.firePurchaseFailed(offer(), player, "", 1, PurchaseFailureReason.CANNOT_PAY);
        ShopScripts.fireAfterPurchase(offer(), player, "", 1);

        assertEquals(2, calls.get());
    }

    @Test
    void priceHandlersChangeFinalPrices() {
        CostComponent first = mock(CostComponent.class);
        CostComponent second = mock(CostComponent.class);
        when(first.getBaseAmount()).thenReturn(100D);
        Map<CostComponent, Double> prices = new HashMap<>();
        prices.put(first, 100D);
        prices.put(second, 10D);

        ShopScripts.price(ScriptSource.JAVA, ctx -> ctx.multiplyAll(0.5));
        ShopScripts.price(ScriptSource.JAVA, ctx -> ctx.getCosts().stream()
                .filter(entry -> entry.getBasePrice() == 100D)
                .forEach(entry -> entry.add(1)));

        ShopScripts.firePrice(offer(), player, "", prices);

        assertEquals(51D, prices.get(first));
        assertEquals(5D, prices.get(second));
    }

    @Test
    void failingPriceHandlerDoesNotStopOthers() {
        CostComponent cost = mock(CostComponent.class);
        Map<CostComponent, Double> prices = new HashMap<>(Map.of(cost, 8D));

        ShopScripts.price(ScriptSource.JAVA, ctx -> {
            throw new RuntimeException("boom");
        });
        ShopScripts.price(ScriptSource.JAVA, ctx -> ctx.setAll(2));

        ShopScripts.firePrice(offer(), null, "", prices);

        assertEquals(2D, prices.get(cost));
    }

    private static ShopOffer offer() {
        ShopOffer offer = mock(ShopOffer.class);
        when(offer.getUUID()).thenReturn(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        return offer;
    }
}
