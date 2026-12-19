package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiStructs.Category;
import dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiStructs.Currency;
import dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiStructs.Limit;
import dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiStructs.Offer;
import dev.sixik.sdmshop2.libs.shop.components.ItemCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.components.conditions.CooldownConditionComponent;
import dev.sixik.sdmshop2.libs.shop.components.limiter.LimiterComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.NameComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.conditions.PromoTimeComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.effects.DiscountComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.effects.PriceModifierPromoEffectComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Товары для превью в UI Editor. Это настоящие {@link ShopOffer} с компонентами, поэтому ноды {@code SdmShop.*}
 * считают их так же, как товары магазина: цены, скидки, акции. Каждый товар показывает свой случай:
 *
 * <ul>
 *     <li>Diamond Sword — скидка 20% по акции, которая закончится через 2 часа; игрок может купить;</li>
 *     <li>Bread — личный лимит: осталось 3 из 10, обновится через 3 часа;</li>
 *     <li>Golden Apple — две цены в одной группе и наценка 25%; золота не хватает;</li>
 *     <li>Elytra — две группы оплаты (алмазы или золото) и кулдаун 5 часов.</li>
 * </ul>
 *
 * <p>То, что зависит от игрока (баланс, остаток лимита, кулдаун), задано здесь числами: в редакторе игрока может
 * не быть, а превью должно выглядеть одинаково. Покупка sample-товара не уходит на сервер.</p>
 */
public final class ShopUiSamples {
    public static final UUID SWORD = UUID.fromString("5d5d0000-0000-4000-8000-000000000001");
    public static final UUID BREAD = UUID.fromString("5d5d0000-0000-4000-8000-000000000002");
    public static final UUID APPLE = UUID.fromString("5d5d0000-0000-4000-8000-000000000003");
    public static final UUID ELYTRA = UUID.fromString("5d5d0000-0000-4000-8000-000000000004");

    private static final long HOUR = 3_600_000L;

    private static @Nullable Map<UUID, ShopOffer> offers;
    /**
     * Время создания: от него отсчитываются таймеры акций, лимитов и кулдаунов.
     */
    private static long createdAt;

    private ShopUiSamples() {
    }

    private static synchronized Map<UUID, ShopOffer> all() {
        long now = System.currentTimeMillis();
        // Таймеры превью отсчитываются от создания; раз в час товары пересобираются, чтобы скидка не «кончилась».
        if (offers != null && now - createdAt < HOUR) return offers;
        createdAt = now;
        Map<UUID, ShopOffer> built = new LinkedHashMap<>();

        ShopOffer sword = offer(SWORD, "Diamond Sword", "tools", Items.DIAMOND_SWORD, 1);
        sword.addComponent(new ItemCostComponent(Items.EMERALD, 32));
        PromoTimeComponent summer = new PromoTimeComponent(PromoTimeComponent.TimeMode.REAL_TIME_EPOCH,
                createdAt - HOUR, createdAt + 2 * HOUR);
        summer.setPromoId("summer_sale");
        sword.addComponent(summer);
        DiscountComponent discount = new DiscountComponent(20.0);
        discount.setTargetPromoId("summer_sale");
        sword.addComponent(discount);
        built.put(SWORD, sword);

        ShopOffer bread = offer(BREAD, "Bread", "food", Items.BREAD, 4);
        bread.addComponent(new ItemCostComponent(Items.EMERALD, 3));
        bread.addComponent(new LimiterComponent(LimiterComponent.LimiterType.Player, 10, 24 * HOUR));
        built.put(BREAD, bread);

        ShopOffer apple = offer(APPLE, "Golden Apple", "food", Items.GOLDEN_APPLE, 1);
        apple.addComponent(new ItemCostComponent(Items.GOLD_INGOT, 8));
        apple.addComponent(new ItemCostComponent(Items.EMERALD, 2));
        PromoTimeComponent always = new PromoTimeComponent(PromoTimeComponent.TimeMode.REAL_TIME_EPOCH, 0, 0);
        always.setPromoId("rare_goods");
        apple.addComponent(always);
        PriceModifierPromoEffectComponent surcharge =
                new PriceModifierPromoEffectComponent(PriceModifierPromoEffectComponent.Operation.ADD_PERCENT, 25.0);
        surcharge.setTargetPromoId("rare_goods");
        apple.addComponent(surcharge);
        built.put(APPLE, apple);

        ShopOffer elytra = offer(ELYTRA, "Elytra", "misc", Items.ELYTRA, 1);
        elytra.addComponent(new ItemCostComponent(Items.DIAMOND, 64));
        ItemCostComponent gold = new ItemCostComponent(Items.GOLD_INGOT, 256);
        gold.setGroupId("gold");
        elytra.addComponent(gold);
        elytra.addComponent(new CooldownConditionComponent(12 * HOUR, LimiterComponent.LimiterType.Player));
        built.put(ELYTRA, elytra);

        offers = Collections.unmodifiableMap(built);
        return offers;
    }

