package dev.sixik.sdmshop2.libs.shop.client.ui.root;

import dev.sixik.sdmshop2.utils.McCompat;

import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.SDMShopClient;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopScreen;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopScreenController;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopCatalogItem;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopCatalogQuery;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopScreenElement;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopUiContext;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopEditorState;
import dev.sixik.sdmshop2.libs.shop.client.ui.modal.ShopPurchaseModal;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopStyles;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopContentButton;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopItemWidget;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
import dev.sixik.sdmshop2.libs.shop.network.ShopNetworkManager;
import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.api.layout.AlignContent;
import dev.sixik.unigui.api.layout.Alignment;
import dev.sixik.unigui.api.layout.Justify;
import dev.sixik.unigui.api.layout.Overflow;
import dev.sixik.unigui.api.render.SimpleTextureHandle;
import dev.sixik.unigui.api.text.TextOverflowMode;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.widgets.containers.Box;
import dev.sixik.unigui.widgets.containers.GridBox;
import dev.sixik.unigui.widgets.containers.HBox;
import dev.sixik.unigui.widgets.containers.PanelWidget;
import dev.sixik.unigui.widgets.containers.ScrollView;
import dev.sixik.unigui.widgets.containers.VBox;
import dev.sixik.unigui.widgets.display.ImageView;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.unigui.widgets.interaction.Button;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Основная панель магазина:
 * - Левая колонка: Категории (сверху, с индикаторами и счётчиками) и Кошелёк игрока (снизу)
 * - Центральная область: Адаптивная витрина предложений магазина
 */
public class ShopRootPanel implements ShopScreenElement {
    /** Actions and overlays of the owning window; null uses the compatibility facade. */
    private final ShopUiContext context;

    /** Creates a standalone panel using the default window actions. */
    public ShopRootPanel() {
        this(null);
    }

    /**
     * Creates a panel for a specific window.
     *
     * @param context owning window, or null for legacy integration.
     */
    public ShopRootPanel(ShopUiContext context) {
        this.context = context;
    }

    private ShopUiContext context() {
        return context != null ? context : ShopScreenController.context();
    }

    public static final String CAT_ALL = "ALL";

    public record CategoryEntry(
            String id,
            String displayName,
            CatalogComponent.IconType iconType,
            @Nullable ItemStack iconItem,
            @Nullable ResourceLocation iconTexture,
            int offerCount) {
        public CategoryEntry(String id, String displayName) {
            this(id, displayName, CatalogComponent.IconType.NONE, null, null, 0);
        }

        public CategoryEntry(
                String id,
                String displayName,
                CatalogComponent.IconType iconType,
                @Nullable ItemStack iconItem,
                @Nullable ResourceLocation iconTexture) {
            this(id, displayName, iconType, iconItem, iconTexture, 0);
        }
    }

    /** Compatibility model; new integrations may use {@link ShopCatalogItem}. */
    public static class CatalogItemModel extends ShopCatalogItem {
        public CatalogItemModel(ShopOffer offer) {
            super(offer);
        }

        public CatalogItemModel(
                UUID uuid,
                String categoryId,
                String title,
                List<ItemStack> rewards,
                List<ShopCatalogElement.CostGroup> costGroups,
                double discountPercent) {
            super(uuid, categoryId, title, rewards, costGroups, discountPercent);
        }
    }

    private String selectedCategoryId = CAT_ALL;
    private String currentSearchQuery = "";
    private boolean favoritesFirst = false;
    private boolean discountsOnly = false;
    private boolean affordableOnly = false;
    private int totalOfferCount = 0;
    private int filteredOfferCount = 0;

    private VBox categoriesPanel;
    private final Map<String, Button> categoryButtons = new LinkedHashMap<>();
    private ShopCurrencyPanel moneyPanel;
    private ScrollView catalogScroll;
    private GridBox itemsGrid;
    private final List<ShopCatalogElement> currentCards = new ArrayList<>();
    private long priceFetchGeneration = 0L;

