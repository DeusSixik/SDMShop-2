package dev.sixik.sdmshop2.libs.shop.client.ui;

import dev.sixik.sdmshop2.utils.Ids;
import static org.junit.jupiter.api.Assertions.*;

import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.SDMShopClient;
import dev.sixik.sdmshop2.libs.shop.client.cache.ClientCache;
import dev.sixik.sdmshop2.libs.shop.client.cache.ShopClientCache;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopCatalogItem;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopCatalogQuery;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation;
import dev.sixik.sdmshop2.libs.shop.client.ui.modal.ShopPurchaseModal;
import dev.sixik.sdmshop2.libs.shop.client.ui.root.ShopCatalogElement;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopBadge;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopComponentPanel;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopItemWidget;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopStrikethroughLabel;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopWidgetTooltip;
import dev.sixik.sdmshop2.libs.shop.components.CommandRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemCostComponent;
import dev.sixik.sdmshop2.libs.shop.components.ItemRewardComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.conditions.PromoTimeComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.effects.DiscountComponent;
import dev.sixik.sdmshop2.libs.shop.components.promo.effects.PriceModifierPromoEffectComponent;
import dev.sixik.sdmshop2.libs.shop.register.ShopRegister;
import dev.sixik.unigui.api.core.FrameContext;
import dev.sixik.unigui.api.core.FramePhase;
import dev.sixik.unigui.api.event.EventPhase;
import dev.sixik.unigui.api.event.PointerEnteredEvent;
import dev.sixik.unigui.api.layout.LayoutContext;
import dev.sixik.unigui.api.math.MutableRect;
import dev.sixik.unigui.api.render.DrawList;
import dev.sixik.unigui.api.widget.Visibility;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.impl.render.DefaultRenderContext;
import dev.sixik.unigui.widgets.containers.Box;
import dev.sixik.unigui.widgets.containers.ChildContainer;
import dev.sixik.unigui.widgets.containers.ScrollView;
import dev.sixik.unigui.widgets.containers.VBox;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.unigui.widgets.feedback.Tooltip;
import dev.sixik.unigui.widgets.interaction.Button;
import dev.sixik.unigui.widgets.minecraft.MinecraftItemTooltip;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

class ShopUiRedesignTest {

    @BeforeAll
    static void initAll() {
        ShopRegister.init();
        ShopClientCache.setCache(ClientCache.load(Path.of("build/tmp/test_ui_redesign_cache.json")));
    }

    @AfterAll
    static void tearDownAll() {
        ShopClientCache.setCache(null);
    }

    @Test
    void bundleOffer_sixItems_fitWithoutScrollingInsideCardViewport() {
        ShopOffer offer = ShopOffer.create(UUID.randomUUID(), false);
        offer.addComponent(new ItemRewardComponent(Items.DIAMOND_HELMET, 1));
        offer.addComponent(new ItemRewardComponent(Items.DIAMOND_CHESTPLATE, 1));
        offer.addComponent(new ItemRewardComponent(Items.DIAMOND_LEGGINGS, 1));
        offer.addComponent(new ItemRewardComponent(Items.DIAMOND_BOOTS, 1));
        offer.addComponent(new ItemRewardComponent(Items.DIAMOND_SWORD, 1));
        offer.addComponent(new ItemRewardComponent(Items.SHIELD, 1));
        offer.addComponent(new ItemCostComponent(Items.EMERALD, 32));

        ShopCatalogElement card = new ShopCatalogElement(new ShopCatalogItem(offer), false, null);
        card.measure(new LayoutContext(180.0f, 400.0f));
        card.arrange(new MutableRect(0, 0, 180.0f, card.desiredSize().height()));

        List<ShopItemWidget> items = find(card, ShopItemWidget.class);
        // 6 reward items + 1 cost icon = 7 item widgets total
        assertEquals(7, items.size());

        ScrollView viewport = find(card, ScrollView.class).get(0);
        assertEquals(0.0f, viewport.maxScrollY(), 0.01f, "6 bundle items should fit in 2 rows without scrolling");
        assertEquals(0.0f, viewport.maxScrollX(), 0.01f);

        card.dispose();
    }

