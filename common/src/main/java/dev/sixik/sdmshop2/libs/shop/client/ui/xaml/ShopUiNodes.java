package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation;
import dev.sixik.unigui.xaml.logic.node.GraphNode;
import dev.sixik.unigui.xaml.logic.node.InputPort;
import dev.sixik.unigui.xaml.logic.node.NodeRegistry;
import dev.sixik.unigui.xaml.logic.node.OutputPort;
import dev.sixik.unigui.xaml.logic.node.PureNode;

import java.util.ArrayList;
import java.util.List;

import static dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiStructs.*;

/**
 * Ноды графа «SDM Shop». Все ноды чистые: они читают данные магазина и ничего не меняют, поэтому пак сам решает,
 * когда и как их показывать. Действия (покупка, избранное) — функции контракта экрана {@link ShopUiScreen}.
 *
 * <p>Товар передаётся структурой {@code SdmShopOffer} (из параметра {@code Offers} или ноды {@code SdmShop.Offers}).
 * Группа оплаты — строка; пустая строка означает первую группу товара.</p>
 */
public final class ShopUiNodes {
    /**
     * Группа нод в палитре.
     */
    public static final String PALETTE = "SDM Shop";
    private static final String OFFER_PIN = "struct:" + OFFER;
    private static boolean registered;

    private ShopUiNodes() {
    }

    /**
     * Регистрирует ноды; повторный вызов ничего не делает. Структуры регистрируются раньше.
     */
    public static synchronized void register() {
        if (registered) return;
        ShopUiStructs.register();
        NodeRegistry.register(types().toArray(Class[]::new));
        registered = true;
    }

    /**
     * @return классы нод в порядке палитры
     */
    public static List<Class<? extends PureNode>> types() {
        return List.of(Offers.class, Categories.class, Currencies.class, FindOffer.class, FilterOffers.class,
                Rewards.class, PaymentGroups.class, Costs.class, Price.class, PriceText.class, HasDiscount.class,
                Promos.class, PromoEffects.class, Limit.class, Conditions.class, Cooldown.class, CanPurchase.class,
                MaxQuantity.class, StepQuantity.class, Balance.class, FormatAmount.class, FormatDuration.class,
                Translate.class);
    }

    private static <T> List<Object> objects(List<T> values) {
        return new ArrayList<>(values);
    }

    // ---------------------------------------------------------------------------------------------
    // Каталог
    // ---------------------------------------------------------------------------------------------

    @GraphNode(id = "SdmShop.Offers", title = "Shop Offers", category = PALETTE,
            description = "All offers of the open shop in storage order")
    public static final class Offers extends PureNode {
        @OutputPort(type = "list:struct:" + OFFER)
        public List<Object> offers = List.of();

        @Override
        protected void compute() {
            offers = objects(ShopUiData.offers());
        }
    }

    @GraphNode(id = "SdmShop.Categories", title = "Shop Categories", category = PALETTE,
            description = "Categories: first the 'All' pseudo category (id ALL), then the shop categories")
    public static final class Categories extends PureNode {
        @OutputPort(type = "list:struct:" + ShopUiStructs.CATEGORY)
        public List<Object> categories = List.of();

        @Override
        protected void compute() {
            categories = objects(ShopUiData.categories());
        }
    }

    @GraphNode(id = "SdmShop.Currencies", title = "Player Currencies", category = PALETTE,
            description = "Currencies with the player's balance")
    public static final class Currencies extends PureNode {
        @OutputPort(type = "list:struct:" + ShopUiStructs.CURRENCY)
        public List<Object> currencies = List.of();

        @Override
        protected void compute() {
            currencies = objects(ShopUiData.currencies());
        }
    }

    @GraphNode(id = "SdmShop.FindOffer", title = "Find Offer", category = PALETTE,
            description = "Finds an offer by its id")
    public static final class FindOffer extends PureNode {
        @InputPort
        public String id = "";
        @OutputPort(type = OFFER_PIN)
        public Object offer;
        @OutputPort
        public boolean found;

        @Override
        protected void compute() {
            ShopOffer live = ShopUiData.offer(id);
            found = live != null;
            offer = live == null ? null : ShopUiData.offerData(live);
        }
    }

    @GraphNode(id = "SdmShop.FilterOffers", title = "Filter Offers", category = PALETTE,
            description = "Category, search and filters exactly like the built-in catalog. "
                    + "Leave 'offers' unconnected to use all offers")
    public static final class FilterOffers extends PureNode {
        @InputPort(type = "list:struct:" + OFFER)
        public List<Object> offers;
        @InputPort(initial = "ALL")
        public String category = "ALL";
        @InputPort
        public String search = "";
        @InputPort(initial = "true")
        public boolean favoritesFirst = true;
        @InputPort
        public boolean onlyDiscounted;
        @InputPort
        public boolean onlyAffordable;
        @OutputPort(type = "list:struct:" + OFFER)
        public List<Object> result = List.of();

