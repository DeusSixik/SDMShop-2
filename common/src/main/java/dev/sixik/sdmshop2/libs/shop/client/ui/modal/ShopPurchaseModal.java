package dev.sixik.sdmshop2.libs.shop.client.ui.modal;

import dev.sixik.unigui.widgets.core.Orientation;
import dev.sixik.unigui.widgets.containers.LinearBox;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.SDMShopClient;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopScreenController;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopModalHost;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation.GroupPriceSummary;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation.PromoLine;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopPurchasePolicy;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopRenderElement;
import dev.sixik.sdmshop2.libs.shop.client.ui.root.ShopCatalogElement;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopEffects;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopStyles;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopPrimaryButton;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopToasts;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopComponentPanel;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopContentButton;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopRenderWidgets;
import dev.sixik.sdmshop2.libs.shop.components.CommandRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemTagCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.ConditionComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.RewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.money.MoneyCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.money.MoneyRewardComponent;
import dev.sixik.sdmshop2.libs.shop.limiter.ShopLimiters;
import dev.sixik.sdmshop2.libs.shop.network.ShopNetworkManager;
import dev.sixik.unigui.api.event.EventPhase;
import dev.sixik.unigui.api.event.PointerPressedEvent;
import dev.sixik.unigui.api.input.MouseCursor;
import dev.sixik.unigui.api.layout.*;
import dev.sixik.unigui.api.math.ColorView;
import dev.sixik.unigui.api.math.MutableColor;
import dev.sixik.unigui.api.math.MutableRect;
import dev.sixik.unigui.api.math.RectView;
import dev.sixik.unigui.api.render.DrawScope;
import dev.sixik.unigui.api.render.RenderContext;
import dev.sixik.unigui.api.widget.Visibility;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.impl.widget.WidgetBase;
import dev.sixik.unigui.widgets.containers.Box;
import dev.sixik.unigui.widgets.containers.HBox;
import dev.sixik.unigui.widgets.containers.ScrollView;
import dev.sixik.unigui.widgets.containers.VBox;
import dev.sixik.unigui.widgets.containers.WrapPanel;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.feedback.OverlayHostAware;
import dev.sixik.unigui.widgets.interaction.Button;
import dev.sixik.unigui.widgets.interaction.NumberField;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.player.Player;

import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Модальное окно покупки товара в стиле "Obsidian & Gold".
 * Поддерживает наборы из 5-6+ компонентов, активные акции/скидки с зачёркнутой базовой ценой,
 * карточки выбора альтернативных способов оплаты, расчёт сдачи/остатка и синхронизацию с сервером.
 */
public class ShopPurchaseModal extends Box implements OverlayHostAware {
    private static final float CARD_WIDTH = 396.0f;
    private static final float HEIGHT_RATIO = 0.84f;
    private static final int MAX_QUANTITY = 9999;

    /** Modal host captured at creation rather than looked up on close. */
    private final ShopModalHost host;

    private final ShopCatalogElement sourceCard;
    private final @Nullable ShopOffer offer;

    /** Factories from the source offer; no widgets are shared with the catalog. */
    private final List<ShopRenderElement> renderElements;

    private ShopComponentPanel componentPanel;
    private WrapPanel componentBadgeStrip;
    private final List<ShopComponentPanel> costPanels = new ArrayList<>();
    private final Map<String, Map<CostComponent, Double>> serverGroupPrices = new HashMap<>();

    /** Prevents duplicate disposal when the host and dialog both close. */
    private boolean closed;

    private final List<ShopCatalogElement.CostGroup> costGroups;

    private int activeGroupIndex = 0;
    private int quantity = 1;
    private int maxQuantity = MAX_QUANTITY;
    private boolean syncingQuantity;

    private LinearBox dialogCard;
    private VBox scrollableContent;
    private VBox totalSummaryBox;
    private NumberField quantityField;
    private ShopPrimaryButton buyButton;
    private Button maxButton;
    private Label limitLabel;
    private Label headerDiscountBadge;
    private long serverPriceGeneration = 0L;

    /**
     * Creates a purchase dialog in the default shop window.
     *
     * @param sourceCard source offer card.
     */
    public ShopPurchaseModal(ShopCatalogElement sourceCard) {
        this(sourceCard, ShopScreenController.context());
    }

    /**
     * Creates a purchase dialog in a specific window.
     *
     * @param sourceCard source offer card.
     * @param host owner of this modal and its tooltips.
     */
    public ShopPurchaseModal(ShopCatalogElement sourceCard, ShopModalHost host) {
        this.host = Objects.requireNonNull(host, "host");
        this.sourceCard = sourceCard;
        this.offer = sourceCard.getOffer();
        this.renderElements = sourceCard.getRenderElements();
        this.costGroups = sourceCard.getCostGroups();

        this.activeGroupIndex =
                Math.min(
                        Math.max(0, sourceCard.getActiveCostGroupIndex()),
                        Math.max(0, this.costGroups.size() - 1));

        themeEnabled(false);
        boxVisualEnabled(true);
        backgroundVisible(true);
        background().setArgb(0xB805070B);
        borderVisible(false);
        layout(style -> style.position(PositionType.ABSOLUTE).inset(0.0f).fill());

        // Клик по затемнению вокруг карточки закрывает окно покупки
        on(
                PointerPressedEvent.TYPE,
                event -> {
                    if (event.phase() == EventPhase.CAPTURE) return;
                    if (event.target() == this) {
                        close();
                        event.cancel();
                    }
                });

        initDialog();
        requestServerPricesAsync();
    }