    @Override
    public Widget initWidget(PanelWidget root) {
        currentCards.clear();
        categoryButtons.clear();

        HBox mainContainer = new HBox();
        mainContainer.layout(style -> style.expand().padding(0.0f).gap(6.0f));

        // --- 1. Левая колонка (Категории + Кошелёк) ---
        VBox leftSidebar = new VBox();
        leftSidebar.layout(style -> style.width(170.0f).flexNone().gap(6.0f).overflow(Overflow.HIDDEN));

        // Карточка категорий
        VBox categoriesCard = new VBox();
        ShopStyles.surface(
                categoriesCard,
                ShopTheme.BG_SURFACE,
                ShopTheme.BORDER_SUBTLE,
                ShopTheme.RADIUS_PANEL);
        categoriesCard.layout(style -> style.expand().minHeight(0.0f).overflow(Overflow.HIDDEN));

        categoriesCard.addChild(
                createSectionHeader(
                        I18n.get("shop.ui.tabs.categories_title"), ShopTheme.GOLD_PRIMARY));

        categoriesPanel = new VBox();
        categoriesPanel.layout(
                style ->
                        style.padding(4.0f, 2.0f, 4.0f, 4.0f)
                                .gap(2.0f)
                                .widthPercent(100.0f)
                                .minWidth(0.0f)
                                .overflowX(Overflow.HIDDEN));
        buildCategoriesList();

        ScrollView categoriesPanelScroll =
                ShopStyles.scrollView(
                        new ScrollView(categoriesPanel).scrollStep(18.0f), 4.0f);
        categoriesPanelScroll.layout(
                layout ->
                        layout.widthPercent(100.0f)
                                .expand()
                                .minWidth(0.0f)
                                .minHeight(0.0f)
                                .overflowX(Overflow.HIDDEN)
                                .overflowY(Overflow.AUTO));
        categoriesCard.addChild(categoriesPanelScroll);

        // Карточка кошелька игрока
        VBox moneyCard = new VBox();
        ShopStyles.surface(
                moneyCard, ShopTheme.BG_SURFACE, ShopTheme.BORDER_SUBTLE, ShopTheme.RADIUS_PANEL);
        moneyCard.layout(
                style -> style.heightPercent(38.0f).minHeight(0.0f).overflow(Overflow.HIDDEN));

        moneyCard.addChild(
                createSectionHeader(I18n.get("shop.ui.tabs.money_title"), ShopTheme.SUCCESS));

        moneyPanel = new ShopCurrencyPanel();
        moneyPanel.layout(
                style ->
                        style.padding(4.0f, 2.0f, 4.0f, 6.0f)
                                .gap(3.0f)
                                .widthPercent(100.0f)
                                .minWidth(0.0f)
                                .overflowX(Overflow.HIDDEN));
        refreshCurrencies();

        ScrollView moneyPanelScroll =
                ShopStyles.scrollView(
                        new ScrollView(moneyPanel).scrollStep(18.0f), 4.0f);
        moneyPanelScroll.layout(
                layout ->
                        layout.widthPercent(100.0f)
                                .expand()
                                .minWidth(0.0f)
                                .minHeight(0.0f)
                                .overflowX(Overflow.HIDDEN)
                                .overflowY(Overflow.AUTO));
        moneyCard.addChild(moneyPanelScroll);

        leftSidebar.addChild(categoriesCard);
        leftSidebar.addChild(moneyCard);

        // --- 2. Центральная панель (Каталог товаров) ---
        VBox catalogPanel = new VBox();
        ShopStyles.surface(
                catalogPanel,
                ShopTheme.BG_CATALOG,
                ShopTheme.BORDER_SUBTLE,
                ShopTheme.RADIUS_PANEL);
        catalogPanel.layout(style -> style.expand().padding(4.0f).gap(6.0f));

        // Адаптивная сетка: столбцов столько, сколько карточек минимальной ширины влезает в каталог.
        // На узком экране — 1-2 столбца, на широком — сколько поместится (не больше ShopTheme.GRID_MAX_COLUMNS).
        itemsGrid = new GridBox();
        itemsGrid.columns(3);
        itemsGrid.minColumnWidth(ShopTheme.GRID_CARD_MIN_WIDTH);
        itemsGrid.maxColumns(ShopTheme.GRID_MAX_COLUMNS);
        itemsGrid.horizontalSpacing(10.0f);
        itemsGrid.verticalSpacing(10.0f);
        itemsGrid.layout(
                style ->
                        style.alignContent(AlignContent.START)
                                .gap(10.0f)
                                .padding(6.0f)
                                .widthPercent(100.0f));

        catalogScroll =
                ShopStyles.scrollView(
                        new ScrollView(itemsGrid).scrollStep(24.0f), 4.0f);
        catalogScroll.layout(
                layout -> layout.fill().overflowX(Overflow.HIDDEN).overflowY(Overflow.AUTO));
        catalogPanel.addChild(catalogScroll);

        mainContainer.addChild(leftSidebar);
        mainContainer.addChild(catalogPanel);

        refreshOffers();
        root.addChild(mainContainer);
        return mainContainer;
    }

