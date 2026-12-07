package dev.sixik.sdmshop2.libs.shop.scripting.compat.crafttweaker;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopConditionContext;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopLoadContext;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopPriceContext;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopPriceEntry;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopPurchaseContext;
import dev.sixik.sdmshop2.libs.shop.scripting.api.context.ShopRewardContext;
import net.minecraft.world.entity.player.Player;
import org.openzen.zencode.java.ZenCodeType;

/**
 * Контексты обработчиков в ZenScript: обёртки над контекстами {@code ShopScripts}
 * с полями, доступными из скрипта ({@code ctx.player}, {@code ctx.amount}, …).
 */
public final class CTShopContexts {

    private CTShopContexts() {
    }

    @ZenRegister
    @ZenCodeType.Name("mods.sdmshop.ConditionContext")
    public static final class Condition {

        private final ShopConditionContext ctx;

        Condition(ShopConditionContext ctx) {
            this.ctx = ctx;
        }

        @ZenCodeType.Getter("player")
        public Player getPlayer() {
            return ctx.getPlayer();
        }

        @ZenCodeType.Getter("scriptId")
        public String getScriptId() {
            return ctx.getScriptId();
        }

        @ZenCodeType.Getter("offerId")
        public String getOfferId() {
            return ctx.getOfferId();
        }

        @ZenCodeType.Getter("shopId")
        public String getShopId() {
            return ctx.getShopId();
        }
    }

    @ZenRegister
    @ZenCodeType.Name("mods.sdmshop.RewardContext")
    public static final class Reward {

        private final ShopRewardContext ctx;

        Reward(ShopRewardContext ctx) {
            this.ctx = ctx;
        }

        @ZenCodeType.Getter("player")
        public Player getPlayer() {
            return ctx.getPlayer();
        }

        @ZenCodeType.Getter("amount")
        public int getAmount() {
            return ctx.getAmount();
        }

        @ZenCodeType.Getter("scriptId")
        public String getScriptId() {
            return ctx.getScriptId();
        }

        @ZenCodeType.Getter("offerId")
        public String getOfferId() {
            return ctx.getOfferId();
        }

        @ZenCodeType.Getter("shopId")
        public String getShopId() {
            return ctx.getShopId();
        }
    }

    @ZenRegister
    @ZenCodeType.Name("mods.sdmshop.PurchaseContext")
    public static final class Purchase {

        private final ShopPurchaseContext ctx;

        Purchase(ShopPurchaseContext ctx) {
            this.ctx = ctx;
        }

        @ZenCodeType.Getter("player")
        public Player getPlayer() {
            return ctx.getPlayer();
        }

        @ZenCodeType.Getter("amount")
        public int getAmount() {
            return ctx.getAmount();
        }

        @ZenCodeType.Getter("costGroup")
        public String getCostGroup() {
            return ctx.getCostGroup();
        }

        @ZenCodeType.Getter("reason")
        public String getReason() {
            return ctx.getReason();
        }

        @ZenCodeType.Getter("offerId")
        public String getOfferId() {
            return ctx.getOfferId();
        }

        @ZenCodeType.Getter("shopId")
        public String getShopId() {
            return ctx.getShopId();
        }

        @ZenCodeType.Getter("cancelled")
        public boolean isCancelled() {
            return ctx.isCancelled();
        }

        /** Отменяет покупку (только в {@code beforePurchase}). */
        @ZenCodeType.Method
        public void cancel() {
            ctx.cancel();
        }
    }

    @ZenRegister
    @ZenCodeType.Name("mods.sdmshop.PriceContext")
    public static final class Price {

        private final ShopPriceContext ctx;

        Price(ShopPriceContext ctx) {
            this.ctx = ctx;
        }

        /** Покупатель; {@code null}, если цена считается без игрока. */
        @ZenCodeType.Nullable
        @ZenCodeType.Getter("player")
        public Player getPlayer() {
            return ctx.getPlayer();
        }

        @ZenCodeType.Getter("costGroup")
        public String getCostGroup() {
            return ctx.getCostGroup();
        }

        @ZenCodeType.Getter("offerId")
        public String getOfferId() {
            return ctx.getOfferId();
        }

        @ZenCodeType.Getter("shopId")
        public String getShopId() {
            return ctx.getShopId();
        }

        @ZenCodeType.Getter("costs")
        public PriceEntry[] getCosts() {
            return ctx.getCosts().stream().map(PriceEntry::new).toArray(PriceEntry[]::new);
        }

        @ZenCodeType.Method
        public void multiplyAll(double factor) {
            ctx.multiplyAll(factor);
        }

        @ZenCodeType.Method
        public void addAll(double value) {
            ctx.addAll(value);
        }

        @ZenCodeType.Method
        public void setAll(double price) {
            ctx.setAll(price);
        }
    }

    @ZenRegister
    @ZenCodeType.Name("mods.sdmshop.PriceEntry")
    public static final class PriceEntry {

        private final ShopPriceEntry entry;

        PriceEntry(ShopPriceEntry entry) {
            this.entry = entry;
        }

        /** Тип стоимости, например {@code sdm:cost_currency}. */
        @ZenCodeType.Getter("type")
        public String getType() {
            return entry.getType();
        }

        @ZenCodeType.Getter("basePrice")
        public double getBasePrice() {
            return entry.getBasePrice();
        }

        @ZenCodeType.Getter("price")
        public double getPrice() {
            return entry.getPrice();
        }

        @ZenCodeType.Setter("price")
        public void setPrice(double price) {
            entry.setPrice(price);
        }

        @ZenCodeType.Method
        public void multiply(double factor) {
            entry.multiply(factor);
        }

        @ZenCodeType.Method
        public void add(double value) {
            entry.add(value);
        }
    }

    @ZenRegister
    @ZenCodeType.Name("mods.sdmshop.ShopLoadContext")
    public static final class ShopLoad {

        private final ShopLoadContext ctx;

        ShopLoad(ShopLoadContext ctx) {
            this.ctx = ctx;
        }

        /** Сколько магазинов загружено. */
        @ZenCodeType.Getter("shopCount")
        public int getShopCount() {
            return ctx.getShops().getShopsCount();
        }
    }
}
