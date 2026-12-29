package dev.sixik.sdmshop2.libs.shop.client.ui.root;

import dev.sixik.sdmshop2.libs.shop.client.SDMShopClient;
import dev.sixik.sdmshop2.libs.shop.client.cache.PersistentEditSession;
import dev.sixik.sdmshop2.libs.shop.client.cache.ShopClientCache;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopScreenController;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopUiScale;
import dev.sixik.sdmshop2.libs.shop.client.ui.modal.ShopUiScaleModal;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopScreenElement;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopUiContext;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopEditorScreen;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopEditorState;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopExistingSessionModal;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopStyles;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopItemWidget;
import dev.sixik.sdmshop2.utils.ShopUtils;
import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.api.layout.FlexDirection;
import dev.sixik.unigui.api.layout.Justify;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.widgets.containers.HBox;
import dev.sixik.unigui.widgets.containers.ChildContainer;
import dev.sixik.unigui.widgets.containers.VBox;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.unigui.widgets.feedback.Tooltip;
import dev.sixik.unigui.widgets.interaction.Button;
import dev.sixik.unigui.widgets.interaction.SearchField;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Top shop toolbar with brand title, search input, filter pills, and admin edit button.
 */
public class ShopToolPanel implements ShopScreenElement {
    /**
     * Actions and overlays of the owning window; null uses the compatibility facade.
     */
    private final ShopUiContext context;
    private final List<Tooltip> tooltips = new ArrayList<>();
    private @Nullable Button editBtn;
    private Button favBtn;
    private Button discountBtn;
    private Button affordableBtn;
    private Button scaleBtn;
    private Runnable scaleSubscription = () -> {};
    private Label offerCountLabel;
    private SearchField searchInput;
    private boolean favoritesActive = false;
    private boolean discountsActive = false;
    private boolean affordableActive = false;
    /**
     * Creates a standalone panel using the default window actions.
     */
    public ShopToolPanel() {
        this(null);
    }
    /**
     * Creates a panel for a specific window.
     *
     * @param context owning window, or null for legacy integration.
     */
    public ShopToolPanel(ShopUiContext context) {
        this.context = context;
    }

    private ShopUiContext context() {
        return context != null ? context : ShopScreenController.context();
    }

    @Override
    public Widget initWidget(ChildContainer root) {
        return initWidget(root, context());
    }

    @Override
    public Widget initWidget(ChildContainer root, ShopUiContext uiContext) {
        detachTooltips();
        this.favoritesActive = false;
        this.discountsActive = false;
        this.affordableActive = false;

        HBox toolbar = new HBox();
        ShopStyles.surface(
                toolbar, ShopTheme.BG_SURFACE, ShopTheme.BORDER_SUBTLE, ShopTheme.RADIUS_PANEL);
        toolbar.layout(
                style ->
                        style.flexDirection(FlexDirection.ROW)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.SPACE_BETWEEN)
                                .padding(8.0f, 4.0f)
                                .gap(10.0f)
                                .height(36.0f)
                                .flexNone());

        // --- Left: Brand title + optional Admin Edit ---
        HBox leftGroup = new HBox();
        leftGroup.layout(style -> style.alignItems(Align.CENTER).gap(8.0f).flexNone());

        HBox brandBadge = new HBox();
        brandBadge.layout(style -> style.alignItems(Align.CENTER).gap(7.0f).flexNone());

