package dev.sixik.sdmshop2.libs.shop.client.ui.api;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferView.CostEntry;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferView.CostGroup;
import dev.sixik.sdmshop2.libs.shop.components.CommandRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemTagCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.*;
import dev.sixik.sdmshop2.libs.shop.components.conditions.CooldownConditionComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.NameComponent;
import dev.sixik.sdmshop2.libs.shop.components.money.MoneyCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.conditions.PromoCooldownComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.conditions.PromoTimeComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.conditions.PromoTriggerComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.conditions.PromoWeeklyTimeComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.effects.DiscountComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.effects.PriceModifierPromoEffectComponent;
import dev.sixik.sdmshop2.utils.McCompat;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.*;

/**
 * Resolves display data, local/server promo pricing, and offer metadata without widget state.
 */
public final class ShopOfferPresentation {
    /**
     * Prevents instantiation.
     */
    private ShopOfferPresentation() {
    }

    /**
     * Captures factories for all non-payment components, including add-on types. Payment components
     * are presented inside their respective payment groups.
     *
     * @param offer offer whose components determine the display order.
     * @return immutable factory list; factories create widgets only when a view is mounted.
     */
    public static List<ShopRenderElement> resolveRenderElements(ShopOffer offer) {
        List<ShopRenderElement> elements = new ArrayList<>();
        for (ShopComponent component : offer.getComponents()) {
            if (component instanceof CostComponent) continue;
            if (component instanceof CommandRewardComponent cmd
                    && (cmd.getDisplayName() == null
                    || cmd.getDisplayName().isBlank()
                    || CommandRewardComponent.EMPTY.equals(cmd.getDisplayName().trim()))) {
                continue;
            }
            elements.add(component::createRender);
        }
        return List.copyOf(elements);
    }

    /**
     * Formats a numbered summary of the payment group.
     *
     * @param group payment group to describe.
     * @param index zero-based group position.
     * @return formatted display text; never null.
     */
    public static String formatCostGroupTitle(CostGroup group, int index) {
        List<String> parts = new ArrayList<>();
        for (CostEntry cost : group.costs()) {
            String name = resolveCostName(cost);
            parts.add(cost.amount() + "x " + name);
        }
        if (parts.isEmpty()) {
            return I18n.get("shop.ui.purchase.variant", String.valueOf(index + 1));
        }
        return (index + 1) + ". " + String.join(" + ", parts);
    }

    /**
     * Resolves a concise display name for a single cost entry.
     *
     * @param cost payment entry.
     * @return human-readable name; never null.
     */
    public static String resolveCostName(CostEntry cost) {
        if (cost.component() != null) {
            Component display = cost.component().getDisplayName();
            if (display != null && !display.getString().isBlank()) {
                return display.getString();
            }
        }
        if (cost.itemIcon() != null && !cost.itemIcon().isEmpty()) {
            return cost.itemIcon().getHoverName().getString();
        }
        if (cost.textureIcon() != null) {
            return cost.textureIcon().getPath();
        }
        if (cost.textIcon() != null && !cost.textIcon().isBlank()) {
            return cost.textIcon();
        }
        return "Coins";
    }

    /**
     * Resolves the explicit offer name, reward title or identifier in fallback order.
     *
     * @param offer draft offer to inspect or change; null makes editing commands a no-op.
     * @return formatted display text; never null.
     */
    public static String resolveTitle(ShopOffer offer) {
        return offer.getComponent(NameComponent.class)
                .map(NameComponent::getName)
                .filter(name -> !name.isBlank())
                .map(name -> McCompat.hasTranslation(name) ? Component.translatable(name).getString() : name)
                .orElseGet(
                        () ->
                                offer.getComponents(RewardComponent.class).stream()
                                        .map(RewardComponent::getDisplayTitle)
                                        .filter(Objects::nonNull)
                                        .map(Component::getString)
                                        .filter(title -> !title.isBlank())
                                        .findFirst()
                                        .orElse(offer.getUUID().toString()));
    }

