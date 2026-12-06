package dev.sixik.sdmshop2.libs.shop.client.ui.editor;

import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopUiSubscription;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.preset.ShopCreatePresetModal;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.preset.ShopOfferPreset;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.preset.ShopOfferPresetManager;
import dev.sixik.sdmshop2.libs.shop.client.ui.root.ShopCatalogElement;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.unigui.api.core.FrameContext;
import dev.sixik.unigui.api.event.PointerPressedEvent;
import dev.sixik.unigui.api.input.PointerButton;
import dev.sixik.unigui.api.layout.Align;
import dev.sixik.unigui.api.layout.AlignContent;
import dev.sixik.unigui.api.layout.Justify;
import dev.sixik.unigui.api.layout.Overflow;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.editor.ContextMenus;
import dev.sixik.unigui.editor.style.EditorStyles;
import dev.sixik.unigui.widgets.containers.*;
import dev.sixik.unigui.widgets.core.Orientation;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.dnd.DragController;
import dev.sixik.unigui.widgets.dnd.DragPayload;
import dev.sixik.unigui.widgets.dnd.DropController;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.unigui.widgets.interaction.TextField;
import net.minecraft.client.resources.language.I18n;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Центральная рабочая панель «Catalog» (предпросмотр офферов магазина). Поддерживает Drag-and-Drop
 * переупорядочивание предложений, контекстное меню (ПКМ) и отключение звезды избранного в режиме
 * предпросмотра.
 */
public class ShopCatalogPreviewView extends LinearBox {
    /**
     * Editor notification registration released with this view.
     */
    private final ShopUiSubscription stateSubscription;
    private final GridBox itemsGrid = new GridBox();
    private final List<ShopCatalogElement> currentCards = new ArrayList<>();
    private final ScrollView scrollView;
    private float pendingScrollY = -1.0f;
    private long lastRenderedRevision = -1;
    private String searchQuery = "";
    private ShopOffer pendingScrollOffer;

    public ShopCatalogPreviewView() {
        super(Orientation.VERTICAL);
        spacing(0.0f);
        layout(style -> style.sizePercent(100.0f, 100.0f).flexGrow(1.0f).flexShrink(1.0f));

        // Верхняя панель фильтрации
        HBox topBar = new HBox();
        topBar.spacing(6.0f);
        topBar.layout(
                style ->
                        style.widthPercent(100.0f)
                                .height(26.0f)
                                .padding(4.0f, 6.0f)
                                .alignItems(Align.CENTER)
                                .flexGrow(0.0f)
                                .flexShrink(0.0f));

        TextField filterInput = EditorStyles.searchField();
        filterInput.placeholder(I18n.get("shop.ui.catalog_preview.filter"));
        filterInput.layout(style -> style.width(220.0f).height(20.0f).flexNone());
        filterInput.onTextChanged(
                e -> {
                    this.searchQuery = e.newText().trim().toLowerCase(Locale.ROOT);
                    refreshGrid();
                });
        topBar.addChild(filterInput);

        addChild(topBar);
        addChild(EditorStyles.separatorLine());

        // Сетка предложений
        // Адаптивная сетка: столбцов столько, сколько карточек минимальной ширины влезает.
        itemsGrid.columns(3);
        itemsGrid.minColumnWidth(ShopTheme.GRID_CARD_MIN_WIDTH);
        itemsGrid.maxColumns(ShopTheme.GRID_MAX_COLUMNS);
        itemsGrid.horizontalSpacing(8.0f);
        itemsGrid.verticalSpacing(8.0f);
        itemsGrid.layout(
                style ->
                        style.alignContent(AlignContent.START)
                                .gap(8.0f)
                                .widthPercent(100.0f)
                                .padding(8.0f));

        this.scrollView = new ScrollView(itemsGrid);
        EditorStyles.styleScroll(this.scrollView);
        this.scrollView.scrollStep(24.0f);
        this.scrollView.layout(
                style ->
                        style.sizePercent(100.0f, 100.0f)
                                .overflowX(Overflow.HIDDEN)
                                .overflowY(Overflow.AUTO)
                                .flexGrow(1.0f)
                                .flexShrink(1.0f));
        addChild(this.scrollView);

        stateSubscription = ShopEditorState.get().subscribe(this::onEditorStateChanged);
        refreshGrid();
    }

    /**
     * Releases editor notifications before disposing child widgets.
     */
    @Override
    public void dispose() {
        stateSubscription.close();
        super.dispose();
    }

