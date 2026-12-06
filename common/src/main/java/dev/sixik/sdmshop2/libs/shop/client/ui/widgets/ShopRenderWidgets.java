package dev.sixik.sdmshop2.libs.shop.client.ui.widgets;

import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferView.CostEntry;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.sdmshop2.utils.McCompat;
import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.api.render.SimpleTextureHandle;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.widgets.containers.HBox;
import dev.sixik.unigui.widgets.display.ImageView;
import dev.sixik.unigui.widgets.display.Label;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Optional building blocks for built-in components and add-ons; cards do not select these.
 */
public final class ShopRenderWidgets {
    /**
     * Prevents instantiation.
     */
    private ShopRenderWidgets() {
    }

    /**
     * Creates a decorated item preview whose tooltip is managed by the containing component panel.
     *
     * @param stack displayed item and amount.
     * @return fresh item widget.
     */
    public static ShopItemWidget item(ItemStack stack) {
        return new ShopItemWidget(stack, 28).asSlot(36, 36).decorations(true);
    }

    /**
     * Creates a themed text presentation without imposing a fixed height.
     *
     * @param text component-owned display text.
     * @return fresh label.
     */
    public static Label text(String text) {
        Label label = new Label(text);
        label.color(ShopTheme.color(ShopTheme.TEXT_PRIMARY));
        return label;
    }

    /**
     * Creates a rounded badge, placed above the separator below the products by the component host.
     *
     * @param text promotion text.
     * @return fresh badge containing a readable foreground label.
     */
    public static Widget badge(String text) {
        return badge(text, ShopTheme.DISCOUNT_BADGE, 0);
    }

    /**
     * Creates a rounded badge with custom surface colors.
     *
     * @param text           badge text.
     * @param backgroundArgb ARGB background fill color.
     * @param borderArgb     ARGB border color, or zero for borderless.
     * @return fresh badge.
     */
    public static Widget badge(String text, int backgroundArgb, int borderArgb) {
        ShopBadge badge = new ShopBadge(backgroundArgb, borderArgb);
        badge.addChild(text(text));
        return badge;
    }

    /**
     * Creates a payment row from a component-owned icon and formatted amount.
     *
     * @param icon   arbitrary fresh icon widget, or null for text-only payment.
     * @param amount displayed amount.
     * @return fresh row.
     */
    public static Widget cost(@Nullable Widget icon, String amount) {
        HBox row = new HBox();
        row.layout(style -> style.alignItems(Align.CENTER).gap(3).flexNone());
        if (icon != null) row.addChild(icon);
        row.addChild(text(amount));
        return row;
    }

    /**
     * Creates a payment row displaying both a crossed-out base price and the active promo price.
     *
     * @param icon         arbitrary fresh icon widget, or null for text-only payment.
     * @param baseAmount   formatted base price before promo modifiers.
     * @param actualAmount formatted final price after promo modifiers.
     * @param discounted   true if the final price is lower than base; false if increased.
     * @param free         true if the final price is zero.
     * @return fresh row.
     */
    public static Widget discountedCost(
            @Nullable Widget icon,
            String baseAmount,
            String actualAmount,
            boolean discounted,
            boolean free) {
        HBox row = new HBox();
        row.layout(style -> style.alignItems(Align.CENTER).gap(3).flexNone());
        if (icon != null) row.addChild(icon);
        row.addChild(new ShopStrikethroughLabel(baseAmount));
        String displayActual =
                free && McCompat.hasTranslation("shop.ui.purchase.free")
                        ? I18n.get("shop.ui.purchase.free")
                        : actualAmount;
        Label finalLbl = new Label(displayActual);
        finalLbl.color().setArgb(discounted ? ShopTheme.SUCCESS : ShopTheme.SURGE_BADGE);
        row.addChild(finalLbl);
        return row;
    }

    /**
     * Adapts the former icon DTO for standalone previews that have no backing component.
     *
     * @param entry legacy preview data; real costs use CostComponent.createRender instead.
     * @return fresh payment row.
     */
    public static Widget legacyCost(CostEntry entry) {
        return cost(legacyCostIcon(entry), entry.amount());
    }

    /**
     * Creates just the icon widget for a legacy preview {@link CostEntry}.
     *
     * @param entry legacy preview data.
     * @return fresh icon widget, or null if none.
     */
    public static @Nullable Widget legacyCostIcon(CostEntry entry) {
        if (entry.itemIcon() != null && !entry.itemIcon().isEmpty()) {
            ShopItemWidget icon = new ShopItemWidget(entry.itemIcon(), 12);
            icon.layout(style -> style.fixed(12, 12).flexNone());
            return icon;
        } else if (entry.textureIcon() != null) {
            String texture = entry.textureIcon().toString();
            ImageView image = new ImageView(new SimpleTextureHandle(texture, 12, 12, texture));
            image.layout(style -> style.fixed(12, 12).flexNone());
            return image;
        } else if (entry.textIcon() != null) {
            return text(entry.textIcon());
        }
        return null;
    }
}