        // Логотип: золотая плашка с иконкой изумруда
        HBox logo = new HBox();
        ShopStyles.surface(logo, ShopTheme.GOLD_SUBTLE_BG, ShopTheme.GOLD_SOFT_BORDER, ShopTheme.RADIUS_BUTTON);
        logo.layout(
                style ->
                        style.fixed(24.0f, 24.0f)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.CENTER)
                                .flexNone());
        ShopItemWidget logoItem = new ShopItemWidget(new ItemStack(Items.EMERALD), 16.0f);
        logoItem.layout(style -> style.fixed(16.0f, 16.0f).flexNone());
        logo.addChild(logoItem);

        VBox titleStack = new VBox();
        titleStack.layout(style -> style.gap(1.0f).minWidth(92.0f).flexNone());
        Label shopTitle = new Label(I18n.get("shop.ui.header.title"));
        shopTitle.color().setArgb(ShopTheme.TEXT_GOLD);
        offerCountLabel = new Label(I18n.get("shop.ui.header.offers", "0"));
        offerCountLabel.color().setArgb(ShopTheme.TEXT_MUTED);
        titleStack.addChild(shopTitle);
        titleStack.addChild(offerCountLabel);

        brandBadge.addChild(logo);
        brandBadge.addChild(titleStack);
        leftGroup.addChild(brandBadge);

        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;
        boolean isAdmin = ShopUtils.isPlayerAdmin(player);

        if (isAdmin) {
            editBtn = createToolButton(I18n.get("shop.ui.tool_panel.button.edit"));
            editBtn.onClick(event -> handleEditToggle());
            leftGroup.addChild(editBtn);
        } else {
            editBtn = null;
        }

        // --- Center: Dark SearchField ---
        searchInput = new SearchField();
        ShopStyles.textInput(searchInput);
        searchInput.placeholder(I18n.get("shop.ui.tool_panel.search.placeholder"));
        searchInput.searchChangeDebounceSeconds(0.05f);
        searchInput.layout(
                style -> style.height(22.0f).minWidth(120.0f).maxWidth(320.0f).flexGrow(1.0f));
        searchInput.onSearchChanged(e -> uiContext.search(e.newQuery()));
        searchInput.onTextChanged(e -> uiContext.search(e.newText()));

        // --- Right: Filter Pills + Offer Counter ---
        HBox rightGroup = new HBox();
        rightGroup.layout(style -> style.alignItems(Align.CENTER).gap(4.0f).flexNone());

        favBtn = createFilterPill("★", ShopTheme.GOLD_PRIMARY, false);
        favBtn.onClick(event -> uiContext.toggleFavorites());
        attachTooltip(uiContext.overlay(), favBtn, I18n.get("shop.ui.tool_panel.filter.favorites"));

        discountBtn = createFilterPill("%", ShopTheme.DISCOUNT_BADGE, false);
        discountBtn.onClick(event -> uiContext.toggleDiscountsOnly());
        attachTooltip(
                uiContext.overlay(), discountBtn, I18n.get("shop.ui.tool_panel.filter.discounts"));

        affordableBtn = createFilterPill("✓", ShopTheme.SUCCESS, false);
        affordableBtn.onClick(event -> uiContext.toggleAffordableOnly());
        attachTooltip(
                uiContext.overlay(),
                affordableBtn,
                I18n.get("shop.ui.tool_panel.filter.affordable"));

        // Масштаб окна магазина поверх GUI Scale Minecraft; подпись показывает текущий множитель.
        scaleBtn = createToolButton(ShopUiScale.percent(ShopUiScale.get()));
        scaleBtn.textPadding(4.0f, 1.0f);
        scaleBtn.layout(style -> style.height(22.0f).minWidth(36.0f).flexNone());
        scaleBtn.onClick(event -> uiContext.openModal(new ShopUiScaleModal()));
        attachTooltip(uiContext.overlay(), scaleBtn, I18n.get("shop.ui.tool_panel.scale"));
        scaleSubscription.run();
        scaleSubscription = ShopUiScale.onChanged(() -> {
            if (scaleBtn != null) scaleBtn.text(ShopUiScale.percent(ShopUiScale.get()));
        });

        rightGroup.addChild(favBtn);
        rightGroup.addChild(discountBtn);
        rightGroup.addChild(affordableBtn);
        rightGroup.addChild(scaleBtn);

        toolbar.addChild(leftGroup);
        toolbar.addChild(searchInput);
        toolbar.addChild(rightGroup);

        root.addChild(toolbar);
        return toolbar;
    }

    public @Nullable Button getEditBtn() {
        return editBtn;
    }

    private void handleEditToggle() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;
        if (!ShopUtils.isPlayerAdmin(player)) {
            return;
        }
        PersistentEditSession saved = ShopClientCache.getEditSession();
        if (saved != null
                && saved.shopId() != null
                && SDMShopClient.Shop != null
                && !saved.shopId().equals(SDMShopClient.Shop.getId())) {
            context().openModal(new ShopExistingSessionModal(saved, SDMShopClient.Shop.getId()));
        } else {
            ShopEditorState.get().startEditor(false);
            ShopEditorScreen.open();
        }
    }

    public boolean isFavoritesActive() {
        return favoritesActive;
    }

    public void setFavoritesActive(boolean active) {
        this.favoritesActive = active;
        if (favBtn != null) {
            ShopStyles.togglePill(favBtn, active, ShopTheme.GOLD_PRIMARY);
        }
    }

    public boolean isDiscountsActive() {
        return discountsActive;
    }

    public void setDiscountsActive(boolean active) {
        this.discountsActive = active;
        if (discountBtn != null) {
            ShopStyles.togglePill(discountBtn, active, ShopTheme.DISCOUNT_BADGE);
        }
    }

    public boolean isAffordableActive() {
        return affordableActive;
    }

    public void setAffordableActive(boolean active) {
        this.affordableActive = active;
        if (affordableBtn != null) {
            ShopStyles.togglePill(affordableBtn, active, ShopTheme.SUCCESS);
        }
    }

    /**
     * Updates the visible catalog counter pill.
     */
    public void updateOfferCount(int filtered, int total) {
        if (offerCountLabel == null) return;
        String text =
                filtered == total
                        ? I18n.get("shop.ui.header.offers", String.valueOf(total))
                        : I18n.get(
                        "shop.ui.header.offers_filtered",
                        String.valueOf(filtered),
                        String.valueOf(total));
        offerCountLabel.text(text);
        offerCountLabel.color().setArgb(filtered == total ? ShopTheme.TEXT_MUTED : ShopTheme.TEXT_GOLD);
    }

    /**
     * Clears the search field and switches the narrowing filter pills off.
     */
    public void resetFilters() {
        if (searchInput != null) searchInput.clear();
        setDiscountsActive(false);
        setAffordableActive(false);
    }

    private Button createToolButton(String text) {
        Button btn = new Button(text);
        ShopStyles.button(btn);
        btn.textColor().setArgb(ShopTheme.TEXT_SECONDARY);
        btn.textPadding(8.0f, 1.0f);
        btn.layout(style -> style.height(22.0f).flexNone());
        return btn;
    }

    private Button createFilterPill(String label, int accentArgb, boolean active) {
        Button btn = new Button(label);
        ShopStyles.togglePill(btn, active, accentArgb);
        btn.textPadding(0.0f, 0.0f);
        btn.layout(style -> style.fixed(24.0f, 22.0f).flexNone());
        return btn;
    }

    private void attachTooltip(@Nullable OverlayLayer layer, Widget anchor, String text) {
        if (layer == null || text == null || text.isBlank()) return;
        Tooltip tooltip = new Tooltip(anchor, text);
        tooltips.add(tooltip);
        layer.addOverlay(tooltip);
    }

    private void detachTooltips() {
        OverlayLayer layer = context().overlay();
        for (Tooltip tip : tooltips) {
            if (layer != null) layer.removeOverlay(tip);
            tip.dispose();
        }
        tooltips.clear();
    }

    @Override
    public void dispose() {
        scaleSubscription.run();
        scaleSubscription = () -> {};
        detachTooltips();
    }

    @Override
    public int priority() {
        return -1;
    }
}
