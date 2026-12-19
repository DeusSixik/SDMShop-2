package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.sdmshop2.libs.sdmeconomy.ICurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyServiceClient;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation;
import dev.sixik.sdmshop2.libs.shop.client.ui.root.ShopCurrencyPanel;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopItemWidget;
import dev.sixik.sdmshop2.libs.shop.components.ItemRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.ShopComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
import dev.sixik.sdmshop2.utils.Ids;
import dev.sixik.sdmshop2.utils.McCompat;
import dev.sixik.unigui.api.render.SimpleTextureHandle;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.widgets.display.ImageView;
import dev.sixik.unigui.widgets.display.Label;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Строковые ключи иконок и виджетов для паков. XAML-свойства принимают только простые значения, поэтому данные
 * магазина передают не {@link ItemStack}, а ключ, который виджеты {@code SdmShopIcon} и {@code SdmShopVisual}
 * разрешают при отрисовке.
 *
 * <ul>
 *     <li>{@code item:minecraft:diamond} — предмет из реестра;</li>
 *     <li>{@code texture:modid:textures/gui/icon.png} — текстура;</li>
 *     <li>{@code text:$} — символ в значке;</li>
 *     <li>{@code sdm:offer/<uuid>} — иконка товара (первая награда-предмет);</li>
 *     <li>{@code sdm:component/<uuid>/<index>} — компонент товара по номеру: его иконка или родной виджет;</li>
 *     <li>{@code sdm:category/<id>} — иконка категории;</li>
 *     <li>{@code sdm:currency/<id>} — иконка валюты.</li>
 * </ul>
 */
public final class ShopUiIcons {
    public static final String ITEM = "item:";
    public static final String TEXTURE = "texture:";
    public static final String TEXT = "text:";
    public static final String OFFER = "sdm:offer/";
    public static final String COMPONENT = "sdm:component/";
    public static final String CATEGORY = "sdm:category/";
    public static final String CURRENCY = "sdm:currency/";

    private ShopUiIcons() {
    }

    /**
     * @param offer товар
     * @return ключ иконки товара
     */
    public static String offer(ShopOffer offer) {
        return OFFER + offer.getUUID();
    }

    /**
     * @param offer товар
     * @param index номер компонента в товаре
     * @return ключ иконки компонента
     */
    public static String component(ShopOffer offer, int index) {
        return COMPONENT + offer.getUUID() + "/" + index;
    }

    /**
     * @param offer товар
     * @param index номер компонента в товаре
     * @return ключ родного виджета компонента; совпадает с ключом иконки, виджеты рисуют его по-разному
     */
    public static String visual(ShopOffer offer, int index) {
        return component(offer, index);
    }

    /**
     * @param category категория
     * @return ключ иконки категории или пустая строка
     */
    public static String category(CatalogComponent category) {
        return category.hasIcon() ? CATEGORY + category.getId() : "";
    }

    /**
     * @param currencyId валюта
     * @return ключ иконки валюты
     */
    public static String currency(String currencyId) {
        return CURRENCY + currencyId;
    }

