package dev.sixik.sdmshop2.libs.shop.client.ui.editor;

import dev.sixik.sdmshop2.libs.sdmeconomy.CurrencyDraft;
import dev.sixik.sdmshop2.libs.sdmeconomy.ICurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyServiceClient;
import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopUiSubscription;
import dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopEditorIcons.ShopObjectType;
import dev.sixik.sdmshop2.libs.shop.client.ui.root.ShopCatalogElement;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
import dev.sixik.unigui.api.utils.reactive.SignalSubscription;
import dev.sixik.unigui.editor.ContextMenus;
import dev.sixik.unigui.editor.style.EditorIcons;
import dev.sixik.unigui.editor.style.ToolButton;
import dev.sixik.unigui.editorkit.EditorHierarchy;
import dev.sixik.unigui.editorkit.EditorSelection;
import dev.sixik.unigui.widgets.containers.LinearBox;
import dev.sixik.unigui.widgets.core.Orientation;
import dev.sixik.unigui.widgets.navigation.TreeViewNode;
import net.minecraft.client.resources.language.I18n;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Панель Hierarchy: дерево объектов магазина (категории, товары, валюты) на {@link EditorHierarchy}
 * из UniGUI Editor Toolkit. Поиск, прокрутку, выделение и стили строк даёт тулкит; здесь только
 * модель дерева, иконки типов и действия меню.
 */
public class ShopHierarchyView extends LinearBox {

    private final ShopUiSubscription stateSubscription;
    private final EditorSelection<Node> selection = new EditorSelection<>();
    private final SignalSubscription selectionSubscription;
    private final EditorHierarchy<Node> hierarchy;
    private final Node categoriesFolder = new Node(ShopObjectType.CATEGORIES_FOLDER, null, "Categories");
    private final Node offersFolder = new Node(ShopObjectType.OFFERS_FOLDER, null, "Offers");
    private final Node moneyFolder = new Node(ShopObjectType.CURRENCIES_FOLDER, null, "Money");
    /**
     * Строки объектов по ссылке на объект: одна и та же строка для объекта между перестроениями.
     */
    private Map<Object, Node> nodes = new IdentityHashMap<>();
    private Consumer<String> onTabSwitchRequested;
    /**
     * Выбор пришёл из состояния редактора, а не от пользователя: не отправлять его обратно.
     */
    private boolean projecting;
    private boolean expandedOnce;
    public ShopHierarchyView() {
        super(Orientation.VERTICAL);
        spacing(0.0f);
        layout(style -> style.sizePercent(100.0f, 100.0f).flexGrow(1.0f).flexShrink(1.0f));

        hierarchy = new EditorHierarchy<>(Node.class, new Model(), selection, shopName());
        hierarchy.multiSelection(false);
        hierarchy.root().iconDraw(iconFor(ShopObjectType.SHOP));
        hierarchy.onContextMenu(
                (event, node) -> {
                    if (node == null || node.target == null) return;
                    hierarchy.select(node, false);
                    ShopEditorMenus.open(event.rootX(), event.rootY(), itemEntries(node.target));
                    event.cancel();
                });

        ToolButton createBtn = new ToolButton(EditorIcons.PLUS, "Create");
        createBtn.onClick(
                e ->
                        ShopEditorMenus.open(
                                createBtn.layoutBounds().x(),
                                createBtn.layoutBounds().y() + createBtn.layoutBounds().height() + 2.0f,
                                createEntries(this)));
        hierarchy.addToolbarWidget(createBtn);

        addChild(hierarchy.panel());

        selectionSubscription = selection.subscribe(this::onSelectionChanged);
        stateSubscription = ShopEditorState.get().subscribe(this::rebuildTree);
        rebuildTree();
    }

    private static String shopName() {
        ShopInstance shop = ShopEditorState.get().getDraftShop();
        return shop != null ? (shop.getId() != null ? shop.getId().toString() : "Shop") : "SDM Shop";
    }

    private static TreeViewNode.IconDraw iconFor(ShopObjectType type) {
        return (draw, owner, x, y, width, height) ->
                ShopEditorIcons.forType(type)
                        .draw(draw, x + 2.0f, y + 2.0f, width - 4.0f, ShopEditorIcons.colorFor(type));
    }

