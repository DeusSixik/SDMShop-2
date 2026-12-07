package dev.sixik.sdmshop2.libs.shop.client.ui.theme;

import dev.sixik.unigui.widgets.containers.ScrollView;
import dev.sixik.unigui.widgets.containers.SurfaceWidget;
import dev.sixik.unigui.widgets.core.Orientation;
import dev.sixik.unigui.widgets.display.Separator;
import dev.sixik.unigui.widgets.interaction.Button;
import dev.sixik.unigui.widgets.interaction.TextInput;

/**
 * Explicit shop styles, insulated from UniGUI's default widget theme.
 */
public final class ShopStyles {
    /**
     * Prevents instantiation.
     */
    private ShopStyles() {
    }

    /**
     * Applies a surface without changing its layout.
     *
     * @param widget     target surface.
     * @param background ARGB fill color.
     * @param border     ARGB border color.
     * @param radius     corner radius in logical UI pixels.
     * @param <T>        surface type.
     * @return the styled widget.
     */
    public static <T extends SurfaceWidget<?>> T surface(
            T widget, int background, int border, float radius) {
        widget.themeEnabled(false);
        widget.boxVisualEnabled(true);
        widget.backgroundVisible(true);
        widget.background().setArgb(background);
        widget.borderVisible(true);
        widget.borderColor().setArgb(border);
        widget.borderWidth(ShopTheme.BORDER_WIDTH_THIN);
        widget.radius(radius);
        return widget;
    }

    /**
     * Applies the shared shop button style, including hover and pressed states.
     *
     * @param button target button.
     * @return the styled button.
     */
    public static Button button(Button button) {
        surface(button, ShopTheme.BG_CARD, ShopTheme.BORDER_SUBTLE, ShopTheme.RADIUS_BUTTON);
        button.hoverBackground().setArgb(ShopTheme.BG_CARD_HOVER);
        button.pressedBackground().setArgb(ShopTheme.GOLD_MUTED);
        button.textColor().setArgb(ShopTheme.TEXT_PRIMARY);
        button.focusRingVisible(false);
        button.mouseCursor(dev.sixik.unigui.api.input.MouseCursor.POINTER);
        return button;
    }

    /**
     * Creates a muted section caption used above sidebar lists.
     *
     * @param text      caption text.
     * @param colorArgb ARGB text color.
     * @return configured label.
     */
    public static dev.sixik.unigui.widgets.display.Label caption(String text, int colorArgb) {
        dev.sixik.unigui.widgets.display.Label label =
                new dev.sixik.unigui.widgets.display.Label(text);
        label.color().setArgb(colorArgb);
        return label;
    }

    /**
     * Applies toggle pill styling for toolbar filters and compact selectors.
     *
     * @param button     target button.
     * @param active     whether the toggle is currently active.
     * @param accentArgb ARGB accent color for border/text when active.
     * @return the styled button.
     */
    public static Button togglePill(Button button, boolean active, int accentArgb) {
        int bg = active ? ShopTheme.withAlpha(accentArgb, 0.18f) : ShopTheme.BG_PILL;
        int hoverBg = active ? ShopTheme.withAlpha(accentArgb, 0.28f) : ShopTheme.BG_CARD_HOVER;
        int border = active ? ShopTheme.withAlpha(accentArgb, 0.75f) : ShopTheme.BORDER_SUBTLE;
        int text = active ? accentArgb : ShopTheme.TEXT_SECONDARY;
        surface(button, bg, border, ShopTheme.RADIUS_BUTTON);
        button.hoverBackground().setArgb(hoverBg);
        button.pressedBackground().setArgb(ShopTheme.BG_INPUT);
        button.textColor().setArgb(text);
        button.mouseCursor(dev.sixik.unigui.api.input.MouseCursor.POINTER);
        button.focusRingVisible(false);
        return button;
    }

    /**
     * Styles a single-line input field in dark Obsidian & Gold colors.
     *
     * @param input target input field.
     * @param <T>   input widget type.
     * @return the styled input field.
     */
    public static <T extends TextInput> T textInput(T input) {
        input.themeEnabled(false);
        input.boxVisualEnabled(true);
        input.backgroundVisible(true);
        input.background().setArgb(ShopTheme.BG_INPUT);
        input.borderVisible(true);
        input.borderColor().setArgb(ShopTheme.BORDER_SLOT);
        input.borderWidth(ShopTheme.BORDER_WIDTH_THIN);
        input.radius(ShopTheme.RADIUS_BUTTON);
        input.textColor().setArgb(ShopTheme.TEXT_PRIMARY);
        input.placeholderColor().setArgb(ShopTheme.TEXT_MUTED);
        input.focusBorderColor().setArgb(ShopTheme.GOLD_PRIMARY);
        input.hoverBorderColor().setArgb(ShopTheme.BORDER_HOVER);
        input.caretColor().setArgb(ShopTheme.GOLD_HOVER);
        input.textPaddingX(6.0f);
        return input;
    }

    /**
     * Styles scrollbars to match the dark Obsidian theme rather than UniGUI's bright default.
     *
     * @param scroll        target scroll view.
     * @param scrollbarSize track thickness in logical pixels.
     * @return the styled scroll view.
     */
    public static ScrollView scrollView(ScrollView scroll, float scrollbarSize) {
        scroll.scrollbarSize(scrollbarSize);
        scroll.scrollbarGap(2.0f);
        scroll.overlayScrollBars(false);
        scroll.scrollbarTrackColor().setArgb(ShopTheme.SCROLLBAR_TRACK);
        scroll.scrollbarThumbColor().setArgb(ShopTheme.SCROLLBAR_THUMB);
        return scroll;
    }

    /**
     * Creates a 1px horizontal separator in the theme separator color.
     *
     * @return configured separator widget.
     */
    public static Separator separator() {
        Separator sep = new Separator();
        sep.orientation(Orientation.HORIZONTAL);
        sep.thickness(1.0f);
        sep.color().setArgb(ShopTheme.BORDER_SEPARATOR);
        sep.layout(style -> style.widthPercent(100.0f).height(1.0f).flexNone());
        return sep;
    }
}
