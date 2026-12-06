package dev.sixik.sdmshop2.libs.shop.scripting.api;

import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopConditionContext;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopLoadContext;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopPriceContext;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopPurchaseContext;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopRewardContext;

/**
 * Функциональные интерфейсы обработчиков {@link ShopScripts}. У каждого один аргумент — контекст,
 * поэтому в KubeJS обработчик пишется как {@code ctx => ...}, а новые данные добавляются в контекст
 * без поломки уже написанных скриптов.
 */
public final class ShopScriptHandlers {

    private ShopScriptHandlers() {
    }

    /** Условие скриптового компонента {@code sdm:condition_script}. */
    @FunctionalInterface
    public interface Condition {

        /**
         * @return {@code true}, если игрок проходит условие
         */
        boolean test(ShopConditionContext ctx);
    }

    /** Награда скриптового компонента {@code sdm:reward_script}. */
    @FunctionalInterface
    public interface Reward {

        void give(ShopRewardContext ctx);
    }

    /** Обработчик этапа покупки: до оплаты (можно отменить), после успешной покупки или после отказа. */
    @FunctionalInterface
    public interface Purchase {

        void handle(ShopPurchaseContext ctx);
    }

    /** Изменение цены товара после применения акций. */
    @FunctionalInterface
    public interface Price {

        void handle(ShopPriceContext ctx);
    }

    /** Вызывается после загрузки (и перезагрузки) магазинов. */
    @FunctionalInterface
    public interface ShopLoad {

        void handle(ShopLoadContext ctx);
    }
}