    private void onEditorStateChanged() {
        long currentRev = ShopEditorState.get().getRevision();
        if (currentRev != lastRenderedRevision) {
            refreshGrid();
        } else {
            updateCardSelections();
        }
    }

    public void updateCardSelections() {
        Object currentTarget = ShopEditorState.get().getSelectedTarget();
        for (ShopCatalogElement card : currentCards) {
            boolean isSelected = card.getOffer() == currentTarget;
            card.setSelected(isSelected);
            if (isSelected) {
                card.border(EditorStyles.SELECTION_BLUE);
                card.borderWidth(2.0f);
            } else {
                card.border(ShopTheme.color(ShopTheme.BORDER_SUBTLE));
                card.borderWidth(ShopTheme.BORDER_WIDTH_THIN);
            }
        }
    }

    public void refreshGrid() {
        this.lastRenderedRevision = ShopEditorState.get().getRevision();
        float prevScrollY = scrollView != null ? scrollView.scrollY() : 0.0f;
        itemsGrid.clearChildren();
        currentCards.clear();

        // 1. Первая карточка — "+ Add New Offer" в начале списка
        itemsGrid.addChild(createAddOfferCard(true));

        ShopInstance shop = ShopEditorState.get().getDraftShop();
        if (shop != null && shop.getEntries() != null) {
            Map<UUID, ShopOffer> map = shop.getEntries().getEntryMap();
            if (map != null && !map.isEmpty()) {
                Object currentTarget = ShopEditorState.get().getSelectedTarget();

                for (ShopOffer offer : map.values()) {
                    String title = ShopCatalogElement.resolveTitle(offer);
                    if (!searchQuery.isEmpty()) {
                        boolean matches = title.toLowerCase(Locale.ROOT).contains(searchQuery);
                        if (!matches && offer.getUUID() != null) {
                            matches =
                                    offer.getUUID()
                                            .toString()
                                            .toLowerCase(Locale.ROOT)
                                            .contains(searchQuery);
                        }
                        if (!matches) continue;
                    }

                    ShopCatalogElement card =
                            new ShopCatalogElement(
                                    offer,
                                    c -> {
                                        ShopEditorState.get().selectTarget(offer);
                                    });
                    // В режиме Preview отключаем звездочку избранного
                    card.showFavorite(false);

                    boolean isSelected = offer == currentTarget;
                    card.setSelected(isSelected);
                    if (isSelected) {
                        card.border(EditorStyles.SELECTION_BLUE);
                        card.borderWidth(2.0f);
                    }

                    // Drag and Drop: перетаскивание карточек товаров
                    String cardTitle = title;
                    DragController.attach(card)
                            .dragged(card)
                            .payload(
                                    () ->
                                            DragPayload.of(
                                                    offer.getUUID().toString(),
                                                    "shop.offer",
                                                    cardTitle,
                                                    offer))
                            .threshold(4.0f)
                            .sourceOpacity(0.4f)
                            .ghost(card)
                            .ghostOpacity(0.8f)
                            .onDragStart(
                                    session -> {
                                        ShopEditorState.get().selectTarget(offer);
                                    });

                    DropController.attach(card)
                            .accepts("shop.offer")
                            .onDragEnter(
                                    e -> {
                                        card.border(EditorStyles.SELECTION_BLUE);
                                        card.borderWidth(2.0f);
                                    })
                            .onDragLeave(
                                    e -> {
                                        boolean selected =
                                                card.getOffer()
                                                        == ShopEditorState.get()
                                                        .getSelectedTarget();
                                        if (selected) {
                                            card.border(EditorStyles.SELECTION_BLUE);
                                            card.borderWidth(2.0f);
                                        } else {
                                            card.border(ShopTheme.color(ShopTheme.BORDER_SUBTLE));
                                            card.borderWidth(ShopTheme.BORDER_WIDTH_THIN);
                                        }
                                    })
                            .onDrop(
                                    e -> {
                                        DragPayload payload = e.payload();
                                        if (payload != null && payload.matchesType("shop.offer")) {
                                            ShopOffer draggedOffer = payload.data(ShopOffer.class);
                                            if (draggedOffer != null
                                                    && !draggedOffer
                                                    .getUUID()
                                                    .equals(offer.getUUID())) {
                                                ShopInstance shopInstance =
                                                        ShopEditorState.get().getDraftShop();
                                                if (shopInstance != null
                                                        && shopInstance.getEntries() != null) {
                                                    List<ShopOffer> offers =
                                                            new ArrayList<>(
                                                                    shopInstance
                                                                            .getEntries()
                                                                            .getEntryMap()
                                                                            .values());
                                                    int targetIdx = -1;
                                                    for (int i = 0; i < offers.size(); i++) {
                                                        if (offers.get(i)
                                                                .getUUID()
                                                                .equals(offer.getUUID())) {
                                                            targetIdx = i;
                                                            break;
                                                        }
                                                    }
                                                    if (targetIdx >= 0) {
                                                        ShopEditorState.get()
                                                                .moveOfferToIndex(
                                                                        draggedOffer, targetIdx);
                                                    }
                                                }
                                            }
                                        }
                                    });

                    // Контекстное меню по ПКМ
                    card.on(
                            PointerPressedEvent.TYPE,
                            event -> {
                                if (event.button() == PointerButton.SECONDARY) {
                                    ShopEditorState.get().selectTarget(offer);
                                    openContextMenu(event.rootX(), event.rootY(), offer);
                                    event.cancel();
                                }
                            });

                    currentCards.add(card);
                    itemsGrid.addChild(card);
                }
            }
        }

        // 2. Вторая карточка — "+ Add New Offer" в конце списка
        if (!currentCards.isEmpty()) {
            itemsGrid.addChild(createAddOfferCard(false));
        }

        if (scrollView != null && prevScrollY > 0.0f) {
            scrollView.scrollTo(0.0f, prevScrollY);
            pendingScrollY = prevScrollY;
        } else {
            pendingScrollY = -1.0f;
        }
    }

