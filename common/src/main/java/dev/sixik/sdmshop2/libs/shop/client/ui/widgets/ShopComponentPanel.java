package dev.sixik.sdmshop2.libs.shop.client.ui.widgets;

import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopRenderElement;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopStyles;
import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.api.layout.AlignContent;
import dev.sixik.unigui.api.layout.Justify;
import dev.sixik.unigui.api.layout.Overflow;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.widgets.containers.HBox;
import dev.sixik.unigui.widgets.containers.LinearBox;
import dev.sixik.unigui.widgets.containers.PanelWidget;
import dev.sixik.unigui.widgets.containers.ScrollView;
import dev.sixik.unigui.widgets.containers.WrapPanel;
import dev.sixik.unigui.widgets.core.Orientation;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Mounts arbitrary component widgets without interpreting their type, data or visual layout.
 * Automatically adapts between single-item showcase, small horizontal rows, and multi-row wrapped
 * grids for bundles with 4+ components.
 */
public final class ShopComponentPanel extends LinearBox {
    /** Prevents repeated container disposal from disposing add-on widgets twice. */
    private boolean disposed;

    /** Content host (HBox for 1-3 elements, WrapPanel for 4+ bundle elements). */
    private final PanelWidget content;

    /** Badges mounted below the products and above the separator. */
    private final WrapPanel badges = new WrapPanel().spacing(3).lineSpacing(3);

    /** Number of non-badge component widgets mounted in this panel. */
    private final int contentCount;

    /**
     * Creates a fresh widget for every visible element in encounter order.
     *
     * @param elements component factories; null widgets are skipped.
     */
    public ShopComponentPanel(List<ShopRenderElement> elements) {
        this(elements, null);
    }

    /**
     * Mounts content horizontally or wrapped and routes component-owned badges to the requested area.
     *
     * @param elements component factories; null widgets are skipped.
     * @param badgeHost separator area, or null to display badges above this panel's content.
     */
    public ShopComponentPanel(List<ShopRenderElement> elements, @Nullable PanelWidget badgeHost) {
        this(elements, badgeHost, 0);
    }