    @Test
    void activePromoDiscount_rendersStrikethroughBasePriceAndBadgeOnCardAndModal() {
        ShopOffer offer = ShopOffer.create(UUID.randomUUID(), false);
        offer.addComponent(new ItemRewardComponent(Items.DIAMOND, 4));
        ItemCostComponent cost = new ItemCostComponent(Items.EMERALD, 100);
        offer.addComponent(cost);

        PromoTimeComponent alwaysActive =
                new PromoTimeComponent(PromoTimeComponent.TimeMode.REAL_TIME_EPOCH, 0L, 0L);
        alwaysActive.setPromoId("weekend_sale");
        offer.addComponent(alwaysActive);

        DiscountComponent discount = new DiscountComponent(25.0);
        discount.setTargetPromoId("weekend_sale");
        offer.addComponent(discount);

        Map<CostComponent, Double> unitPrices =
                ShopOfferPresentation.resolveUnitPrices(offer, null, "", null);
        assertEquals(75.0, unitPrices.get(cost), 0.001);

        ShopCatalogElement card = new ShopCatalogElement(new ShopCatalogItem(offer), false, null);
        List<ShopStrikethroughLabel> strikes = find(card, ShopStrikethroughLabel.class);
        assertEquals(1, strikes.size());
        assertEquals("100", strikes.get(0).text());

        List<ShopBadge> badges = find(card, ShopBadge.class);
        assertFalse(badges.isEmpty());
        assertEquals("-25%", find(badges.get(0), Label.class).get(0).text());

        ShopPurchaseModal modal = new ShopPurchaseModal(card, () -> null);
        assertFalse(find(modal, ShopStrikethroughLabel.class).isEmpty());
        modal.close();
        card.dispose();
    }

    @Test
    void priceModifierPromo_addsDynamicBadgeWhenNoDiscountComponentExists() {
        ShopOffer offer = ShopOffer.create(UUID.randomUUID(), false);
        offer.addComponent(new ItemRewardComponent(Items.GOLD_INGOT, 8));
        ItemCostComponent cost = new ItemCostComponent(Items.EMERALD, 40);
        offer.addComponent(cost);

        PromoTimeComponent active =
                new PromoTimeComponent(PromoTimeComponent.TimeMode.REAL_TIME_EPOCH, 0L, 0L);
        active.setPromoId("flash");
        offer.addComponent(active);

        PriceModifierPromoEffectComponent mod =
                new PriceModifierPromoEffectComponent(
                        PriceModifierPromoEffectComponent.Operation.ADD_PERCENT, -50.0);
        mod.setTargetPromoId("flash");
        offer.addComponent(mod);

        ShopCatalogElement card = new ShopCatalogElement(new ShopCatalogItem(offer), false, null);
        List<ShopBadge> badges = find(card, ShopBadge.class);
        assertEquals(1, badges.size());
        assertEquals("-50%", find(badges.get(0), Label.class).get(0).text());
        assertEquals("40", find(card, ShopStrikethroughLabel.class).get(0).text());
        card.dispose();
    }