    /**
     * Resolves item reward previews, using a barrier when no item reward exists.
     *
     * @param offer draft offer to inspect or change; null makes editing commands a no-op.
     * @return ordered result list; never null.
     */
    public static List<ItemStack> resolveRewardItems(ShopOffer offer) {
        List<ItemStack> list = new ObjectArrayList<>();
        for (RewardComponent reward : offer.getComponents(RewardComponent.class)) {
            if (reward instanceof ItemRewardComponent itemReward) {
                list.add(itemReward.getRewardItem().copyWithCount(itemReward.getAmount()));
            }
        }
        if (list.isEmpty()) {
            list.add(Items.BARRIER.getDefaultInstance());
        }
        return list;
    }

    /**
     * Groups costs by their server payment-group identifier in encounter order.
     *
     * @param offer draft offer to inspect or change; null makes editing commands a no-op.
     * @return ordered result list; never null.
     */
    public static List<CostGroup> resolveCostGroups(ShopOffer offer) {
        Map<String, List<CostEntry>> groups = new LinkedHashMap<>();
        for (CostComponent cost : offer.getComponents(CostComponent.class)) {
            String groupId = cost.getGroupId() == null ? "" : cost.getGroupId();
            CostEntry entry = resolveCostEntry(cost);
            groups.computeIfAbsent(groupId, k -> new ArrayList<>()).add(entry);
        }
        List<CostGroup> result = new ArrayList<>();
        for (Map.Entry<String, List<CostEntry>> entry : groups.entrySet()) {
            result.add(new CostGroup(entry.getKey(), entry.getValue()));
        }
        return result;
    }

    /**
     * Captures payment metadata without interpreting the component's visual representation.
     *
     * @param cost component owning the payment presentation and numeric amount.
     * @return payment metadata retaining the component's render factory; never null.
     */
    public static CostEntry resolveCostEntry(CostComponent cost) {
        return new CostEntry(null, null, null, formatAmount(cost.getBaseAmount()), cost);
    }

    /**
     * Resolves the displayed discount percentage, or zero when absent.
     *
     * @param offer draft offer to inspect or change; null makes editing commands a no-op.
     * @return resolved numeric value.
     */
    public static double resolveDiscount(ShopOffer offer) {
        return offer.getComponent(DiscountComponent.class)
                .map(DiscountComponent::getDiscount)
                .orElse(0.0);
    }

    /**
     * @return true for built-in numeric costs whose amount text can display strikethrough promo
     * adjustments without breaking custom add-on renderers.
     */
    public static boolean isStandardCostComponent(@Nullable CostComponent component) {
        return component instanceof MoneyCostComponent
                || component instanceof ItemCostComponent
                || component instanceof ItemTagCostComponent;
    }

    /**
     * Computes unit prices for a payment group using server overrides when available, falling back
     * to safe client-side promo evaluation when offline or in preview mode.
     *
     * @param offer           source offer, or null for previews.
     * @param player          local player, or null in headless tests.
     * @param groupId         chosen payment group identifier.
     * @param serverOverrides authoritative server prices keyed by component, or null.
     * @return map of cost components in the group to their effective unit price.
     */
    public static Map<CostComponent, Double> resolveUnitPrices(
            @Nullable ShopOffer offer,
            @Nullable Player player,
            @Nullable String groupId,
            @Nullable Map<CostComponent, Double> serverOverrides) {
        Map<CostComponent, Double> prices = new LinkedHashMap<>();
        if (offer == null) return prices;

        String selectedGroup = groupId == null ? "" : groupId;
        List<CostComponent> groupCosts = new ArrayList<>();
        for (CostComponent cost : offer.getComponents(CostComponent.class)) {
            String costGroup = cost.getGroupId() == null ? "" : cost.getGroupId();
            if (costGroup.equals(selectedGroup)) {
                groupCosts.add(cost);
            }
        }
        if (groupCosts.isEmpty()) return prices;

        Set<String> activePromos = collectClientActivePromos(offer, player);
        List<PromoEffectComponent> activeEffects = new ArrayList<>();
        for (PromoEffectComponent effect : offer.getComponents(PromoEffectComponent.class)) {
            if (effect.canApply(activePromos, selectedGroup)) {
                activeEffects.add(effect);
            }
        }
        activeEffects.sort(Comparator.comparingInt(PromoEffectComponent::getPriority));

        for (CostComponent cost : groupCosts) {
            if (serverOverrides != null && serverOverrides.containsKey(cost)) {
                prices.put(cost, sanitizePrice(serverOverrides.get(cost)));
                continue;
            }
            double basePrice = sanitizePrice(cost.getBaseAmount());
            double currentPrice = basePrice;
            for (PromoEffectComponent effect : activeEffects) {
                currentPrice =
                        sanitizePrice(
                                effect.applyPrice(
                                        new PromoPriceContext(
                                                offer,
                                                cost,
                                                null,
                                                player,
                                                selectedGroup,
                                                activePromos,
                                                basePrice,
                                                currentPrice)));
            }
            prices.put(cost, currentPrice);
        }
        return prices;
    }

