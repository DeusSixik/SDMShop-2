package dev.sixik.sdmshop2.libs.shop.client.ui.widgets;

import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopStyles;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.unigui.api.core.FrameContext;
import dev.sixik.unigui.api.core.UIContext;
import dev.sixik.unigui.api.layout.LayoutContext;
import dev.sixik.unigui.api.layout.LayoutSize;
import dev.sixik.unigui.api.math.MutableRect;
import dev.sixik.unigui.api.math.RectView;
import dev.sixik.unigui.api.render.DrawScope;
import dev.sixik.unigui.api.render.RenderContext;
import dev.sixik.unigui.api.widget.Visibility;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.impl.widget.PanelChildren;
import dev.sixik.unigui.widgets.containers.ScrollView;
import dev.sixik.unigui.widgets.feedback.Tooltip;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Rich widget-hosting tooltip in Obsidian & Gold style, positioned via UniGUI's native
 * {@link Tooltip} hover/placement lifecycle while rendering an arbitrary child widget tree.
 */
public final class ShopWidgetTooltip extends Tooltip {
    private static final float PAD_X = 6.0f;
    private static final float PAD_Y = 6.0f;

    /**
     * Owns the content: {@link Tooltip} itself has no child list.
     */
    private final PanelChildren parts = new PanelChildren(this);
    private final Widget content;
    private final @Nullable Runnable onDispose;
    private float lastContentBoundsX = Float.NaN;
    private float lastContentBoundsY = Float.NaN;
    private float lastContentBoundsW = Float.NaN;
    private float lastContentBoundsH = Float.NaN;
    private float lastSeenAnchorX = Float.NaN;
    private float lastSeenAnchorY = Float.NaN;
    private float lastSeenAnchorW = Float.NaN;
    private float lastSeenAnchorH = Float.NaN;

    /**
     * Creates a non-interactive widget tooltip anchored to {@code anchor}.
     *
     * @param anchor    hovered widget that triggers this tooltip.
     * @param content   widget tree rendered inside the tooltip surface.
     * @param onDispose optional cleanup callback (e.g. disposing owned component panels).
     */
    public ShopWidgetTooltip(Widget anchor, Widget content, @Nullable Runnable onDispose) {
        super(anchor, " ");
        this.content = Objects.requireNonNull(content, "content");
        this.onDispose = onDispose;

        enabled(false);
        ShopStyles.surface(this, ShopTheme.BG_MODAL, ShopTheme.BORDER_SUBTLE, ShopTheme.RADIUS_MODAL);
        parts.replacePart(null, content);
    }

    private static boolean isAnchorVisibleInScrollViewports(@Nullable Widget anchorWidget) {
        if (anchorWidget == null) {
            return false;
        }
        RectView anchorBounds = anchorWidget.layoutBounds();
        if (anchorBounds.width() <= 0.0f || anchorBounds.height() <= 0.0f) {
            return false;
        }
        Widget current = anchorWidget.parent();
        while (current != null) {
            if (current instanceof ScrollView scrollView) {
                RectView viewBounds = scrollView.layoutBounds();
                if (!rectsIntersect(anchorBounds, viewBounds)) {
                    return false;
                }
            }
            current = current.parent();
        }
        return true;
    }

    private static boolean rectsIntersect(RectView a, RectView b) {
        return a.x() + a.width() > b.x()
                && a.x() < b.x() + b.width()
                && a.y() + a.height() > b.y()
                && a.y() < b.y() + b.height();
    }

    public Widget getContent() {
        return content;
    }

    @Override
    public void measure(LayoutContext context) {
        if (visibility() == Visibility.COLLAPSED) {
            setDesiredSize(LayoutSize.ZERO);
            return;
        }
        float maxW = context != null ? Math.min(maxWidth(), context.availableWidth()) : maxWidth();
        float maxH = context != null ? context.availableHeight() : Float.POSITIVE_INFINITY;
        content.measure(new LayoutContext(Math.max(0.0f, maxW - PAD_X * 2), maxH));
        LayoutSize childSize = content.desiredSize();
        setDesiredSize(
                resolveDesiredSize(
                        context,
                        childSize.width() + PAD_X * 2,
                        childSize.height() + PAD_Y * 2));
    }