    @Test
    void multiplePaymentMethods_renderPaymentCardsInPurchaseModalAndDiscountFilterWorks() {
        ShopOffer discountedOffer = ShopOffer.create(UUID.randomUUID(), false);
        discountedOffer.addComponent(new ItemRewardComponent(Items.ELYTRA, 1));
        ItemCostComponent c1 = new ItemCostComponent(Items.DIAMOND, 20);
        c1.setGroupId("diamonds");
        ItemCostComponent c2 = new ItemCostComponent(Items.EMERALD, 64);
        c2.setGroupId("emeralds");
        discountedOffer.addComponent(c1);
        discountedOffer.addComponent(c2);

        PromoTimeComponent active =
                new PromoTimeComponent(PromoTimeComponent.TimeMode.REAL_TIME_EPOCH, 0L, 0L);
        active.setPromoId("sale");
        discountedOffer.addComponent(active);
        DiscountComponent discount = new DiscountComponent(20.0);
        discount.setTargetPromoId("sale");
        discountedOffer.addComponent(discount);

        ShopOffer plainOffer = ShopOffer.create(UUID.randomUUID(), false);
        plainOffer.addComponent(new ItemRewardComponent(Items.STONE, 16));
        plainOffer.addComponent(new ItemCostComponent(Items.EMERALD, 2));

        List<ShopCatalogItem> filtered =
                ShopCatalogQuery.select(
                        List.of(new ShopCatalogItem(discountedOffer), new ShopCatalogItem(plainOffer)),
                        "ALL",
                        "",
                        false,
                        true,
                        false,
                        null);
        assertEquals(1, filtered.size());
        assertEquals(discountedOffer.getUUID(), filtered.get(0).uuid);

        ShopCatalogElement card = new ShopCatalogElement(filtered.get(0), false, null);
        ShopPurchaseModal modal = new ShopPurchaseModal(card, () -> null);
        List<ShopPurchaseModal.PaymentMethodButton> methodButtons =
                find(modal, ShopPurchaseModal.PaymentMethodButton.class);
        assertEquals(2, methodButtons.size());
        methodButtons.get(1).click();
        modal.close();
        card.dispose();
    }

    @Test
    void shopScreen_filtersToggleAndSyncOfferCounter() {
        try (ShopScreen screen = new ShopScreen()) {
            screen.createScreen();
            assertTrue(screen.toggleDiscountsOnly());
            assertTrue(screen.toolPanel().isDiscountsActive());
            assertFalse(screen.toggleDiscountsOnly());
            assertFalse(screen.toolPanel().isDiscountsActive());

            assertTrue(screen.toggleAffordableOnly());
            assertTrue(screen.toolPanel().isAffordableActive());
            assertFalse(screen.toggleAffordableOnly());
            assertFalse(screen.toolPanel().isAffordableActive());
        }
    }

    @Test
    void sidebarPanels_stayWithinBoundsAndHaveNoCategoryDots() {
        ShopInstance prev = SDMShopClient.Shop;
        try {
            ShopInstance shop =
                    ShopInstance.createManager(Ids.of("sdm", "sidebar_bounds"), true);
            for (int i = 0; i < 15; i++) {
                shop.getCategories()
                        .addCategory(
                                new CatalogComponent(
                                        "Very Long Category Name Number " + i));
            }
            shop.getCategories().reindex();
            SDMShopClient.Shop = shop;

            try (ShopScreen screen = new ShopScreen()) {
                OverlayLayer root = (OverlayLayer) screen.createScreen().root();
                root.measure(new LayoutContext(640.0f, 360.0f));
                root.arrange(new MutableRect(0.0f, 0.0f, 640.0f, 360.0f));

                List<ScrollView> scrolls = find(root, ScrollView.class);
                for (ScrollView sv : scrolls) {
                    Widget parent = sv.parent();
                    assertNotNull(parent);
                    assertTrue(
                            sv.layoutBounds().y() + sv.layoutBounds().height()
                                    <= parent.layoutBounds().y()
                                            + parent.layoutBounds().height()
                                            + 0.01f,
                            "ScrollView must not overflow its parent card");
                    assertTrue(
                            sv.layoutBounds().x() + sv.layoutBounds().width()
                                    <= parent.layoutBounds().x()
                                            + parent.layoutBounds().width()
                                            + 0.01f);
                }
                for (Button catBtn : screen.rootPanel().getCategoryButtons().values()) {
                    assertTrue(
                            find(catBtn, Box.class).stream()
                                    .noneMatch(
                                            b ->
                                                    Math.abs(b.layoutBounds().width() - 5.0f)
                                                            < 0.1f),
                            "Category buttons must not render dot markers");
                }
            }
        } finally {
            SDMShopClient.Shop = prev;
        }
    }