    /**
     * Summarizes base vs actual totals across a single payment group.
     *
     * @param group        payment group to summarize.
     * @param actualPrices effective unit prices, or null to use base amounts.
     * @return summary with discount/surcharge percentage.
     */
    public static GroupPriceSummary summarizeGroupPrices(
            CostGroup group, @Nullable Map<CostComponent, Double> actualPrices) {
        double baseTotal = 0.0;
        double actualTotal = 0.0;
        for (CostEntry entry : group.costs()) {
            double base =
                    entry.component() != null
                            ? sanitizePrice(entry.component().getBaseAmount())
                            : ShopPurchasePolicy.parseAmount(entry.amount());
            double actual =
                    entry.component() != null && actualPrices != null
                            ? sanitizePrice(actualPrices.getOrDefault(entry.component(), base))
                            : base;
            baseTotal += base;
            actualTotal += actual;
        }
        if (baseTotal <= 1e-9) {
            return new GroupPriceSummary(baseTotal, actualTotal, 0.0, false, false);
        }
        double diff = baseTotal - actualTotal;
        if (diff > 1e-6) {
            double pct = (diff / baseTotal) * 100.0;
            return new GroupPriceSummary(baseTotal, actualTotal, pct, true, false);
        }
        if (diff < -1e-6) {
            double pct = (-diff / baseTotal) * 100.0;
            return new GroupPriceSummary(baseTotal, actualTotal, pct, false, true);
        }
        return new GroupPriceSummary(baseTotal, actualTotal, 0.0, false, false);
    }

    /**
     * Checks whether an offer has any active discount (for filtering or card badges).
     *
     * @param offer  offer to inspect.
     * @param player local player.
     * @return true when any payment group has a discounted price or positive discount component.
     */
    public static boolean hasAnyDiscount(@Nullable ShopOffer offer, @Nullable Player player) {
        if (offer == null) return false;
        List<CostGroup> groups = resolveCostGroups(offer);
        for (CostGroup group : groups) {
            Map<CostComponent, Double> prices = resolveUnitPrices(offer, player, group.groupId(), null);
            if (summarizeGroupPrices(group, prices).hasDiscount()) {
                return true;
            }
        }
        return resolveDiscount(offer) > 0.0;
    }

