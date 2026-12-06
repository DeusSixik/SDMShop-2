package dev.sixik.sdmshop2.libs.shop.scripting.api;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.base.ShopTable;
import dev.sixik.sdmshop2.libs.shop.components.api.ConditionComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.RewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.ShopComponent;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopConditionContext;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopLoadContext;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopPriceContext;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopPurchaseContext;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopRewardContext;
import dev.sixik.sdmshop2.libs.shop.scripting.events.ShopScriptEvents.PurchaseFailureReason;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Скриптовый API магазина: единый реестр обработчиков для KubeJS, CraftTweaker и Java-модов.
 *
 * <p>Условия и награды привязываются к id скрипта, который задаётся в компонентах
 * {@code sdm:condition_script} и {@code sdm:reward_script}. На один id можно повесить несколько
 * обработчиков: условие проходит, только если прошли все, награды выдаются все по очереди.</p>
 *
 * <p>Ошибка в обработчике не роняет сервер: она пишется в лог, условие считается непройденным,
 * покупка в {@code beforePurchase} отменяется, а ошибка награды отменяет покупку с возвратом оплаты.</p>
 *
 * <p>Пример для Java-мода:</p>
 * <pre>{@code
 * ShopScripts.condition(ScriptSource.JAVA, "vip", ctx -> ctx.getPlayer().getTags().contains("vip"));
 * ShopScripts.beforePurchase(ScriptSource.JAVA, ctx -> { if (ctx.getAmount() > 64) ctx.cancel(); });
 * }</pre>
 */
public final class ShopScripts {

    private static final Logger LOGGER = LoggerFactory.getLogger(ShopScripts.class);

    private static final Map<String, List<Entry<ShopScriptHandlers.Condition>>> CONDITIONS = new ConcurrentHashMap<>();
    private static final Map<String, List<Entry<ShopScriptHandlers.Reward>>> REWARDS = new ConcurrentHashMap<>();
    private static final List<Entry<ShopScriptHandlers.Purchase>> BEFORE_PURCHASE = new CopyOnWriteArrayList<>();
    private static final List<Entry<ShopScriptHandlers.Purchase>> AFTER_PURCHASE = new CopyOnWriteArrayList<>();
    private static final List<Entry<ShopScriptHandlers.Purchase>> PURCHASE_FAILED = new CopyOnWriteArrayList<>();
    private static final List<Entry<ShopScriptHandlers.Price>> PRICE = new CopyOnWriteArrayList<>();
    private static final List<Entry<ShopScriptHandlers.ShopLoad>> SHOP_LOAD = new CopyOnWriteArrayList<>();

    private ShopScripts() {
    }

    // ---------------------------------------------------------------- регистрация

    /** Условие для компонентов {@code sdm:condition_script} с этим id скрипта. */
    public static ScriptRegistration condition(ScriptSource source, String scriptId, ShopScriptHandlers.Condition handler) {
        return addKeyed(CONDITIONS, source, scriptId, handler);
    }

    /** Награда для компонентов {@code sdm:reward_script} с этим id скрипта. */
    public static ScriptRegistration reward(ScriptSource source, String scriptId, ShopScriptHandlers.Reward handler) {
        return addKeyed(REWARDS, source, scriptId, handler);
    }

    /** Перед покупкой любого товара; {@link ShopPurchaseContext#cancel()} отменяет покупку. */
    public static ScriptRegistration beforePurchase(ScriptSource source, ShopScriptHandlers.Purchase handler) {
        return add(BEFORE_PURCHASE, source, handler);
    }

    /** После успешной покупки. */
    public static ScriptRegistration afterPurchase(ScriptSource source, ShopScriptHandlers.Purchase handler) {
        return add(AFTER_PURCHASE, source, handler);
    }

    /** Покупка не состоялась; причина — {@link ShopPurchaseContext#getReason()}. */
    public static ScriptRegistration purchaseFailed(ScriptSource source, ShopScriptHandlers.Purchase handler) {
        return add(PURCHASE_FAILED, source, handler);
    }

