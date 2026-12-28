package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.sdmshop2.SDMShop2;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopUiScale;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation.GroupPriceSummary;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferView.CostGroup;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopPurchasePolicy;
import dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiStructs.*;
import dev.sixik.sdmshop2.libs.shop.components.CommandRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemTagCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.RewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.money.MoneyCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.money.MoneyRewardComponent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Готовые тексты и состояния окна магазина — те же, что показывает встроенный Java-экран. Ноды
 * {@link ShopUiNodes} отдают их паку; свой пак может собрать то же из простых нод.
 */
final class ShopUiView {
    static final String STAR_FULL = ShopUiIcons.TEXTURE + SDMShop2.resourceTexture("gui/star.png");
    static final String STAR_EMPTY = ShopUiIcons.TEXTURE + SDMShop2.resourceTexture("gui/star_empty.png");

    private ShopUiView() {
    }

    /**
     * Состояние окна покупки.
     *
     * @param canBuy       можно ли купить
     * @param buttonText   текст кнопки покупки
     * @param limitText    «Лимит: 3 / 10» или «Лимит: без ограничений»
     * @param limitReached лимит исчерпан
     * @param maxQuantity  наибольшее количество по лимиту и балансу
     * @param maxText      «Макс (12)»
     * @param totalText    «Итого: 96 Emerald»
     * @param savingsText  «Экономия: 32 (-25%)»; пусто без экономии
     * @param receivingText «Итого (×3): 48× Diamond»; пусто при количестве 1
     * @param badgeText    «-25%» / «+10%»; пусто без изменения цены
     * @param discount     цена снижена (иначе повышена)
     */
    record Purchase(boolean canBuy, String buttonText, String limitText, boolean limitReached, int maxQuantity,
                    String maxText, String totalText, String savingsText, String receivingText, String badgeText,
                    boolean discount) {
    }

    static Purchase purchase(@Nullable ShopOffer offer, @Nullable String group, int quantity) {
        int count = ShopUiData.clampQuantity(quantity);
        if (offer == null) {
            return new Purchase(false, I18n.get("shop.ui.offer_element.button.buy"),
                    I18n.get("shop.ui.purchase.limit_unlimited"), false, 1,
                    I18n.get("shop.ui.purchase.button.max") + " (1)", I18n.get("shop.ui.purchase.total",
                    I18n.get("shop.ui.purchase.free")), "", "", "", false);
        }
        Player player = ShopUiData.player();
        boolean sample = ShopUiSamples.isSample(offer);
        Limit limit = ShopUiData.limit(offer);
        String limitText = limit.limited()
                ? I18n.get("shop.ui.purchase.limit_value", String.valueOf(limit.available()),
                String.valueOf(limit.capacity()))
                : I18n.get("shop.ui.purchase.limit_unlimited");
        boolean limiterOk = !limit.limited() || limit.available() >= count;

        List<Cost> costs = ShopUiData.costs(offer, group, count);
        boolean affordAll = true;
        double base = 0.0;
        double actual = 0.0;
        List<String> parts = new ArrayList<>();
        for (Cost cost : costs) {
            if (!cost.enough()) affordAll = false;
            base += cost.baseAmount();
            actual += cost.amount();
            parts.add(ShopOfferPresentation.formatAmount(cost.amount()) + " " + cost.title());
        }
        boolean conditionsMet = true;
        for (Condition condition : ShopUiData.conditions(offer)) {
            if (!condition.checkedOnServer() && !condition.met()) conditionsMet = false;
        }
        long cooldown = ShopUiData.cooldownMs(offer);
        boolean canBuy = (player != null || sample) && affordAll && conditionsMet && limiterOk;
        String button;
        if (!limiterOk) button = I18n.get("shop.ui.purchase.button.limit_reached");
        else if (cooldown > 0) {
            button = I18n.get("shop.ui.purchase.button.cooldown", ShopOfferPresentation.formatDuration(cooldown));
        } else if (!conditionsMet) button = I18n.get("shop.ui.purchase.button.condition_failed");
        else if (!affordAll) button = I18n.get("shop.ui.purchase.button.not_enough_funds");
        else button = I18n.get("shop.ui.purchase.button.buy_quantity", String.valueOf(count));

        Price price = ShopUiData.price(offer, group, count);
        String savings = "";
        if (base - actual > 1e-6 && base > 1e-6) {
            savings = I18n.get("shop.ui.purchase.savings", ShopOfferPresentation.formatAmount(base - actual),
                    ShopOfferPresentation.formatAmount(price.changePercent()) + "%");
        }
        String receiving = "";
        if (count > 1) {
            List<String> rewards = scaledRewards(offer, count);
            if (!rewards.isEmpty()) {
                receiving = I18n.get("shop.ui.purchase.receiving_total", String.valueOf(count),
                        String.join(", ", rewards));
            }
        }
        String badge = "";
        if (price.discounted()) badge = "-" + ShopOfferPresentation.formatAmount(price.changePercent()) + "%";
        else if (price.surcharged()) badge = "+" + ShopOfferPresentation.formatAmount(price.changePercent()) + "%";
        int max = ShopUiData.maxQuantity(offer, group);
        return new Purchase(canBuy, button, limitText, limit.limited() && limit.available() <= 0, max,
                I18n.get("shop.ui.purchase.button.max") + " (" + max + ")",
                I18n.get("shop.ui.purchase.total", parts.isEmpty() ? I18n.get("shop.ui.purchase.free")
                        : String.join(" + ", parts)),
                savings, receiving, badge, price.discounted());
    }

