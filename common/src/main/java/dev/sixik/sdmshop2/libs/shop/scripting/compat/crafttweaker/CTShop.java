package dev.sixik.sdmshop2.libs.shop.scripting.compat.crafttweaker;

import com.blamejared.crafttweaker.api.CraftTweakerAPI;
import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import dev.sixik.sdmshop2.libs.shop.scripting.ShopScriptApi;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ScriptSource;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ShopScripts;
import net.minecraft.world.entity.player.Player;
import org.openzen.zencode.java.ZenCodeType;

/**
 * Скриптовый API магазина для CraftTweaker.
 *
 * <pre>{@code
 * import mods.sdmshop.Shop;
 *
 * Shop.condition("vip", (ctx as mods.sdmshop.ConditionContext) => ctx.player.creative);
 * Shop.beforePurchase((ctx as mods.sdmshop.PurchaseContext) => {
 *     if (ctx.amount > 64) ctx.cancel();
 * });
 * Shop.price((ctx as mods.sdmshop.PriceContext) => ctx.multiplyAll(0.9));
 * }</pre>
 */
@ZenRegister
@ZenCodeType.Name("mods.sdmshop.Shop")
public final class CTShop {

    private CTShop() {
    }

    // ---------------------------------------------------------------- обработчики

    /** Условие для компонентов «Скрипт» (условие) с этим id. */
    @ZenCodeType.Method
    public static void condition(String scriptId, CTShopHandlers.Condition handler) {
        apply("condition '" + scriptId + "'", () -> ShopScripts.condition(ScriptSource.CRAFTTWEAKER, scriptId,
                ctx -> handler.test(new CTShopContexts.Condition(ctx))));
    }

    /** Награда для компонентов «Скрипт» (награда) с этим id. */
    @ZenCodeType.Method
    public static void reward(String scriptId, CTShopHandlers.Reward handler) {
        apply("reward '" + scriptId + "'", () -> ShopScripts.reward(ScriptSource.CRAFTTWEAKER, scriptId,
                ctx -> handler.give(new CTShopContexts.Reward(ctx))));
    }

    /** Перед покупкой любого товара; {@code ctx.cancel()} отменяет покупку. */
    @ZenCodeType.Method
    public static void beforePurchase(CTShopHandlers.Purchase handler) {
        apply("beforePurchase handler", () -> ShopScripts.beforePurchase(ScriptSource.CRAFTTWEAKER,
                ctx -> handler.handle(new CTShopContexts.Purchase(ctx))));
    }

    /** После успешной покупки. */
    @ZenCodeType.Method
    public static void afterPurchase(CTShopHandlers.Purchase handler) {
        apply("afterPurchase handler", () -> ShopScripts.afterPurchase(ScriptSource.CRAFTTWEAKER,
                ctx -> handler.handle(new CTShopContexts.Purchase(ctx))));
    }

    /** Покупка не состоялась ({@code ctx.reason}). */
    @ZenCodeType.Method
    public static void purchaseFailed(CTShopHandlers.Purchase handler) {
        apply("purchaseFailed handler", () -> ShopScripts.purchaseFailed(ScriptSource.CRAFTTWEAKER,
                ctx -> handler.handle(new CTShopContexts.Purchase(ctx))));
    }

    /** Изменение цены товара после акций. */
    @ZenCodeType.Method
    public static void price(CTShopHandlers.Price handler) {
        apply("price handler", () -> ShopScripts.price(ScriptSource.CRAFTTWEAKER,
                ctx -> handler.handle(new CTShopContexts.Price(ctx))));
    }

    /** После загрузки магазинов. */
    @ZenCodeType.Method
    public static void shopLoaded(CTShopHandlers.ShopLoad handler) {
        apply("shopLoaded handler", () -> ShopScripts.shopLoaded(ScriptSource.CRAFTTWEAKER,
                ctx -> handler.handle(new CTShopContexts.ShopLoad(ctx))));
    }

    // ---------------------------------------------------------------- акции

