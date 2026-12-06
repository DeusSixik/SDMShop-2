package dev.sixik.sdmshop2.libs.shop.client.ui.api;

import dev.sixik.sdmshop2.libs.sdmeconomy.ICurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyServiceClient;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferView.CostEntry;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferView.CostGroup;
import dev.sixik.sdmshop2.libs.shop.components.ItemCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemTagCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.ConditionComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.components.money.MoneyCostComponent;
import dev.sixik.sdmshop2.libs.shop.limiter.ShopLimiters;
import dev.sixik.sdmshop2.utils.Ids;
import dev.sixik.sdmshop2.utils.ShopItemHelper;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Client-side balance and eligibility checks shared by purchase views.
 */
public final class ShopPurchasePolicy {
    /**
     * Prevents instantiation.
     */
    private ShopPurchasePolicy() {
    }

    /**
     * Checks the player, limiter, client conditions and selected payment group using base amounts.
     *
     * @param offer                draft offer to inspect or change; null makes editing commands a no-op.
     * @param costGroups           alternative payment groups in display order.
     * @param activeCostGroupIndex selected group index, clamped to the available groups.
     * @param player               local player; null yields no balance and prevents purchase.
     * @return true when the requested operation or check succeeds.
     */
    public static boolean canPurchase(
            @Nullable ShopOffer offer,
            List<CostGroup> costGroups,
            int activeCostGroupIndex,
            @Nullable Player player) {
        return canPurchase(offer, costGroups, activeCostGroupIndex, player, null);
    }

    /**
     * Checks the player, limiter, client conditions and selected payment group with optional
     * discounted/server unit prices.
     *
     * @param offer                draft offer to inspect; may be null for previews.
     * @param costGroups           alternative payment groups in display order.
     * @param activeCostGroupIndex selected group index, clamped to the available groups.
     * @param player               local player; null yields no balance and prevents purchase.
     * @param actualUnitPrices     optional unit prices per component; null uses component base amounts.
     * @return true when the player meets limiter, conditions, and payment requirements.
     */
    public static boolean canPurchase(
            @Nullable ShopOffer offer,
            List<CostGroup> costGroups,
            int activeCostGroupIndex,
            @Nullable Player player,
            @Nullable Map<CostComponent, Double> actualUnitPrices) {
        if (player == null) return false;
        if (!passesLimiterAndConditions(offer, player, 1)) {
            return false;
        }
        if (costGroups.isEmpty()) {
            return true;
        }
        int currentGroupIdx = Math.min(Math.max(0, activeCostGroupIndex), costGroups.size() - 1);
        return canAffordGroup(costGroups.get(currentGroupIdx), player, actualUnitPrices, 1);
    }

