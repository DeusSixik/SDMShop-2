package dev.sixik.sdmshop2.libs.shop.client.ui.root;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.cache.ShopClientCache;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopCatalogItem;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferView;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopPurchasePolicy;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopRenderElement;
import dev.sixik.sdmshop2.libs.shop.client.ui.assets.ShopIcons;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopEditorScreen;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopEditorState;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopEffects;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopStyles;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopBadge;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopComponentPanel;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopContentButton;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopPrimaryButton;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopRenderWidgets;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopWidgetTooltip;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.limiter.ShopLimiters;
import dev.sixik.sdmshop2.libs.shop.network.ShopNetworkManager;
import dev.sixik.unigui.api.animation.AnimationEasing;
import dev.sixik.unigui.api.animation.TransitionSpec;
import dev.sixik.unigui.api.core.FrameContext;
import dev.sixik.unigui.api.core.InvalidationFlags;
import dev.sixik.unigui.api.event.EventPhase;
import dev.sixik.unigui.api.event.PointerEnteredEvent;
import dev.sixik.unigui.api.event.PointerExitedEvent;
import dev.sixik.unigui.api.event.PointerPressedEvent;
import dev.sixik.unigui.api.event.PointerReleasedEvent;
import dev.sixik.unigui.api.input.MouseCursor;
import dev.sixik.unigui.api.input.PointerButton;
import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.api.layout.Alignment;
import dev.sixik.unigui.api.layout.Justify;
import dev.sixik.unigui.api.layout.Overflow;
import dev.sixik.unigui.api.math.RectView;
import dev.sixik.unigui.api.render.DrawScope;
import dev.sixik.unigui.api.render.RenderContext;
import dev.sixik.unigui.api.widget.Visibility;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.widgets.containers.Box;
import dev.sixik.unigui.widgets.containers.HBox;
import dev.sixik.unigui.widgets.containers.LinearBox;
import dev.sixik.unigui.widgets.containers.ScrollView;
import dev.sixik.unigui.widgets.containers.VBox;
import dev.sixik.unigui.widgets.core.Orientation;
import dev.sixik.unigui.widgets.display.ImageView;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.display.Separator;
import dev.sixik.unigui.widgets.feedback.ContextMenu;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.unigui.widgets.feedback.Tooltip;
import dev.sixik.unigui.widgets.interaction.Button;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;

/**
 * Catalog card owning a fresh component widget tree, adaptive multi-item bundle viewport, promo
 * pricing display, favorite action, and payment-group selection.
 */
public class ShopCatalogElement extends LinearBox implements ShopOfferView {
    /** Fixed product viewport height in logical UI pixels (fits 2 rows of bundle slots cleanly). */
    public static final float PRODUCT_VIEWPORT_HEIGHT = 60.0f;

    private final @Nullable ShopOffer offer;
    private final @Nullable UUID offerUuid;
    private final String title;

    /** Component-driven presentation shared as factories, never as widget instances. */
    private final ShopCatalogItem presentation;

    private ShopComponentPanel componentPanel;
    private VBox separatorRow;
    private @Nullable Widget dynamicPromoBadge;
    private final List<ShopComponentPanel> costPanels = new ArrayList<>();
    private final List<CostGroup> costGroups;
    private final Map<String, Map<CostComponent, Double>> serverPricesByGroup = new HashMap<>();

    private boolean favorite;
    private boolean selected = false;
    private boolean showFavorite = true;
    private Button favoriteButton;
    private ImageView favoriteIcon;
    private @Nullable Consumer<ShopCatalogElement> onOpenPurchase;

    /** Actual overlay hosting the component tree's nested item tooltips and switcher hints. */
    private @Nullable OverlayLayer tooltipOverlay;

    private @Nullable ShopWidgetTooltip paymentTooltip;
    private final List<ShopComponentPanel> paymentTooltipPanels = new ArrayList<>();
    private final List<Tooltip> headerTooltips = new ArrayList<>();

    private int activeCostGroupIndex = 0;
    private HBox pricesBox;

    private float lastClickRootX = -1.0f;
    private float lastClickRootY = -1.0f;
    private boolean cardPressed = false;
    private boolean hovered = false;
    private ShopPrimaryButton buyBtn;

    /** Price chip of the active payment group; tinted when the player cannot pay. */
    private @Nullable HBox currentPricePanel;

    /** Animated hover amount in [0, 1] driving shadow depth and the golden glow. */
    private float hoverAmount = 0.0f;

    public ShopCatalogElement(
            ShopOffer offer, @Nullable Consumer<ShopCatalogElement> onOpenPurchase) {
        this(
                new ShopCatalogItem(offer),
                ShopClientCache.isFavorite(offer.getUUID()),
                onOpenPurchase);
    }

    public ShopCatalogElement(ShopOffer offer) {
        this(offer, elem -> ShopNetworkManager.purchaseOffer(offer, "", 1));
    }

    public ShopCatalogElement(
            String title,
            ItemStack itemStack,
            List<CostEntry> costs,
            boolean favorite,
            @Nullable Runnable onBuy) {
        this(title, itemStack, costs, favorite, onBuy != null ? elem -> onBuy.run() : null);
    }

    public ShopCatalogElement(
            String title,
            ItemStack itemStack,
            List<CostEntry> costs,
            boolean favorite,
            @Nullable Consumer<ShopCatalogElement> onOpenPurchase) {
        this(
                null,
                null,
                title,
                List.of(itemStack),
                List.of(new CostGroup("", costs)),
                0.0,
                favorite,
                onOpenPurchase);
    }