    /**
     * Creates a quiet section caption: a small colored dot followed by muted text.
     *
     * @param title caption text.
     * @param accentArgb ARGB color of the leading dot.
     * @return header row.
     */
    private static HBox createSectionHeader(String title, int accentArgb) {
        HBox header = new HBox();
        header.layout(
                style ->
                        style.height(22.0f)
                                .widthPercent(100.0f)
                                .padding(10.0f, 0.0f)
                                .gap(6.0f)
                                .alignItems(Align.CENTER)
                                .flexNone());
        Box dot = new Box();
        ShopStyles.surface(dot, accentArgb, ShopTheme.withAlpha(accentArgb, 0.35f), 2.5f);
        dot.layout(style -> style.fixed(5.0f, 5.0f).flexNone());
        header.addChild(dot);
        header.addChild(ShopStyles.caption(title, ShopTheme.TEXT_SECONDARY));
        return header;
    }

    /** Category row with decorative content and one pointer target. */
    public static class CategoryButton extends ShopContentButton {
        private final Label label;
        private @Nullable Box accentIndicator;
        private @Nullable Label countLabel;

        public CategoryButton(Widget content, Label label) {
            this(content, label, null, null);
        }

        public CategoryButton(
                Widget content,
                Label label,
                @Nullable Box accentIndicator,
                @Nullable Label countLabel) {
            super(content);
            this.label = label;
            this.accentIndicator = accentIndicator;
            this.countLabel = countLabel;
        }

        public Label getLabel() {
            return label;
        }

        public @Nullable Box getAccentIndicator() {
            return accentIndicator;
        }

        public @Nullable Label getCountLabel() {
            return countLabel;
        }
    }

    public void buildCategoriesList() {
        if (categoriesPanel == null) return;
        categoriesPanel.clearChildren();
        categoryButtons.clear();

        List<CatalogItemModel> allOffers = getAllItems();
        Map<String, Integer> categoryCounts = new HashMap<>();
        for (CatalogItemModel item : allOffers) {
            String cid = item.categoryId != null ? item.categoryId.toLowerCase(Locale.ROOT) : "all";
            categoryCounts.merge(cid, 1, Integer::sum);
        }

        List<CategoryEntry> categories = new ArrayList<>();
        categories.add(
                new CategoryEntry(
                        CAT_ALL,
                        I18n.get("shop.ui.tabs.button.all"),
                        CatalogComponent.IconType.NONE,
                        null,
                        null,
                        allOffers.size()));
        Set<String> seenIds = new HashSet<>();
        seenIds.add(CAT_ALL.toLowerCase(Locale.ROOT));

        ShopInstance shop = SDMShopClient.Shop;
        if (shop != null
                && shop.hasComponent(
                        dev.sixik.sdmshop2.libs.shop.components.misc.ShopCategoriesContainerComponent
                                .class)
                && shop.getCategories() != null) {
            List<CatalogComponent> comps = shop.getCategories().getCatalogsComponents();
            if (comps != null && !comps.isEmpty()) {
                for (CatalogComponent comp : comps) {
                    if (comp.getId() != null && !comp.getId().isBlank()) {
                        String idKey = comp.getId().toLowerCase(Locale.ROOT);
                        if (seenIds.add(idKey)) {
                            String name =
                                    McCompat.hasTranslation(comp.getId())
                                            ? Component.translatable(comp.getId()).getString()
                                            : comp.getId();
                            CatalogComponent.IconType iconType =
                                    comp.getIconType() != null
                                            ? comp.getIconType()
                                            : CatalogComponent.IconType.NONE;
                            ItemStack iconItem = comp.getIconItem();
                            ResourceLocation iconTex = comp.getIconTexture();
                            categories.add(
                                    new CategoryEntry(
                                            comp.getId(),
                                            name,
                                            iconType,
                                            iconItem,
                                            iconTex,
                                            categoryCounts.getOrDefault(idKey, 0)));
                        }
                    }
                }
            }
        }
        if (!seenIds.contains(this.selectedCategoryId.toLowerCase(Locale.ROOT))) {
            this.selectedCategoryId = CAT_ALL;
        }
        boolean anyHasIcon =
                categories.stream().anyMatch(ShopRootPanel::hasVisibleCategoryIcon);
        for (CategoryEntry cat : categories) {
            Button btn = createCategoryBtn(cat, anyHasIcon);
            categoryButtons.put(cat.id(), btn);
            categoriesPanel.addChild(btn);
        }
    }