    /**
     * Checks whether the player can purchase using at least one available payment group.
     *
     * @param offer            source offer, or null for previews.
     * @param costGroups       payment groups.
     * @param player           local player.
     * @param actualUnitPrices optional price overrides across groups.
     * @return true if limiter/conditions pass and at least one payment group is affordable.
     */
    public static boolean canPurchaseAnyGroup(
            @Nullable ShopOffer offer,
            List<CostGroup> costGroups,
            @Nullable Player player,
            @Nullable Map<CostComponent, Double> actualUnitPrices) {
        if (!passesLimiterAndConditions(offer, player, 1)) {
            return false;
        }
        if (costGroups.isEmpty()) return true;
        for (CostGroup group : costGroups) {
            if (canAffordGroup(group, player, actualUnitPrices, 1)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks limiter and client-side conditions without inspecting payment balances.
     *
     * @param offer    source offer.
     * @param player   local player.
     * @param quantity requested purchase count.
     * @return true when limiter and all client-verifiable conditions succeed.
     */
    public static boolean passesLimiterAndConditions(
            @Nullable ShopOffer offer, @Nullable Player player, int quantity) {
        if (player == null || quantity <= 0) return false;
        if (offer != null && !ShopLimiters.canPurchase(offer, player, quantity)) {
            return false;
        }
        if (offer != null) {
            for (ConditionComponent condition : offer.getComponents(ConditionComponent.class)) {
                if (condition.verifiedOnClient() && !condition.isChecked(player)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Checks whether the player has sufficient balance/items for every cost in a group.
     *
     * @param group            payment group.
     * @param player           local player.
     * @param actualUnitPrices optional unit prices; null falls back to component base amounts.
     * @param quantity         purchase quantity multiplier.
     * @return true if all costs in the group can be paid.
     */
    public static boolean canAffordGroup(
            CostGroup group,
            @Nullable Player player,
            @Nullable Map<CostComponent, Double> actualUnitPrices,
            int quantity) {
        if (player == null || quantity <= 0) return false;
        for (CostEntry cost : group.costs()) {
            double unitAmount = resolveUnitAmount(cost, actualUnitPrices);
            double totalAmount = unitAmount * quantity;
            if (cost.component() != null) {
                if (!cost.component().canPay(player, totalAmount)) {
                    return false;
                }
                continue;
            }
            if (checkCostBalance(cost, player) < totalAmount) {
                return false;
            }
        }
        return true;
    }

    /**
     * Resolves the effective unit cost for a {@link CostEntry}.
     *
     * @param cost             payment entry.
     * @param actualUnitPrices optional price overrides.
     * @return non-negative unit amount.
     */
    public static double resolveUnitAmount(
            CostEntry cost, @Nullable Map<CostComponent, Double> actualUnitPrices) {
        if (cost.component() != null) {
            if (actualUnitPrices != null && actualUnitPrices.containsKey(cost.component())) {
                return Math.max(0.0, actualUnitPrices.get(cost.component()));
            }
            return Math.max(0.0, cost.component().getBaseAmount());
        }
        return Math.max(0.0, parseAmount(cost.amount()));
    }

    /**
     * Reads the player balance or inventory count represented by a cost.
     *
     * @param cost   display cost with its optional backing component.
     * @param player local player; null yields no balance and prevents purchase.
     * @return resolved numeric value.
     */
    public static double checkCostBalance(CostEntry cost, @Nullable Player player) {
        if (player == null) return 0.0;
        if (cost.component() != null) {
            if (cost.component() instanceof MoneyCostComponent moneyCost) {
                ICurrency currency = SDMEconomyServiceClient.getCurrency(moneyCost.getMoneyId());
                if (currency != null) {
                    java.math.BigDecimal bal = SDMEconomyServiceClient.getBalance(currency, player);
                    return bal != null ? bal.doubleValue() : 0.0;
                }
            } else if (cost.component() instanceof ItemCostComponent itemCost) {
                return ShopItemHelper.countItem(
                        player.getInventory(), itemCost.getItem(), true, true);
            } else if (cost.component() instanceof ItemTagCostComponent tagCost) {
                return ShopItemHelper.countItem(player.getInventory(), tagCost.getTagKey());
            }
        }
        if (cost.itemIcon() != null && !cost.itemIcon().isEmpty()) {
            return ShopItemHelper.countItem(player.getInventory(), cost.itemIcon(), true, true);
        }
        ICurrency defaultCur =
                SDMEconomyServiceClient.getCurrency(Ids.of("sdm", "coin"));
        if (defaultCur != null) {
            java.math.BigDecimal bal = SDMEconomyServiceClient.getBalance(defaultCur, player);
            return bal != null ? bal.doubleValue() : 0.0;
        }
        return 0.0;
    }

    /**
     * Parses a preview amount, accepting decimal commas and falling back to one.
     *
     * @param str formatted preview amount, or null to use the fallback.
     * @return resolved numeric value.
     */
    public static double parseAmount(String str) {
        if (str == null) return 1.0;
        try {
            return Double.parseDouble(str.replace(",", "."));
        } catch (Exception e) {
            return 1.0;
        }
    }
}