    public ShopCatalogElement(
            String title,
            List<ItemStack> rewards,
            List<CostGroup> costGroups,
            double discountPercent,
            boolean favorite,
            @Nullable Consumer<ShopCatalogElement> onOpenPurchase) {
        this(null, null, title, rewards, costGroups, discountPercent, favorite, onOpenPurchase);
    }

    public ShopCatalogElement(
            @Nullable UUID offerUuid,
            String title,
            List<ItemStack> rewards,
            List<CostGroup> costGroups,
            double discountPercent,
            boolean favorite,
            @Nullable Consumer<ShopCatalogElement> onOpenPurchase) {
        this(
                null,
                offerUuid,
                title,
                rewards,
                costGroups,
                discountPercent,
                favorite,
                onOpenPurchase);
    }

    private ShopCatalogElement(
            @Nullable ShopOffer offer,
            @Nullable UUID offerUuid,
            String title,
            List<ItemStack> rewards,
            List<CostGroup> costGroups,
            double discountPercent,
            boolean favorite,
            @Nullable Consumer<ShopCatalogElement> onOpenPurchase) {
        this(
                new ShopCatalogItem(offerUuid, "ALL", title, rewards, costGroups, discountPercent),
                favorite,
                onOpenPurchase);
    }

    /**
     * Creates a card from component factories without restricting the rendered widget types.
     *
     * @param presentation offer presentation containing component factories and payment groups.
     * @param favorite initial favorite state.
     * @param onOpenPurchase purchase or selection action; null disables the action.
     */
    public ShopCatalogElement(
            ShopCatalogItem presentation,
            boolean favorite,
            @Nullable Consumer<ShopCatalogElement> onOpenPurchase) {
        super(Orientation.VERTICAL);
        this.presentation = presentation;
        this.offer = presentation.offer;
        this.offerUuid = presentation.uuid;
        this.title = presentation.title;
        this.costGroups = presentation.costGroups;
        this.favorite = favorite;
        this.onOpenPurchase = onOpenPurchase;

        ShopStyles.surface(
                this, ShopTheme.BG_CARD, ShopTheme.BORDER_SUBTLE, ShopTheme.RADIUS_CARD);
        spacing(5.0f);
        layout(style -> style.minHeight(124.0f).flexNone().padding(8.0f, 8.0f));
        mouseCursor(MouseCursor.POINTER);

        on(
                PointerEnteredEvent.TYPE,
                event -> {
                    hovered = true;
                    applyCardChrome();
                });
        on(
                PointerPressedEvent.TYPE,
                event -> {
                    if (event.phase() == EventPhase.CAPTURE) return;
                    if (event.button() == PointerButton.PRIMARY) {
                        cardPressed = true;
                    }
                });
        on(
                PointerReleasedEvent.TYPE,
                event -> {
                    if (event.phase() == EventPhase.CAPTURE) return;
                    if (event.button() != PointerButton.PRIMARY) return;
                    if (!cardPressed) return;
                    cardPressed = false;
                    if (event.isCancelled()) return;
                    if (ShopEditorState.get().isEditorMode()) {
                        if (offer != null) {
                            ShopEditorState.get().selectTarget(offer);
                        }
                    } else if (onOpenPurchase != null && !isInteractiveControl(event.target())) {
                        onOpenPurchase.accept(this);
                    }
                });
        on(
                PointerExitedEvent.TYPE,
                event -> {
                    cardPressed = false;
                    hovered = false;
                    applyCardChrome();
                });
        initChildren();
    }

    private boolean isInteractiveControl(@Nullable Widget target) {
        Widget cur = target;
        while (cur != null && cur != this) {
            if (cur instanceof Button) return true;
            cur = cur.parent();
        }
        return false;
    }

    private void initChildren() {
        // --- 1. Шапка (Заголовок / Статус-пилюли / Звезда) ---
        HBox header = new HBox();
        header.layout(
                style ->
                        style.minHeight(15.0f)
                                .gap(4.0f)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.SPACE_BETWEEN)
                                .flexNone());

        Label titleLabel = new Label(title);
        titleLabel.color().setArgb(ShopTheme.TEXT_PRIMARY);
        titleLabel.textAlignment(Alignment.START);
        titleLabel.layout(style -> style.minWidth(0.0f).flexGrow(1.0f).flexShrink(1.0f));
        header.addChild(titleLabel);

        HBox headerMeta = new HBox();
        headerMeta.layout(style -> style.alignItems(Align.CENTER).gap(3.0f).flexNone());

        separatorRow = new VBox();
        separatorRow.layout(
                style ->
                        style.widthPercent(100)
                                .minWidth(0)
                                .minHeight(16.0f)
                                .gap(3)
                                .margin(1, 0)
                                .flexNone());
        Separator separator = new Separator();
        separator.orientation(Orientation.HORIZONTAL);
        separator.thickness(1);
        separator.color().setArgb(ShopTheme.BORDER_SEPARATOR);
        separator.layout(
                style -> style.widthPercent(100).height(1).verticalAlignment(Alignment.CENTER));

        componentPanel =
                new ShopComponentPanel(
                        presentation.getRenderElements(), separatorRow, PRODUCT_VIEWPORT_HEIGHT);
        separatorRow.addChild(separator);
        componentPanel.layout(style -> style.widthPercent(100).minWidth(0));

