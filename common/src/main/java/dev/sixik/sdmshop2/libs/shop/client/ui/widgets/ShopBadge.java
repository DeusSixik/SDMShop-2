package dev.sixik.sdmshop2.libs.shop.client.ui.widgets;

import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.widgets.containers.LinearBox;
import dev.sixik.unigui.widgets.core.Orientation;

/**
 * Component-owned badge placed above the separator below the products. Add-ons may add decorative
 * widgets to this container; the UI uses the container's role without inspecting the component
 * type.
 */
public final class ShopBadge extends LinearBox {
    /**
     * Creates a compact badge with the shop discount accent background and rounded corners.
     */
    public ShopBadge() {
        this(ShopTheme.DISCOUNT_BADGE, 0x00000000);
    }

    /**
     * Creates a compact badge with custom background and optional border colors.
     *
     * @param backgroundArgb ARGB background fill color.
     * @param borderArgb     ARGB border color; zero hides the border.
     */
    public ShopBadge(int backgroundArgb, int borderArgb) {
        super(Orientation.HORIZONTAL);
        themeEnabled(false);
        boxVisualEnabled(true);
        backgroundVisible(true);
        background().setArgb(backgroundArgb);
        if (borderArgb != 0) {
            borderVisible(true);
            borderColor().setArgb(borderArgb);
            borderWidth(ShopTheme.BORDER_WIDTH_THIN);
        } else {
            borderVisible(false);
        }
        radius(ShopTheme.RADIUS_BADGE);
        layout(style -> style.flexNone().alignItems(Align.CENTER).padding(4, 1).gap(2));
    }
}
