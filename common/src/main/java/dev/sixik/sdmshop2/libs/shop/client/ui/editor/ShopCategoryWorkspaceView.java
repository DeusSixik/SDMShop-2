package dev.sixik.sdmshop2.libs.shop.client.ui.editor;

import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopUiSubscription;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.sdmshop2.libs.shop.client.ui.widgets.ShopItemWidget;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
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
import dev.sixik.unigui.widgets.containers.GridBox;
import dev.sixik.unigui.widgets.containers.LinearBox;
import dev.sixik.unigui.widgets.containers.ScrollView;
import dev.sixik.unigui.widgets.containers.VBox;
import dev.sixik.unigui.widgets.core.Orientation;
import dev.sixik.unigui.widgets.display.CanvasWidget;
import dev.sixik.unigui.widgets.display.ImageView;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.dnd.DragController;
import dev.sixik.unigui.widgets.dnd.DragPayload;
import dev.sixik.unigui.widgets.dnd.DropController;
import net.minecraft.client.resources.language.I18n;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Центральная рабочая панель «Category» (список категорий магазина).
 */
public class ShopCategoryWorkspaceView extends LinearBox {
    /**
     * Editor notification registration released with this view.
     */
    private final ShopUiSubscription stateSubscription;
    private final GridBox grid = new GridBox();
    private final Map<CatalogComponent, Widget> categoryCards = new HashMap<>();
    private final ScrollView scrollView;
    private CatalogComponent pendingScrollCategory;
    public ShopCategoryWorkspaceView() {
        super(Orientation.VERTICAL);
        spacing(0.0f);
        layout(style -> style.sizePercent(100.0f, 100.0f).flexGrow(1.0f).flexShrink(1.0f));

        // Адаптивная сетка: столбцов столько, сколько карточек минимальной ширины влезает.
        grid.columns(3);
        grid.minColumnWidth(ShopTheme.GRID_CARD_MIN_WIDTH);
        grid.maxColumns(ShopTheme.GRID_MAX_COLUMNS);
        grid.horizontalSpacing(8.0f);
        grid.verticalSpacing(8.0f);
        grid.layout(
                style ->
                        style.alignContent(AlignContent.START)
                                .gap(8.0f)
                                .widthPercent(100.0f)
                                .padding(8.0f));

        this.scrollView = new ScrollView(grid);
        EditorStyles.styleScroll(this.scrollView);
        this.scrollView.layout(
                style ->
                        style.sizePercent(100.0f, 100.0f)
                                .overflowX(Overflow.HIDDEN)
                                .overflowY(Overflow.AUTO)
                                .flexGrow(1.0f)
                                .flexShrink(1.0f));
        addChild(this.scrollView);

        stateSubscription = ShopEditorState.get().subscribe(this::refreshView);
        refreshView();
    }

    /**
     * Releases editor notifications before disposing child widgets.
     */
    @Override
    public void dispose() {
        stateSubscription.close();
        super.dispose();
    }