    /**
     * Collects human-readable promotion status lines for the purchase modal.
     *
     * @param offer        offer to inspect.
     * @param player       local player.
     * @param groupId      selected payment group.
     * @param priceSummary optional computed summary for server-synced price changes.
     * @return ordered list of promo descriptions; empty when no promo components are attached.
     */
    public static List<PromoLine> describePromotions(
            @Nullable ShopOffer offer,
            @Nullable Player player,
            @Nullable String groupId,
            @Nullable GroupPriceSummary priceSummary) {
        if (offer == null) return List.of();

        String selectedGroup = groupId == null ? "" : groupId;
        Set<String> activePromos = collectClientActivePromos(offer, player);
        List<PromoLine> lines = new ArrayList<>();

        for (PromoEffectComponent effect : offer.getComponents(PromoEffectComponent.class)) {
            boolean groupMatches =
                    effect.getApplyGroups().isEmpty()
                            || effect.getApplyGroups().contains(selectedGroup);
            if (!groupMatches) continue;

            boolean isActive = effect.canApply(activePromos, selectedGroup);
            if (effect instanceof DiscountComponent discount && discount.getDiscount() > 0.0) {
                String text =
                        I18n.get(
                                "shop.ui.offer.tooltip.discount",
                                "-" + formatAmount(discount.getDiscount()) + "%");
                lines.add(new PromoLine(text, isActive, true));
            } else if (effect instanceof PriceModifierPromoEffectComponent mod) {
                String label = formatModifierLabel(mod);
                boolean isDiscount =
                        mod.getOperation() == PriceModifierPromoEffectComponent.Operation.ADD_PERCENT
                                && mod.getValue() < 0
                                || mod.getOperation()
                                == PriceModifierPromoEffectComponent.Operation
                                .ADD_FLAT
                                && mod.getValue() < 0
                                || mod.getOperation()
                                == PriceModifierPromoEffectComponent.Operation
                                .MULTIPLY
                                && mod.getValue() < 1.0;
                lines.add(new PromoLine(label, isActive, isDiscount));
            }
        }

        for (PromoComponent promo : offer.getComponents(PromoComponent.class)) {
            boolean active = isPromoActiveClientSafe(promo, player);
            String desc = describePromoCondition(promo);
            if (!desc.isBlank()) {
                lines.add(new PromoLine(desc, active, active));
            }
        }

        if (lines.isEmpty() && priceSummary != null && (priceSummary.hasDiscount() || priceSummary.hasSurcharge())) {
            String key =
                    priceSummary.hasDiscount()
                            ? "shop.ui.offer.tooltip.discount"
                            : "shop.ui.offer.tooltip.price_increase";
            String sign = priceSummary.hasDiscount() ? "-" : "+";
            lines.add(
                    new PromoLine(
                            I18n.get(key, sign + formatAmount(priceSummary.changePercent()) + "%"),
                            true,
                            priceSummary.hasDiscount()));
        }

        return lines;
    }

    /**
     * Returns the longest active cooldown remaining on this offer in milliseconds, or 0 if ready.
     *
     * @param offer  offer to inspect.
     * @param player local player.
     * @return remaining cooldown in milliseconds, or 0.
     */
    public static long resolveRemainingCooldownMs(
            @Nullable ShopOffer offer, @Nullable Player player) {
        if (offer == null || player == null) return 0L;
        long maxRemaining = 0L;
        for (CooldownConditionComponent cooldown :
                offer.getComponents(CooldownConditionComponent.class)) {
            long remaining = cooldown.getRemainingCooldownMs(player);
            if (remaining > maxRemaining && remaining < Long.MAX_VALUE) {
                maxRemaining = remaining;
            }
        }
        return maxRemaining;
    }

    /**
     * Formats a duration in milliseconds into compact human-readable segments (e.g. "4h 12m", "45s").
     *
     * @param millis duration in milliseconds.
     * @return formatted duration string.
     */
    public static String formatDuration(long millis) {
        long totalSeconds = Math.max(1L, (millis + 999L) / 1000L);
        long days = totalSeconds / 86400L;
        long hours = (totalSeconds % 86400L) / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (days > 0) return days + "d " + hours + "h";
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + seconds + "s";
        return seconds + "s";
    }

    /**
     * Formats an amount with no decimal places for integers and two otherwise.
     *
     * @param amount numeric amount to display.
     * @return formatted display text; never null.
     */
    public static String formatAmount(double amount) {
        if (Math.abs(amount - Math.rint(amount)) < 1e-6) {
            return String.valueOf((long) Math.rint(amount));
        }
        return String.format(Locale.ROOT, "%.2f", amount).replaceAll("\\.00$", "");
    }