        @Override
        protected void compute() {
            result = objects(ShopUiData.filter(offers, category, search, favoritesFirst, onlyDiscounted,
                    onlyAffordable));
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Награды и оплата
    // ---------------------------------------------------------------------------------------------

    @GraphNode(id = "SdmShop.Rewards", title = "Offer Rewards", category = PALETTE,
            description = "What the player gets for one purchase")
    public static final class Rewards extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @OutputPort(type = "list:struct:" + REWARD)
        public List<Object> rewards = List.of();

        @Override
        protected void compute() {
            rewards = objects(ShopUiData.rewards(ShopUiData.offer(offer)));
        }
    }

    @GraphNode(id = "SdmShop.PaymentGroups", title = "Payment Groups", category = PALETTE,
            description = "Alternative ways to pay for the offer")
    public static final class PaymentGroups extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @OutputPort(type = "list:struct:" + PAYMENT_GROUP)
        public List<Object> groups = List.of();

        @Override
        protected void compute() {
            groups = objects(ShopUiData.paymentGroups(ShopUiData.offer(offer)));
        }
    }

    @GraphNode(id = "SdmShop.Costs", title = "Offer Costs", category = PALETTE,
            description = "Each cost of a payment group with promotions applied, the player's balance and "
                    + "whether it is enough")
    public static final class Costs extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @InputPort(tips = "Payment group; empty means the first group")
        public String group = "";
        @InputPort(initial = "1")
        public int quantity = 1;
        @OutputPort(type = "list:struct:" + COST)
        public List<Object> costs = List.of();

