package dev.sixik.sdmshop2.libs.shop.scripting.compat.kubejs;

import dev.sixik.sdmshop2.libs.shop.scripting.ShopScriptApi;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ScriptSource;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ShopScriptHandlers;
import dev.sixik.sdmshop2.libs.shop.scripting.api.ShopScripts;
import dev.sixik.sdmshop2.libs.shop.scripting.events.ShopScriptEvents;
import net.minecraft.world.entity.player.Player;
//? if >=1.21 {
/*import dev.latvian.mods.kubejs.event.KubeEvent;
*///?} else {
import dev.latvian.mods.kubejs.event.EventJS;
//?}

/**
 * Событие {@code SDMShop.register} серверных скриптов KubeJS. Вызывается при запуске сервера и после каждого
 * {@code /reload}; зарегистрированные здесь обработчики снимаются перед следующим вызовом.
 *
 * <pre>{@code
 * SDMShop.register(event => {
 *   event.condition('vip', ctx => ctx.player.tags.contains('vip'))
 *   event.reward('diamonds', ctx => ctx.player.give(Item.of('minecraft:diamond', ctx.amount)))
 *   event.beforePurchase(ctx => { if (ctx.amount > 64) ctx.cancel() })
 *   event.price(ctx => { if (ctx.player && ctx.player.tags.contains('vip')) ctx.multiplyAll(0.9) })
 * })
 * }</pre>
 */
//? if >=1.21 {
/*public class ShopScriptKubeEvent implements KubeEvent {
*///?} else {
public class ShopScriptKubeEvent extends EventJS {
//?}

    /** Условие для компонентов «Скрипт» (условие) с этим id: {@code ctx => boolean}. */
    public void condition(String scriptId, ShopScriptHandlers.Condition handler) {
        ShopScripts.condition(ScriptSource.KUBEJS, scriptId, handler);
    }

    /** Награда для компонентов «Скрипт» (награда) с этим id. */
    public void reward(String scriptId, ShopScriptHandlers.Reward handler) {
        ShopScripts.reward(ScriptSource.KUBEJS, scriptId, handler);
    }

    /** Перед покупкой любого товара; {@code ctx.cancel()} отменяет покупку. */
    public void beforePurchase(ShopScriptHandlers.Purchase handler) {
        ShopScripts.beforePurchase(ScriptSource.KUBEJS, handler);
    }

    /** После успешной покупки. */
    public void afterPurchase(ShopScriptHandlers.Purchase handler) {
        ShopScripts.afterPurchase(ScriptSource.KUBEJS, handler);
    }

    /** Покупка не состоялась ({@code ctx.reason}). */
    public void purchaseFailed(ShopScriptHandlers.Purchase handler) {
        ShopScripts.purchaseFailed(ScriptSource.KUBEJS, handler);
    }

    /** Изменение цены товара после акций. */
    public void price(ShopScriptHandlers.Price handler) {
        ShopScripts.price(ScriptSource.KUBEJS, handler);
    }

    /** После загрузки магазинов. */
    public void shopLoaded(ShopScriptHandlers.ShopLoad handler) {
        ShopScripts.shopLoaded(ScriptSource.KUBEJS, handler);
    }

    // ---------------------------------------------------------------- старый API (совместимость)

    /** @deprecated используйте {@link #condition}. */
    @Deprecated
    public void registerConditionEvent(ShopScriptEvents.ScripConditionEvent event) {
        ShopScriptEvents.SCRIP_CONDITION_EVENT.register(event);
    }

    /** @deprecated используйте {@link #reward}. */
    @Deprecated
    public void registerRewardEvent(ShopScriptEvents.ScripRewardEvent event) {
        ShopScriptEvents.SCRIP_REWARD_EVENT.register(event);
    }

    public void registerPriceEvent(ShopScriptEvents.ScriptCalculatePriceEvent event) {
        ShopScriptEvents.SCRIPT_CALCULATE_PRICE_EVENT.register(event);
    }

    public void registerShopLoadEvent(ShopScriptEvents.ScriptShopLoadEvent event) {
        ShopScriptEvents.SCRIPT_SHOP_LOAD_EVENT.register(event);
    }

    public void registerBeforePurchaseEvent(ShopScriptEvents.ScriptBeforePurchaseEvent event) {
        ShopScriptEvents.SCRIPT_BEFORE_PURCHASE_EVENT.register(event);
    }

    public void registerAfterPurchaseEvent(ShopScriptEvents.ScriptAfterPurchaseEvent event) {
        ShopScriptEvents.SCRIPT_AFTER_PURCHASE_EVENT.register(event);
    }

    public void registerPurchaseFailedEvent(ShopScriptEvents.ScriptPurchaseFailedEvent event) {
        ShopScriptEvents.SCRIPT_PURCHASE_FAILED_EVENT.register(event);
    }

    public int triggerGlobalPromo(String triggerId) {
        return ShopScriptApi.triggerGlobalPromo(triggerId);
    }

    public int triggerPlayerPromo(Player player, String triggerId) {
        return ShopScriptApi.triggerPlayerPromo(player, triggerId);
    }

    public int stopGlobalPromoTrigger(String triggerId) {
        return ShopScriptApi.stopGlobalPromoTrigger(triggerId);
    }

    public int stopPlayerPromoTrigger(Player player, String triggerId) {
        return ShopScriptApi.stopPlayerPromoTrigger(player, triggerId);
    }

    public void activateGlobalPromo(String promoId, long durationMillis) {
        ShopScriptApi.activateGlobalPromo(promoId, durationMillis);
    }

    public void activatePlayerPromo(Player player, String promoId, long durationMillis) {
        ShopScriptApi.activatePlayerPromo(player, promoId, durationMillis);
    }

    public void deactivateGlobalPromo(String promoId) {
        ShopScriptApi.deactivateGlobalPromo(promoId);
    }

    public void deactivatePlayerPromo(Player player, String promoId) {
        ShopScriptApi.deactivatePlayerPromo(player, promoId);
    }

    public boolean isGlobalPromoActive(String promoId) {
        return ShopScriptApi.isGlobalPromoActive(promoId);
    }

    public boolean isPlayerPromoActive(Player player, String promoId) {
        return ShopScriptApi.isPlayerPromoActive(player, promoId);
    }

    public boolean resetOfferLimits(String offerId) {
        return ShopScriptApi.resetOfferLimits(offerId);
    }

    public boolean resetWorldLimits(String offerId) {
        return ShopScriptApi.resetWorldLimits(offerId);
    }

    public boolean resetPlayerLimits(Player player, String offerId) {
        return ShopScriptApi.resetPlayerLimits(player, offerId);
    }

    public boolean canPurchase(Player player, String offerId, int amount) {
        return ShopScriptApi.canPurchase(player, offerId, amount);
    }

    public int getAvailableLimit(Player player, String offerId) {
        return ShopScriptApi.getAvailableLimit(player, offerId);
    }

    public void syncLimiterData(Player player) {
        ShopScriptApi.syncLimiterData(player);
    }
}