    @Override
    public void measure(LayoutContext context) {
        super.measure(context);
        float cardW = Math.min(CARD_WIDTH, Math.max(260.0f, context.availableWidth() * 0.92f));
        float cardH = context.availableHeight() * HEIGHT_RATIO;
        dialogCard.measure(new LayoutContext(cardW, cardH));
    }

    @Override
    public void arrangeInHost(RectView hostBounds) {
        this.arrange(hostBounds);
        float hostW = hostBounds.width();
        float hostH = hostBounds.height();
        float cardW = Math.min(CARD_WIDTH, Math.max(260.0f, hostW * 0.92f));
        float cardH = hostH * HEIGHT_RATIO;
        float cardX = hostBounds.x() + (hostW - cardW) * 0.5f;
        float cardY = hostBounds.y() + (hostH - cardH) * 0.5f;
        dialogCard.layout(style -> style.fixed(cardW, cardH));
        dialogCard.arrange(new MutableRect(cardX, cardY, cardW, cardH));
    }

    private void initDialog() {
        dialogCard =
                new LinearBox(Orientation.VERTICAL) {
                    @Override
                    protected void renderSurface(RenderContext context) {
                        RectView b = layoutBounds();
                        DrawScope draw = new DrawScope(context, transform(), b);
                        ShopEffects.shadow(
                                draw, b.x(), b.y(), b.width(), b.height(), radius(), 0xB3000000, 8.0f, 3.0f);
                        super.renderSurface(context);
                        ShopEffects.topHighlight(
                                draw, b.x(), b.y(), b.width(), radius(), ShopTheme.HIGHLIGHT_TOP);
                    }
                };
        ShopStyles.surface(
                dialogCard, ShopTheme.BG_MODAL, ShopTheme.BORDER_SUBTLE, ShopTheme.RADIUS_MODAL);
        dialogCard.spacing(7.0f);
        dialogCard.layout(style -> style.width(CARD_WIDTH).padding(10.0f, 12.0f).flexNone());

        // ==========================================
        // 1. ШАПКА МОДАЛЬНОГО ОКНА
        // ==========================================
        HBox header = new HBox();
        header.layout(
                style ->
                        style.height(20.0f)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.SPACE_BETWEEN)
                                .flexNone());

        HBox titleGroup = new HBox();
        titleGroup.layout(style -> style.alignItems(Align.CENTER).gap(6.0f).flexNone());
        Box accent = new Box();
        accent.themeEnabled(false);
        accent.boxVisualEnabled(true);
        accent.backgroundVisible(true);
        accent.background().setArgb(ShopTheme.GOLD_PRIMARY);
        accent.borderVisible(false);
        accent.radius(1.5f);
        accent.layout(style -> style.fixed(3.0f, 12.0f).flexNone());
        Label title = new Label(I18n.get("shop.ui.purchase.title"));
        title.color().setArgb(ShopTheme.TEXT_GOLD);
        titleGroup.addChild(accent);
        titleGroup.addChild(title);
        header.addChild(titleGroup);

        Button closeBtn = new Button("✕");
        closeBtn.themeEnabled(false);
        closeBtn.boxVisualEnabled(true);
        closeBtn.backgroundVisible(true);
        closeBtn.background().setArgb(ShopTheme.BG_CARD);
        closeBtn.hoverBackground().setArgb(ShopTheme.DANGER_BG);
        closeBtn.pressedBackground().setArgb(ShopTheme.DANGER);
        closeBtn.borderVisible(true);
        closeBtn.borderColor().setArgb(ShopTheme.BORDER_SUBTLE);
        closeBtn.borderWidth(ShopTheme.BORDER_WIDTH_THIN);
        closeBtn.radius(ShopTheme.RADIUS_SLOT);
        closeBtn.focusRingVisible(false);
        closeBtn.mouseCursor(MouseCursor.POINTER);
        closeBtn.textPadding(0.0f, 0.0f);
        closeBtn.textColor().setArgb(ShopTheme.TEXT_SECONDARY);
        closeBtn.layout(style -> style.fixed(18.0f, 18.0f).flexNone());
        closeBtn.onClick(event -> close());
        header.addChild(closeBtn);
        dialogCard.addChild(header);
        dialogCard.addChild(ShopStyles.separator());

        // ==========================================
        // 2. ЗАГОЛОВОК ТОВАРА И ЛИМИТ
        // ==========================================
        HBox productHeader = new HBox();
        productHeader.layout(
                style ->
                        style.alignItems(Align.CENTER)
                                .justifyContent(Justify.SPACE_BETWEEN)
                                .gap(8.0f)
                                .flexNone());

        VBox productMeta = new VBox();
        productMeta.spacing(2.0f);
        productMeta.layout(style -> style.minWidth(0.0f).flexGrow(1.0f));
        Label offerTitleLabel = new Label(sourceCard.getTitle());
        offerTitleLabel.color().setArgb(ShopTheme.TEXT_PRIMARY);
        productMeta.addChild(offerTitleLabel);

