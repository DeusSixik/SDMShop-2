package dev.sixik.sdmshop2.libs.shop.client.ui;

import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopScreenElement;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopUiContext;
import dev.sixik.sdmshop2.libs.shop.client.ui.root.ShopRootPanel;
import dev.sixik.sdmshop2.libs.shop.client.ui.root.ShopToolPanel;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopStyles;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.unigui.api.input.ClipboardService;
import dev.sixik.unigui.api.screen.UniScreen;
import dev.sixik.unigui.impl.core.DefaultUIContext;
import net.minecraft.client.Minecraft;
import dev.sixik.unigui.widgets.containers.VBox;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * One shop window with its own widgets, filters, overlays and lifecycle.
 */
public final class ShopScreen implements ShopUiContext, AutoCloseable {
    /**
     * Catalog belonging to this window.
     */
    private final ShopRootPanel rootPanel = new ShopRootPanel(this);

    /**
     * Toolbar belonging to this window.
     */
    private final ShopToolPanel toolPanel = new ShopToolPanel(this);

    /**
     * Contributions in mounting order.
     */
    private final List<ShopScreenElement> elements = new ArrayList<>();

    /**
     * Root overlay while mounted.
     */
    private @Nullable OverlayLayer overlay;

    /**
     * Lazily initialized backend screen.
     */
    private @Nullable UniScreen screen;

    /**
     * Prevents reusing disposed widgets.
     */
    private boolean disposed;

    /**
     * Creates a window containing the standard toolbar and catalog.
     */
    public ShopScreen() {
        this(List.of());
    }

    /**
     * Creates fresh contributions for this window.
     *
     * @param factories contribution factories in registration order.
     */
    private ShopScreen(List<Function<ShopUiContext, ShopScreenElement>> factories) {
        elements.add(toolPanel);
        elements.add(rootPanel);
        for (Function<ShopUiContext, ShopScreenElement> factory : factories) {
            elements.add(Objects.requireNonNull(factory.apply(this), "element"));
        }
        elements.sort(Comparator.comparingInt(ShopScreenElement::priority));
    }

    /**
     * @return a builder for independent windows with contributed elements.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * @return catalog belonging to this window.
     */
    public ShopRootPanel rootPanel() {
        return rootPanel;
    }

    /**
     * @return toolbar belonging to this window.
     */
    public ShopToolPanel toolPanel() {
        return toolPanel;
    }

