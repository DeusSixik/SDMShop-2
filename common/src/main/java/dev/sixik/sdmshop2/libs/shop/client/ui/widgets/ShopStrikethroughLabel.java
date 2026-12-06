package dev.sixik.sdmshop2.libs.shop.client.ui.widgets;

import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.unigui.api.layout.LayoutContext;
import dev.sixik.unigui.api.layout.LayoutSize;
import dev.sixik.unigui.api.math.ColorView;
import dev.sixik.unigui.api.math.RectView;
import dev.sixik.unigui.api.render.DrawScope;
import dev.sixik.unigui.api.render.RenderContext;
import dev.sixik.unigui.api.widget.Visibility;
import dev.sixik.unigui.impl.widget.WidgetBase;
import net.minecraft.client.Minecraft;

/**
 * Compact text label rendered with a clean horizontal strikethrough line, used to show original
 * prices next to discounted prices.
 */
public final class ShopStrikethroughLabel extends WidgetBase {
    private final String text;
    private final ColorView color;
    private final float textWidth;
    private final float textHeight = 10.0f;

    /**
     * Creates a strikethrough price label in muted secondary text color.
     *
     * @param text original amount text.
     */
    public ShopStrikethroughLabel(String text) {
        this(text, ShopTheme.color(ShopTheme.TEXT_MUTED));
    }

    /**
     * Creates a strikethrough label with a specific text color.
     *
     * @param text  displayed text.
     * @param color foreground and strike color.
     */
    public ShopStrikethroughLabel(String text, ColorView color) {
        this.text = text == null ? "" : text;
        this.color = color;
        Minecraft mc = Minecraft.getInstance();
        float w = (mc != null && mc.font != null) ? mc.font.width(this.text) : (this.text.length() * 5.8f);
        this.textWidth = Math.max(4.0f, w + 2.0f);
        layout(style -> style.fixed(this.textWidth, this.textHeight).flexNone());
    }

    public String text() {
        return text;
    }

    @Override
    public void measure(LayoutContext context) {
        if (visibility() == Visibility.COLLAPSED) {
            setDesiredSize(LayoutSize.ZERO);
            return;
        }
        setDesiredSize(resolveDesiredSize(context, textWidth, textHeight));
    }

    @Override
    public void render(RenderContext context) {
        if (visibility() != Visibility.VISIBLE || context == null || text.isEmpty()) return;
        RectView b = layoutBounds();
        if (b.width() <= 0.0f || b.height() <= 0.0f) return;

        DrawScope draw = new DrawScope(context, transform(), b);
        float textY = b.y() + Math.max(0.0f, (b.height() - 8.0f) * 0.5f);
        draw.pushTextClip(b.x(), b.y(), b.width(), b.height());
        try {
            draw.addText(text, b.x() + 1.0f, textY, b.width(), b.height(), color);
        } finally {
            draw.popClip();
        }
        float strikeY = b.y() + b.height() * 0.5f;
        draw.rectFilled(b.x(), strikeY, b.width(), 1.0f, color);
    }
}
