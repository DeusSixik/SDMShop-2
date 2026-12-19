package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.sdmshop2.libs.sdmeconomy.ICurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyServiceClient;
import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.SDMShopClient;
import dev.sixik.sdmshop2.libs.shop.client.cache.ShopClientCache;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopCatalogItem;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopCatalogQuery;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferView.CostEntry;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferView.CostGroup;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopPurchasePolicy;
import dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiStructs.*;
import dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiStructs.Currency;
import dev.sixik.sdmshop2.libs.shop.components.CommandRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.*;
import dev.sixik.sdmshop2.libs.shop.components.conditions.CooldownConditionComponent;
import dev.sixik.sdmshop2.libs.shop.components.limiter.LimiterComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.ShopCategoriesContainerComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.ShopOffersContainerComponent;
import dev.sixik.sdmshop2.libs.shop.components.money.MoneyRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.conditions.PromoTimeComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.effects.DiscountComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.effects.PriceModifierPromoEffectComponent;
import dev.sixik.sdmshop2.libs.shop.limiter.ShopLimiters;
import dev.sixik.sdmshop2.utils.McCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.*;

/**
 * Данные магазина для графов UI Editor: снимки товаров, цены с акциями, лимиты и условия.
 *
 * <p>Все расчёты повторяют текущий интерфейс магазина ({@link ShopOfferPresentation}, {@link ShopPurchasePolicy},
 * {@link ShopLimiters}), поэтому пак видит те же цены и ограничения, что и встроенный экран, а сервер проверяет
 * покупку как обычно. Методы вызываются на клиентском потоке и не бросают исключений из-за отсутствующих данных:
 * неизвестный товар даёт пустые списки.</p>
 */
public final class ShopUiData {
    /**
     * Псевдокатегория «все товары».
     */
    public static final String ALL = "ALL";
    /**
     * Наибольшее количество за одну покупку, как в диалоге покупки.
     */
    public static final int MAX_QUANTITY = 9999;

    private ShopUiData() {
    }

    // ---------------------------------------------------------------------------------------------
    // Источники
    // ---------------------------------------------------------------------------------------------

    static @Nullable ShopInstance shop() {
        return SDMShopClient.Shop;
    }

    static @Nullable Player player() {
        try {
            Minecraft mc = Minecraft.getInstance();
            return mc != null ? mc.player : null;
        } catch (RuntimeException | LinkageError headless) {
            return null;
        }
    }

    /**
     * Товары открытого магазина. В редакторе и до загрузки магазина {@link SDMShopClient#Shop} бывает пустым
     * экземпляром без контейнеров, а его {@code getEntries()} бросает исключение, поэтому контейнер берётся так.
     *
     * @return карта товаров или {@code null}
     */
    static @Nullable Map<UUID, ShopOffer> entryMap() {
        ShopInstance shop = shop();
        if (shop == null) return null;
        return shop.getComponent(ShopOffersContainerComponent.class)
                .map(ShopOffersContainerComponent::getEntryMap).orElse(null);
    }

    /**
     * @return категории магазина или пустой список, если контейнера нет
     */
    static List<CatalogComponent> catalogComponents() {
        ShopInstance shop = shop();
        if (shop == null) return List.of();
        List<CatalogComponent> list = shop.getComponent(ShopCategoriesContainerComponent.class)
                .map(ShopCategoriesContainerComponent::getCatalogsComponents).orElse(null);
        return list == null ? List.of() : list;
    }

    /**
     * @return товары открытого магазина в порядке хранения
     */
    public static List<ShopOffer> liveOffers() {
        Map<UUID, ShopOffer> entries = entryMap();
        return entries == null ? List.of() : List.copyOf(entries.values());
    }

    /**
     * Находит товар по ссылке из графа.
     *
     * @param ref запись {@link Offer}, строка с UUID или сам {@link ShopOffer}
     * @return товар или {@code null}
     */
    public static @Nullable ShopOffer offer(@Nullable Object ref) {
        if (ref instanceof ShopOffer offer) return offer;
        String id = ref instanceof Offer data ? data.id() : ref instanceof String text ? text : null;
        if (id == null || id.isBlank()) return null;
        UUID uuid;
        try {
            uuid = UUID.fromString(id.trim());
        } catch (IllegalArgumentException notUuid) {
            return null;
        }
        Map<UUID, ShopOffer> entries = entryMap();
        ShopOffer live = entries == null ? null : entries.get(uuid);
        // Товары превью из контракта (UI Editor) не лежат в магазине.
        return live != null ? live : ShopUiSamples.offer(uuid);
    }

