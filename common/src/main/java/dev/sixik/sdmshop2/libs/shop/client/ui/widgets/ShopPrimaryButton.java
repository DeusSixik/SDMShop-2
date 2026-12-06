package dev.sixik.sdmshop2.libs.shop.client.ui.widgets;

import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopEffects;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.unigui.api.input.MouseCursor;
import dev.sixik.unigui.api.math.RectView;
import dev.sixik.unigui.api.render.DrawScope;
import dev.sixik.unigui.api.render.RenderContext;
import dev.sixik.unigui.widgets.interaction.Button;

/**
 * Call-to-action button of the shop: a solid gold pill with dark text, a soft glow and a light top
 * edge while {@link #primary(boolean) primary}; a muted ghost button otherwise.
 */
public class ShopPrimaryButton extends Button {
    /**
     * Whether the button is rendered as the active gold call to action.
     */
    private boolean primary = true;

    /**
     * Creates a primary call-to-action button.
     *
     * @param text button caption.
     */
    public ShopPrimaryButton(String text) {
        super(text);
        themeEnabled(false);
        boxVisualEnabled(true);
        backgroundVisible(true);
        borderVisible(true);
        borderWidth(ShopTheme.BORDER_WIDTH_THIN);
        radius(ShopTheme.RADIUS_BUTTON);
        focusRingVisible(false);
        mouseCursor(MouseCursor.POINTER);
        applyVisual();
    }

    /**
     * @return true while the button is displayed as the gold call to action.
     */
    public boolean primary() {
        return primary;
    }

    /**
     * Switches between the gold call-to-action and the muted ghost appearance.
     *
     * @param primary true for the gold call to action.
     * @return this button.
     */
    public ShopPrimaryButton primary(boolean primary) {
        if (this.primary != primary) {
            this.primary = primary;
            applyVisual();
        }
        return this;
    }

    /**
     * Applies colors of the current appearance.
     */
    private void applyVisual() {
        if (primary) {
            background().setArgb(ShopTheme.BUY_BG);
            hoverBackground().setArgb(ShopTheme.BUY_BG_HOVER);
            pressedBackground().setArgb(ShopTheme.BUY_BG_PRESSED);
            borderColor().setArgb(ShopTheme.GOLD_HOVER);
            textColor().setArgb(ShopTheme.TEXT_ON_GOLD);
        } else {
            background().setArgb(ShopTheme.BG_PILL);
            hoverBackground().setArgb(ShopTheme.BG_CARD_HOVER);
            pressedBackground().setArgb(ShopTheme.BG_INPUT);
            borderColor().setArgb(ShopTheme.BORDER_SLOT);
            textColor().setArgb(ShopTheme.TEXT_SECONDARY);
        }
    }

    /**
     * Draws the glow below and the highlight above the regular button chrome.
     */
    @Override
    protected void renderSurface(RenderContext context) {
        RectView b = layoutBounds();
        DrawScope draw = new DrawScope(context, transform(), b);
        if (primary && enabled()) {
            ShopEffects.shadow(
                    draw,
                    b.x(),
                    b.y(),
                    b.width(),
                    b.height(),
                    radius(),
                    hovered() ? 0x8CE3B341 : 0x4DE3B341,
                    hovered() ? 4.0f : 3.0f,
                    1.0f);
        }
        super.renderSurface(context);
        if (primary) {
            ShopEffects.topHighlight(
                    draw, b.x(), b.y(), b.width(), radius(), ShopTheme.HIGHLIGHT_GOLD);
        }
    }
}