    @Test
    void paymentSwitcher_tooltipPersistsAfterSelection() {
        ShopOffer offer = ShopOffer.create(UUID.randomUUID(), false);
        offer.addComponent(new ItemRewardComponent(Items.DIAMOND, 1));
        ItemCostComponent c1 = new ItemCostComponent(Items.EMERALD, 5);
        c1.setGroupId("g1");
        ItemCostComponent c2 = new ItemCostComponent(Items.GOLD_INGOT, 10);
        c2.setGroupId("g2");
        ItemCostComponent c3 = new ItemCostComponent(Items.IRON_INGOT, 20);
        c3.setGroupId("g3");
        offer.addComponent(c1);
        offer.addComponent(c2);
        offer.addComponent(c3);

        ShopCatalogElement card = new ShopCatalogElement(new ShopCatalogItem(offer), false, null);
        OverlayLayer overlay = new OverlayLayer();
        card.attachTooltips(overlay);

        Button firstBtn = (Button) card.getPricesBox().children().get(1);
        List<Tooltip> tipsBefore =
                find(overlay, Tooltip.class).stream()
                        .filter(t -> !(t instanceof MinecraftItemTooltip))
                        .toList();
        assertEquals(1, tipsBefore.size());
        assertSame(firstBtn, tipsBefore.get(0).anchor());

        // Open 3-option dropdown and select variant 2
        firstBtn.click();
        List<ShopCatalogElement.CostOptionButton> options =
                find(overlay, ShopCatalogElement.CostOptionButton.class);
        assertEquals(3, options.size());
        options.get(1).click();
        assertEquals(1, card.getActiveCostGroupIndex());

        Button secondBtn = (Button) card.getPricesBox().children().get(1);
        List<Tooltip> tipsAfter =
                find(overlay, Tooltip.class).stream()
                        .filter(t -> !(t instanceof MinecraftItemTooltip))
                        .toList();
        assertEquals(1, tipsAfter.size());
        assertSame(secondBtn, tipsAfter.get(0).anchor());
        ShopWidgetTooltip visualTip = assertInstanceOf(ShopWidgetTooltip.class, tipsAfter.get(0));
        assertEquals(3, find(visualTip.getContent(), ShopComponentPanel.class).size());
        overlay.measure(new LayoutContext(640.0f, 360.0f));
        overlay.arrange(new MutableRect(0.0f, 0.0f, 640.0f, 360.0f));
        assertTrue(visualTip.desiredSize().width() > 40.0f);
        assertTrue(visualTip.desiredSize().height() > 40.0f);
        assertTrue(visualTip.getContent().layoutBounds().width() > 30.0f);
        assertTrue(visualTip.getContent().layoutBounds().height() > 30.0f);

        card.dispose();
    }

    @Test
    void commandReward_withoutCustomName_isOmittedAndEmptyShowcaseCollapsed() {
        ShopOffer silentCmdOffer = ShopOffer.create(UUID.randomUUID(), false);
        silentCmdOffer.addComponent(new CommandRewardComponent("/say hi", CommandRewardComponent.EMPTY));
        silentCmdOffer.addComponent(new CommandRewardComponent("/say hi2", ""));
        silentCmdOffer.addComponent(new ItemCostComponent(Items.EMERALD, 1));

        assertTrue(ShopOfferPresentation.resolveRenderElements(silentCmdOffer).isEmpty());

        ShopCatalogElement card =
                new ShopCatalogElement(new ShopCatalogItem(silentCmdOffer), false, null);
        card.applyQueuedMutations();
        assertEquals(Visibility.COLLAPSED, card.children().get(1).visibility());
        assertTrue(find(card, Label.class).stream().noneMatch(l -> "Command".equals(l.text())));
        card.dispose();

        ShopOffer namedCmdOffer = ShopOffer.create(UUID.randomUUID(), false);
        namedCmdOffer.addComponent(new CommandRewardComponent("/time set day", "Daytime"));
        assertEquals(1, ShopOfferPresentation.resolveRenderElements(namedCmdOffer).size());

        ShopOffer bundleOffer = ShopOffer.create(UUID.randomUUID(), false);
        bundleOffer.addComponent(new ItemRewardComponent(Items.DIAMOND, 1));
        bundleOffer.addComponent(new ItemRewardComponent(Items.EMERALD, 1));
        ShopCatalogElement bundleCard =
                new ShopCatalogElement(new ShopCatalogItem(bundleOffer), false, null);
        assertTrue(find(bundleCard, Label.class).stream().noneMatch(l -> "×2".equals(l.text())));
        bundleCard.dispose();
    }