        limitLabel = new Label(I18n.get("shop.ui.purchase.limit_unlimited"));
        limitLabel.color().setArgb(ShopTheme.TEXT_MUTED);
        productMeta.addChild(limitLabel);
        productHeader.addChild(productMeta);

        headerDiscountBadge = new Label("");
        headerDiscountBadge.visibility(Visibility.COLLAPSED);
        productHeader.addChild(headerDiscountBadge);
        dialogCard.addChild(productHeader);

        // ==========================================
        // 3. СКРОЛЛИРУЕМАЯ ОБЛАСТЬ (Награды, Акции, Способы оплаты, Расчет)
        // ==========================================
        VBox detailsContent = new VBox();
        detailsContent.layout(style -> style.widthPercent(100.0f).flexNone().gap(8.0f));

        // 3a. Блок наград (адаптируется для 1 или 5-6+ компонентов и аддонов)
        VBox rewardsCard = new VBox();
        ShopStyles.surface(
                rewardsCard, ShopTheme.BG_SLOT, ShopTheme.BORDER_SLOT, ShopTheme.RADIUS_PANEL);
        rewardsCard.spacing(6.0f);
        rewardsCard.layout(
                style -> style.widthPercent(100.0f).padding(7.0f, 8.0f).flexNone());

        Label rewardsHeader = new Label(I18n.get("shop.ui.purchase.rewards_title"));
        rewardsHeader.color().setArgb(ShopTheme.TEXT_SECONDARY);
        rewardsCard.addChild(rewardsHeader);

        componentBadgeStrip = new WrapPanel().spacing(4.0f).lineSpacing(4.0f);
        componentBadgeStrip.layout(style -> style.widthPercent(100.0f).flexNone());
        componentPanel = new ShopComponentPanel(renderElements, componentBadgeStrip);
        componentPanel.attachTooltips(host.overlay());
        componentPanel.layout(style -> style.widthPercent(100.0f).flexNone());
        rewardsCard.addChild(componentPanel);
        if (componentPanel.getContentCount() == 0) {
            rewardsCard.visibility(Visibility.COLLAPSED);
        }
        detailsContent.addChild(rewardsCard);

        scrollableContent = new VBox();
        scrollableContent.spacing(8.0f);
        scrollableContent.layout(style -> style.widthPercent(100.0f).flexNone());
        detailsContent.addChild(scrollableContent);

        ScrollView descriptionScroll =
                ShopStyles.scrollView(
                        new ScrollView(detailsContent).scrollStep(20.0f), 4.0f);
        descriptionScroll.layout(
                style ->
                        style.expand()
                                .widthPercent(100.0f)
                                .overflowX(Overflow.HIDDEN)
                                .overflowY(Overflow.AUTO));
        dialogCard.addChild(descriptionScroll);

        // ==========================================
        // 4. ФИКСИРОВАННЫЙ ПОДВАЛ ПОКУПКИ
        // ==========================================
        dialogCard.addChild(ShopStyles.separator());

        totalSummaryBox = new VBox();
        totalSummaryBox.spacing(2.0f);
        totalSummaryBox.layout(style -> style.widthPercent(100.0f).flexNone());
        dialogCard.addChild(totalSummaryBox);

        HBox quantityRow = new HBox();
        quantityRow.layout(
                style ->
                        style.alignItems(Align.CENTER)
                                .justifyContent(Justify.CENTER)
                                .gap(5.0f)
                                .height(22.0f)
                                .flexNone());
        Button btnMin = createSmallButton(I18n.get("shop.ui.purchase.button.min"), () -> setQuantity(1));
        Button btnMinus = createSmallButton("-", () -> setQuantity(quantity - 1));
        quantityField = new NumberField();
        ShopStyles.textInput(quantityField);
        quantityField.range(1.0, maxQuantity);
        quantityField.step(1.0);
        quantityField.value(quantity);
        quantityField.layout(style -> style.fixed(56.0f, 20.0f).flexNone());
        quantityField.onValueChanged(
                event -> {
                    if (syncingQuantity) return;
                    setQuantity((int) Math.round(event.newValue()));
                });
        Button btnPlus = createSmallButton("+", () -> setQuantity(quantity + 1));
        maxButton =
                createSmallButton(
                        I18n.get("shop.ui.purchase.button.max"),
                        () -> setQuantity(affordableQuantity()));
        quantityRow.addChild(btnMin);
        quantityRow.addChild(btnMinus);
        quantityRow.addChild(quantityField);
        quantityRow.addChild(btnPlus);
        quantityRow.addChild(maxButton);
        dialogCard.addChild(quantityRow);

        buyButton = new ShopPrimaryButton(I18n.get("shop.ui.offer_element.button.buy"));
        buyButton.layout(style -> style.height(26.0f).widthPercent(100.0f).flexNone());
        buyButton.onClick(event -> executePurchase());
        dialogCard.addChild(buyButton);