    public void refreshView() {
        grid.clearChildren();
        categoryCards.clear();

        // 1. Карточка "+ Add New Category"
        VBox addCard = new VBox();
        addCard.spacing(4.0f);
        addCard.layout(
                style ->
                        style.height(96.0f)
                                .padding(6.0f)
                                .alignItems(Align.CENTER)
                                .justifyContent(Justify.CENTER)
                                .flexNone());
        addCard.themeEnabled(false);
        addCard.boxVisualEnabled(true);
        addCard.backgroundVisible(true);
        addCard.background(EditorStyles.BG_PANEL);
        addCard.borderVisible(true);
        addCard.border(EditorStyles.SELECTION_BLUE);
        addCard.borderWidth(1.0f);
        addCard.radius(ShopTheme.RADIUS_CARD);

        Label plus = new Label("+");
        plus.color(EditorStyles.SELECTION_BLUE);
        Label addLbl = new Label(I18n.get("shop.ui.category_workspace.add"));
        addLbl.color(EditorStyles.TEXT_PRIMARY);

        addCard.addChild(plus);
        addCard.addChild(addLbl);
        addCard.on(
                PointerPressedEvent.TYPE,
                event -> {
                    if (event.button() == PointerButton.PRIMARY) {
                        CatalogComponent newCat = ShopEditorState.get().createNewCategory();
                        ShopEditorState.get().selectTarget(newCat);
                        refreshView();
                        event.cancel();
                    }
                });

        // Drop на карточку добавления перемещает категорию на первое место (индекс 0)
        DropController.attach(addCard)
                .accepts("shop.category")
                .onDragEnter(
                        e -> {
                            addCard.border(EditorStyles.SELECTION_BLUE);
                            addCard.borderWidth(2.0f);
                        })
                .onDragLeave(
                        e -> {
                            addCard.border(EditorStyles.SELECTION_BLUE);
                            addCard.borderWidth(1.0f);
                        })
                .onDrop(
                        e -> {
                            DragPayload payload = e.payload();
                            if (payload != null && payload.matchesType("shop.category")) {
                                CatalogComponent draggedCat = payload.data(CatalogComponent.class);
                                if (draggedCat != null) {
                                    ShopEditorState.get().moveCategoryToIndex(draggedCat, 0);
                                    refreshView();
                                }
                            }
                        });

        grid.addChild(addCard);

        ShopInstance shop = ShopEditorState.get().getDraftShop();
        if (shop == null || shop.getCategories() == null) return;

        List<CatalogComponent> cats = shop.getCategories().getCatalogsComponents();
        if (cats == null) return;

        Object currentTarget = ShopEditorState.get().getSelectedTarget();

        for (CatalogComponent cat : cats) {
            VBox card = new VBox();
            card.spacing(3.0f);
            card.layout(
                    style ->
                            style.height(96.0f)
                                    .padding(6.0f)
                                    .alignItems(Align.CENTER)
                                    .justifyContent(Justify.CENTER)
                                    .flexNone());

            boolean isSelected = cat == currentTarget;
            card.themeEnabled(false);
            card.boxVisualEnabled(true);
            card.backgroundVisible(true);
            card.background(
                    isSelected ? EditorStyles.BG_HEADER_HOVER : EditorStyles.BG_PANEL);
            card.borderVisible(true);
            card.border(
                    isSelected ? EditorStyles.SELECTION_BLUE : EditorStyles.BORDER_DEFAULT);
            card.borderWidth(isSelected ? 2.0f : 1.0f);
            card.radius(ShopTheme.RADIUS_CARD);

            // Визуальная иконка категории
            if (cat.getIconType() == CatalogComponent.IconType.ITEM
                    && cat.getIconItem() != null
                    && !cat.getIconItem().isEmpty()) {
                ShopItemWidget itemSlot =
                        new ShopItemWidget(cat.getIconItem(), 20.0f).asSlot(24.0f, 24.0f);
                itemSlot.background().set(EditorStyles.BG_INPUT);
                itemSlot.borderWidth(1.0f);
                itemSlot.radius(3.0f);
                itemSlot.layout(s -> s.fixed(24.0f, 24.0f).flexNone());
                card.addChild(itemSlot);
            } else if (cat.getIconType() == CatalogComponent.IconType.TEXTURE
                    && cat.getIconTexture() != null
                    && !CatalogComponent.EMPTY_ICON_TEXTURE.equals(cat.getIconTexture())) {
                String tex = cat.getIconTexture().toString();
                ImageView img =
                        new ImageView(
                                new dev.sixik.unigui.api.render.SimpleTextureHandle(
                                        tex, 24, 24, tex));
                img.layout(s -> s.size(24.0f, 24.0f).flexNone());
                card.addChild(img);
            } else {
                CanvasWidget cube =
                        ShopEditorIcons.typeIcon(ShopEditorIcons.ShopObjectType.CATEGORY, 20.0f);
                cube.layout(s -> s.size(20.0f, 20.0f).flexNone());
                card.addChild(cube);
            }

            Label idLbl =
                    new Label(
                            cat.getId() != null && !cat.getId().isBlank()
                                    ? cat.getId()
                                    : "unnamed");
            idLbl.color(isSelected ? EditorStyles.TEXT_BOLD : EditorStyles.TEXT_PRIMARY);
            Label orderLbl = new Label(I18n.get("shop.ui.category_workspace.order", String.valueOf(cat.getOrder())));
            orderLbl.color(EditorStyles.TEXT_MUTED);

            card.addChild(idLbl);
            card.addChild(orderLbl);

            // Drag and Drop для категорий
            String catName = cat.getId() != null ? cat.getId() : "Category";
            DragController.attach(card)
                    .dragged(card)
                    .payload(
                            () ->
                                    DragPayload.of(
                                            cat.getUuid() != null
                                                    ? cat.getUuid().toString()
                                                    : catName,
                                            "shop.category",
                                            catName,
                                            cat))
                    .threshold(4.0f)
                    .sourceOpacity(0.4f)
                    .ghost(card)
                    .ghostOpacity(0.8f)
                    .onDragStart(
                            session -> {
                                ShopEditorState.get().selectTarget(cat);
                            });

            DropController.attach(card)
                    .accepts("shop.category")
                    .onDragEnter(
                            e -> {
                                card.border(EditorStyles.SELECTION_BLUE);
                                card.borderWidth(2.0f);
                            })
                    .onDragLeave(
                            e -> {
                                boolean selected = cat == ShopEditorState.get().getSelectedTarget();
                                if (selected) {
                                    card.border(EditorStyles.SELECTION_BLUE);
                                    card.borderWidth(2.0f);
                                } else {
                                    card.border(EditorStyles.BORDER_DEFAULT);
                                    card.borderWidth(1.0f);
                                }
                            })
                    .onDrop(
                            e -> {
                                DragPayload payload = e.payload();
                                if (payload != null && payload.matchesType("shop.category")) {
                                    CatalogComponent draggedCat =
                                            payload.data(CatalogComponent.class);
                                    if (draggedCat != null
                                            && !draggedCat.getUuid().equals(cat.getUuid())) {
                                        ShopInstance shopInstance =
                                                ShopEditorState.get().getDraftShop();
                                        if (shopInstance != null
                                                && shopInstance.getCategories() != null) {
                                            List<CatalogComponent> allCats =
                                                    shopInstance
                                                            .getCategories()
                                                            .getCatalogsComponents();
                                            int targetIdx = -1;
                                            for (int i = 0; i < allCats.size(); i++) {
                                                if (allCats.get(i)
                                                        .getUuid()
                                                        .equals(cat.getUuid())) {
                                                    targetIdx = i;
                                                    break;
                                                }
                                            }
                                            if (targetIdx >= 0) {
                                                ShopEditorState.get()
                                                        .moveCategoryToIndex(draggedCat, targetIdx);
                                                refreshView();
                                            }
                                        }
                                    }
                                }
                            });

            card.on(
                    PointerPressedEvent.TYPE,
                    event -> {
                        if (event.button() == PointerButton.PRIMARY) {
                            ShopEditorState.get().selectTarget(cat);
                            refreshView();
                            event.cancel();
                        } else if (event.button() == PointerButton.SECONDARY) {
                            ShopEditorState.get().selectTarget(cat);
                            openCategoryContextMenu(event.rootX(), event.rootY(), cat);
                            event.cancel();
                        }
                    });

            categoryCards.put(cat, card);
            grid.addChild(card);
        }
    }