    @Override
    public boolean showing() {
        return super.showing() && isAnchorVisibleInScrollViewports(anchor());
    }

    @Override
    public void arrangeInHost(RectView hostBounds) {
        super.arrangeInHost(hostBounds);
        rememberAnchorGeometry();
        syncContentBounds(true);
    }

    @Override
    public void tick(FrameContext frame) {
        super.tick(frame);
        // Tooltip.tick moves the tooltip on scroll/pointer moves without invoking arrangeInHost;
        // keep the child tree locked to the new tooltip surface bounds.
        syncContentBounds(false);
        parts.tick(frame);
    }

    @Override
    public List<Widget> children() {
        return parts.children();
    }

    @Override
    public void setUiContextInternal(UIContext context) {
        super.setUiContextInternal(context);
        parts.updateContext(context);
    }

    @Override
    protected boolean preparePaint(RenderContext context) {
        if (!showing()) {
            return false;
        }
        Widget anchorWidget = anchor();
        if (anchorWidget != null && parent() != null && hasAnchorMoved(anchorWidget.layoutBounds())) {
            arrangeInHost(parent().layoutBounds());
        }
        // The base pass may re-place the tooltip once the backend font is known.
        boolean paint = super.preparePaint(context);
        syncContentBounds(false);
        return paint;
    }

    @Override
    protected void paintContent(DrawScope draw) {
        // The widget tree replaces Tooltip's plain text.
    }

    @Override
    protected void paintChildren(DrawScope draw, boolean custom) {
        parts.renderChildren(draw.context());
    }

    private void syncContentBounds(boolean force) {
        RectView b = layoutBounds();
        if (b.width() <= 0.0f || b.height() <= 0.0f) {
            return;
        }
        if (!force
                && Float.compare(b.x(), lastContentBoundsX) == 0
                && Float.compare(b.y(), lastContentBoundsY) == 0
                && Float.compare(b.width(), lastContentBoundsW) == 0
                && Float.compare(b.height(), lastContentBoundsH) == 0) {
            return;
        }
        lastContentBoundsX = b.x();
        lastContentBoundsY = b.y();
        lastContentBoundsW = b.width();
        lastContentBoundsH = b.height();
        content.arrange(
                new MutableRect(
                        b.x() + PAD_X,
                        b.y() + PAD_Y,
                        Math.max(0.0f, b.width() - PAD_X * 2),
                        Math.max(0.0f, b.height() - PAD_Y * 2)));
    }

    private void rememberAnchorGeometry() {
        Widget anchorWidget = anchor();
        if (anchorWidget == null) {
            lastSeenAnchorX = Float.NaN;
            lastSeenAnchorY = Float.NaN;
            lastSeenAnchorW = Float.NaN;
            lastSeenAnchorH = Float.NaN;
            return;
        }
        RectView b = anchorWidget.layoutBounds();
        lastSeenAnchorX = b.x();
        lastSeenAnchorY = b.y();
        lastSeenAnchorW = b.width();
        lastSeenAnchorH = b.height();
    }

    private boolean hasAnchorMoved(RectView b) {
        return Float.compare(b.x(), lastSeenAnchorX) != 0
                || Float.compare(b.y(), lastSeenAnchorY) != 0
                || Float.compare(b.width(), lastSeenAnchorW) != 0
                || Float.compare(b.height(), lastSeenAnchorH) != 0;
    }

    @Override
    public void dispose() {
        if (onDispose != null) {
            onDispose.run();
        }
        parts.dispose();
        super.dispose();
    }
}