    /** Изменение цены товара (после акций). */
    public static ScriptRegistration price(ScriptSource source, ShopScriptHandlers.Price handler) {
        return add(PRICE, source, handler);
    }

    /** После загрузки магазинов. */
    public static ScriptRegistration shopLoaded(ScriptSource source, ShopScriptHandlers.ShopLoad handler) {
        return add(SHOP_LOAD, source, handler);
    }

    /** Снимает все обработчики источника (KubeJS — перед повторным запуском скриптов). */
    public static void clear(ScriptSource source) {
        CONDITIONS.values().forEach(list -> list.removeIf(entry -> entry.source == source));
        REWARDS.values().forEach(list -> list.removeIf(entry -> entry.source == source));
        CONDITIONS.values().removeIf(List::isEmpty);
        REWARDS.values().removeIf(List::isEmpty);
        for (List<? extends Entry<?>> list : List.of(BEFORE_PURCHASE, AFTER_PURCHASE, PURCHASE_FAILED, PRICE, SHOP_LOAD)) {
            list.removeIf(entry -> entry.source == source);
        }
    }

    /** Есть ли обработчики условия для этого id. */
    public static boolean hasCondition(String scriptId) {
        List<?> list = CONDITIONS.get(normalize(scriptId));
        return list != null && !list.isEmpty();
    }

    /** Есть ли обработчики награды для этого id. */
    public static boolean hasReward(String scriptId) {
        List<?> list = REWARDS.get(normalize(scriptId));
        return list != null && !list.isEmpty();
    }

    // ---------------------------------------------------------------- вызов из магазина

    /**
     * Проверяет условие скрипта.
     *
     * @return результат или {@code null}, если для id нет обработчиков
     */
    @Nullable
    public static Boolean testCondition(Player player, ConditionComponent component, String scriptId) {
        List<Entry<ShopScriptHandlers.Condition>> handlers = CONDITIONS.get(normalize(scriptId));
        if (handlers == null || handlers.isEmpty()) {
            return null;
        }

        ShopConditionContext ctx = new ShopConditionContext(player, normalize(scriptId), component, offerOf(component));
        for (Entry<ShopScriptHandlers.Condition> entry : handlers) {
            try {
                if (!entry.handler.test(ctx)) {
                    return false;
                }
            } catch (Throwable throwable) {
                LOGGER.error("Script condition '{}' ({}) failed", scriptId, entry.source, throwable);
                return false;
            }
        }
        return true;
    }

    /**
     * Выдаёт награды скрипта. Исключение пробрасывается: магазин отменит покупку и вернёт оплату.
     *
     * @return {@code true}, если для id был хотя бы один обработчик
     */
    public static boolean giveReward(ServerPlayer player, int amount, RewardComponent component, String scriptId) {
        List<Entry<ShopScriptHandlers.Reward>> handlers = REWARDS.get(normalize(scriptId));
        if (handlers == null || handlers.isEmpty()) {
            return false;
        }

        ShopRewardContext ctx = new ShopRewardContext(player, amount, normalize(scriptId), component, offerOf(component));
        for (Entry<ShopScriptHandlers.Reward> entry : handlers) {
            try {
                entry.handler.give(ctx);
            } catch (RuntimeException exception) {
                LOGGER.error("Script reward '{}' ({}) failed", scriptId, entry.source, exception);
                throw exception;
            }
        }
        return true;
    }

    /**
     * @return {@code false}, если обработчик отменил покупку или упал
     */
    public static boolean fireBeforePurchase(ShopOffer offer, ServerPlayer player, String costGroup, int amount) {
        if (BEFORE_PURCHASE.isEmpty()) return true;

        ShopPurchaseContext ctx = new ShopPurchaseContext(offer, player, costGroup, amount, true, null);
        for (Entry<ShopScriptHandlers.Purchase> entry : BEFORE_PURCHASE) {
            try {
                entry.handler.handle(ctx);
            } catch (Throwable throwable) {
                LOGGER.error("Script beforePurchase handler ({}) failed for offer {}", entry.source, offer.getUUID(), throwable);
                return false;
            }
            if (ctx.isCancelled()) {
                return false;
            }
        }
        return true;
    }

