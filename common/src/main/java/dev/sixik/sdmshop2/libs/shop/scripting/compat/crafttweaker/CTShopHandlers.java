package dev.sixik.sdmshop2.libs.shop.scripting.compat.crafttweaker;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import org.openzen.zencode.java.ZenCodeType;

/**
 * Типы функций-обработчиков для ZenScript. Лямбда в скрипте приводится к ним автоматически:
 * {@code (ctx as ConditionContext) => ctx.player.creative}.
 */
public final class CTShopHandlers {

    private CTShopHandlers() {
    }

    @ZenRegister
    @FunctionalInterface
    @ZenCodeType.Name("mods.sdmshop.ConditionHandler")
    public interface Condition {

        @ZenCodeType.Method
        boolean test(CTShopContexts.Condition ctx);
    }

    @ZenRegister
    @FunctionalInterface
    @ZenCodeType.Name("mods.sdmshop.RewardHandler")
    public interface Reward {

        @ZenCodeType.Method
        void give(CTShopContexts.Reward ctx);
    }

    @ZenRegister
    @FunctionalInterface
    @ZenCodeType.Name("mods.sdmshop.PurchaseHandler")
    public interface Purchase {

        @ZenCodeType.Method
        void handle(CTShopContexts.Purchase ctx);
    }

    @ZenRegister
    @FunctionalInterface
    @ZenCodeType.Name("mods.sdmshop.PriceHandler")
    public interface Price {

        @ZenCodeType.Method
        void handle(CTShopContexts.Price ctx);
    }

    @ZenRegister
    @FunctionalInterface
    @ZenCodeType.Name("mods.sdmshop.ShopLoadHandler")
    public interface ShopLoad {

        @ZenCodeType.Method
        void handle(CTShopContexts.ShopLoad ctx);
    }
}