    @ZenCodeType.Method
    public static int triggerGlobalPromo(String triggerId) {
        return ShopScriptApi.triggerGlobalPromo(triggerId);
    }

    @ZenCodeType.Method
    public static int triggerPlayerPromo(Player player, String triggerId) {
        return ShopScriptApi.triggerPlayerPromo(player, triggerId);
    }

    @ZenCodeType.Method
    public static int stopGlobalPromoTrigger(String triggerId) {
        return ShopScriptApi.stopGlobalPromoTrigger(triggerId);
    }

    @ZenCodeType.Method
    public static int stopPlayerPromoTrigger(Player player, String triggerId) {
        return ShopScriptApi.stopPlayerPromoTrigger(player, triggerId);
    }

    @ZenCodeType.Method
    public static void activateGlobalPromo(String promoId, long durationMillis) {
        ShopScriptApi.activateGlobalPromo(promoId, durationMillis);
    }

    @ZenCodeType.Method
    public static void activatePlayerPromo(Player player, String promoId, long durationMillis) {
        ShopScriptApi.activatePlayerPromo(player, promoId, durationMillis);
    }

    @ZenCodeType.Method
    public static void deactivateGlobalPromo(String promoId) {
        ShopScriptApi.deactivateGlobalPromo(promoId);
    }

    @ZenCodeType.Method
    public static void deactivatePlayerPromo(Player player, String promoId) {
        ShopScriptApi.deactivatePlayerPromo(player, promoId);
    }

    @ZenCodeType.Method
    public static boolean isGlobalPromoActive(String promoId) {
        return ShopScriptApi.isGlobalPromoActive(promoId);
    }

    @ZenCodeType.Method
    public static boolean isPlayerPromoActive(Player player, String promoId) {
        return ShopScriptApi.isPlayerPromoActive(player, promoId);
    }

    // ---------------------------------------------------------------- лимиты

    @ZenCodeType.Method
    public static boolean resetOfferLimits(String offerId) {
        return ShopScriptApi.resetOfferLimits(offerId);
    }

    @ZenCodeType.Method
    public static boolean resetWorldLimits(String offerId) {
        return ShopScriptApi.resetWorldLimits(offerId);
    }

    @ZenCodeType.Method
    public static boolean resetPlayerLimits(Player player, String offerId) {
        return ShopScriptApi.resetPlayerLimits(player, offerId);
    }

    @ZenCodeType.Method
    public static boolean canPurchase(Player player, String offerId, int amount) {
        return ShopScriptApi.canPurchase(player, offerId, amount);
    }

    @ZenCodeType.Method
    public static int getAvailableLimit(Player player, String offerId) {
        return ShopScriptApi.getAvailableLimit(player, offerId);
    }

    @ZenCodeType.Method
    public static void syncLimiterData(Player player) {
        ShopScriptApi.syncLimiterData(player);
    }

    // ---------------------------------------------------------------- экономика

    @ZenCodeType.Method
    public static double getBalance(Player player, String currencyId) {
        return ShopScriptApi.getBalance(player, currencyId);
    }

    @ZenCodeType.Method
    public static boolean hasBalance(Player player, String currencyId, double amount) {
        return ShopScriptApi.hasBalance(player, currencyId, amount);
    }

    @ZenCodeType.Method
    public static boolean deposit(Player player, String currencyId, double amount) {
        return ShopScriptApi.deposit(player, currencyId, amount);
    }

    @ZenCodeType.Method
    public static boolean withdraw(Player player, String currencyId, double amount) {
        return ShopScriptApi.withdraw(player, currencyId, amount);
    }

    @ZenCodeType.Method
    public static String formatCurrency(String currencyId, double amount) {
        return ShopScriptApi.formatCurrency(currencyId, amount);
    }

    private static void apply(String description, java.util.function.Supplier<dev.sixik.sdmshop2.libs.shop.scripting.api.ScriptRegistration> register) {
        CraftTweakerAPI.apply(new CTShopAction(description, register));
    }
}