        @Override
        protected void compute() {
            costs = objects(ShopUiData.costs(ShopUiData.offer(offer), group, quantity));
        }
    }

    @GraphNode(id = "SdmShop.Price", title = "Offer Price", category = PALETTE,
            description = "Total of a payment group: base and final price, discount or surcharge")
    public static final class Price extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @InputPort(tips = "Payment group; empty means the first group")
        public String group = "";
        @InputPort(initial = "1")
        public int quantity = 1;
        @OutputPort(type = "struct:" + PRICE)
        public Object price;

        @Override
        protected void compute() {
            price = ShopUiData.price(ShopUiData.offer(offer), group, quantity);
        }
    }

    @GraphNode(id = "SdmShop.PriceText", title = "Price Text", category = PALETTE,
            description = "Final price as text, for example '5 Coins + 2 Diamond'")
    public static final class PriceText extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @InputPort(tips = "Payment group; empty means the first group")
        public String group = "";
        @InputPort(initial = "1")
        public int quantity = 1;
        @OutputPort
        public String text = "";

        @Override
        protected void compute() {
            text = ShopUiData.priceText(ShopUiData.offer(offer), group, quantity);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Акции
    // ---------------------------------------------------------------------------------------------

    @GraphNode(id = "SdmShop.HasDiscount", title = "Has Discount", category = PALETTE,
            description = "Whether any payment group is cheaper than its base price right now")
    public static final class HasDiscount extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @OutputPort
        public boolean result;

        @Override
        protected void compute() {
            result = ShopUiData.hasDiscount(ShopUiData.offer(offer));
        }
    }

    @GraphNode(id = "SdmShop.Promos", title = "Offer Promotions", category = PALETTE,
            description = "When the offer's promotions are active: time windows, weekdays, cooldowns, triggers")
    public static final class Promos extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @OutputPort(type = "list:struct:" + PROMO)
        public List<Object> promos = List.of();

        @Override
        protected void compute() {
            promos = objects(ShopUiData.promos(ShopUiData.offer(offer)));
        }
    }

    @GraphNode(id = "SdmShop.PromoEffects", title = "Promotion Effects", category = PALETTE,
            description = "How promotions change the price, in the order they apply")
    public static final class PromoEffects extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @InputPort(tips = "Payment group for 'active'; empty means the first group")
        public String group = "";
        @OutputPort(type = "list:struct:" + PROMO_EFFECT)
        public List<Object> effects = List.of();

        @Override
        protected void compute() {
            effects = objects(ShopUiData.promoEffects(ShopUiData.offer(offer), group));
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Ограничения
    // ---------------------------------------------------------------------------------------------

    @GraphNode(id = "SdmShop.Limit", title = "Purchase Limit", category = PALETTE,
            description = "How many more can be bought and when the limit resets")
    public static final class Limit extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @OutputPort(type = "struct:" + LIMIT)
        public Object limit;

        @Override
        protected void compute() {
            limit = ShopUiData.limit(ShopUiData.offer(offer));
        }
    }

    @GraphNode(id = "SdmShop.Conditions", title = "Purchase Conditions", category = PALETTE,
            description = "Conditions of the offer and whether they are met; server-only conditions count as met")
    public static final class Conditions extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @OutputPort(type = "list:struct:" + CONDITION)
        public List<Object> conditions = List.of();

        @Override
        protected void compute() {
            conditions = objects(ShopUiData.conditions(ShopUiData.offer(offer)));
        }
    }

    @GraphNode(id = "SdmShop.Cooldown", title = "Purchase Cooldown", category = PALETTE,
            description = "Milliseconds until the offer can be bought again")
    public static final class Cooldown extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @OutputPort
        public double remainingMs;
        @OutputPort
        public boolean ready = true;

        @Override
        protected void compute() {
            remainingMs = ShopUiData.cooldownMs(ShopUiData.offer(offer));
            ready = remainingMs <= 0;
        }
    }

    @GraphNode(id = "SdmShop.CanPurchase", title = "Can Purchase", category = PALETTE,
            description = "Limit, conditions and balance checked on the client; the server checks again")
    public static final class CanPurchase extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @InputPort(tips = "Payment group; empty means the first group")
        public String group = "";
        @InputPort(initial = "1")
        public int quantity = 1;
        @OutputPort
        public boolean result;

        @Override
        protected void compute() {
            result = ShopUiData.canPurchase(ShopUiData.offer(offer), group, quantity);
        }
    }

    @GraphNode(id = "SdmShop.MaxQuantity", title = "Max Quantity", category = PALETTE,
            description = "Largest quantity allowed by the limit and the player's balance (at least 1)")
    public static final class MaxQuantity extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @InputPort(tips = "Payment group; empty means the first group")
        public String group = "";
        @OutputPort
        public int result = 1;

        @Override
        protected void compute() {
            result = ShopUiData.maxQuantity(ShopUiData.offer(offer), group);
        }
    }

    @GraphNode(id = "SdmShop.StepQuantity", title = "Step Quantity", category = PALETTE,
            description = "Adds 'delta' to the quantity and keeps it between 1 and Max Quantity. "
                    + "Use delta -1 / 1 for -/+ buttons and a large delta for a Max button")
    public static final class StepQuantity extends PureNode {
        @InputPort(type = OFFER_PIN)
        public Object offer;
        @InputPort(tips = "Payment group; empty means the first group")
        public String group = "";
        @InputPort(initial = "1")
        public int quantity = 1;
        @InputPort(initial = "1")
        public int delta = 1;
        @OutputPort
        public int result = 1;

        @Override
        protected void compute() {
            int max = ShopUiData.maxQuantity(ShopUiData.offer(offer), group);
            long next = (long) quantity + delta;
            result = (int) Math.max(1L, Math.min(max, next));
        }
    }

    @GraphNode(id = "SdmShop.Balance", title = "Currency Balance", category = PALETTE,
            description = "The player's balance of one currency")
    public static final class Balance extends PureNode {
        @InputPort(tips = "Currency id, for example sdm:coins")
        public String currency = "";
        @OutputPort
        public double balance;

        @Override
        protected void compute() {
            balance = ShopUiData.balance(currency);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Форматирование
    // ---------------------------------------------------------------------------------------------

    @GraphNode(id = "SdmShop.FormatAmount", title = "Format Amount", category = PALETTE,
            description = "Whole numbers without decimals, others with two")
    public static final class FormatAmount extends PureNode {
        @InputPort
        public double amount;
        @OutputPort
        public String text = "";

        @Override
        protected void compute() {
            text = ShopOfferPresentation.formatAmount(amount);
        }
    }

    @GraphNode(id = "SdmShop.FormatDuration", title = "Format Duration", category = PALETTE,
            description = "Milliseconds as '4h 12m' or '45s'")
    public static final class FormatDuration extends PureNode {
        @InputPort
        public double milliseconds;
        @OutputPort
        public String text = "";

        @Override
        protected void compute() {
            text = ShopOfferPresentation.formatDuration((long) milliseconds);
        }
    }

    @GraphNode(id = "SdmShop.Translate", title = "Translate", category = PALETTE,
            description = "Text from the language files by key; arg1 and arg2 replace %s. "
                    + "Add your own keys with a resource pack")
    public static final class Translate extends PureNode {
        @InputPort(initial = "shop.ui.pack.buy")
        public String key = "";
        @InputPort
        public String arg1 = "";
        @InputPort
        public String arg2 = "";
        @OutputPort
        public String text = "";

        @Override
        protected void compute() {
            text = key == null || key.isBlank() ? "" : ShopUiLang.translate(key.trim(), arg1, arg2);
        }
    }
}