    // ---------------------------------------------------------------------------------------------
    // Каталог
    // ---------------------------------------------------------------------------------------------

    /**
     * @param offer товар
     * @return снимок товара
     */
    public static Offer offerData(ShopOffer offer) {
        CatalogComponent category = offer.getComponent(CatalogComponent.class).orElse(null);
        String categoryId = category != null && category.getId() != null ? category.getId() : ALL;
        return new Offer(offer.getUUID().toString(), categoryId, ShopOfferPresentation.resolveTitle(offer),
                ShopUiSamples.isSample(offer) ? ShopUiSamples.favorite(offer) : ShopClientCache.isFavorite(offer.getUUID()),
                ShopUiIcons.offer(offer));
    }

    /**
     * @return все товары магазина
     */
    public static List<Offer> offers() {
        List<Offer> result = new ArrayList<>();
        for (ShopOffer offer : liveOffers()) result.add(offerData(offer));
        return result;
    }

    /**
     * @return категории: сначала «все товары», затем категории магазина по порядку
     */
    public static List<Category> categories() {
        List<ShopOffer> offers = liveOffers();
        Map<String, Integer> counts = new HashMap<>();
        for (ShopOffer offer : offers) {
            String id = offerData(offer).categoryId().toLowerCase(Locale.ROOT);
            counts.merge(id, 1, Integer::sum);
        }
        List<Category> result = new ArrayList<>();
        result.add(new Category(ALL, I18n.get("shop.ui.tabs.button.all"), offers.size(), ""));
        Set<String> seen = new HashSet<>();
        seen.add(ALL.toLowerCase(Locale.ROOT));
        {
            for (CatalogComponent category : catalogComponents()) {
                String id = category.getId();
                if (id == null || id.isBlank() || !seen.add(id.toLowerCase(Locale.ROOT))) continue;
                String title = McCompat.hasTranslation(id) ? Component.translatable(id).getString() : id;
                result.add(new Category(id, title, counts.getOrDefault(id.toLowerCase(Locale.ROOT), 0),
                        ShopUiIcons.category(category)));
            }
        }
        return result;
    }

    /**
     * Отбирает товары так же, как встроенный каталог: категория, поиск, избранное сверху, фильтры.
     *
     * @param offers         исходные товары ({@link Offer} или ссылки на них); {@code null} — все товары
     * @param category       категория; пусто или {@code ALL} — все
     * @param search         строка поиска
     * @param favoritesFirst избранное сверху
     * @param onlyDiscounted только товары со скидкой
     * @param onlyAffordable только товары, которые игрок может купить
     * @return отобранные товары в порядке показа
     */
    public static List<Offer> filter(@Nullable Collection<?> offers, @Nullable String category,
                                     @Nullable String search, boolean favoritesFirst, boolean onlyDiscounted,
                                     boolean onlyAffordable) {
        List<ShopCatalogItem> items = new ArrayList<>();
        if (offers == null) {
            for (ShopOffer offer : liveOffers()) items.add(new ShopCatalogItem(offer));
        } else {
            for (Object ref : offers) {
                ShopOffer offer = offer(ref);
                if (offer != null) items.add(new ShopCatalogItem(offer));
            }
        }
        String selected = category == null || category.isBlank() ? ALL : category;
        List<ShopCatalogItem> picked = ShopCatalogQuery.select(items, selected, search == null ? "" : search,
                favoritesFirst, onlyDiscounted, onlyAffordable, player());
        List<Offer> result = new ArrayList<>(picked.size());
        for (ShopCatalogItem item : picked) {
            if (item.offer != null) result.add(offerData(item.offer));
        }
        return result;
    }

    // ---------------------------------------------------------------------------------------------
    // Награды и оплата
    // ---------------------------------------------------------------------------------------------