    private static boolean hasVisibleCategoryIcon(CategoryEntry entry) {
        if (entry.iconType() == CatalogComponent.IconType.ITEM
                && entry.iconItem() != null
                && !entry.iconItem().isEmpty()) {
            return true;
        }
        return entry.iconType() == CatalogComponent.IconType.TEXTURE
                && entry.iconTexture() != null
                && !CatalogComponent.isEmptyIconTexture(entry.iconTexture());
    }

    private Button createCategoryBtn(CategoryEntry entry, boolean reserveIconSpace) {
        HBox row = new HBox();
        row.layout(
                style ->
                        style.alignItems(Align.CENTER)
                                .justifyContent(Justify.SPACE_BETWEEN)
                                .widthPercent(100.0f)
                                .minWidth(0.0f)
                                .overflow(Overflow.HIDDEN)
                                .gap(4.0f));

        HBox leftPart = new HBox();
        leftPart.layout(
                style ->
                        style.alignItems(Align.CENTER)
                                .gap(5.0f)
                                .minWidth(0.0f)
                                .overflow(Overflow.HIDDEN)
                                .flexGrow(1.0f)
                                .flexShrink(1.0f));

        Box accentBar = new Box();
        accentBar.themeEnabled(false);
        accentBar.boxVisualEnabled(true);
        accentBar.backgroundVisible(true);
        accentBar.borderVisible(false);
        accentBar.radius(1.0f);
        accentBar.layout(style -> style.fixed(2.0f, 14.0f).flexNone());
        leftPart.addChild(accentBar);

        boolean hasIcon = false;
        if (entry.iconType() == CatalogComponent.IconType.ITEM
                && entry.iconItem() != null
                && !entry.iconItem().isEmpty()) {
            ShopItemWidget itemWidget = new ShopItemWidget(entry.iconItem(), 14.0f);
            itemWidget.decorations(false);
            itemWidget.layout(s -> s.fixed(14.0f, 14.0f).flexNone());
            leftPart.addChild(itemWidget);
            hasIcon = true;
        } else if (entry.iconType() == CatalogComponent.IconType.TEXTURE
                && entry.iconTexture() != null
                && !CatalogComponent.isEmptyIconTexture(entry.iconTexture())) {
            String tex = entry.iconTexture().toString();
            ImageView img = new ImageView(new SimpleTextureHandle(tex, 14, 14, tex));
            img.layout(s -> s.fixed(14.0f, 14.0f).flexNone());
            leftPart.addChild(img);
            hasIcon = true;
        }
        if (!hasIcon && reserveIconSpace) {
            Box iconSpacer = new Box();
            iconSpacer.layout(style -> style.fixed(14.0f, 14.0f).flexNone());
            leftPart.addChild(iconSpacer);
        }

        Label label = new Label(entry.displayName());
        label.overflowMode(TextOverflowMode.ELLIPSIS);
        label.textAlignment(Alignment.START);
        label.layout(
                s -> s.minWidth(0.0f).flexGrow(1.0f).flexShrink(1.0f));
        leftPart.addChild(label);

        Label countLbl = new Label(String.valueOf(entry.offerCount()));
        HBox countPill = new HBox();
        ShopStyles.surface(countPill, ShopTheme.BG_PILL, 0x00000000, ShopTheme.RADIUS_PILL);
        countPill.borderVisible(false);
        countPill.layout(
                s ->
                        s.height(13.0f)
                                .minWidth(18.0f)
                                .padding(4.0f, 0.0f)
                                .alignSelf(Align.CENTER)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.CENTER)
                                .flexNone());
        countPill.addChild(countLbl);

        row.addChild(leftPart);
        row.addChild(countPill);
        row.applyQueuedMutations();