    /**
     * Mounts the widget tree once without opening a backend GUI.
     *
     * @return backend screen description.
     * @throws IllegalStateException if this window was disposed.
     */
    public UniScreen createScreen() {
        if (disposed) throw new IllegalStateException("Shop screen has been disposed");
        if (screen == null) {
            VBox backdrop = new VBox();
            backdrop.themeEnabled(false);
            backdrop.boxVisualEnabled(true);
            backdrop.backgroundVisible(true);
            backdrop.background().setArgb(ShopTheme.BG_SCREEN);
            backdrop.borderVisible(false);
            backdrop.layout(style -> style.fill().padding(8.0f));

            ShellBox shell = new ShellBox();
            ShopStyles.surface(
                    shell, ShopTheme.BG_SHELL, ShopTheme.BORDER_SUBTLE, ShopTheme.RADIUS_MODAL);
            shell.layout(style -> style.fill().padding(7.0f).gap(7.0f));
            backdrop.addChild(shell);

            overlay = new OverlayLayer(backdrop);
            overlay.modalScrimColor().setArgb(0xB805070B);
            try {
                for (ShopScreenElement element : elements) element.initWidget(shell, this);
                toolPanel.updateOfferCount(rootPanel.getFilteredOfferCount(), rootPanel.getTotalOfferCount());
                screen = new UniScreen("SDMShop", overlay, createUiContext())
                        .scaleWithGameGui(true)
                        .onClose(this::close);
            } catch (RuntimeException | Error failure) {
                try {
                    close();
                } catch (RuntimeException cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
                throw failure;
            }
        }
        return screen;
    }

    /**
     * Контекст окна: масштаб = GUI Scale Minecraft × пользовательский множитель {@link ShopUiScale}.
     * Буфер обмена задаётся явно: без своего контекста его подставлял бэкенд UniGui.
     */
    private static DefaultUIContext createUiContext() {
        ClipboardService clipboard = new ClipboardService() {
            @Override
            public String getText() {
                Minecraft minecraft = Minecraft.getInstance();
                return minecraft == null ? "" : minecraft.keyboardHandler.getClipboard();
            }

            @Override
            public void setText(String text) {
                Minecraft minecraft = Minecraft.getInstance();
                if (minecraft != null) minecraft.keyboardHandler.setClipboard(text == null ? "" : text);
            }
        };
        DefaultUIContext context = new DefaultUIContext(clipboard);
        context.scaleProvider(ShopUiScale.provider());
        return context;
    }

    /**
     * Opens this window through the installed UniGUI backend.
     */
    public void open() {
        createScreen().openGui();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public @Nullable OverlayLayer overlay() {
        return overlay;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void search(String query) {
        rootPanel.setSearchQuery(query);
        toolPanel.updateOfferCount(rootPanel.getFilteredOfferCount(), rootPanel.getTotalOfferCount());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void toggleFavorites() {
        toolPanel.setFavoritesActive(rootPanel.toggleFavoritesFirst());
        toolPanel.updateOfferCount(rootPanel.getFilteredOfferCount(), rootPanel.getTotalOfferCount());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean toggleDiscountsOnly() {
        boolean active = rootPanel.toggleDiscountsOnly();
        toolPanel.setDiscountsActive(active);
        toolPanel.updateOfferCount(rootPanel.getFilteredOfferCount(), rootPanel.getTotalOfferCount());
        return active;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean toggleAffordableOnly() {
        boolean active = rootPanel.toggleAffordableOnly();
        toolPanel.setAffordableActive(active);
        toolPanel.updateOfferCount(rootPanel.getFilteredOfferCount(), rootPanel.getTotalOfferCount());
        return active;
    }

    /**
     * Clears the search query and narrowing filters in both the toolbar and the catalog, keeping
     * the selected category.
     */
    public void resetFilters() {
        toolPanel.resetFilters();
        rootPanel.clearFilters();
        toolPanel.updateOfferCount(rootPanel.getFilteredOfferCount(), rootPanel.getTotalOfferCount());
    }

    /**
     * Synchronizes the toolbar offer count after external catalog refreshes.
     */
    public void syncOfferCount() {
        toolPanel.updateOfferCount(rootPanel.getFilteredOfferCount(), rootPanel.getTotalOfferCount());
    }

    /**
     * Releases this tree once; invoked when the backend closes its GUI.
     */
    @Override
    public void close() {
        if (disposed) return;
        disposed = true;
        RuntimeException failure = null;
        for (int i = elements.size() - 1; i >= 0; i--) {
            try {
                elements.get(i).dispose();
            } catch (RuntimeException ex) {
                if (failure == null) failure = ex;
                else failure.addSuppressed(ex);
            }
        }
        if (overlay != null) {
            try {
                overlay.dispose();
            } catch (RuntimeException ex) {
                if (failure == null) failure = ex;
                else failure.addSuppressed(ex);
            }
        }
        overlay = null;
        screen = null;
        if (failure != null) throw failure;
    }

    /**
     * Window shell with a soft drop shadow separating it from the world behind.
     */
    private static final class ShellBox extends dev.sixik.unigui.widgets.containers.LinearBox {
        ShellBox() {
            super(dev.sixik.unigui.widgets.core.Orientation.VERTICAL);
        }

        @Override
        protected void renderSurface(dev.sixik.unigui.api.render.RenderContext context) {
            dev.sixik.unigui.api.math.RectView b = layoutBounds();
            dev.sixik.unigui.api.render.DrawScope draw =
                    new dev.sixik.unigui.api.render.DrawScope(context, transform(), b);
            dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopEffects.shadow(
                    draw, b.x(), b.y(), b.width(), b.height(), radius(), 0x99000000, 6.0f, 2.0f);
            super.renderSurface(context);
            dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopEffects.topHighlight(
                    draw, b.x(), b.y(), b.width(), radius(), ShopTheme.HIGHLIGHT_TOP);
        }
    }

    /**
     * Reusable configuration that creates independent contributions per window.
     */
    public static final class Builder {
        /**
         * Factories in registration order.
         */
        private final List<Function<ShopUiContext, ShopScreenElement>> factories =
                new ArrayList<>();

        /**
         * Creates an empty contribution list.
         */
        private Builder() {
        }

        /**
         * Registers an element factory.
         *
         * @param factory factory receiving the owning window's context.
         * @return this builder.
         * @throws NullPointerException if factory is null.
         */
        public Builder element(Function<ShopUiContext, ShopScreenElement> factory) {
            factories.add(Objects.requireNonNull(factory, "factory"));
            return this;
        }

        /**
         * @return a fresh unmounted window.
         */
        public ShopScreen build() {
            return new ShopScreen(List.copyOf(factories));
        }
    }
}