    /**
     * @param offer товар
     * @return награды в порядке компонентов
     */
    public static List<Reward> rewards(@Nullable ShopOffer offer) {
        if (offer == null) return List.of();
        List<Reward> result = new ArrayList<>();
        List<ShopComponent> components = offer.getComponents();
        for (int i = 0; i < components.size(); i++) {
            if (!(components.get(i) instanceof RewardComponent reward)) continue;
            if (reward instanceof CommandRewardComponent command && (command.getDisplayName() == null
                    || command.getDisplayName().isBlank()
                    || CommandRewardComponent.EMPTY.equals(command.getDisplayName().trim()))) continue;
            double amount = 0.0;
            if (reward instanceof ItemRewardComponent item) amount = item.getAmount();
            else if (reward instanceof MoneyRewardComponent money) amount = money.getAmount();
            String title = text(reward.getDisplayTitle());
            if (title.isBlank()) title = componentTitle(reward);
            result.add(new Reward(kind(reward), title, amount, ShopUiIcons.component(offer, i),
                    ShopUiIcons.visual(offer, i)));
        }
        return result;
    }

    /**
     * @param offer товар
     * @return группы оплаты по порядку
     */
    public static List<PaymentGroup> paymentGroups(@Nullable ShopOffer offer) {
        if (offer == null) return List.of();
        List<CostGroup> groups = ShopOfferPresentation.resolveCostGroups(offer);
        List<PaymentGroup> result = new ArrayList<>(groups.size());
        for (int i = 0; i < groups.size(); i++) {
            result.add(new PaymentGroup(groups.get(i).groupId(), i,
                    ShopOfferPresentation.formatCostGroupTitle(groups.get(i), i)));
        }
        return result;
    }

    /**
     * Приводит выбор группы: пустая или неизвестная группа заменяется первой группой товара.
     *
     * @param offer товар
     * @param group выбранная группа
     * @return существующая группа или пустая строка, если у товара нет цены
     */
    public static String resolveGroup(@Nullable ShopOffer offer, @Nullable String group) {
        if (offer == null) return group == null ? "" : group;
        List<CostGroup> groups = ShopOfferPresentation.resolveCostGroups(offer);
        if (groups.isEmpty()) return "";
        if (group != null) {
            for (CostGroup candidate : groups) if (candidate.groupId().equals(group)) return group;
        }
        return groups.get(0).groupId();
    }

    private static @Nullable CostGroup costGroup(ShopOffer offer, String group) {
        for (CostGroup candidate : ShopOfferPresentation.resolveCostGroups(offer)) {
            if (candidate.groupId().equals(group)) return candidate;
        }
        return null;
    }

    private static Map<CostComponent, Double> unitPrices(ShopOffer offer, String group) {
        return ShopOfferPresentation.resolveUnitPrices(offer, player(), group, ShopUiPrices.get(offer, group));
    }

    /**
     * @param offer    товар
     * @param group    группа оплаты; пусто — первая
     * @param quantity количество
     * @return цены группы с учётом акций и количества
     */
    public static List<Cost> costs(@Nullable ShopOffer offer, @Nullable String group, int quantity) {
        if (offer == null) return List.of();
        String groupId = resolveGroup(offer, group);
        CostGroup costGroup = costGroup(offer, groupId);
        if (costGroup == null) return List.of();
        int count = clampQuantity(quantity);
        Player player = player();
        Map<CostComponent, Double> prices = unitPrices(offer, groupId);
        List<ShopComponent> components = offer.getComponents();
        List<Cost> result = new ArrayList<>();
        for (CostEntry entry : costGroup.costs()) {
            CostComponent component = entry.component();
            double baseUnit = component != null ? Math.max(0.0, component.getBaseAmount())
                    : ShopPurchasePolicy.parseAmount(entry.amount());
            double unit = ShopPurchasePolicy.resolveUnitAmount(entry, prices);
            double balance = balanceOf(offer, entry, player);
            int index = component == null ? -1 : components.indexOf(component);
            result.add(new Cost(groupId, component == null ? "" : kind(component),
                    ShopOfferPresentation.resolveCostName(entry), baseUnit * count, unit * count, balance,
                    (player != null || ShopUiSamples.isSample(offer)) && balance + 1e-9 >= unit * count,
                    ShopOfferPresentation.isStandardCostComponent(component),
                    index < 0 ? "" : ShopUiIcons.component(offer, index),
                    index < 0 ? "" : ShopUiIcons.visual(offer, index)));
        }
        return result;
    }