    public void scrollToOffer(ShopOffer offer) {
        if (offer == null) return;
        if (!scrollToOfferInternal(offer)) {
            this.pendingScrollOffer = offer;
        }
    }

    private boolean scrollToOfferInternal(ShopOffer offer) {
        if (scrollView == null) return false;
        for (ShopCatalogElement card : currentCards) {
            if (card.getOffer() == offer
                    || (card.getOffer() != null
                    && offer.getUUID() != null
                    && offer.getUUID().equals(card.getOffer().getUUID()))) {
                float targetY = card.layoutBounds().y();
                if (targetY > 0.0f || card.layoutBounds().height() > 0.0f) {
                    scrollView.scrollTo(0.0f, Math.max(0.0f, targetY - 16.0f));
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void tick(FrameContext context) {
        super.tick(context);
        if (pendingScrollY >= 0.0f && scrollView != null) {
            scrollView.scrollTo(0.0f, pendingScrollY);
            pendingScrollY = -1.0f;
        }
        if (pendingScrollOffer != null && scrollView != null) {
            if (scrollToOfferInternal(pendingScrollOffer)) {
                pendingScrollOffer = null;
            }
        }
    }

    private void openContextMenu(float x, float y, ShopOffer offer) {
        ShopInstance shop = ShopEditorState.get().getDraftShop();
        if (shop == null || shop.getEntries() == null) return;

        List<ShopOffer> offers = new ArrayList<>(shop.getEntries().getEntryMap().values());
        int index = offers.indexOf(offer);
        int total = offers.size();
        boolean canMoveUp = index > 0;
        boolean canMoveDown = index >= 0 && index < total - 1;

        ShopEditorMenus.open(
                x,
                y,
                List.of(
                        ContextMenus.Entry.of("Move Up", canMoveUp, () -> ShopEditorState.get().moveOffer(offer, -1)),
                        ContextMenus.Entry.of("Move Down", canMoveDown, () -> ShopEditorState.get().moveOffer(offer, 1)),
                        ContextMenus.Entry.separator(),
                        ContextMenus.Entry.of("Duplicate", () -> ShopEditorState.get().duplicateOffer(offer)),
                        ContextMenus.Entry.separator(),
                        ContextMenus.Entry.of("Delete", () -> ShopEditorState.get().deleteOffer(offer))));
    }

    private OverlayLayer findOverlayLayer() {
        Widget current = this;
        while (current != null) {
            if (current instanceof OverlayLayer layer) return layer;
            current = current.parent();
        }
        return ShopEditorScreen.getActiveOverlay();
    }

    private VBox createAddOfferCard(boolean atBeginning) {
        VBox card = new VBox();
        card.spacing(4.0f);
        card.layout(
                style ->
                        style.height(96.0f)
                                .flexNone()
                                .padding(6.0f, 8.0f)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.CENTER));

        card.themeEnabled(false);

        card.boxVisualEnabled(true);
        card.backgroundVisible(true);
        card.background(EditorStyles.BG_PANEL);
        card.borderVisible(true);
        card.border(EditorStyles.SELECTION_BLUE);
        card.borderWidth(1.0f);
        card.radius(ShopTheme.RADIUS_CARD);

        Label plus = new Label("+");
        plus.color(EditorStyles.SELECTION_BLUE);
        Label addLbl = new Label(I18n.get("shop.ui.catalog_preview.add_offer"));
        addLbl.color(EditorStyles.TEXT_PRIMARY);

        card.addChild(plus);
        card.addChild(addLbl);

        card.on(
                PointerPressedEvent.TYPE,
                event -> {
                    if (event.button() == PointerButton.PRIMARY) {
                        ShopOffer newOffer = ShopEditorState.get().createNewOffer(atBeginning);
                        if (newOffer != null) {
                            ShopEditorState.get().selectTarget(newOffer);
                            refreshGrid();
                        }
                        event.cancel();
                    } else if (event.button() == PointerButton.SECONDARY) {
                        openPresetContextMenu(event.rootX(), event.rootY(), atBeginning);
                        event.cancel();
                    }
                });

        // Drop на карточку Add Offer переносит товар на первую/последнюю позицию
        DropController.attach(card)
                .accepts("shop.offer")
                .onDragEnter(
                        e -> {
                            card.border(EditorStyles.SELECTION_BLUE);
                            card.borderWidth(2.0f);
                        })
                .onDragLeave(
                        e -> {
                            card.border(EditorStyles.SELECTION_BLUE);
                            card.borderWidth(1.0f);
                        })
                .onDrop(
                        e -> {
                            DragPayload payload = e.payload();
                            if (payload != null && payload.matchesType("shop.offer")) {
                                ShopOffer draggedOffer = payload.data(ShopOffer.class);
                                if (draggedOffer != null) {
                                    if (atBeginning) {
                                        ShopEditorState.get().moveOfferToIndex(draggedOffer, 0);
                                    } else {
                                        ShopInstance shopInstance =
                                                ShopEditorState.get().getDraftShop();
                                        int count =
                                                (shopInstance != null
                                                        && shopInstance.getEntries()
                                                        != null)
                                                        ? shopInstance
                                                        .getEntries()
                                                        .getEntryMap()
                                                        .size()
                                                        : 0;
                                        ShopEditorState.get()
                                                .moveOfferToIndex(
                                                        draggedOffer, Math.max(0, count - 1));
                                    }
                                }
                            }
                        });

        return card;
    }

    private void openPresetContextMenu(float x, float y, boolean atBeginning) {
        List<ContextMenus.Entry> entries = new ArrayList<>();
        // 1. Встроенные пресеты
        for (ShopOfferPreset preset : ShopOfferPresetManager.getBuiltInPresets()) {
            entries.add(ContextMenus.Entry.of(preset.name(),
                    () -> ShopEditorState.get().createOfferFromPreset(preset, atBeginning)));
        }
        // 2. Пользовательские пресеты
        List<ShopOfferPreset> customPresets = ShopOfferPresetManager.getCustomPresets();
        if (!customPresets.isEmpty()) {
            entries.add(ContextMenus.Entry.separator());
            for (ShopOfferPreset preset : customPresets) {
                entries.add(ContextMenus.Entry.of(preset.name(),
                        () -> ShopEditorState.get().createOfferFromPreset(preset, atBeginning)));
            }
        }
        // 3. Создание и управление пресетами
        entries.add(ContextMenus.Entry.separator());
        ShopOffer currentOffer =
                ShopEditorState.get().getSelectedTarget() instanceof ShopOffer o ? o : null;
        entries.add(ContextMenus.Entry.of("Save Selected as Preset...", currentOffer != null,
                () -> openCreatePresetModal(currentOffer)));
        entries.add(ContextMenus.Entry.of("Preset Manager...", () -> openCreatePresetModal(null)));
        ShopEditorMenus.open(x, y, entries);
    }

    private void openCreatePresetModal(@Nullable ShopOffer sourceOffer) {
        OverlayLayer layer = findOverlayLayer();
        if (layer == null) return;
        ShopCreatePresetModal modal = new ShopCreatePresetModal(sourceOffer);
        layer.addOverlay(modal);
    }
}