        CategoryButton btn = new CategoryButton(row, label, accentBar, countLbl);
        btn.themeEnabled(false);
        btn.boxVisualEnabled(true);
        btn.backgroundVisible(true);
        btn.borderVisible(true);
        btn.borderWidth(ShopTheme.BORDER_WIDTH_THIN);
        btn.radius(ShopTheme.RADIUS_BUTTON);
        btn.focusRingVisible(false);
        btn.mouseCursor(dev.sixik.unigui.api.input.MouseCursor.POINTER);
        btn.textPadding(5.0f, 2.0f);
        btn.layout(
                style ->
                        style.height(24.0f)
                                .widthPercent(100.0f)
                                .minWidth(0.0f)
                                .overflow(Overflow.HIDDEN)
                                .flexNone());
        updateCategoryButtonStyle(btn, entry.id().equalsIgnoreCase(selectedCategoryId));
        btn.onClick(event -> selectCategory(entry.id()));
        return btn;
    }

    public void selectCategory(String categoryId) {
        if (categoryId == null || categoryId.isBlank()) categoryId = CAT_ALL;
        this.selectedCategoryId = categoryId;
        for (Map.Entry<String, Button> e : categoryButtons.entrySet()) {
            updateCategoryButtonStyle(
                    e.getValue(), e.getKey().equalsIgnoreCase(this.selectedCategoryId));
        }
        refreshOffers();
        if (context instanceof ShopScreen shopScreen) {
            shopScreen.syncOfferCount();
        }
    }

    public void resetViewState() {
        this.selectedCategoryId = CAT_ALL;
        this.currentSearchQuery = "";
        this.favoritesFirst = false;
        this.discountsOnly = false;
        this.affordableOnly = false;
        refreshOffers();
    }

    private void updateCategoryButtonStyle(Button btn, boolean isSelected) {
        btn.background().setArgb(isSelected ? ShopTheme.GOLD_SUBTLE_BG : 0x00000000);
        btn.hoverBackground()
                .setArgb(isSelected ? ShopTheme.withAlpha(ShopTheme.GOLD_PRIMARY, 0.22f) : ShopTheme.BG_CARD_HOVER);
        btn.pressedBackground().setArgb(ShopTheme.withAlpha(ShopTheme.GOLD_PRIMARY, 0.3f));
        btn.borderColor().setArgb(isSelected ? ShopTheme.GOLD_SOFT_BORDER : 0x00000000);
        btn.textColor().setArgb(isSelected ? ShopTheme.TEXT_GOLD : ShopTheme.TEXT_SECONDARY);
        if (btn instanceof CategoryButton catBtn) {
            if (catBtn.getLabel() != null) {
                catBtn.getLabel()
                        .color()
                        .setArgb(isSelected ? ShopTheme.TEXT_GOLD : ShopTheme.TEXT_SECONDARY);
            }
            if (catBtn.getAccentIndicator() != null) {
                catBtn.getAccentIndicator()
                        .background()
                        .setArgb(isSelected ? ShopTheme.GOLD_PRIMARY : 0x00000000);
            }
            Label count = catBtn.getCountLabel();
            if (count != null) {
                count.color().setArgb(isSelected ? ShopTheme.TEXT_GOLD : ShopTheme.TEXT_MUTED);
                if (count.parent() instanceof Box pill) {
                    pill.background()
                            .setArgb(
                                    isSelected
                                            ? ShopTheme.withAlpha(ShopTheme.GOLD_PRIMARY, 0.2f)
                                            : ShopTheme.BG_PILL);
                }
            }
        }
    }

    public void setSearchQuery(String query) {
        this.currentSearchQuery = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        refreshOffers();
    }

    public boolean toggleFavoritesFirst() {
        this.favoritesFirst = !this.favoritesFirst;
        refreshOffers();
        return this.favoritesFirst;
    }

    public boolean isFavoritesFirst() {
        return favoritesFirst;
    }

    public boolean toggleDiscountsOnly() {
        this.discountsOnly = !this.discountsOnly;
        refreshOffers();
        return this.discountsOnly;
    }

    public boolean isDiscountsOnly() {
        return discountsOnly;
    }

    public boolean toggleAffordableOnly() {
        this.affordableOnly = !this.affordableOnly;
        refreshOffers();
        return this.affordableOnly;
    }

    public boolean isAffordableOnly() {
        return affordableOnly;
    }

    public int getTotalOfferCount() {
        return totalOfferCount;
    }

    public int getFilteredOfferCount() {
        return filteredOfferCount;
    }

    public void onFavoritesChanged(UUID offerId, boolean favorite) {
        if (favoritesFirst) {
            refreshOffers();
        } else {
            for (ShopCatalogElement card : currentCards) {
                if (offerId != null && offerId.equals(card.getOfferUuid())) {
                    card.setFavorite(favorite);
                    break;
                }
            }
        }
    }

    /** Refreshes the reusable currency balance view when mounted. */
    public void refreshCurrencies() {
        if (moneyPanel == null) return;
        moneyPanel.refreshCurrencies();
        for (ShopCatalogElement card : currentCards) card.updateBuyButtonState();
    }

    public void refreshOffers() {
        if (itemsGrid == null) return;
        OverlayLayer overlay = context().overlay();
        for (ShopCatalogElement card : currentCards) {
            card.detachTooltips(overlay);
            card.dispose();
        }
        currentCards.clear();
        itemsGrid.clearChildren();

        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;

        List<CatalogItemModel> allItems = getAllItems();
        this.totalOfferCount = allItems.size();

        List<CatalogItemModel> filtered =
                ShopCatalogQuery.select(
                        allItems,
                        selectedCategoryId,
                        currentSearchQuery,
                        favoritesFirst,
                        discountsOnly,
                        affordableOnly,
                        player);
        this.filteredOfferCount = filtered.size();

        // Пустой каталог — одна ячейка на всю ширину; иначе адаптивные столбцы.
        itemsGrid.minColumnWidth(filtered.isEmpty() ? 0.0f : ShopTheme.GRID_CARD_MIN_WIDTH);
        itemsGrid.columns(filtered.isEmpty() ? 1 : 3);

        if (filtered.isEmpty()) {
            itemsGrid.addChild(createEmptyState());
        } else {
            List<ShopOffer> liveOffers = new ArrayList<>();
            int cardIndex = 0;
            for (CatalogItemModel item : filtered) {
                ShopCatalogElement card =
                        new ShopCatalogElement(
                                item,
                                item.isFavorite(),
                                c -> context().openModal(new ShopPurchaseModal(c, context())));
                card.attachTooltips(overlay);
                card.playEnterAnimation(cardIndex++);
                currentCards.add(card);
                itemsGrid.addChild(card);
                if (item.offer != null) liveOffers.add(item.offer);
            }
            fetchServerPricesAsync(liveOffers);
        }
        if (context instanceof ShopScreen shopScreen) {
            shopScreen.syncOfferCount();
        }
    }

    /**
     * @return true when a search query or a narrowing filter hides part of the catalog.
     */
    public boolean hasActiveFilters() {
        return !currentSearchQuery.isEmpty() || discountsOnly || affordableOnly;
    }

    /** Clears the search query and narrowing filters while keeping the selected category. */
    public void clearFilters() {
        this.currentSearchQuery = "";
        this.discountsOnly = false;
        this.affordableOnly = false;
        refreshOffers();
    }

    /**
     * Builds the empty catalog placeholder: an illustrated icon, a title, a hint and, when filters
     * hide offers, a reset action.
     *
     * @return placeholder spanning the whole grid row.
     */
    private Widget createEmptyState() {
        boolean filtersActive = hasActiveFilters();
        VBox emptyBox = new VBox();
        emptyBox.layout(
                s ->
                        s.gridColumn(1, 3)
                                .alignSelf(Align.CENTER)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.CENTER)
                                .padding(32.0f, 28.0f)
                                .gap(6.0f));

        HBox iconHalo = new HBox();
        ShopStyles.surface(
                iconHalo, ShopTheme.BG_SURFACE, ShopTheme.BORDER_SUBTLE, 22.0f);
        iconHalo.layout(
                s ->
                        s.fixed(44.0f, 44.0f)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.CENTER)
                                .margin(0.0f, 0.0f, 0.0f, 4.0f)
                                .flexNone());
        ShopItemWidget icon =
                new ShopItemWidget(
                        new ItemStack(filtersActive ? Items.SPYGLASS : Items.CHEST), 24.0f);
        icon.layout(s -> s.fixed(24.0f, 24.0f).flexNone());
        iconHalo.addChild(icon);
        emptyBox.addChild(iconHalo);

        Label title =
                new Label(
                        I18n.get(
                                filtersActive
                                        ? "shop.ui.root.empty"
                                        : "shop.ui.root.empty.category_title"));
        title.color().setArgb(ShopTheme.TEXT_PRIMARY);
        emptyBox.addChild(title);

        Label hint =
                new Label(
                        I18n.get(
                                filtersActive
                                        ? "shop.ui.root.empty.hint_filters"
                                        : "shop.ui.root.empty.hint_category"));
        hint.color().setArgb(ShopTheme.TEXT_MUTED);
        emptyBox.addChild(hint);

        if (filtersActive) {
            Button reset = new Button(I18n.get("shop.ui.root.empty.reset"));
            ShopStyles.togglePill(reset, true, ShopTheme.GOLD_PRIMARY);
            reset.textPadding(10.0f, 2.0f);
            reset.layout(s -> s.height(20.0f).margin(0.0f, 4.0f, 0.0f, 0.0f).flexNone());
            reset.onClick(
                    event -> {
                        // Defer: resetting rebuilds the grid that owns this button.
                        Minecraft mc = Minecraft.getInstance();
                        Runnable action =
                                () -> {
                                    if (context instanceof ShopScreen shopScreen) {
                                        shopScreen.resetFilters();
                                    } else {
                                        clearFilters();
                                    }
                                };
                        if (mc == null) action.run();
                        //? if >=26.1 {
                        /*else mc.schedule(action);
                        *///?} else {
                        else mc.tell(action);
                        //?}
                    });
            emptyBox.addChild(reset);
        }
        return emptyBox;
    }

    private void fetchServerPricesAsync(List<ShopOffer> offers) {
        if (offers.isEmpty() || ShopEditorState.get().isEditorMode()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getConnection() == null || SDMShopClient.Shop == null) return;

        final long gen = ++priceFetchGeneration;
        Set<String> groupIds = new LinkedHashSet<>();
        for (ShopCatalogElement card : currentCards) {
            for (ShopCatalogElement.CostGroup group : card.getCostGroups()) {
                groupIds.add(group.groupId());
            }
        }
        for (String groupId : groupIds) {
            ShopNetworkManager.getOffersPrice(offers, groupId)
                    .thenAccept(
                            priceMap -> {
                                if (priceMap == null || priceMap.isEmpty()) return;
                                mc.execute(
                                        () -> {
                                            if (gen != priceFetchGeneration) return;
                                            for (ShopCatalogElement card : currentCards) {
                                                UUID id = card.getOfferUuid();
                                                if (id != null && priceMap.containsKey(id)) {
                                                    Map<CostComponent, Double> prices =
                                                            priceMap.get(id);
                                                    if (prices != null && !prices.isEmpty()) {
                                                        card.applyServerPrices(groupId, prices);
                                                    }
                                                }
                                            }
                                        });
                            });
        }
    }

    private List<CatalogItemModel> getAllItems() {
        ShopInstance shop = SDMShopClient.Shop;
        if (shop != null
                && shop.hasComponent(
                        dev.sixik.sdmshop2.libs.shop.components.misc.ShopOffersContainerComponent
                                .class)
                && shop.getEntries() != null) {
            Map<UUID, ShopOffer> entryMap = shop.getEntries().getEntryMap();
            if (entryMap != null && !entryMap.isEmpty()) {
                List<CatalogItemModel> list = new ArrayList<>();
                for (ShopOffer offer : entryMap.values()) {
                    list.add(new CatalogItemModel(offer));
                }
                return list;
            }
        }
        return Collections.emptyList();
    }

    public void refreshOffer(UUID offerId) {
        if (offerId == null) return;
        for (ShopCatalogElement card : currentCards) {
            if (offerId.equals(card.getOfferUuid())) {
                buildCategoriesList();
                refreshOffers();
                break;
            }
        }
    }

    public List<ShopCatalogElement> getCurrentCards() {
        return Collections.unmodifiableList(currentCards);
    }

    public Map<String, Button> getCategoryButtons() {
        return Collections.unmodifiableMap(categoryButtons);
    }

    /** Releases all card tooltips before the window overlay is discarded. */
    @Override
    public void dispose() {
        priceFetchGeneration++;
        OverlayLayer overlay = context().overlay();
        for (ShopCatalogElement card : currentCards) {
            card.detachTooltips(overlay);
            card.dispose();
        }
        currentCards.clear();
        categoryButtons.clear();
        categoriesPanel = null;
        moneyPanel = null;
        catalogScroll = null;
        itemsGrid = null;
    }

    @Override
    public int priority() {
        return 0;
    }
}