    /**
     * Пункты меню создания объектов.
     *
     * @param view иерархия, в которой выбрать созданный объект, или {@code null}
     * @return пункты меню
     */
    static List<ContextMenus.Entry> createEntries(@Nullable ShopHierarchyView view) {
        return List.of(
                ContextMenus.Entry.of("Create Offer", () -> created(view, ShopEditorState.get().createNewOffer())),
                ContextMenus.Entry.of("Create Category", () -> created(view, ShopEditorState.get().createNewCategory())),
                ContextMenus.Entry.of("Create Currency", () -> created(view, ShopEditorState.get().createNewCurrency())));
    }

    private static void created(@Nullable ShopHierarchyView view, @Nullable Object target) {
        if (target == null) return;
        ShopHierarchyView hierarchyView = view != null ? view : ShopEditorScreen.getHierarchyView();
        if (hierarchyView != null) {
            hierarchyView.rebuildTree();
            hierarchyView.selectNodeFor(target);
        }
        ShopEditorScreen.navigateTo(target);
    }

    /**
     * Releases editor notifications before disposing child widgets.
     */
    @Override
    public void dispose() {
        stateSubscription.close();
        selectionSubscription.close();
        hierarchy.close();
        super.dispose();
    }

    public void setOnTabSwitchRequested(Consumer<String> listener) {
        this.onTabSwitchRequested = listener;
    }

    /**
     * @return дерево тулкита; нужно тестам и навигации
     */
    public EditorHierarchy<Node> hierarchy() {
        return hierarchy;
    }

    public void rebuildTree() {
        hierarchy.root().text(shopName());
        projecting = true;
        try {
            hierarchy.rememberExpansion();
            // Строки помнят раскрытие; при первом показе папки раскрыты.
            if (!expandedOnce) {
                expandedOnce = true;
                hierarchy.expand(categoriesFolder);
                hierarchy.expand(offersFolder);
                hierarchy.expand(moneyFolder);
            }
            hierarchy.rebuild();
            projectState();
        } finally {
            projecting = false;
        }
    }

    public void selectNodeFor(@Nullable Object target) {
        if (target == null) return;
        Node node = nodes.get(target);
        if (node != null) hierarchy.select(node, false);
    }

    private void projectState() {
        Object target = ShopEditorState.get().getSelectedTarget();
        Node node = target == null ? null : nodes.get(target);
        Node active = selection.state().active();
        if (node != null && node != active) {
            hierarchy.select(node, false);
        }
    }

    private void onSelectionChanged(EditorSelection.State<Node> state) {
        if (projecting) return;
        Node node = state.active();
        if (node == null || node.target == null) return;
        Object target = node.target;
        if (target != ShopEditorState.get().getSelectedTarget()) {
            projecting = true;
            try {
                ShopEditorState.get().selectTarget(target);
            } finally {
                projecting = false;
            }
        }
        if (onTabSwitchRequested == null) return;
        if (target instanceof ShopOffer) {
            onTabSwitchRequested.accept(ShopEditorScreen.CATALOG);
        } else if (target instanceof CatalogComponent) {
            onTabSwitchRequested.accept(ShopEditorScreen.CATEGORY);
        } else if (target instanceof ICurrency || target instanceof CurrencyDraft) {
            onTabSwitchRequested.accept(ShopEditorScreen.MONEY);
        }
    }

    private Node node(Map<Object, Node> next, ShopObjectType type, Object target, String label) {
        Node node = nodes.get(target);
        if (node == null) node = new Node(type, target, label);
        node.label = label;
        next.put(target, node);
        return node;
    }

    // ------------------------------------------------------------------ меню