    /**
     * @param offer    товар
     * @param group    группа оплаты; пусто — первая
     * @param quantity количество
     * @return итог группы
     */
    public static Price price(@Nullable ShopOffer offer, @Nullable String group, int quantity) {
        int count = clampQuantity(quantity);
        if (offer == null) return new Price("", count, 0, 0, 0, false, false, false);
        String groupId = resolveGroup(offer, group);
        CostGroup costGroup = costGroup(offer, groupId);
        if (costGroup == null) return new Price(groupId, count, 0, 0, 0, false, false, false);
        ShopOfferPresentation.GroupPriceSummary summary =
                ShopOfferPresentation.summarizeGroupPrices(costGroup, unitPrices(offer, groupId));
        return new Price(groupId, count, summary.baseTotal() * count, summary.actualTotal() * count,
                summary.changePercent(), summary.hasDiscount(), summary.hasSurcharge(),
                ShopUiPrices.get(offer, groupId) != null);
    }

    /**
     * Цена текстом: «5 Coins + 2 Diamond».
     *
     * @param offer    товар
     * @param group    группа оплаты; пусто — первая
     * @param quantity количество
     * @return текст цены; пусто, если товар бесплатный
     */
    public static String priceText(@Nullable ShopOffer offer, @Nullable String group, int quantity) {
        List<String> parts = new ArrayList<>();
        for (Cost cost : costs(offer, group, quantity)) {
            parts.add(ShopOfferPresentation.formatAmount(cost.amount()) + " " + cost.title());
        }
        return String.join(" + ", parts);
    }

    // ---------------------------------------------------------------------------------------------
    // Акции
    // ---------------------------------------------------------------------------------------------

    /**
     * @param offer товар
     * @return условия акций товара
     */
    public static List<Promo> promos(@Nullable ShopOffer offer) {
        if (offer == null) return List.of();
        Player player = player();
        long now = System.currentTimeMillis();
        List<Promo> result = new ArrayList<>();
        for (PromoComponent promo : offer.getComponents(PromoComponent.class)) {
            long startsAt = 0L;
            long endsAt = 0L;
            if (promo instanceof PromoTimeComponent time && time.getMode() == PromoTimeComponent.TimeMode.REAL_TIME_EPOCH
                    && time.getStartTime() != time.getEndTime()) {
                startsAt = time.getStartTime();
                endsAt = time.getEndTime();
            }
            boolean active = ShopOfferPresentation.isPromoActiveClientSafe(promo, player);
            result.add(new Promo(promo.getPromoId() == null ? "" : promo.getPromoId(), kind(promo),
                    promo.getScope() == null ? "" : promo.getScope().name(), active,
                    ShopOfferPresentation.describePromoCondition(promo), startsAt, endsAt,
                    endsAt > now ? endsAt - now : 0L));
        }
        return result;
    }

    /**
     * @param offer товар
     * @param group группа оплаты, для которой проверяется применимость; пусто — первая
     * @return эффекты акций товара по возрастанию приоритета
     */
    public static List<PromoEffect> promoEffects(@Nullable ShopOffer offer, @Nullable String group) {
        if (offer == null) return List.of();
        String groupId = resolveGroup(offer, group);
        Set<String> activePromos = ShopOfferPresentation.collectClientActivePromos(offer, player());
        List<PromoEffectComponent> effects = new ArrayList<>(offer.getComponents(PromoEffectComponent.class));
        effects.sort(Comparator.comparingInt(PromoEffectComponent::getPriority));
        List<PromoEffect> result = new ArrayList<>();
        for (PromoEffectComponent effect : effects) {
            String operation;
            double value;
            boolean lowers;
            String description;
            if (effect instanceof DiscountComponent discount) {
                operation = "DISCOUNT_PERCENT";
                value = discount.getDiscount();
                lowers = value > 0.0;
                description = I18n.get("shop.ui.offer.tooltip.discount",
                        "-" + ShopOfferPresentation.formatAmount(value) + "%");
            } else if (effect instanceof PriceModifierPromoEffectComponent modifier) {
                operation = modifier.getOperation().name();
                value = modifier.getValue();
                lowers = switch (modifier.getOperation()) {
                    case ADD_PERCENT, ADD_FLAT -> value < 0;
                    case MULTIPLY -> value < 1.0;
                    default -> false;
                };
                description = ShopOfferPresentation.formatModifierLabel(modifier);
            } else {
                operation = "";
                value = 0.0;
                lowers = false;
                description = componentTitle(effect);
            }
            result.add(new PromoEffect(effect.getTargetPromoId() == null ? "" : effect.getTargetPromoId(),
                    kind(effect), operation, value, effect.getPriority(), String.join(",", effect.getApplyGroups()),
                    effect.canApply(activePromos, groupId), lowers, description));
        }
        return result;
    }