    /**
     * Collects ids of the offer's promotions that are active on this client.
     *
     * @param offer  offer to inspect.
     * @param player local player.
     * @return active promo ids; the empty id stands for promotions without an id.
     */
    public static Set<String> collectClientActivePromos(ShopOffer offer, @Nullable Player player) {
        Set<String> activePromos = new HashSet<>();
        for (PromoComponent promo : offer.getComponents(PromoComponent.class)) {
            if (isPromoActiveClientSafe(promo, player)) {
                String id = promo.getPromoId();
                activePromos.add(id == null ? "" : id);
            }
        }
        return activePromos;
    }

    /**
     * Checks a promotion without server-only state: tick and day-time windows count as inactive.
     *
     * @param promo  promotion condition.
     * @param player local player.
     * @return whether the promotion is active on this client.
     */
    public static boolean isPromoActiveClientSafe(PromoComponent promo, @Nullable Player player) {
        try {
            if (promo instanceof PromoTimeComponent time
                    && time.getMode() != PromoTimeComponent.TimeMode.REAL_TIME_EPOCH) {
                return false;
            }
            return player != null ? promo.isActive(player) : promo.isActive((net.minecraft.server.MinecraftServer) null);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    /**
     * @param mod price modifier.
     * @return short label such as "+10%" or "×0.5".
     */
    public static String formatModifierLabel(PriceModifierPromoEffectComponent mod) {
        String val = formatAmount(mod.getValue());
        return switch (mod.getOperation()) {
            case ADD_PERCENT -> (mod.getValue() < 0
                    ? I18n.get("shop.ui.offer.tooltip.discount", val + "%")
                    : I18n.get("shop.ui.offer.tooltip.price_increase", "+" + val + "%"));
            case ADD_FLAT -> (mod.getValue() >= 0 ? "+" : "") + val;
            case MULTIPLY -> "×" + val;
            case SET -> "= " + val;
            case MIN -> "min " + val;
            case MAX -> "max " + val;
        };
    }

    /**
     * @param promo promotion condition.
     * @return human-readable window or trigger description; may be blank.
     */
    public static String describePromoCondition(PromoComponent promo) {
        if (promo instanceof PromoWeeklyTimeComponent weekly && !weekly.getDays().isEmpty()) {
            List<String> dayNames = new ArrayList<>();
            for (DayOfWeek day : weekly.getDays()) {
                dayNames.add(day.getDisplayName(TextStyle.SHORT, Locale.getDefault()));
            }
            String window =
                    !weekly.getStartTime().isBlank() && !weekly.getEndTime().isBlank()
                            ? " (" + weekly.getStartTime() + "–" + weekly.getEndTime() + ")"
                            : "";
            return String.join(", ", dayNames) + window;
        }
        if (promo instanceof PromoCooldownComponent cd) {
            return I18n.get("component.sdm.promo_cooldown") + " (" + formatDuration(cd.getCooldownMs()) + ")";
        }
        if (promo instanceof PromoTriggerComponent trigger) {
            String name = trigger.getEffectiveTriggerId();
            return name.isBlank() ? I18n.get("component.sdm.promo_trigger") : name;
        }
        if (promo instanceof PromoTimeComponent) {
            return I18n.get("component.sdm.promo_time");
        }
        return promo.getPromoId() != null ? promo.getPromoId() : "";
    }

    private static double sanitizePrice(Double price) {
        if (price == null || !Double.isFinite(price) || price < 0.0) {
            return 0.0;
        }
        return price;
    }

    /**
     * Price comparison summary for one payment group.
     */
    public record GroupPriceSummary(
            double baseTotal,
            double actualTotal,
            double changePercent,
            boolean hasDiscount,
            boolean hasSurcharge) {
    }

    /**
     * Human-readable promotion status line shown in the purchase modal.
     */
    public record PromoLine(String label, boolean active, boolean positiveDiscount) {
    }
}