    private static ShopOffer offer(UUID id, String name, String category, Item reward, int amount) {
        ShopOffer offer = ShopOffer.create(id, false);
        offer.addComponent(new NameComponent(name));
        offer.addComponent(new ItemRewardComponent(reward, amount));
        offer.addComponent(new CatalogComponent(category));
        return offer;
    }

    /**
     * @param id UUID
     * @return sample-товар или {@code null}
     */
    public static @Nullable ShopOffer offer(UUID id) {
        return all().get(id);
    }

    /**
     * @param offer товар
     * @return товар из превью, а не из магазина
     */
    public static boolean isSample(@Nullable ShopOffer offer) {
        return offer != null && all().get(offer.getUUID()) == offer;
    }

    /**
     * @return sample-товары для параметра {@code Offers}
     */
    public static List<Offer> offers() {
        List<Offer> result = new ArrayList<>();
        for (ShopOffer offer : all().values()) result.add(ShopUiData.offerData(offer));
        return result;
    }

    /**
     * @return категории sample-товаров
     */
    public static List<Category> categories() {
        return List.of(
                new Category(ShopUiData.ALL, "All", 4, ""),
                new Category("tools", "Tools", 1, "item:minecraft:iron_pickaxe"),
                new Category("food", "Food", 2, "item:minecraft:apple"),
                new Category("misc", "Misc", 1, "item:minecraft:ender_pearl"));
    }

    /**
     * @return валюты превью
     */
    public static List<Currency> currencies() {
        return List.of(
                new Currency("sdm:coins", "Coins", 1250, "1 250", "text:$"),
                new Currency("sdm:gems", "Gems", 14, "14", "item:minecraft:emerald"));
    }

    /**
     * @param offer sample-товар
     * @return в избранном ли товар в превью
     */
    static boolean favorite(ShopOffer offer) {
        return SWORD.equals(offer.getUUID());
    }

    /**
     * Баланс игрока в превью: 40 изумрудов, 5 слитков золота, 10 алмазов.
     *
     * @param cost цена
     * @return сколько этого «есть» у игрока
     */
    static double balance(@Nullable CostComponent cost) {
        if (!(cost instanceof ItemCostComponent item)) return 0.0;
        ItemStack stack = item.getItem();
        if (stack == null) return 0.0;
        if (stack.is(Items.EMERALD)) return 40;
        if (stack.is(Items.GOLD_INGOT)) return 5;
        if (stack.is(Items.DIAMOND)) return 10;
        return 0.0;
    }

    /**
     * @param offer sample-товар
     * @return лимит в превью
     */
    static Limit limit(ShopOffer offer) {
        if (!BREAD.equals(offer.getUUID())) return new Limit(false, "", 0, ShopUiData.MAX_QUANTITY, 0, 0L, 0L);
        long resetsAt = createdAt + 3 * HOUR;
        return new Limit(true, LimiterComponent.LimiterType.Player.name(), 10, 3, 7, resetsAt,
                Math.max(0L, resetsAt - System.currentTimeMillis()));
    }

    /**
     * @param offer sample-товар
     * @return оставшийся кулдаун в превью, мс
     */
    static long cooldownMs(ShopOffer offer) {
        if (!ELYTRA.equals(offer.getUUID())) return 0L;
        return Math.max(0L, createdAt + 5 * HOUR - System.currentTimeMillis());
    }
}