        // Пилюля лимита и кулдауна (если есть)
        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;
        ShopLimiters.LimitSnapshot limitSnap = ShopLimiters.getSnapshot(offer, player);
        if (limitSnap.isLimited()) {
            int avail = limitSnap.getAvailable();
            int cap = limitSnap.getCapacity();
            int bg = avail <= 0 ? ShopTheme.DANGER_BG : ShopTheme.BG_PILL;
            int border = avail <= 0 ? ShopTheme.DANGER : ShopTheme.BORDER_SLOT;
            int fg = avail <= 0 ? ShopTheme.DANGER : ShopTheme.TEXT_SECONDARY;
            headerMeta.addChild(createHeaderPill(avail + "/" + cap, bg, border, fg));
        }
        long cdMs = ShopOfferPresentation.resolveRemainingCooldownMs(offer, player);
        if (cdMs > 0) {
            headerMeta.addChild(
                    createHeaderPill(
                            ShopOfferPresentation.formatDuration(cdMs),
                            ShopTheme.SURGE_BG,
                            ShopTheme.SURGE_BADGE,
                            ShopTheme.TEXT_GOLD));
        }

        // Кнопка избранного
        favoriteButton = new Button("");
        favoriteButton.themeEnabled(false);
        favoriteButton.mouseCursor(MouseCursor.POINTER);
        favoriteButton.boxVisualEnabled(false);
        favoriteButton.backgroundVisible(false);
        favoriteButton.borderVisible(false);
        favoriteButton.focusRingVisible(false);
        favoriteButton.textPadding(0.0f, 0.0f);
        favoriteButton.layout(style -> style.fixed(12.0f, 12.0f).flexNone());
        favoriteIcon = new ImageView(favorite ? ShopIcons.STAR_FULL : ShopIcons.STAR_EMPTY);
        favoriteIcon.layout(style -> style.fixed(12.0f, 12.0f));
        favoriteIcon.enabled(false);
        favoriteButton.addChild(favoriteIcon);
        favoriteButton.onClick(
                event -> {
                    UUID id = getOfferUuid();
                    if (id != null) {
                        boolean newFav = ShopClientCache.toggleFavorite(id);
                        setFavorite(newFav);
                    } else {
                        setFavorite(!this.favorite);
                    }
                });
        if (!showFavorite || ShopEditorState.get().isEditorMode()) {
            favoriteButton.visibility(Visibility.HIDDEN);
        }
        headerMeta.addChild(favoriteButton);
        header.addChild(headerMeta);

        // --- 2. Витрина наград (утопленная область) ---
        Box showcaseWell = new ShowcaseWell();
        ShopStyles.surface(
                showcaseWell, ShopTheme.BG_SLOT, ShopTheme.BORDER_SEPARATOR, ShopTheme.RADIUS_SLOT);
        showcaseWell.layout(style -> style.widthPercent(100.0f).minWidth(0.0f).padding(3.0f).flexNone());
        showcaseWell.addChild(componentPanel);
        if (componentPanel.getContentCount() == 0) {
            showcaseWell.visibility(Visibility.COLLAPSED);
        }