    /**
     * Рисует иконку по ключу.
     *
     * @param key  ключ
     * @param size сторона иконки
     * @return виджет или {@code null}, если ключ пустой или ничего не нашёл
     */
    public static @Nullable Widget icon(@Nullable String key, float size) {
        if (key == null || key.isBlank()) return null;
        String value = key.trim();
        try {
            if (value.startsWith(ITEM)) return item(itemStack(value.substring(ITEM.length())), size);
            if (value.startsWith(TEXTURE)) return texture(value.substring(TEXTURE.length()), size);
            if (value.startsWith(TEXT)) return text(value.substring(TEXT.length()));
            if (value.startsWith(OFFER)) {
                ShopOffer offer = ShopUiData.offer(value.substring(OFFER.length()));
                if (offer == null) return null;
                List<ItemStack> items = ShopOfferPresentation.resolveRewardItems(offer);
                return items.isEmpty() ? null : item(items.get(0), size);
            }
            if (value.startsWith(COMPONENT)) {
                ShopComponent component = component(value.substring(COMPONENT.length()));
                if (component instanceof ItemRewardComponent reward) {
                    return item(reward.getRewardItem().copyWithCount(Math.max(1, reward.getAmount())), size);
                }
                if (component instanceof CostComponent cost) {
                    Widget icon = cost.getRenderIcon();
                    if (icon != null) return icon;
                }
                return component == null ? null : component.createRender();
            }
            if (value.startsWith(CATEGORY)) return categoryIcon(value.substring(CATEGORY.length()), size);
            if (value.startsWith(CURRENCY)) {
                ICurrency currency = SDMEconomyServiceClient.getCurrency(Ids.parse(value.substring(CURRENCY.length())));
                return ShopCurrencyPanel.currencyIcon(currency);
            }
        } catch (RuntimeException invalid) {
            return null;
        }
        return null;
    }

    /**
     * Рисует компонент его собственным виджетом, как во встроенном каталоге. Так работают компоненты аддонов.
     *
     * @param key ключ {@code sdm:component/...}
     * @return виджет или {@code null}
     */
    public static @Nullable Widget visual(@Nullable String key) {
        if (key == null || !key.trim().startsWith(COMPONENT)) return icon(key, 16.0f);
        try {
            ShopComponent component = component(key.trim().substring(COMPONENT.length()));
            return component == null ? null : component.createRender();
        } catch (RuntimeException invalid) {
            return null;
        }
    }

    private static @Nullable ShopComponent component(String path) {
        int slash = path.lastIndexOf('/');
        if (slash <= 0) return null;
        ShopOffer offer = ShopUiData.offer(path.substring(0, slash));
        if (offer == null) return null;
        int index = Integer.parseInt(path.substring(slash + 1));
        List<ShopComponent> components = offer.getComponents();
        return index >= 0 && index < components.size() ? components.get(index) : null;
    }

    private static @Nullable Widget categoryIcon(String id, float size) {
        for (CatalogComponent category : ShopUiData.catalogComponents()) {
            if (category.getId() == null || !category.getId().equalsIgnoreCase(id)) continue;
            if (category.hasItemIcon()) return item(category.getIconItem(), size);
            if (category.hasTextureIcon()) return texture(category.getIconTexture().toString(), size);
        }
        return null;
    }

    private static ItemStack itemStack(String id) {
        Item item = McCompat.item(Ids.parse(id.trim().toLowerCase(Locale.ROOT)));
        return item == null ? ItemStack.EMPTY : item.getDefaultInstance();
    }

    private static @Nullable Widget item(@Nullable ItemStack stack, float size) {
        if (stack == null || stack.isEmpty()) return null;
        ShopItemWidget widget = new ShopItemWidget(stack, size);
        widget.layout(style -> style.fixed(size, size).flexNone());
        return widget;
    }

    private static Widget texture(String location, float size) {
        int side = Math.max(1, Math.round(size));
        ImageView image = new ImageView(new SimpleTextureHandle(location, side, side, location));
        image.layout(style -> style.fixed(size, size).flexNone());
        return image;
    }

    private static Widget text(String symbol) {
        Label label = new Label(symbol.isBlank() ? "$" : symbol);
        label.color().setArgb(ShopTheme.TEXT_GOLD);
        return label;
    }

    /**
     * Проверяет ключ компонента, не разрешая его; нужен тестам.
     *
     * @param key ключ
     * @return UUID товара или {@code null}
     */
    static @Nullable UUID offerOf(String key) {
        if (!key.startsWith(COMPONENT) && !key.startsWith(OFFER)) return null;
        String path = key.substring(key.startsWith(COMPONENT) ? COMPONENT.length() : OFFER.length());
        int slash = path.indexOf('/');
        try {
            return UUID.fromString(slash < 0 ? path : path.substring(0, slash));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