    private List<ContextMenus.Entry> itemEntries(Object target) {
        ShopEditorState state = ShopEditorState.get();
        boolean canDelete =
                !(target instanceof ICurrency cur && state.isDefaultCurrency(cur.getId()))
                        && !(target instanceof CurrencyDraft draft && state.isDefaultCurrency(draft.id()));
        return List.of(
                ContextMenus.Entry.of("Delete", canDelete, () -> {
                    if (target instanceof ShopOffer offer) {
                        state.deleteOffer(offer);
                    } else if (target instanceof CatalogComponent cat) {
                        state.deleteCategory(cat);
                    } else if (target instanceof CurrencyDraft draft) {
                        state.deleteCurrency(draft);
                    } else if (target instanceof ICurrency cur) {
                        state.deleteCurrency(cur);
                    }
                    rebuildTree();
                }),
                ContextMenus.Entry.of("Duplicate", () -> {
                    Object duplicated = null;
                    if (target instanceof ShopOffer offer) {
                        duplicated = state.duplicateOffer(offer);
                    } else if (target instanceof CatalogComponent cat) {
                        duplicated = state.duplicateCategory(cat);
                    } else if (target instanceof CurrencyDraft draft) {
                        duplicated = state.duplicateCurrency(draft);
                    } else if (target instanceof ICurrency cur) {
                        duplicated = state.duplicateCurrency(cur);
                    }
                    rebuildTree();
                    if (duplicated != null) selectNodeFor(duplicated);
                }),
                ContextMenus.Entry.separator(),
                ContextMenus.Entry.of("Move To", () -> ShopEditorScreen.navigateTo(target)));
    }

    /**
     * Строка дерева: папка или объект магазина. Сравнивается по ссылке и переживает перестроения.
     */
    static final class Node {
        final ShopObjectType type;
        final @Nullable Object target;
        String label;

        Node(ShopObjectType type, @Nullable Object target, String label) {
            this.type = type;
            this.target = target;
            this.label = label;
        }
    }

    /**
     * Модель дерева: читает черновик магазина при каждом перестроении.
     */
    private final class Model implements EditorHierarchy.Model<Node> {
        @Override
        public List<? extends Node> roots() {
            // Перестроение начинается с корней: собираем строки заново, сохраняя прежние объекты строк.
            Map<Object, Node> next = new IdentityHashMap<>();
            categories(next);
            offers(next);
            currencies(next);
            nodes = next;
            return List.of(categoriesFolder, offersFolder, moneyFolder);
        }

        @Override
        public List<? extends Node> children(Node item) {
            if (item.target != null) return List.of();
            List<Node> list = new ArrayList<>();
            for (Node node : nodes.values()) {
                if (parentOf(node) == item) list.add(node);
            }
            return list;
        }

        @Override
        public String label(Node item) {
            return item.label;
        }

        @Override
        public boolean selectable(Node item) {
            return item.target != null;
        }

        @Override
        public void decorate(Node item, TreeViewNode row) {
            row.iconDraw(iconFor(item.type));
        }

        private Node parentOf(Node node) {
            return switch (node.type) {
                case CATEGORY -> categoriesFolder;
                case OFFER -> offersFolder;
                case CURRENCY -> moneyFolder;
                default -> null;
            };
        }

        private void categories(Map<Object, Node> next) {
            ShopInstance shop = ShopEditorState.get().getDraftShop();
            if (shop == null || shop.getCategories() == null) return;
            for (CatalogComponent cat : shop.getCategories().getCatalogsComponents()) {
                String id = cat.getId() != null ? cat.getId() : "unnamed";
                node(next, ShopObjectType.CATEGORY, cat, id);
            }
        }

        private void offers(Map<Object, Node> next) {
            ShopInstance shop = ShopEditorState.get().getDraftShop();
            if (shop == null || shop.getEntries() == null) return;
            for (ShopOffer offer : shop.getEntries().getEntryMap().values()) {
                node(next, ShopObjectType.OFFER, offer, ShopCatalogElement.resolveTitle(offer));
            }
        }

        private void currencies(Map<Object, Node> next) {
            ShopEditorState state = ShopEditorState.get();
            for (ICurrency currency : SDMEconomyServiceClient.getAllCurrencies().values()) {
                if (state.isCurrencyDeleted(currency.getId())) continue;
                if (state.hasCurrencyDraft(currency.getId())) continue;
                node(next, ShopObjectType.CURRENCY, currency, currency.getDisplayName().getString());
            }
            if (state.getSession() != null) {
                for (CurrencyDraft draft : state.getSession().currencyDrafts()) {
                    if (draft.kind() == CurrencyDraft.Kind.DELETE) continue;
                    node(next, ShopObjectType.CURRENCY, draft,
                            draft.displayName() + " " + I18n.get("shop.ui.common.draft_suffix"));
                }
            }
        }
    }
}