    @Test
    void widgetTooltip_tracksScrollWithoutContentDrift() {
        VBox list = new VBox();
        list.layout(s -> s.padding(0.0f));
        Box topSpacer = new Box();
        topSpacer.layout(s -> s.width(120.0f).height(80.0f));
        Button anchor = new Button("Pay");
        anchor.layout(s -> s.width(80.0f).height(20.0f));
        Box bottomSpacer = new Box();
        bottomSpacer.layout(s -> s.width(120.0f).height(300.0f));
        list.addChild(topSpacer);
        list.addChild(anchor);
        list.addChild(bottomSpacer);

        ScrollView scrollView = new ScrollView(list);
        scrollView.layout(s -> s.width(200.0f).height(160.0f));
        OverlayLayer overlay = new OverlayLayer(scrollView);

        VBox tipContent = new VBox();
        tipContent.addChild(new Label("Option 1"));
        tipContent.addChild(new Label("Option 2"));
        ShopWidgetTooltip tooltip = new ShopWidgetTooltip(anchor, tipContent, null);
        overlay.addOverlay(tooltip);

        overlay.measure(new LayoutContext(640.0f, 360.0f));
        overlay.arrange(new MutableRect(0.0f, 0.0f, 640.0f, 360.0f));

        anchor.handle(
                new PointerEnteredEvent(
                        anchor, anchor, EventPhase.TARGET, 40.0f, 90.0f, 40.0f, 10.0f, 0));
        assertTrue(tooltip.showing());

        float initialTipY = tooltip.layoutBounds().y();
        assertEquals(tooltip.layoutBounds().x() + 6.0f, tipContent.layoutBounds().x(), 0.05f);
        assertEquals(initialTipY + 6.0f, tipContent.layoutBounds().y(), 0.05f);

        // Scroll while anchor stays visible: tick updates tooltip and keeps content locked to it
        scrollView.scrollTo(0.0f, 30.0f);
        overlay.tick(new FrameContext(1L, 0.016f, 0.0f, FramePhase.ANIMATION));
        assertTrue(tooltip.showing());
        float scrolledTickTipY = tooltip.layoutBounds().y();
        assertTrue(scrolledTickTipY < initialTipY, "tooltip should follow scrolled anchor");
        assertEquals(tooltip.layoutBounds().x() + 6.0f, tipContent.layoutBounds().x(), 0.05f);
        assertEquals(scrolledTickTipY + 6.0f, tipContent.layoutBounds().y(), 0.05f);

        // Scroll again and render immediately before tick: render syncs both surface and content
        scrollView.scrollTo(0.0f, 55.0f);
        overlay.render(new DefaultRenderContext(new DrawList()));
        assertTrue(tooltip.showing());
        float renderedTipY = tooltip.layoutBounds().y();
        assertTrue(renderedTipY < scrolledTickTipY);
        assertEquals(tooltip.layoutBounds().x() + 6.0f, tipContent.layoutBounds().x(), 0.05f);
        assertEquals(renderedTipY + 6.0f, tipContent.layoutBounds().y(), 0.05f);

        // Scroll anchor completely out of viewport: tooltip hides even if pointer hasn't left yet
        scrollView.scrollTo(0.0f, 150.0f);
        assertFalse(tooltip.showing());

        overlay.dispose();
    }

    private static <T extends Widget> List<T> find(Widget root, Class<T> type) {
        if (root instanceof ChildContainer panel) panel.applyQueuedMutations();
        List<T> found = new ArrayList<>();
        if (type.isInstance(root)) found.add(type.cast(root));
        for (Widget child : root.children()) found.addAll(find(child, type));
        return found;
    }
}