    private static List<String> scaledRewards(ShopOffer offer, int count) {
        List<String> out = new ArrayList<>();
        for (RewardComponent reward : offer.getComponents(RewardComponent.class)) {
            if (reward instanceof ItemRewardComponent item) {
                out.add((long) item.getAmount() * count + "× " + item.getRewardItem().getHoverName().getString());
            } else if (reward instanceof MoneyRewardComponent money) {
                out.add("+" + ShopOfferPresentation.formatAmount(money.getAmount() * count));
            } else if (reward instanceof CommandRewardComponent command) {
                out.add(command.getDisplayName() + " ×" + count);
            }
        }
        return out;
    }

    /**
     * @return строки расчёта выбранной группы
     */
    static List<CostLine> costLines(@Nullable ShopOffer offer, @Nullable String group, int quantity) {
        if (offer == null) return List.of();
        int count = ShopUiData.clampQuantity(quantity);
        CostGroup costGroup = ShopUiData.costGroup(offer, ShopUiData.resolveGroup(offer, group));
        if (costGroup == null) return List.of();
        List<Cost> costs = ShopUiData.costs(offer, group, count);
        boolean known = ShopUiData.player() != null || ShopUiSamples.isSample(offer);
        List<CostLine> result = new ArrayList<>(costs.size());
        for (int i = 0; i < costs.size() && i < costGroup.costs().size(); i++) {
            Cost cost = costs.get(i);
            CostComponent component = costGroup.costs().get(i).component();
            boolean badge = component == null || component instanceof ItemCostComponent
                    || component instanceof ItemTagCostComponent || component instanceof MoneyCostComponent;
            double missing = Math.max(0.0, cost.amount() - cost.balance());
            String status = badge
                    ? (cost.enough() ? I18n.get("shop.ui.purchase.badge.enough")
                    : I18n.get("shop.ui.purchase.badge.missing", ShopOfferPresentation.formatAmount(missing)))
                    : (cost.enough() ? "✓" : "✗");
            String balance = !known ? "" : cost.enough()
                    ? I18n.get("shop.ui.purchase.balance_after", ShopOfferPresentation.formatAmount(cost.balance()),
                    ShopOfferPresentation.formatAmount(Math.max(0.0, cost.balance() - cost.amount())))
                    : I18n.get("shop.ui.purchase.balance_only", ShopOfferPresentation.formatAmount(cost.balance()));
            result.add(new CostLine(i, cost.title(), I18n.get("shop.ui.purchase.cost_multiplier",
                    String.valueOf(count), ShopOfferPresentation.formatAmount(cost.amount())),
                    cost.enough(), status, badge, balance));
        }
        return result;
    }