        // --- 4. Подвал (Цены, переключатель оплаты и кнопка покупки) ---
        HBox footer = new HBox();
        footer.layout(
                style ->
                        style.minHeight(24.0f)
                                .minWidth(0.0f)
                                .gap(4.0f)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.SPACE_BETWEEN)
                                .flexNone());

        pricesBox = new HBox();
        pricesBox.layout(
                style -> style.alignItems(Align.CENTER).gap(3.0f).minWidth(0.0f).flexGrow(1.0f));

        buyBtn =
                new ShopPrimaryButton(
                        Component.translatable("shop.ui.offer_element.button.buy").getString());
        buyBtn.textPadding(10.0f, 2.0f);
        buyBtn.layout(style -> style.minHeight(19.0f).minWidth(44.0f).flexNone());
        buyBtn.onClick(
                event -> {
                    if (ShopEditorState.get().isEditorMode()) {
                        if (offer != null) {
                            ShopEditorState.get().selectTarget(offer);
                        }
                        return;
                    }
                    if (onOpenPurchase != null) {
                        onOpenPurchase.accept(this);
                    }
                });

        // Строгий порядок детей карточки: 0=header, 1=showcaseWell, 2=separatorRow, 3=footer
        addChild(header);
        addChild(showcaseWell);
        addChild(separatorRow);
        footer.addChild(pricesBox);
        footer.addChild(buyBtn);
        addChild(footer);

        refreshPrices();
    }

    private static HBox createHeaderPill(String text, int bgArgb, int borderArgb, int textArgb) {
        HBox pill = new HBox();
        ShopStyles.surface(pill, bgArgb, borderArgb, ShopTheme.RADIUS_PILL);
        pill.layout(
                style ->
                        style.height(13.0f)
                                .padding(5.0f, 0.0f)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.CENTER)
                                .flexNone());
        Label lbl = new Label(text);
        lbl.color().setArgb(textArgb);
        pill.addChild(lbl);
        return pill;
    }

    /** Releases tooltips and the payment menu owned by this card. */
    @Override
    public void dispose() {
        detachTooltips(tooltipOverlay);
        componentPanel.dispose();
        for (ShopComponentPanel panel : costPanels) panel.dispose();
        super.dispose();
    }

    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
        applyCardChrome();
    }

    /** Applies the card surface for the current selected/hovered state. */
    private void applyCardChrome() {
        int bg;
        int border;
        if (selected) {
            bg = ShopTheme.BG_CARD_HOVER;
            border = ShopTheme.GOLD_PRIMARY;
            borderWidth(ShopTheme.BORDER_WIDTH_ACCENT);
        } else if (hovered) {
            bg = ShopTheme.BG_CARD_HOVER;
            border = ShopTheme.BORDER_CARD_HOVER;
            borderWidth(ShopTheme.BORDER_WIDTH_THIN);
        } else {
            bg = ShopTheme.BG_CARD;
            border = ShopTheme.BORDER_SUBTLE;
            borderWidth(ShopTheme.BORDER_WIDTH_THIN);
        }
        TransitionSpec spec = TransitionSpec.of(ShopTheme.ANIM_FAST, AnimationEasing.EASE_OUT);
        animateBackgroundColor(ShopTheme.color(bg), spec);
        animateBorderColor(ShopTheme.color(border), spec);
    }

    /**
     * Plays the staggered fade-in used when the catalog grid is rebuilt.
     *
     * @param index position of the card in the grid; later cards fade in slightly slower.
     */
    public void playEnterAnimation(int index) {
        opacity(0.0f);
        float duration = ShopTheme.ANIM_FAST + Math.min(index, 12) * 0.018f;
        animateOpacity(1.0f, TransitionSpec.of(duration, AnimationEasing.EASE_OUT));
    }

    /** Eases the hover amount towards the pointer state each frame. */
    @Override
    public void tick(FrameContext frame) {
        super.tick(frame);
        float target = (hovered || selected) ? 1.0f : 0.0f;
        if (hoverAmount != target) {
            float dt = frame == null || frame.deltaSeconds() <= 0.0f ? 1.0f / 60.0f : frame.deltaSeconds();
            float step = dt / ShopTheme.ANIM_NORMAL;
            hoverAmount =
                    target > hoverAmount
                            ? Math.min(target, hoverAmount + step)
                            : Math.max(target, hoverAmount - step);
            invalidate(InvalidationFlags.VISUAL);
        }
    }

    /** Draws the soft elevation shadow and hover glow beneath the card, then its top highlight. */
    @Override
    protected void renderSurface(RenderContext context) {
        RectView b = layoutBounds();
        DrawScope draw = new DrawScope(context, transform(), b);
        float r = radius();
        float t = hoverAmount;
        ShopEffects.shadow(
                draw, b.x(), b.y(), b.width(), b.height(), r, ShopTheme.SHADOW, 3.0f + 2.0f * t, 1.0f + t);
        if (t > 0.01f) {
            ShopEffects.shadow(
                    draw,
                    b.x(),
                    b.y(),
                    b.width(),
                    b.height(),
                    r,
                    ShopTheme.withAlpha(ShopTheme.GOLD_GLOW, t),
                    3.0f,
                    0.0f);
        }
        super.renderSurface(context);
        ShopEffects.topHighlight(draw, b.x(), b.y(), b.width(), r, ShopTheme.HIGHLIGHT_TOP);
    }

    /** Recessed product showcase with a soft golden spotlight behind the rewards. */
    private static final class ShowcaseWell extends Box {
        @Override
        protected void renderSurface(RenderContext context) {
            super.renderSurface(context);
            RectView b = layoutBounds();
            if (b.width() <= 4.0f || b.height() <= 4.0f) return;
            DrawScope draw = new DrawScope(context, transform(), b);
            float radius = Math.min(b.width(), b.height()) * 0.5f;
            ShopEffects.radialGlow(
                    draw,
                    b.x() + b.width() * 0.5f,
                    b.y() + b.height() * 0.5f,
                    radius,
                    ShopTheme.SHOWCASE_GLOW,
                    9);
            ShopEffects.topHighlight(
                    draw, b.x(), b.y(), b.width(), ShopTheme.RADIUS_SLOT, 0x0AFFFFFF);
        }
    }

    public @Nullable UUID getOfferUuid() {
        return offer != null ? offer.getUUID() : offerUuid;
    }

    public void attachTooltips(@Nullable OverlayLayer overlayLayer) {
        tooltipOverlay = overlayLayer;
        componentPanel.attachTooltips(overlayLayer);
        for (ShopComponentPanel panel : costPanels) panel.attachTooltips(overlayLayer);
        attachPaymentTooltip();
    }

    public void detachTooltips(@Nullable OverlayLayer overlayLayer) {
        componentPanel.attachTooltips(null);
        for (ShopComponentPanel panel : costPanels) panel.attachTooltips(null);
        detachPaymentTooltip();
        for (Tooltip tip : headerTooltips) {
            if (tooltipOverlay != null) tooltipOverlay.removeOverlay(tip);
            tip.dispose();
        }
        headerTooltips.clear();
        detachDropdownTooltips(overlayLayer);
        for (ShopComponentPanel panel : activeDropdownPanels) panel.dispose();
        activeDropdownPanels.clear();
        if (activeCostDropdown != null) {
            activeCostDropdown.close();
            if (tooltipOverlay != null) tooltipOverlay.removeOverlay(activeCostDropdown);
            activeCostDropdown = null;
        }
        tooltipOverlay = null;
    }

    private void detachPaymentTooltip() {
        if (paymentTooltip != null) {
            if (tooltipOverlay != null) {
                tooltipOverlay.removeOverlay(paymentTooltip);
                tooltipOverlay.applyQueuedMutations();
            }
            paymentTooltip.dispose();
            paymentTooltip = null;
        }
        for (ShopComponentPanel panel : paymentTooltipPanels) panel.dispose();
        paymentTooltipPanels.clear();
    }

    private void attachPaymentTooltip() {
        detachPaymentTooltip();
        if (tooltipOverlay == null || costGroups.size() <= 1) return;
        if (pricesBox != null) pricesBox.applyQueuedMutations();
        Widget switcher =
                pricesBox != null && pricesBox.children().size() > 1
                        ? pricesBox.children().get(1)
                        : null;
        if (switcher == null) return;

        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;

        VBox content = new VBox();
        content.spacing(3.0f);
        content.layout(style -> style.minWidth(100.0f).flexNone());

        Label titleLbl = new Label(I18n.get("shop.ui.purchase.payment_method"));
        titleLbl.color().setArgb(ShopTheme.TEXT_GOLD);
        content.addChild(titleLbl);

        for (int i = 0; i < costGroups.size(); i++) {
            CostGroup group = costGroups.get(i);
            boolean isSelected = (i == activeCostGroupIndex);
            HBox row =
                    buildPaymentOptionRow(
                            group, isSelected, player, paymentTooltipPanels, null);

            Box rowCard = new Box();
            ShopStyles.surface(
                    rowCard,
                    isSelected ? ShopTheme.BG_CARD_HOVER : ShopTheme.BG_CARD,
                    isSelected ? ShopTheme.GOLD_PRIMARY : ShopTheme.BORDER_SLOT,
                    ShopTheme.RADIUS_SLOT);
            rowCard.layout(
                    style ->
                            style.minHeight(20.0f)
                                    .widthPercent(100.0f)
                                    .padding(6.0f, 3.0f)
                                    .flexNone());
            rowCard.addChild(row);
            content.addChild(rowCard);
        }
        content.applyQueuedMutations();

        paymentTooltip =
                new ShopWidgetTooltip(
                        switcher,
                        content,
                        () -> {
                            for (ShopComponentPanel panel : paymentTooltipPanels) panel.dispose();
                            paymentTooltipPanels.clear();
                        });
        tooltipOverlay.addOverlay(paymentTooltip);
        tooltipOverlay.applyQueuedMutations();
    }

    private HBox buildPaymentOptionRow(
            CostGroup group,
            boolean isSelected,
            @Nullable Player player,
            List<ShopComponentPanel> ownedPanels,
            @Nullable OverlayLayer tooltipTarget) {
        Map<CostComponent, Double> groupPrices = getEffectiveUnitPrices(group.groupId());
        boolean canAfford =
                player == null || ShopPurchasePolicy.canAffordGroup(group, player, groupPrices, 1);

        HBox row = new HBox();
        row.layout(
                style ->
                        style.alignItems(Align.CENTER)
                                .justifyContent(Justify.SPACE_BETWEEN)
                                .widthPercent(100.0f)
                                .gap(6.0f));

        HBox left = new HBox();
        left.layout(style -> style.alignItems(Align.CENTER).gap(3.0f).flexNone());

        HBox checkContainer = new HBox();
        checkContainer.layout(
                style ->
                        style.fixed(12.0f, 12.0f)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.CENTER)
                                .flexNone());
        if (isSelected) {
            Label checkLabel = new Label("✔");
            checkLabel.color().setArgb(ShopTheme.GOLD_PRIMARY);
            checkContainer.addChild(checkLabel);
        }
        left.addChild(checkContainer);

        List<CostEntry> costs = group.costs();
        for (int j = 0; j < costs.size(); j++) {
            if (j > 0) {
                Label plusLabel = new Label("+");
                plusLabel.color().setArgb(ShopTheme.TEXT_MUTED);
                plusLabel.layout(s -> s.alignSelf(Align.CENTER).margin(0.0f, 1.0f));
                left.addChild(plusLabel);
            }
            CostEntry cost = costs.get(j);
            ShopComponentPanel costView = buildCostWidget(cost, groupPrices);
            if (tooltipTarget != null) {
                costView.attachTooltips(tooltipTarget);
            }
            costView.layout(style -> style.flexNone());
            ownedPanels.add(costView);
            left.addChild(costView);
        }
        row.addChild(left);

        if (player != null) {
            Label statusLbl = new Label(canAfford ? "✓" : "✗");
            statusLbl.color().setArgb(canAfford ? ShopTheme.SUCCESS : ShopTheme.DANGER);
            row.addChild(statusLbl);
        }
        row.applyQueuedMutations();
        return row;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
        if (favoriteIcon != null) {
            favoriteIcon.texture(favorite ? ShopIcons.STAR_FULL : ShopIcons.STAR_EMPTY);
        }
    }

    public boolean isFavorite() {
        return favorite;
    }

    public boolean isShowFavorite() {
        return showFavorite;
    }

    public ShopCatalogElement showFavorite(boolean show) {
        this.showFavorite = show;
        if (favoriteButton != null) {
            favoriteButton.visibility(show ? Visibility.VISIBLE : Visibility.HIDDEN);
        }
        return this;
    }

    public @Nullable ShopOffer getOffer() {
        return offer;
    }

    public String getTitle() {
        return title;
    }

    @Override
    public List<ShopRenderElement> getRenderElements() {
        return presentation.getRenderElements();
    }

    @Deprecated
    public List<ItemStack> getRewards() {
        return presentation.getRewards();
    }

    public List<CostGroup> getCostGroups() {
        return costGroups;
    }

    @Deprecated
    public double getDiscountPercent() {
        return presentation.getDiscountPercent();
    }

    public void setOnOpenPurchase(@Nullable Consumer<ShopCatalogElement> onOpenPurchase) {
        this.onOpenPurchase = onOpenPurchase;
    }

    public int getActiveCostGroupIndex() {
        return activeCostGroupIndex;
    }

    public HBox getPricesBox() {
        return pricesBox;
    }

    /**
     * Applies server-authoritative unit prices for one payment group and refreshes the card if
     * currently displayed.
     */
    public void applyServerPrices(String groupId, Map<CostComponent, Double> prices) {
        String key = groupId == null ? "" : groupId;
        serverPricesByGroup.put(key, Map.copyOf(prices));
        if (!costGroups.isEmpty()) {
            int currentIdx = Math.min(Math.max(0, activeCostGroupIndex), costGroups.size() - 1);
            if (costGroups.get(currentIdx).groupId().equals(key)) {
                refreshPrices();
            } else {
                attachPaymentTooltip();
            }
        }
    }

    /**
     * @return current unit prices for the supplied payment group, combining server overrides and
     *     safe client promo evaluation.
     */
    public Map<CostComponent, Double> getEffectiveUnitPrices(String groupId) {
        String key = groupId == null ? "" : groupId;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;
        return ShopOfferPresentation.resolveUnitPrices(
                offer, player, key, serverPricesByGroup.get(key));
    }

    public void setActiveCostGroupIndex(int activeCostGroupIndex) {
        this.activeCostGroupIndex =
                Math.max(0, Math.min(activeCostGroupIndex, costGroups.size() - 1));
        refreshPrices();
    }

    public void refreshPrices() {
        if (pricesBox == null) return;
        detachPaymentTooltip();
        for (ShopComponentPanel panel : costPanels) panel.dispose();
        costPanels.clear();
        pricesBox.clearChildren();

        currentPricePanel = null;
        if (costGroups.isEmpty()) {
            syncDynamicPromoBadge(null);
            updateBuyButtonState();
            return;
        }

        int currentGroupIdx = Math.min(Math.max(0, activeCostGroupIndex), costGroups.size() - 1);
        CostGroup currentGroup = costGroups.get(currentGroupIdx);
        Map<CostComponent, Double> unitPrices = getEffectiveUnitPrices(currentGroup.groupId());
        ShopOfferPresentation.GroupPriceSummary priceSummary =
                ShopOfferPresentation.summarizeGroupPrices(currentGroup, unitPrices);

        syncDynamicPromoBadge(priceSummary);

        List<CostEntry> costs = currentGroup.costs();
        HBox pricePanel = new HBox();
        ShopStyles.surface(
                pricePanel, ShopTheme.BG_SLOT, ShopTheme.BORDER_SLOT, ShopTheme.RADIUS_PILL);
        pricePanel.layout(
                style ->
                        style.minHeight(19.0f)
                                .alignItems(Align.CENTER)
                                .padding(6.0f, 1.0f)
                                .gap(3.0f)
                                .flexNone());
        currentPricePanel = pricePanel;

        for (int i = 0; i < costs.size(); i++) {
            if (i > 0) {
                Label plusLabel = new Label("+");
                plusLabel.color().setArgb(ShopTheme.TEXT_MUTED);
                plusLabel.layout(s -> s.alignSelf(Align.CENTER).margin(0.0f, 1.0f));
                pricePanel.addChild(plusLabel);
            }
            CostEntry cost = costs.get(i);
            ShopComponentPanel costView = buildCostWidget(cost, unitPrices);
            costView.layout(style -> style.flexNone());
            costView.attachTooltips(tooltipOverlay);
            costPanels.add(costView);
            pricePanel.addChild(costView);
        }

        ScrollView priceViewport =
                ShopStyles.scrollView(
                        new ScrollView(pricePanel).scrollStep(16), 3.0f);
        priceViewport.layout(
                style ->
                        style.flexInitial()
                                .minWidth(0.0f)
                                .height(24.0f)
                                .overflowX(Overflow.AUTO)
                                .overflowY(Overflow.HIDDEN));
        pricesBox.addChild(priceViewport);

        if (costGroups.size() == 2) {
            Button switchBtn = new Button("⇄ " + (currentGroupIdx + 1) + "/2");
            stylePaymentSwitchButton(switchBtn, currentGroupIdx);
            switchBtn.onClick(
                    e -> {
                        activeCostGroupIndex = (activeCostGroupIndex == 0) ? 1 : 0;
                        refreshPrices();
                    });
            pricesBox.addChild(switchBtn);
        } else if (costGroups.size() > 2) {
            Button dropdownBtn =
                    new Button("⇄ " + (currentGroupIdx + 1) + "/" + costGroups.size() + " ▾");
            stylePaymentSwitchButton(dropdownBtn, currentGroupIdx);
            dropdownBtn.on(
                    PointerPressedEvent.TYPE,
                    e -> {
                        lastClickRootX = e.rootX();
                        lastClickRootY = e.rootY();
                    });
            dropdownBtn.onClick(e -> openCostGroupsDropdown(dropdownBtn));
            pricesBox.addChild(dropdownBtn);
        }

        pricesBox.applyQueuedMutations();
        attachPaymentTooltip();
        updateBuyButtonState();
    }

    private ShopComponentPanel buildCostWidget(
            CostEntry cost, Map<CostComponent, Double> unitPrices) {
        CostComponent comp = cost.component();
        if (comp != null && ShopOfferPresentation.isStandardCostComponent(comp)) {
            double base = comp.getBaseAmount();
            double actual = unitPrices.getOrDefault(comp, base);
            if (Math.abs(actual - base) > 1e-6) {
                boolean discounted = actual < base;
                boolean free = actual <= 1e-6;
                return new ShopComponentPanel(
                        List.of(
                                () ->
                                        ShopRenderWidgets.discountedCost(
                                                comp.getRenderIcon(),
                                                formatAmount(base),
                                                formatAmount(actual),
                                                discounted,
                                                free)));
            }
        }
        return new ShopComponentPanel(List.of(cost::createRender));
    }

    private void syncDynamicPromoBadge(
            @Nullable ShopOfferPresentation.GroupPriceSummary summary) {
        if (separatorRow == null) return;
        if (dynamicPromoBadge != null) {
            separatorRow.removeChild(dynamicPromoBadge);
            dynamicPromoBadge.dispose();
            dynamicPromoBadge = null;
        }
        if (summary == null || (!summary.hasDiscount() && !summary.hasSurcharge())) {
            return;
        }
        // Не дублируем бейдж, если компонент скидки уже сам создал ShopBadge
        if (hasBadgeInHost(separatorRow)) {
            return;
        }
        String text =
                (summary.hasDiscount() ? "-" : "+")
                        + formatAmount(summary.changePercent())
                        + "%";
        int bg = summary.hasDiscount() ? ShopTheme.DISCOUNT_BADGE : ShopTheme.SURGE_BADGE;
        Widget badge = ShopRenderWidgets.badge(text, bg, 0);
        dynamicPromoBadge = badge;
        // Вставляем перед Separator (последний ребёнок separatorRow)
        int insertIndex = Math.max(0, separatorRow.children().size() - 1);
        separatorRow.insertChild(insertIndex, badge);
    }

    private static boolean hasBadgeInHost(Widget host) {
        if (host instanceof ShopBadge) return true;
        for (Widget child : host.children()) {
            if (hasBadgeInHost(child)) return true;
        }
        return false;
    }

    private void stylePaymentSwitchButton(Button btn, int currentGroupIdx) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;
        boolean currentAffordable =
                player == null
                        || ShopPurchasePolicy.canAffordGroup(
                                costGroups.get(currentGroupIdx),
                                player,
                                getEffectiveUnitPrices(costGroups.get(currentGroupIdx).groupId()),
                                1);
        boolean anotherAffordable = false;
        if (!currentAffordable && player != null) {
            for (int i = 0; i < costGroups.size(); i++) {
                if (i == currentGroupIdx) continue;
                CostGroup alt = costGroups.get(i);
                if (ShopPurchasePolicy.canAffordGroup(
                        alt, player, getEffectiveUnitPrices(alt.groupId()), 1)) {
                    anotherAffordable = true;
                    break;
                }
            }
        }
        int border = anotherAffordable ? ShopTheme.SUCCESS : ShopTheme.BORDER_SLOT;
        int textCol = anotherAffordable ? ShopTheme.SUCCESS : ShopTheme.TEXT_GOLD;
        ShopStyles.surface(btn, ShopTheme.BG_SLOT, border, ShopTheme.RADIUS_SLOT);
        btn.hoverBackground().setArgb(ShopTheme.BG_CARD_HOVER);
        btn.pressedBackground().setArgb(ShopTheme.BG_CARD);
        btn.textColor().setArgb(textCol);
        btn.focusRingVisible(false);
        btn.mouseCursor(MouseCursor.POINTER);
        btn.textPadding(4.0f, 1.0f);
        btn.layout(s -> s.height(19.0f).flexNone().margin(0.0f, 1.0f));
    }

    private @Nullable ContextMenu activeCostDropdown = null;
    private final List<ShopComponentPanel> activeDropdownPanels = new ArrayList<>();

    private void detachDropdownTooltips(@Nullable OverlayLayer layer) {
        for (ShopComponentPanel panel : activeDropdownPanels) panel.attachTooltips(null);
    }

    /** Payment row with decorative content and one pointer target. */
    public static class CostOptionButton extends ShopContentButton {
        public CostOptionButton(Widget content) {
            super(content);
        }
    }

    private void openCostGroupsDropdown(Button triggerBtn) {
        OverlayLayer layer = findOverlayLayer();
        if (layer == null) return;
        if (activeCostDropdown != null) {
            boolean wasOpened = activeCostDropdown.opened();
            detachDropdownTooltips(layer);
            try {
                activeCostDropdown.close();
            } catch (Exception ignored) {
            }
            activeCostDropdown = null;
            if (wasOpened) {
                return;
            }
        }
        for (ShopComponentPanel panel : activeDropdownPanels) panel.dispose();
        activeDropdownPanels.clear();

        ContextMenu menu = new ContextMenu();
        ShopStyles.surface(menu, ShopTheme.BG_MODAL, ShopTheme.BORDER_SUBTLE, ShopTheme.RADIUS_MODAL);
        menu.closeOnOutsideClick(true);

        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;

        for (int i = 0; i < costGroups.size(); i++) {
            final int idx = i;
            CostGroup group = costGroups.get(i);
            boolean isSelected = (i == activeCostGroupIndex);
            HBox row =
                    buildPaymentOptionRow(
                            group, isSelected, player, activeDropdownPanels, null);

            CostOptionButton btn = new CostOptionButton(row);
            ShopStyles.surface(
                    btn,
                    isSelected ? ShopTheme.BG_CARD_HOVER : ShopTheme.BG_CARD,
                    isSelected ? ShopTheme.GOLD_PRIMARY : ShopTheme.BORDER_SLOT,
                    ShopTheme.RADIUS_SLOT);
            btn.hoverBackground().setArgb(ShopTheme.BG_CARD_HOVER);
            btn.pressedBackground().setArgb(ShopTheme.BG_CARD);
            btn.focusRingVisible(false);
            btn.textPadding(6.0f, 2.0f);
            menu.item(btn);
            btn.onClick(
                    e -> {
                        detachDropdownTooltips(layer);
                        for (ShopComponentPanel panel : activeDropdownPanels) panel.dispose();
                        activeDropdownPanels.clear();
                        menu.close();
                        layer.removeOverlay(menu);
                        activeCostDropdown = null;
                        activeCostGroupIndex = idx;
                        refreshPrices();
                    });
            btn.layout(s -> s.minHeight(20.0f).minWidth(100.0f).flexNone().margin(1.0f, 0.0f));
        }

        float openX = lastClickRootX >= 0.0f ? lastClickRootX : getWidgetScreenX(triggerBtn);
        float openY =
                lastClickRootY >= 0.0f
                        ? lastClickRootY
                        : (getWidgetScreenY(triggerBtn)
                                + triggerBtn.layoutBounds().height()
                                + 2.0f);
        lastClickRootX = -1.0f;
        lastClickRootY = -1.0f;
        menu.openAt(openX, openY);
        layer.addOverlay(menu);
        activeCostDropdown = menu;
    }

    private @Nullable OverlayLayer findOverlayLayer() {
        if (tooltipOverlay != null) return tooltipOverlay;
        Widget current = this;
        while (current != null) {
            if (current instanceof OverlayLayer layer) return layer;
            current = current.parent();
        }
        OverlayLayer editorOverlay = ShopEditorScreen.getActiveOverlay();
        if (editorOverlay != null) {
            return editorOverlay;
        }
        return null;
    }

    private static float getWidgetScreenX(Widget widget) {
        float x = 0.0f;
        Widget cur = widget;
        while (cur != null) {
            if (cur instanceof OverlayLayer) break;
            x += cur.layoutBounds().x();
            if (cur instanceof ScrollView sv) {
                x -= sv.scrollX();
            }
            cur = cur.parent();
        }
        return x;
    }

    private static float getWidgetScreenY(Widget widget) {
        float y = 0.0f;
        Widget cur = widget;
        while (cur != null) {
            if (cur instanceof OverlayLayer) break;
            y += cur.layoutBounds().y();
            if (cur instanceof ScrollView sv) {
                y -= sv.scrollY();
            }
            cur = cur.parent();
        }
        return y;
    }

    public static String formatCostGroupTitle(CostGroup group, int index) {
        return ShopOfferPresentation.formatCostGroupTitle(group, index);
    }

    public static String resolveTitle(ShopOffer offer) {
        return ShopOfferPresentation.resolveTitle(offer);
    }

    public static List<ItemStack> resolveRewardItems(ShopOffer offer) {
        return ShopOfferPresentation.resolveRewardItems(offer);
    }

    public static List<CostGroup> resolveCostGroups(ShopOffer offer) {
        return ShopOfferPresentation.resolveCostGroups(offer);
    }

    public static CostEntry resolveCostEntry(CostComponent cost) {
        return ShopOfferPresentation.resolveCostEntry(cost);
    }

    public static double resolveDiscount(ShopOffer offer) {
        return ShopOfferPresentation.resolveDiscount(offer);
    }

    public static String formatAmount(double amount) {
        return ShopOfferPresentation.formatAmount(amount);
    }

    public void updateBuyButtonState() {
        if (buyBtn == null) return;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;
        if (ShopEditorState.get().isEditorMode() && onOpenPurchase == null) {
            buyBtn.enabled(true);
            applyBuyBtnVisual(true);
            return;
        }
        boolean canBuy = canPlayerPurchase(player);
        // Кнопка всегда остаётся кликабельной для открытия модалки деталей/сравнения вариантов,
        // но визуально чётко сигнализирует, доступна ли покупка прямо сейчас
        buyBtn.enabled(true);
        applyBuyBtnVisual(canBuy);
    }

    private void applyBuyBtnVisual(boolean affordable) {
        if (buyBtn == null) return;
        buyBtn.primary(affordable);
        if (currentPricePanel != null) {
            currentPricePanel
                    .background()
                    .setArgb(affordable ? ShopTheme.BG_SLOT : ShopTheme.DANGER_BG);
            currentPricePanel
                    .borderColor()
                    .setArgb(affordable ? ShopTheme.BORDER_SLOT : ShopTheme.DANGER_SOFT_BORDER);
        }
    }

    public boolean canPlayerPurchase(@Nullable Player player) {
        String groupId =
                costGroups.isEmpty()
                        ? ""
                        : costGroups
                                .get(Math.min(Math.max(0, activeCostGroupIndex), costGroups.size() - 1))
                                .groupId();
        return ShopPurchasePolicy.canPurchase(
                offer, costGroups, activeCostGroupIndex, player, getEffectiveUnitPrices(groupId));
    }

    public static double checkCostBalance(CostEntry cost, @Nullable Player player) {
        return ShopPurchasePolicy.checkCostBalance(cost, player);
    }
}