    /**
     * @param offer товар
     * @return есть ли у товара действующая скидка хотя бы в одной группе
     */
    public static boolean hasDiscount(@Nullable ShopOffer offer) {
        return offer != null && ShopOfferPresentation.hasAnyDiscount(offer, player());
    }

    // ---------------------------------------------------------------------------------------------
    // Ограничения
    // ---------------------------------------------------------------------------------------------

    /**
     * @param offer товар
     * @return лимит покупок
     */
    public static Limit limit(@Nullable ShopOffer offer) {
        if (ShopUiSamples.isSample(offer)) return ShopUiSamples.limit(offer);
        Player player = player();
        ShopLimiters.LimitSnapshot snapshot = ShopLimiters.getSnapshot(offer, player);
        if (offer == null || !snapshot.isLimited()) return new Limit(false, "", 0, MAX_QUANTITY, 0, 0L, 0L);
        long resetsAt = 0L;
        for (LimiterComponent limiter : offer.getComponents(LimiterComponent.class)) {
            try {
                long at = limiter.getAvailableAtMs(player);
                if (at > 0 && at != Long.MAX_VALUE) resetsAt = resetsAt == 0 ? at : Math.min(resetsAt, at);
            } catch (RuntimeException ignored) {
            }
        }
        long now = System.currentTimeMillis();
        return new Limit(true, snapshot.getLimiterType() == null ? "" : snapshot.getLimiterType().name(),
                snapshot.getCapacity(), snapshot.getAvailable(),
                Math.max(0, snapshot.getCapacity() - snapshot.getAvailable()), resetsAt,
                resetsAt > now ? resetsAt - now : 0L);
    }

    /**
     * @param offer товар
     * @return условия покупки, кроме лимитов (их отдаёт {@link #limit})
     */
    public static List<Condition> conditions(@Nullable ShopOffer offer) {
        if (offer == null) return List.of();
        Player player = player();
        boolean sample = ShopUiSamples.isSample(offer);
        List<Condition> result = new ArrayList<>();
        for (ConditionComponent condition : offer.getComponents(ConditionComponent.class)) {
            if (condition instanceof LimiterComponent) continue;
            if (sample) {
                long left = condition instanceof CooldownConditionComponent ? ShopUiSamples.cooldownMs(offer) : 0L;
                result.add(new Condition(kind(condition), componentTitle(condition), left <= 0,
                        !condition.verifiedOnClient(), left));
                continue;
            }
            boolean client = condition.verifiedOnClient();
            boolean met = true;
            if (client && player != null) {
                try {
                    met = condition.isChecked(player);
                } catch (RuntimeException ignored) {
                    met = false;
                }
            }
            long remaining = 0L;
            if (condition instanceof CooldownConditionComponent cooldown && player != null) {
                long left = cooldown.getRemainingCooldownMs(player);
                remaining = left == Long.MAX_VALUE ? 0L : Math.max(0L, left);
            }
            result.add(new Condition(kind(condition), componentTitle(condition), met, !client, remaining));
        }
        return result;
    }

    /**
     * @param offer товар
     * @return самый долгий оставшийся кулдаун, мс; 0 — можно покупать
     */
    public static long cooldownMs(@Nullable ShopOffer offer) {
        if (ShopUiSamples.isSample(offer)) return ShopUiSamples.cooldownMs(offer);
        return ShopOfferPresentation.resolveRemainingCooldownMs(offer, player());
    }

    /**
     * Проверка на клиенте: лимит, условия и баланс выбранной группы. Сервер всё равно проверяет покупку сам.
     *
     * @param offer    товар
     * @param group    группа оплаты; пусто — первая
     * @param quantity количество
     * @return можно ли купить
     */
    public static boolean canPurchase(@Nullable ShopOffer offer, @Nullable String group, int quantity) {
        if (offer == null) return false;
        Player player = player();
        int count = clampQuantity(quantity);
        if (ShopUiSamples.isSample(offer)) {
            if (ShopUiSamples.cooldownMs(offer) > 0 || limit(offer).available() < count) return false;
            for (Cost cost : costs(offer, group, count)) if (!cost.enough()) return false;
            return true;
        }
        if (!ShopPurchasePolicy.passesLimiterAndConditions(offer, player, count)) return false;
        String groupId = resolveGroup(offer, group);
        CostGroup costGroup = costGroup(offer, groupId);
        return costGroup == null || ShopPurchasePolicy.canAffordGroup(costGroup, player,
                unitPrices(offer, groupId), count);
    }