    /**
     * @return акции и их действие на выбранную группу
     */
    static List<PromoLine> promoLines(@Nullable ShopOffer offer, @Nullable String group) {
        if (offer == null) return List.of();
        String groupId = ShopUiData.resolveGroup(offer, group);
        CostGroup costGroup = ShopUiData.costGroup(offer, groupId);
        GroupPriceSummary summary = ShopOfferPresentation.summarizeGroupPrices(
                costGroup == null ? new CostGroup(groupId, List.of()) : costGroup,
                ShopUiData.unitPrices(offer, groupId));
        List<PromoLine> result = new ArrayList<>();
        try {
            for (ShopOfferPresentation.PromoLine line : ShopOfferPresentation.describePromotions(offer,
                    ShopUiData.player(), groupId, summary)) {
                result.add(new PromoLine(line.label(), line.active(), line.positiveDiscount()));
            }
        } catch (RuntimeException ignored) {
            // нет данных об акциях — список пуст
        }
        return result;
    }

    /**
     * @return способы оплаты и хватает ли на каждый при выбранном количестве
     */
    static List<PaymentOption> paymentOptions(@Nullable ShopOffer offer, @Nullable String group, int quantity) {
        if (offer == null) return List.of();
        int count = ShopUiData.clampQuantity(quantity);
        Player player = ShopUiData.player();
        boolean sample = ShopUiSamples.isSample(offer);
        String chosen = ShopUiData.resolveGroup(offer, group);
        List<CostGroup> groups = ShopOfferPresentation.resolveCostGroups(offer);
        List<PaymentOption> result = new ArrayList<>(groups.size());
        for (int i = 0; i < groups.size(); i++) {
            CostGroup candidate = groups.get(i);
            boolean affordable;
            if (sample) {
                affordable = true;
                for (Cost cost : ShopUiData.costs(offer, candidate.groupId(), count)) {
                    if (!cost.enough()) affordable = false;
                }
            } else {
                Map<CostComponent, Double> prices = ShopUiData.unitPrices(offer, candidate.groupId());
                affordable = player == null || ShopPurchasePolicy.canAffordGroup(candidate, player, prices, count);
            }
            result.add(new PaymentOption(candidate.groupId(), i, candidate.groupId().equals(chosen), affordable,
                    player != null || sample));
        }
        return result;
    }

    /**
     * Состояние карточки каталога.
     *
     * @param limited      у товара есть лимит
     * @param limitText    «3/10»
     * @param limitEmpty   лимит исчерпан
     * @param onCooldown   идёт перезарядка
     * @param cooldownText оставшееся время
     * @param canBuy       можно ли купить одну штуку выбранной группой
     * @param star         иконка избранного
     */
    record Card(boolean limited, String limitText, boolean limitEmpty, boolean onCooldown, String cooldownText,
                boolean canBuy, String star) {
    }

    static Card card(@Nullable ShopOffer offer, @Nullable String group) {
        if (offer == null) return new Card(false, "", false, false, "", false, STAR_EMPTY);
        Limit limit = ShopUiData.limit(offer);
        long cooldown = ShopUiData.cooldownMs(offer);
        boolean player = ShopUiData.player() != null || ShopUiSamples.isSample(offer);
        return new Card(limit.limited(), limit.available() + "/" + limit.capacity(),
                limit.limited() && limit.available() <= 0, cooldown > 0,
                cooldown > 0 ? ShopOfferPresentation.formatDuration(cooldown) : "",
                !player || ShopUiData.canPurchase(offer, group, 1),
                ShopUiData.offerData(offer).favorite() ? STAR_FULL : STAR_EMPTY);
    }

    /**
     * @return «12 предложений» или «3 из 12 предложений»
     */
    static String offerCount(int shown, int total) {
        return shown == total ? I18n.get("shop.ui.header.offers", String.valueOf(total))
                : I18n.get("shop.ui.header.offers_filtered", String.valueOf(shown), String.valueOf(total));
    }

    /**
     * @return «GUI Scale 3 × 80% = 2.4»
     */
    static String scaleHint(double value) {
        double gui = ShopUiScale.minecraftGuiScale();
        double effective = gui * Math.round(value / ShopUiScale.STEP) * ShopUiScale.STEP;
        return I18n.get("shop.ui.scale.hint", number(gui), ShopUiScale.percent((float) value), number(effective));
    }

    private static String number(double value) {
        return Math.abs(value - Math.rint(value)) < 0.001
                ? String.valueOf((long) Math.rint(value))
                : String.format(Locale.ROOT, "%.2f", value).replaceAll("0+$", "");
    }
}