    public static void fireAfterPurchase(ShopOffer offer, ServerPlayer player, String costGroup, int amount) {
        if (AFTER_PURCHASE.isEmpty()) return;
        firePurchase(AFTER_PURCHASE, "afterPurchase", new ShopPurchaseContext(offer, player, costGroup, amount, false, null));
    }

    public static void firePurchaseFailed(ShopOffer offer, ServerPlayer player, String costGroup, int amount, PurchaseFailureReason reason) {
        if (PURCHASE_FAILED.isEmpty()) return;
        firePurchase(PURCHASE_FAILED, "purchaseFailed", new ShopPurchaseContext(offer, player, costGroup, amount, false, reason));
    }

    public static void firePrice(ShopOffer offer, @Nullable Player player, String costGroup, Map<CostComponent, Double> prices) {
        if (PRICE.isEmpty() || prices.isEmpty()) return;

        ShopPriceContext ctx = new ShopPriceContext(offer, player, costGroup, prices);
        for (Entry<ShopScriptHandlers.Price> entry : PRICE) {
            try {
                entry.handler.handle(ctx);
            } catch (Throwable throwable) {
                LOGGER.error("Script price handler ({}) failed for offer {}", entry.source, offer.getUUID(), throwable);
            }
        }
    }

    public static void fireShopLoaded(MinecraftServer server, ShopTable table) {
        if (SHOP_LOAD.isEmpty()) return;

        ShopLoadContext ctx = new ShopLoadContext(server, table);
        for (Entry<ShopScriptHandlers.ShopLoad> entry : SHOP_LOAD) {
            try {
                entry.handler.handle(ctx);
            } catch (Throwable throwable) {
                LOGGER.error("Script shopLoaded handler ({}) failed", entry.source, throwable);
            }
        }
    }

    // ---------------------------------------------------------------- внутреннее

    private static void firePurchase(List<Entry<ShopScriptHandlers.Purchase>> handlers, String name, ShopPurchaseContext ctx) {
        for (Entry<ShopScriptHandlers.Purchase> entry : handlers) {
            try {
                entry.handler.handle(ctx);
            } catch (Throwable throwable) {
                LOGGER.error("Script {} handler ({}) failed for offer {}", name, entry.source, ctx.getOfferId(), throwable);
            }
        }
    }

    private static <T> ScriptRegistration add(List<Entry<T>> list, ScriptSource source, T handler) {
        if (handler == null) return ScriptRegistration.NONE;
        Entry<T> entry = new Entry<>(Objects.requireNonNull(source, "source"), handler);
        list.add(entry);
        return () -> list.remove(entry);
    }

    private static <T> ScriptRegistration addKeyed(Map<String, List<Entry<T>>> map, ScriptSource source, String scriptId, T handler) {
        String id = normalize(scriptId);
        if (handler == null || id.isEmpty()) {
            LOGGER.warn("Ignored script handler without id or function (id='{}', source={})", scriptId, source);
            return ScriptRegistration.NONE;
        }

        Entry<T> entry = new Entry<>(Objects.requireNonNull(source, "source"), handler);
        map.computeIfAbsent(id, key -> new CopyOnWriteArrayList<>()).add(entry);
        return () -> {
            List<Entry<T>> list = map.get(id);
            if (list != null) {
                list.remove(entry);
                if (list.isEmpty()) map.remove(id, list);
            }
        };
    }

    @Nullable
    private static ShopOffer offerOf(ShopComponent component) {
        return component != null && component.getRoot() instanceof ShopOffer offer ? offer : null;
    }

    private static String normalize(String scriptId) {
        return scriptId == null ? "" : scriptId.trim();
    }

    /** Обработчик и его источник. Сравнение по ссылке: одну и ту же функцию можно зарегистрировать дважды. */
    private static final class Entry<T> {

        final ScriptSource source;
        final T handler;

        Entry(ScriptSource source, T handler) {
            this.source = source;
            this.handler = handler;
        }
    }
}