        addChild(dialogCard);
        refreshDynamicContent();
    }

    private void requestServerPricesAsync() {
        if (offer == null || costGroups.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getConnection() == null || SDMShopClient.Shop == null) return;

        final long gen = ++serverPriceGeneration;
        for (ShopCatalogElement.CostGroup group : costGroups) {
            final String groupId = group.groupId();
            ShopNetworkManager.getOfferPrice(offer, groupId)
                    .thenAccept(
                            prices -> {
                                if (prices == null || prices.isEmpty()) return;
                                mc.execute(
                                        () -> {
                                            if (closed || gen != serverPriceGeneration) return;
                                            serverGroupPrices.put(groupId, Map.copyOf(prices));
                                            refreshDynamicContent();
                                        });
                            });
        }
    }

    private Map<CostComponent, Double> resolveUnitPrices(String groupId, @Nullable Player player) {
        String key = groupId == null ? "" : groupId;
        Map<CostComponent, Double> override = serverGroupPrices.get(key);
        if (override != null) {
            return ShopOfferPresentation.resolveUnitPrices(offer, player, key, override);
        }
        if (sourceCard != null) {
            return sourceCard.getEffectiveUnitPrices(key);
        }
        return ShopOfferPresentation.resolveUnitPrices(offer, player, key, null);
    }

    private void refreshDynamicContent() {
        for (ShopComponentPanel panel : costPanels) panel.dispose();
        costPanels.clear();
        scrollableContent.clearChildren();
        totalSummaryBox.clearChildren();

        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;

        // 1. Обновление лимитера и максимума
        ShopLimiters.LimitSnapshot snapshot = ShopLimiters.getSnapshot(offer, player);
        if (snapshot.isLimited()) {
            int available = snapshot.getAvailable();
            this.maxQuantity = Math.max(1, Math.min(MAX_QUANTITY, available));
            if (quantity > maxQuantity && available > 0) {
                quantity = maxQuantity;
            }
            if (limitLabel != null) {
                limitLabel.text(
                        I18n.get(
                                "shop.ui.purchase.limit_value",
                                String.valueOf(available),
                                String.valueOf(snapshot.getCapacity())));
                limitLabel.color().setArgb(available <= 0 ? ShopTheme.DANGER : ShopTheme.TEXT_MUTED);
            }
        } else {
            this.maxQuantity = MAX_QUANTITY;
            if (limitLabel != null) {
                limitLabel.text(I18n.get("shop.ui.purchase.limit_unlimited"));
                limitLabel.color().setArgb(ShopTheme.TEXT_MUTED);
            }
        }
        syncQuantityField();

        ShopCatalogElement.CostGroup currentGroup =
                costGroups.isEmpty()
                        ? new ShopCatalogElement.CostGroup("", List.of())
                        : costGroups.get(Math.min(activeGroupIndex, costGroups.size() - 1));
        Map<CostComponent, Double> currentUnitPrices =
                resolveUnitPrices(currentGroup.groupId(), player);
        GroupPriceSummary priceSummary =
                ShopOfferPresentation.summarizeGroupPrices(currentGroup, currentUnitPrices);

        // Обновляем заголовок бейджа скидки (если действует)
        if (headerDiscountBadge != null) {
            if (priceSummary.hasDiscount()) {
                headerDiscountBadge.text("-" + formatAmount(priceSummary.changePercent()) + "%");
                headerDiscountBadge.color().setArgb(ShopTheme.DISCOUNT_BADGE);
                headerDiscountBadge.visibility(Visibility.VISIBLE);
            } else if (priceSummary.hasSurcharge()) {
                headerDiscountBadge.text("+" + formatAmount(priceSummary.changePercent()) + "%");
                headerDiscountBadge.color().setArgb(ShopTheme.SURGE_BADGE);
                headerDiscountBadge.visibility(Visibility.VISIBLE);
            } else {
                headerDiscountBadge.visibility(Visibility.COLLAPSED);
            }
        }

        // 2. Сводка получаемых наград при quantity > 1 (удобно для наборов и стаков)
        if (offer != null && quantity > 1) {
            List<String> scaledRewards = describeScaledRewards(offer, quantity);
            if (!scaledRewards.isEmpty()) {
                Box scaledCard = new Box();
                ShopStyles.surface(
                        scaledCard,
                        ShopTheme.BG_INPUT,
                        ShopTheme.BORDER_SEPARATOR,
                        ShopTheme.RADIUS_SLOT);
                scaledCard.layout(
                        style -> style.widthPercent(100.0f).padding(5.0f, 8.0f).flexNone());
                Label scaledLbl =
                        new Label(
                                I18n.get(
                                        "shop.ui.purchase.receiving_total",
                                        String.valueOf(quantity),
                                        String.join(", ", scaledRewards)));
                scaledLbl.color().setArgb(ShopTheme.TEXT_GOLD);
                scaledCard.addChild(scaledLbl);
                scrollableContent.addChild(scaledCard);
            }
        }

        // 3. Активные акции и скидки (баннер)
        List<PromoLine> promoLines =
                ShopOfferPresentation.describePromotions(
                        offer, player, currentGroup.groupId(), priceSummary);
        boolean hasComponentBadges =
                componentBadgeStrip != null && !componentBadgeStrip.children().isEmpty();
        if (!promoLines.isEmpty() || hasComponentBadges) {
            VBox promoCard = new VBox();
            int promoBorder =
                    priceSummary.hasDiscount() ? ShopTheme.DISCOUNT_BADGE : ShopTheme.GOLD_MUTED;
            int promoBg = priceSummary.hasDiscount() ? ShopTheme.DISCOUNT_BG : ShopTheme.BG_INPUT;
            ShopStyles.surface(promoCard, promoBg, promoBorder, ShopTheme.RADIUS_PANEL);
            promoCard.spacing(4.0f);
            promoCard.layout(style -> style.widthPercent(100.0f).padding(6.0f, 8.0f).flexNone());

            Label promoTitle = new Label(I18n.get("shop.ui.purchase.promotions_title"));
            promoTitle.color().setArgb(ShopTheme.TEXT_PRIMARY);
            promoCard.addChild(promoTitle);

            if (hasComponentBadges) {
                promoCard.addChild(componentBadgeStrip);
            }
            for (PromoLine line : promoLines) {
                HBox lineRow = new HBox();
                lineRow.layout(style -> style.alignItems(Align.CENTER).gap(5.0f).flexNone());
                Label dot = new Label(line.active() ? "●" : "○");
                dot.color().setArgb(
                        line.active()
                                ? (line.positiveDiscount() ? ShopTheme.SUCCESS : ShopTheme.SURGE_BADGE)
                                : ShopTheme.TEXT_MUTED);
                Label lineLbl = new Label(line.label());
                lineLbl.color().setArgb(
                        line.active() ? ShopTheme.TEXT_PRIMARY : ShopTheme.TEXT_MUTED);
                lineRow.addChild(dot);
                lineRow.addChild(lineLbl);
                promoCard.addChild(lineRow);
            }
            scrollableContent.addChild(promoCard);
        }

        // 4. Карточки выбора способа оплаты (когда вариантов > 1)
        if (costGroups.size() > 1) {
            Label groupTitle = new Label(I18n.get("shop.ui.purchase.payment_method"));
            groupTitle.color().setArgb(ShopTheme.TEXT_SECONDARY);
            scrollableContent.addChild(groupTitle);

            WrapPanel methodsWrap = new WrapPanel().spacing(5.0f).lineSpacing(5.0f);
            methodsWrap.layout(style -> style.widthPercent(100.0f).flexNone());

            for (int i = 0; i < costGroups.size(); i++) {
                final int idx = i;
                ShopCatalogElement.CostGroup group = costGroups.get(i);
                boolean isActive = (i == activeGroupIndex);
                Map<CostComponent, Double> groupPrices =
                        resolveUnitPrices(group.groupId(), player);
                boolean groupAffordable =
                        player == null
                                || ShopPurchasePolicy.canAffordGroup(
                                        group, player, groupPrices, quantity);

                HBox cardRow = new HBox();
                cardRow.layout(style -> style.alignItems(Align.CENTER).gap(5.0f).flexNone());

                Label radio = new Label(isActive ? "●" : "○");
                radio.color().setArgb(isActive ? ShopTheme.GOLD_PRIMARY : ShopTheme.TEXT_MUTED);
                cardRow.addChild(radio);

                for (int j = 0; j < group.costs().size(); j++) {
                    if (j > 0) {
                        Label plus = new Label("+");
                        plus.color().setArgb(ShopTheme.TEXT_MUTED);
                        cardRow.addChild(plus);
                    }
                    ShopCatalogElement.CostEntry entry = group.costs().get(j);
                    ShopComponentPanel costPreview = buildCostWidget(entry, groupPrices);
                    costPreview.attachTooltips(host.overlay());
                    costPanels.add(costPreview);
                    cardRow.addChild(costPreview);
                }

                if (player != null) {
                    Label statusDot = new Label(groupAffordable ? "✓" : "✗");
                    statusDot.color().setArgb(groupAffordable ? ShopTheme.SUCCESS : ShopTheme.DANGER);
                    cardRow.addChild(statusDot);
                }
                cardRow.applyQueuedMutations();

                PaymentMethodButton methodBtn = new PaymentMethodButton(cardRow);
                ShopStyles.surface(
                        methodBtn,
                        isActive ? ShopTheme.BG_CARD_HOVER : ShopTheme.BG_INPUT,
                        isActive ? ShopTheme.GOLD_PRIMARY : ShopTheme.BORDER_SLOT,
                        ShopTheme.RADIUS_BUTTON);
                methodBtn.hoverBackground().setArgb(ShopTheme.BG_CARD_HOVER);
                methodBtn.pressedBackground().setArgb(ShopTheme.GOLD_MUTED);
                methodBtn.focusRingVisible(false);
                methodBtn.textPadding(7.0f, 4.0f);
                methodBtn.layout(style -> style.minHeight(24.0f).flexNone());
                methodBtn.onClick(
                        e -> {
                            activeGroupIndex = idx;
                            quantity = 1;
                            refreshDynamicContent();
                        });
                methodsWrap.addChild(methodBtn);
            }
            scrollableContent.addChild(methodsWrap);
        }

        // 5. Детальная разбивка стоимости и сверка с балансом
        boolean canAffordAll = true;
        Label costsTitle = new Label(I18n.get("shop.ui.purchase.cost_and_balance"));
        costsTitle.color().setArgb(ShopTheme.TEXT_SECONDARY);
        scrollableContent.addChild(costsTitle);

        VBox costsList = new VBox();
        costsList.spacing(5.0f);
        costsList.layout(style -> style.widthPercent(100.0f).flexNone());

        double totalBasePriceSum = 0.0;
        double totalActualPriceSum = 0.0;

        for (ShopCatalogElement.CostEntry cost : currentGroup.costs()) {
            double baseUnit =
                    cost.component() != null
                            ? cost.component().getBaseAmount()
                            : parseAmount(cost.amount());
            double actualUnit =
                    cost.component() != null
                            ? currentUnitPrices.getOrDefault(cost.component(), baseUnit)
                            : baseUnit;
            double totalBase = baseUnit * quantity;
            double totalActual = actualUnit * quantity;
            totalBasePriceSum += totalBase;
            totalActualPriceSum += totalActual;

            VBox costCard = new VBox();
            ShopStyles.surface(
                    costCard, ShopTheme.BG_INPUT, ShopTheme.BORDER_SLOT, ShopTheme.RADIUS_BUTTON);
            costCard.spacing(3.0f);
            costCard.layout(style -> style.padding(6.0f, 8.0f).widthPercent(100.0f).flexNone());

            HBox topRow = new HBox();
            topRow.layout(
                    style ->
                            style.alignItems(Align.CENTER)
                                    .justifyContent(Justify.SPACE_BETWEEN)
                                    .widthPercent(100.0f));

            HBox leftPart = new HBox();
            leftPart.layout(style -> style.alignItems(Align.CENTER).gap(5.0f).flexNone());
            ShopComponentPanel costView = buildCostWidget(cost, currentUnitPrices);
            costView.attachTooltips(host.overlay());
            costPanels.add(costView);
            leftPart.addChild(costView);

            Label nameLbl = new Label(ShopOfferPresentation.resolveCostName(cost));
            nameLbl.color().setArgb(ShopTheme.TEXT_SECONDARY);
            leftPart.addChild(nameLbl);

            Label calcLabel =
                    new Label(
                            I18n.get(
                                    "shop.ui.purchase.cost_multiplier",
                                    String.valueOf(quantity),
                                    formatAmount(totalActual)));
            calcLabel.color().setArgb(ShopTheme.TEXT_PRIMARY);
            leftPart.addChild(calcLabel);
            topRow.addChild(leftPart);

            double playerBalance = checkCostBalance(cost);
            boolean enough =
                    cost.component() != null
                            ? player != null && cost.component().canPay(player, totalActual)
                            : playerBalance >= totalActual;
            if (!enough) {
                canAffordAll = false;
            }
            double missing = Math.max(0.0, totalActual - playerBalance);
            if (cost.component() == null
                    || cost.component() instanceof ItemCostComponent
                    || cost.component() instanceof ItemTagCostComponent
                    || cost.component() instanceof MoneyCostComponent) {
                topRow.addChild(new CostStatusBadge(enough, missing));
            } else {
                Label statusLbl = new Label(enough ? "✓" : "✗");
                statusLbl.color().setArgb(enough ? ShopTheme.SUCCESS : ShopTheme.DANGER);
                topRow.addChild(statusLbl);
            }
            costCard.addChild(topRow);

            // Строка баланса до / после списания
            if (player != null) {
                double afterBalance = Math.max(0.0, playerBalance - totalActual);
                String balText =
                        enough
                                ? I18n.get(
                                        "shop.ui.purchase.balance_after",
                                        formatAmount(playerBalance),
                                        formatAmount(afterBalance))
                                : I18n.get(
                                        "shop.ui.purchase.balance_only",
                                        formatAmount(playerBalance));
                Label balLabel = new Label(balText);
                balLabel.color().setArgb(ShopTheme.TEXT_MUTED);
                costCard.addChild(balLabel);
            }

            costsList.addChild(costCard);
        }
        scrollableContent.addChild(costsList);

        // 6. Итоговая сводка и экономия над кнопкой покупки
        HBox summaryCard = new HBox();
        ShopStyles.surface(
                summaryCard, ShopTheme.BG_SURFACE, ShopTheme.BORDER_SEPARATOR, ShopTheme.RADIUS_SLOT);
        summaryCard.layout(
                style ->
                        style.widthPercent(100.0f)
                                .padding(5.0f, 8.0f)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.SPACE_BETWEEN)
                                .flexNone());

        Label totalLbl =
                new Label(
                        I18n.get(
                                "shop.ui.purchase.total",
                                formatGroupTotalSummary(currentGroup, currentUnitPrices, quantity)));
        totalLbl.color().setArgb(ShopTheme.TEXT_PRIMARY);
        summaryCard.addChild(totalLbl);

        double savings = totalBasePriceSum - totalActualPriceSum;
        if (savings > 1e-6 && totalBasePriceSum > 1e-6) {
            Label saveLbl =
                    new Label(
                            I18n.get(
                                    "shop.ui.purchase.savings",
                                    formatAmount(savings),
                                    formatAmount(priceSummary.changePercent()) + "%"));
            saveLbl.color().setArgb(ShopTheme.SUCCESS);
            summaryCard.addChild(saveLbl);
        }
        totalSummaryBox.addChild(summaryCard);

        // Обновляем кнопку Max с вычисленным значением
        if (maxButton != null) {
            int maxAff = affordableQuantity();
            maxButton.text(I18n.get("shop.ui.purchase.button.max") + " (" + maxAff + ")");
        }

        // 7. Проверка условий и кулдауна
        boolean conditionsMet = true;
        if (offer != null && player != null) {
            for (ConditionComponent condition : offer.getComponents(ConditionComponent.class)) {
                if (condition.verifiedOnClient() && !condition.isChecked(player)) {
                    conditionsMet = false;
                    break;
                }
            }
        }
        long remainingCd = ShopOfferPresentation.resolveRemainingCooldownMs(offer, player);
        boolean limiterOk =
                offer == null
                        || player == null
                        || ShopLimiters.canPurchase(offer, player, quantity);

        boolean canBuy = player != null && canAffordAll && conditionsMet && limiterOk;
        buyButton.enabled(canBuy);
        buyButton.primary(canBuy);
        if (!canBuy) {
            buyButton.background().setArgb(ShopTheme.BUY_BG_DISABLED);
            buyButton.hoverBackground().setArgb(ShopTheme.BUY_BG_DISABLED);
            buyButton.pressedBackground().setArgb(ShopTheme.BUY_BG_DISABLED);
            buyButton.borderColor().setArgb(ShopTheme.DANGER_SOFT_BORDER);
            buyButton.textColor().setArgb(ShopTheme.DANGER);
        }

        if (!limiterOk) {
            buyButton.text(I18n.get("shop.ui.purchase.button.limit_reached"));
        } else if (remainingCd > 0) {
            buyButton.text(
                    I18n.get(
                            "shop.ui.purchase.button.cooldown",
                            ShopOfferPresentation.formatDuration(remainingCd)));
        } else if (!conditionsMet) {
            buyButton.text(I18n.get("shop.ui.purchase.button.condition_failed"));
        } else if (!canAffordAll) {
            buyButton.text(I18n.get("shop.ui.purchase.button.not_enough_funds"));
        } else {
            buyButton.text(
                    I18n.get("shop.ui.purchase.button.buy_quantity", String.valueOf(quantity)));
        }
    }

    private ShopComponentPanel buildCostWidget(
            ShopCatalogElement.CostEntry cost, Map<CostComponent, Double> unitPrices) {
        CostComponent comp = cost.component();
        if (comp != null && ShopOfferPresentation.isStandardCostComponent(comp)) {
            double base = comp.getBaseAmount();
            double actual = unitPrices.getOrDefault(comp, base);
            if (Math.abs(actual - base) > 1e-6) {
                return new ShopComponentPanel(
                        List.of(
                                () ->
                                        ShopRenderWidgets.discountedCost(
                                                comp.getRenderIcon(),
                                                formatAmount(base),
                                                formatAmount(actual),
                                                actual < base,
                                                actual <= 1e-6)));
            }
        }
        return new ShopComponentPanel(List.of(cost::createRender));
    }

    private static List<String> describeScaledRewards(ShopOffer offer, int qty) {
        List<String> out = new ArrayList<>();
        for (RewardComponent reward : offer.getComponents(RewardComponent.class)) {
            if (reward instanceof ItemRewardComponent itemReward) {
                long total = (long) itemReward.getAmount() * qty;
                out.add(total + "× " + itemReward.getRewardItem().getHoverName().getString());
            } else if (reward instanceof MoneyRewardComponent moneyReward) {
                double total = moneyReward.getAmount() * qty;
                out.add("+" + formatAmount(total));
            } else if (reward instanceof CommandRewardComponent cmdReward) {
                out.add(cmdReward.getDisplayName() + " ×" + qty);
            }
        }
        return out;
    }

    private static String formatGroupTotalSummary(
            ShopCatalogElement.CostGroup group,
            Map<CostComponent, Double> unitPrices,
            int qty) {
        if (group.costs().isEmpty()) {
            return I18n.get("shop.ui.purchase.free");
        }
        List<String> parts = new ArrayList<>();
        for (ShopCatalogElement.CostEntry cost : group.costs()) {
            double unit =
                    cost.component() != null
                            ? unitPrices.getOrDefault(
                                    cost.component(), cost.component().getBaseAmount())
                            : parseAmount(cost.amount());
            double total = unit * qty;
            parts.add(formatAmount(total) + " " + ShopOfferPresentation.resolveCostName(cost));
        }
        return String.join(" + ", parts);
    }

    private void setQuantity(int newQty) {
        this.quantity = Math.max(1, Math.min(maxQuantity, newQty));
        refreshDynamicContent();
    }

    private void syncQuantityField() {
        if (quantityField == null) return;
        syncingQuantity = true;
        try {
            quantityField.range(1.0, maxQuantity);
            quantityField.value(quantity);
        } finally {
            syncingQuantity = false;
        }
    }

    private int affordableQuantity() {
        if (costGroups.isEmpty()) return maxQuantity;
        ShopCatalogElement.CostGroup group =
                costGroups.get(Math.min(activeGroupIndex, costGroups.size() - 1));
        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;
        Map<CostComponent, Double> unitPrices = resolveUnitPrices(group.groupId(), player);
        long best = maxQuantity;
        for (ShopCatalogElement.CostEntry cost : group.costs()) {
            double unit =
                    cost.component() != null
                            ? unitPrices.getOrDefault(
                                    cost.component(), cost.component().getBaseAmount())
                            : parseAmount(cost.amount());
            if (unit <= 1e-9) continue;
            long canPay = (long) Math.floor(checkCostBalance(cost) / unit + 1e-9);
            best = Math.min(best, canPay);
        }
        return (int) Math.max(1L, best);
    }

    private void executePurchase() {
        if (offer != null) {
            String groupId = "";
            if (!costGroups.isEmpty()) {
                groupId =
                        costGroups.get(Math.min(activeGroupIndex, costGroups.size() - 1)).groupId();
            }
            OverlayLayer feedbackLayer = host.overlay();
            String offerTitle = sourceCard.getTitle();
            int boughtQuantity = quantity;
            ShopNetworkManager.purchaseOffer(offer, groupId, quantity)
                    .whenComplete(
                            (success, error) -> {
                                Minecraft mc = Minecraft.getInstance();
                                if (mc == null) return;
                                boolean ok = error == null && Boolean.TRUE.equals(success);
                                mc.execute(
                                        () ->
                                                ShopToasts.show(
                                                        feedbackLayer,
                                                        ok
                                                                ? I18n.get(
                                                                        "shop.ui.purchase.toast.success",
                                                                        boughtQuantity,
                                                                        offerTitle)
                                                                : I18n.get(
                                                                        "shop.ui.purchase.toast.failed"),
                                                        ok));
                            });
        }
        close();
    }

    /** Closes this dialog and releases all reward and cost tooltips. */
    public void close() {
        if (closed) return;
        closed = true;
        serverPriceGeneration++;
        componentPanel.dispose();
        for (ShopComponentPanel panel : costPanels) panel.dispose();
        costPanels.clear();
        host.closeModal(this);
        super.dispose();
    }

    /** Releases owned tooltips when the containing screen is disposed. */
    @Override
    public void dispose() {
        close();
    }

    private Button createSmallButton(String text, Runnable action) {
        Button btn = new Button(text);
        ShopStyles.button(btn);
        btn.mouseCursor(MouseCursor.POINTER);
        btn.textPadding(6.0f, 1.0f);
        float w = text.length() > 1 ? 46.0f : 24.0f;
        btn.layout(style -> style.minWidth(w).height(20.0f).flexNone());
        btn.onClick(event -> action.run());
        return btn;
    }

    private double checkCostBalance(ShopCatalogElement.CostEntry cost) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return 0.0;
        Player player = mc.player;
        if (player == null) return 0.0;
        return ShopPurchasePolicy.checkCostBalance(cost, player);
    }

    private static double parseAmount(String str) {
        return ShopPurchasePolicy.parseAmount(str);
    }

    private static String formatAmount(double amount) {
        return ShopOfferPresentation.formatAmount(amount);
    }

    /** Selectable payment method card with non-interactive decorative content. */
    public static class PaymentMethodButton extends ShopContentButton {
        public PaymentMethodButton(Widget content) {
            super(content);
        }
    }

    /**
     * Плашка статуса стоимости ("✓ Хватает" / "✗ Не хватает: N"), отрисовываемая через DrawScope.
     */
    public static class CostStatusBadge extends WidgetBase {
        private final boolean enough;
        private final String text;
        private final float badgeWidth;

        public CostStatusBadge(boolean enough, double missing) {
            this.enough = enough;
            if (enough) {
                this.text = I18n.get("shop.ui.purchase.badge.enough");
            } else {
                this.text = I18n.get("shop.ui.purchase.badge.missing", formatAmount(missing));
            }
            Minecraft mc = Minecraft.getInstance();
            float fontW =
                    (mc != null && mc.font != null)
                            ? mc.font.width(this.text)
                            : (this.text.length() * 6.5f);
            this.badgeWidth = fontW + 14.0f;
            layout(style -> style.fixed(badgeWidth, 16.0f).alignSelf(Align.CENTER).flexNone());
        }

        public String getText() {
            return text;
        }

        public boolean isEnough() {
            return enough;
        }

        @Override
        public void measure(LayoutContext context) {
            if (visibility() == Visibility.COLLAPSED) {
                setDesiredSize(LayoutSize.ZERO);
                return;
            }
            setDesiredSize(resolveDesiredSize(context, badgeWidth, 16.0f));
        }

        @Override
        public void render(RenderContext context) {
            if (visibility() != Visibility.VISIBLE || context == null) return;
            DrawScope draw = new DrawScope(context, transform(), layoutBounds());
            RectView b = layoutBounds();
            float x = b.x();
            float y = b.y();
            float w = b.width();
            float h = b.height();
            if (w <= 0.0f || h <= 0.0f) return;
            ColorView bg =
                    enough
                            ? MutableColor.rgba255(46, 204, 113, 38)
                            : MutableColor.rgba255(231, 76, 60, 38);
            ColorView border =
                    enough
                            ? MutableColor.rgba255(46, 204, 113, 120)
                            : MutableColor.rgba255(231, 76, 60, 120);
            ColorView textColor =
                    enough ? ShopTheme.color(ShopTheme.SUCCESS) : ShopTheme.color(ShopTheme.DANGER);
            draw.roundedRectFilled(x, y, w, h, 3.0f, bg);
            draw.roundedRectStroke(x, y, w, h, 3.0f, border, 1.0f);
            draw.pushTextClip(
                    x + 1.0f, y + 1.0f, Math.max(0.0f, w - 2.0f), Math.max(0.0f, h - 2.0f));
            try {
                float textY = y + Math.max(0.0f, (h - 8.0f) * 0.5f);
                draw.addText(text, x + 6.0f, textY, Math.max(0.0f, w - 12.0f), h, textColor);
            } finally {
                draw.popClip();
            }
        }
    }
}