    /**
     * Creates a component view with an optional fixed-height adaptive viewport.
     *
     * @param elements factories creating fresh component widgets.
     * @param badgeHost separate badge row, or null to include badges in this panel.
     * @param viewportHeight viewport height in logical pixels; zero uses natural content size.
     */
    public ShopComponentPanel(
            List<ShopRenderElement> elements,
            @Nullable PanelWidget badgeHost,
            float viewportHeight) {
        super(Orientation.VERTICAL);
        themeEnabled(false);
        boxVisualEnabled(false);
        layout(style -> style.flexNone().minWidth(0).gap(4));
        badges.layout(
                style -> style.widthPercent(100).minWidth(0).flexNone().alignItems(Align.CENTER));

        List<Widget> builtContent = new ArrayList<>();
        try {
            for (ShopRenderElement element : elements) {
                Widget widget = element.createRender();
                if (widget == null) continue;
                if (widget.parent() != null)
                    throw new IllegalStateException(
                            "createRender must return a fresh, unparented widget");
                if (widget instanceof ShopBadge) {
                    badges.addChild(widget);
                } else {
                    builtContent.add(widget);
                }
            }
            this.contentCount = builtContent.size();

            boolean useWrapGrid = builtContent.size() >= 4;
            if (useWrapGrid) {
                WrapPanel wrap = new WrapPanel().spacing(3.0f).lineSpacing(3.0f);
                wrap.layout(
                        style -> {
                            style.widthPercent(100.0f)
                                    .minWidth(0.0f)
                                    .flexNone()
                                    .alignItems(Align.CENTER)
                                    .justifyContent(Justify.CENTER);
                            if (viewportHeight > 0) {
                                style.alignContent(AlignContent.CENTER);
                            }
                        });
                this.content = wrap;
            } else {
                HBox row = new HBox();
                row.layout(
                        style -> {
                            style.flexNone()
                                    .alignItems(Align.CENTER)
                                    .justifyContent(Justify.CENTER)
                                    .gap(viewportHeight > 0 ? 5.0f : 4.0f);
                            if (viewportHeight > 0) {
                                style.minHeight(viewportHeight).widthPercent(100.0f);
                            }
                        });
                this.content = row;
            }

            if (viewportHeight > 0) {
                adaptViewportWidgetSizes(builtContent);
            }

            for (Widget widget : builtContent) {
                content.addChild(widget);
            }

            content.applyQueuedMutations();
            badges.applyQueuedMutations();

            if (!badges.children().isEmpty()) {
                if (badgeHost != null) badgeHost.addChild(badges);
                else addChild(badges);
            }

            if (viewportHeight > 0) {
                ScrollView viewport =
                        ShopStyles.scrollView(
                                new ScrollView(content).scrollStep(18.0f), 3.0f);
                viewport.layout(
                        style -> {
                            style.widthPercent(100)
                                    .height(viewportHeight)
                                    .minWidth(0)
                                    .flexNone();
                            if (useWrapGrid) {
                                style.overflowX(Overflow.HIDDEN).overflowY(Overflow.AUTO);
                            } else {
                                style.overflowX(Overflow.AUTO).overflowY(Overflow.HIDDEN);
                            }
                        });
                addChild(viewport);
            } else if (!content.children().isEmpty()) {
                addChild(content);
            }
            applyQueuedMutations();
        } catch (RuntimeException | Error failure) {
            for (Widget widget : builtContent) {
                try {
                    if (widget.parent() == null) widget.dispose();
                } catch (RuntimeException cleanup) {
                    failure.addSuppressed(cleanup);
                }
            }
            try {
                dispose();
            } catch (RuntimeException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
    }

    /**
     * Scales default item slots to match single-item hero, small row, or 2-row bundle layouts inside
     * fixed-height catalog cards without affecting custom add-on widgets.
     */
    private static void adaptViewportWidgetSizes(List<Widget> widgets) {
        int count = widgets.size();
        if (count == 1 && widgets.get(0) instanceof ShopItemWidget item) {
            if (Math.abs(item.size() - 28.0f) < 0.5f) {
                item.size(32.0f).asSlot(42.0f, 42.0f);
            }
        } else if (count >= 4) {
            for (Widget w : widgets) {
                if (w instanceof ShopItemWidget item && Math.abs(item.size() - 28.0f) < 0.5f) {
                    item.size(18.0f).asSlot(26.0f, 26.0f);
                }
            }
        }
    }

    /**
     * @return number of non-badge content widgets mounted in this panel.
     */
    public int getContentCount() {
        return contentCount;
    }

    /**
     * Attaches nested item tooltips to the actual owning surface.
     *
     * @param owner overlay, or null to detach tooltips.
     */
    public void attachTooltips(@Nullable OverlayLayer owner) {
        visit(this, owner);
        visit(content, owner);
        visit(badges, owner);
    }

    /**
     * Walks a complete widget tree, including queued children created by add-ons.
     *
     * @param widget subtree root.
     * @param owner tooltip overlay, or null to detach.
     */
    private static void visit(Widget widget, @Nullable OverlayLayer owner) {
        if (widget instanceof PanelWidget panel) panel.applyQueuedMutations();
        if (widget instanceof ShopItemWidget item) {
            if (owner == null) item.detachTooltip(null);
            else item.attachTooltip(owner);
        }
        for (Widget child : widget.children()) visit(child, owner);
    }

    /** Detaches nested tooltips and disposes every component-owned widget. */
    @Override
    public void dispose() {
        if (disposed) return;
        disposed = true;
        attachTooltips(null);
        if (content != null) content.dispose();
        badges.dispose();
        super.dispose();
    }
}