    /**
     * @param offer товар
     * @param group группа оплаты; пусто — первая
     * @return наибольшее количество, которое разрешает лимит и баланс; не меньше 1
     */
    public static int maxQuantity(@Nullable ShopOffer offer, @Nullable String group) {
        if (offer == null) return 1;
        Player player = player();
        long best = MAX_QUANTITY;
        Limit limit = limit(offer);
        if (limit.limited()) best = Math.min(best, limit.available());
        String groupId = resolveGroup(offer, group);
        CostGroup costGroup = costGroup(offer, groupId);
        if (costGroup != null) {
            Map<CostComponent, Double> prices = unitPrices(offer, groupId);
            for (CostEntry entry : costGroup.costs()) {
                double unit = ShopPurchasePolicy.resolveUnitAmount(entry, prices);
                if (unit <= 1e-9) continue;
                best = Math.min(best, (long) Math.floor(balanceOf(offer, entry, player) / unit + 1e-9));
            }
        }
        return (int) Math.max(1L, best);
    }

    // ---------------------------------------------------------------------------------------------
    // Валюты
    // ---------------------------------------------------------------------------------------------

    /**
     * @return валюты и баланс игрока
     */
    public static List<Currency> currencies() {
        Player player = player();
        List<Currency> result = new ArrayList<>();
        for (Map.Entry<ResourceLocation, ICurrency> entry : SDMEconomyServiceClient.getAllCurrencies().entrySet()) {
            ICurrency currency = entry.getValue();
            BigDecimal balance = balanceOf(currency, player);
            String formatted;
            try {
                formatted = currency.format(balance);
            } catch (RuntimeException e) {
                formatted = ShopOfferPresentation.formatAmount(balance.doubleValue());
            }
            String id = entry.getKey().toString();
            result.add(new Currency(id, text(currency.getDisplayName()), balance.doubleValue(), formatted,
                    ShopUiIcons.currency(id)));
        }
        return result;
    }

    /**
     * @param currencyId идентификатор валюты
     * @return баланс игрока; 0 для неизвестной валюты
     */
    public static double balance(@Nullable String currencyId) {
        if (currencyId == null || currencyId.isBlank()) return 0.0;
        for (Map.Entry<ResourceLocation, ICurrency> entry : SDMEconomyServiceClient.getAllCurrencies().entrySet()) {
            if (entry.getKey().toString().equals(currencyId.trim())) {
                return balanceOf(entry.getValue(), player()).doubleValue();
            }
        }
        return 0.0;
    }

    private static BigDecimal balanceOf(ICurrency currency, @Nullable Player player) {
        try {
            BigDecimal balance = SDMEconomyServiceClient.getBalance(currency, player);
            return balance == null ? BigDecimal.ZERO : balance;
        } catch (RuntimeException e) {
            return BigDecimal.ZERO;
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Общее
    // ---------------------------------------------------------------------------------------------

    private static double balanceOf(ShopOffer offer, CostEntry entry, @Nullable Player player) {
        return ShopUiSamples.isSample(offer) ? ShopUiSamples.balance(entry.component())
                : ShopPurchasePolicy.checkCostBalance(entry, player);
    }

    static int clampQuantity(int quantity) {
        return Math.max(1, Math.min(MAX_QUANTITY, quantity));
    }

    static String kind(ShopComponent component) {
        try {
            return component.getType() == null ? component.getClass().getSimpleName()
                    : String.valueOf(component.getType().getId());
        } catch (RuntimeException e) {
            return component.getClass().getSimpleName();
        }
    }

    /**
     * Название типа компонента по ключу перевода {@code component.<namespace>.<path>}.
     */
    static String componentTitle(ShopComponent component) {
        String kind = kind(component);
        int colon = kind.indexOf(':');
        if (colon > 0) {
            String key = "component." + kind.substring(0, colon) + "." + kind.substring(colon + 1);
            if (McCompat.hasTranslation(key)) return I18n.get(key);
        }
        return kind;
    }

    private static String text(@Nullable Component component) {
        return component == null ? "" : component.getString();
    }
}