    private void openCategoryContextMenu(float x, float y, CatalogComponent cat) {
        ShopInstance shop = ShopEditorState.get().getDraftShop();
        if (shop == null || shop.getCategories() == null) return;

        List<CatalogComponent> list = shop.getCategories().getCatalogsComponents();
        int index = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getUuid().equals(cat.getUuid())) {
                index = i;
                break;
            }
        }
        int total = list.size();
        boolean canMoveUp = index > 0;
        boolean canMoveDown = index >= 0 && index < total - 1;

        ShopEditorMenus.open(
                x,
                y,
                List.of(
                        ContextMenus.Entry.of("Move Up", canMoveUp, () -> {
                            ShopEditorState.get().moveCategory(cat, -1);
                            refreshView();
                        }),
                        ContextMenus.Entry.of("Move Down", canMoveDown, () -> {
                            ShopEditorState.get().moveCategory(cat, 1);
                            refreshView();
                        }),
                        ContextMenus.Entry.separator(),
                        ContextMenus.Entry.of("Duplicate", () -> {
                            ShopEditorState.get().duplicateCategory(cat);
                            refreshView();
                        }),
                        ContextMenus.Entry.separator(),
                        ContextMenus.Entry.of("Delete", () -> {
                            ShopEditorState.get().deleteCategory(cat);
                            refreshView();
                        })));
    }


    public void scrollToCategory(CatalogComponent cat) {
        if (cat == null) return;
        if (!scrollToCategoryInternal(cat)) {
            this.pendingScrollCategory = cat;
        }
    }

    private boolean scrollToCategoryInternal(CatalogComponent cat) {
        if (scrollView == null) return false;
        Widget card = categoryCards.get(cat);
        if (card != null) {
            float targetY = card.layoutBounds().y();
            if (targetY > 0.0f || card.layoutBounds().height() > 0.0f) {
                scrollView.scrollTo(0.0f, Math.max(0.0f, targetY - 16.0f));
                return true;
            }
        }
        return false;
    }

    @Override
    public void tick(FrameContext context) {
        super.tick(context);
        if (pendingScrollCategory != null && scrollView != null) {
            if (scrollToCategoryInternal(pendingScrollCategory)) {
                pendingScrollCategory = null;
            }
        }
    }
}
