package dev.sixik.sdmshop2.libs.shop.client.ui.editor;

import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopScreenController;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopUiSubscription;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
import dev.sixik.sdmshop2.utils.ShopUtils;
import dev.sixik.unigui.api.core.UnityLikeUIScaleProvider;
import dev.sixik.unigui.api.math.MutableColor;
import dev.sixik.unigui.api.render.UiIcon;
import dev.sixik.unigui.api.render.UiRenderPolicy;
import dev.sixik.unigui.api.screen.UniScreen;
import dev.sixik.unigui.api.text.Fonts;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.editor.*;
import dev.sixik.unigui.editor.style.EditorIcons;
import dev.sixik.unigui.editor.style.EditorStyles;
import dev.sixik.unigui.editor.style.ToolButton;
import dev.sixik.unigui.impl.core.DefaultUIContext;
import dev.sixik.unigui.widgets.display.Label;
import dev.sixik.unigui.widgets.docking.DockingRoot;
import dev.sixik.unigui.widgets.feedback.ContextMenu;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.unigui.widgets.interaction.Button;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/**
 * Полноэкранный редактор магазина SDMShop-2 на каркасе {@link EditorShell} из UniGUI Editor
 * Toolkit.
 *
 * <p>Каркас строит строку меню (File, Window), панель инструментов и область докинга; редактор
 * только регистрирует панели, раскладку и команды: слева Hierarchy, по центру вкладки Catalog,
 * Category и Money, справа Inspector.
 */
public final class ShopEditorScreen {

    /**
     * Идентификаторы панелей; на них ссылаются раскладка, меню Window и навигация.
     */
    public static final String HIERARCHY = "hierarchy";

    public static final String CATALOG = "catalog";
    public static final String CATEGORY = "category";
    public static final String MONEY = "money";
    public static final String INSPECTOR = "inspector";

    /**
     * Все панели редактора в порядке регистрации.
     */
    public static final List<String> PANEL_IDS = List.of(HIERARCHY, CATALOG, CATEGORY, MONEY, INSPECTOR);

    private static final String DEFAULT_LAYOUT = "Default";
    /**
     * Имя меню Window фиксировано в каркасе; подпись кнопки переводит {@link LocalizedTheme}.
     */
    private static final String WINDOW_MENU = "Window";

    /**
     * Whether the current description was opened through the game backend.
     */
    private static boolean guiOpened;

    private static UniScreen currentScreen;
    private static EditorShell shell;
    private static ShopHierarchyView hierarchyView;
    private static ShopCatalogPreviewView catalogView;
    private static ShopCategoryWorkspaceView categoryView;
    private static ShopMoneyWorkspaceView moneyView;
    private static ShopInspectorView inspectorView;

    /**
     * Toolbar listener registration owned by the current editor window.
     */
    private static ShopUiSubscription toolbarSubscription;

    private ShopEditorScreen() {
    }

    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc != null ? mc.player : null;
        if (!ShopUtils.isPlayerAdmin(player)) {
            return;
        }
        createScreen().openGui();
        guiOpened = true;
    }

    /**
     * Closes the backend GUI and releases its UI resources.
     */
    public static void close() {
        UniScreen closing = currentScreen;
        if (closing != null) {
            closing.onClose(null);
            try {
                if (guiOpened) closing.closeGui();
            } finally {
                disposeUi();
            }
        } else {
            disposeUi();
        }
    }

    /**
     * Releases subscriptions and widgets without invoking the game backend.
     */
    private static void disposeUi() {
        guiOpened = false;
        closeActiveMenu();
        if (toolbarSubscription != null) {
            toolbarSubscription.close();
            toolbarSubscription = null;
        }
        UniScreen closing = currentScreen;
        currentScreen = null;
        if (hierarchyView != null) hierarchyView.setOnTabSwitchRequested(null);
        // Закрытые панели не входят в дерево корня, поэтому освобождаем их явно.
        if (hierarchyView != null) hierarchyView.dispose();
        if (catalogView != null) catalogView.dispose();
        if (categoryView != null) categoryView.dispose();
        if (moneyView != null) moneyView.dispose();
        if (inspectorView != null) inspectorView.dispose();
        if (closing != null) {
            closing.onClose(null);
            closing.root().dispose();
        }
        shell = null;
        hierarchyView = null;
        catalogView = null;
        categoryView = null;
        moneyView = null;
        inspectorView = null;
    }

    /**
     * @return слой оверлея редактора для модальных окон и меню или {@code null}, если редактор закрыт
     */
    public static OverlayLayer getActiveOverlay() {
        return shell != null ? shell.overlay() : null;
    }

    /**
     * @return контекст тулкита (команды, тема, оверлей) или {@code null}, если редактор закрыт
     */
    public static EditorContext editorContext() {
        return shell != null ? shell.context() : null;
    }

    /**
     * @return каркас открытого редактора или {@code null}
     */
    public static EditorShell getShell() {
        return shell;
    }

    public static ShopHierarchyView getHierarchyView() {
        return hierarchyView;
    }

    public static ShopCatalogPreviewView getCatalogView() {
        return catalogView;
    }

    public static ShopCategoryWorkspaceView getCategoryView() {
        return categoryView;
    }

    public static ShopMoneyWorkspaceView getMoneyView() {
        return moneyView;
    }

    public static ShopInspectorView getInspectorView() {
        return inspectorView;
    }

    public static DockingRoot getDockingRoot() {
        return shell != null ? shell.dock() : null;
    }

    public static void closeActiveMenu() {
        ShopEditorMenus.closeActive();
    }

    public static void openResetSessionModal() {
        OverlayLayer overlay = getActiveOverlay();
        if (overlay != null) {
            overlay.addOverlay(new ShopResetSessionModal());
        } else {
            ShopScreenController.openModal(new ShopResetSessionModal());
        }
    }

    public static void closeEditor() {
        close();
        ShopEditorState.get().exitEditor();
        ShopScreenController.openShop();
    }

    public static UniScreen createScreen() {
        disposeUi();
        DefaultUIContext context = new DefaultUIContext();
        context.scaleProvider(
                new UnityLikeUIScaleProvider()
                        .referenceResolution(1920.0f, 1080.0f)
                        .matchBalanced()
                        .scaleRange(0.75f, 6.0f)
                        .userScale(1.8f));

        Widget root = buildShell().root();
        // Не-continuous политика рисует весь экран в кэш-текстуру. На 26.x бэкенд UniGui не умеет рисовать
        // ванильные предметы в offscreen-цель и молча их пропускает, поэтому там рисуем экран напрямую.
        //? if >=26.1 {
        /*UiRenderPolicy renderPolicy = UiRenderPolicy.continuous();
         *///?} else {
        UiRenderPolicy renderPolicy = UiRenderPolicy.vsync();
        //?}
        currentScreen =
                new UniScreen("SDMShop Editor", root, context)
                        .scaleWithGameGui(false)
                        .renderPolicy(renderPolicy)
                        .defaultFont(Fonts.defaultFace())
                        .onClose(ShopEditorScreen::disposeUi);
        return currentScreen;
    }

    private static EditorShell buildShell() {
        hierarchyView = new ShopHierarchyView();
        catalogView = new ShopCatalogPreviewView();
        categoryView = new ShopCategoryWorkspaceView();
        moneyView = new ShopMoneyWorkspaceView();
        inspectorView = new ShopInspectorView(null);

        ShopInstance shop = ShopEditorState.get().getDraftShop();
        String shopIdStr =
                shop != null && shop.getId() != null
                        ? shop.getId().toString()
                        : I18n.get("shop.ui.editor.shop_fallback");

        Label changesBadge = new Label("");
        changesBadge.color(EditorStyles.WARNING_YELLOW);
        changesBadge.layout(style -> style.height(20.0f).flexShrink(0.0f));

        shell =
                EditorShell.builder()
                        .theme(new LocalizedTheme(EditorTheme.dark()))
                        .title(I18n.get("shop.ui.editor.title", shopIdStr))
                        .menus(I18n.get("shop.ui.editor.menu.file"), WINDOW_MENU)
                        .panel(panel(HIERARCHY, "Hierarchy", PanelSlot.LEFT, 0.20f, EditorIcons.HIERARCHY, hierarchyView))
                        .panel(panel(CATALOG, "Catalog", PanelSlot.CENTER, 0.5f, EditorIcons.VIEWPORT, catalogView))
                        .panel(panel(CATEGORY, "Category", PanelSlot.CENTER, 0.5f, ShopEditorIcons.CATEGORY, categoryView))
                        .panel(panel(MONEY, "Money", PanelSlot.CENTER, 0.5f, ShopEditorIcons.COIN, moneyView))
                        .panel(panel(INSPECTOR, "Inspector", PanelSlot.RIGHT, 0.25f, EditorIcons.INSPECTOR, inspectorView))
                        .layout(
                                EditorLayout.named(DEFAULT_LAYOUT)
                                        .left(0.20f, HIERARCHY)
                                        .right(0.25f, INSPECTOR)
                                        .center(CATALOG, CATEGORY, MONEY)
                                        .active(CATALOG)
                                        .build())
                        .command(fileCommand("file.send_changes", I18n.get("shop.ui.tool_panel.button.send_changes"), 0, "Ctrl+S",
                                () -> ShopEditorState.get().sendChanges()))
                        .command(fileCommand("file.reset_session", I18n.get("shop.ui.tool_panel.button.reset_session"), 1, null,
                                ShopEditorScreen::openResetSessionModal))
                        .command(fileCommand("file.close", I18n.get("shop.ui.common.close"), 100, null,
                                ShopEditorScreen::closeEditor))
                        .command(
                                EditorCommand.builder("window.layout.default")
                                        .title("Restore Default Layout")
                                        .menu(WINDOW_MENU)
                                        .order(1000)
                                        .action(ctx -> restoreDefaultLayout())
                                        .build())
                        .menuBarLeading(s -> ShopEditorIcons.iconWidget(EditorIcons.LOGO, 14.0f, EditorStyles.TAB_ACCENT))
                        .menuBarTrailing(s -> changesBadge)
                        .toolbar(ToolbarSection.LEFT, s -> createButton())
                        .toolbar(ToolbarSection.RIGHT, s -> toolbarButton(s, "file.reset_session", EditorIcons.UNDO, ToolButton.Variant.SOLID))
                        .toolbar(ToolbarSection.RIGHT, s -> toolbarButton(s, "file.send_changes", EditorIcons.EXPORT, ToolButton.Variant.ACCENT))
                        .toolbar(ToolbarSection.RIGHT, s -> toolbarButton(s, "file.close", EditorIcons.CLOSE, ToolButton.Variant.SOLID))
                        .build();

        // Панели не отрываются в плавающие окна: на 26.x плавающие окна рисуются через offscreen-цель,
        // где ванильные предметы не видны.
        shell.dock().tearOffOnDragOut(false);

        hierarchyView.setOnTabSwitchRequested(ShopEditorScreen::restoreOrFocusPane);

        toolbarSubscription =
                ShopEditorState.get()
                        .subscribe(
                                () -> {
                                    int changes = ShopEditorState.get().getChangeCount();
                                    if (changes > 0) {
                                        changesBadge.text(
                                                changes > 1
                                                        ? I18n.get("shop.ui.editor.changes.many", String.valueOf(changes))
                                                        : I18n.get("shop.ui.editor.changes.one", String.valueOf(changes)));
                                    } else {
                                        changesBadge.text("");
                                    }
                                });
        return shell;
    }

    private static EditorPanel panel(
            String id, String title, PanelSlot slot, float share, UiIcon icon, Widget content) {
        return new EditorPanel() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public String title() {
                return title;
            }

            @Override
            public Widget create(EditorContext context) {
                return content;
            }

            @Override
            public UiIcon icon() {
                return icon;
            }

            @Override
            public PanelSlot slot() {
                return slot;
            }

            @Override
            public float share() {
                return share;
            }
        };
    }

    private static EditorCommand fileCommand(
            String id, String title, int order, String shortcut, Runnable action) {
        EditorCommand.Builder builder =
                EditorCommand.builder(id)
                        .title(title)
                        .menu(I18n.get("shop.ui.editor.menu.file"))
                        .order(order)
                        .action(ctx -> action.run());
        if (shortcut != null) builder.shortcut(shortcut);
        return builder.build();
    }

    private static ToolButton toolbarButton(
            EditorShell owner, String commandId, UiIcon icon, ToolButton.Variant variant) {
        EditorCommand command = owner.context().commands().find(commandId).orElseThrow();
        ToolButton button = new ToolButton(icon, command.title(), variant);
        button.id("toolbar." + commandId);
        button.onClick(e -> command.run(owner.context()));
        return button;
    }

    /**
     * Кнопка «+» панели инструментов: создание товара, категории или валюты.
     */
    private static ToolButton createButton() {
        ToolButton button = new ToolButton(EditorIcons.PLUS, "Create", ToolButton.Variant.GHOST);
        button.id("toolbar.create");
        button.onClick(
                e ->
                        ShopEditorMenus.open(
                                button.layoutBounds().x(),
                                button.layoutBounds().y() + button.layoutBounds().height() + 2.0f,
                                ShopHierarchyView.createEntries(null)));
        return button;
    }

    public static void togglePane(String paneId) {
        if (shell == null) return;
        if (shell.isOpen(paneId)) {
            shell.closePanel(paneId);
        } else {
            shell.openPanel(paneId);
        }
    }

    public static void navigateTo(Object target) {
        if (target == null) return;
        ShopEditorState.get().selectTarget(target);

        String tabId = null;
        if (target instanceof ShopOffer) {
            tabId = CATALOG;
        } else if (target instanceof CatalogComponent) {
            tabId = CATEGORY;
        } else if (target instanceof dev.sixik.sdmshop2.libs.sdmeconomy.ICurrency
                || target instanceof dev.sixik.sdmshop2.libs.sdmeconomy.CurrencyDraft) {
            tabId = MONEY;
        }

        if (tabId != null) {
            restoreOrFocusPane(tabId);
        }

        if (target instanceof ShopOffer offer && catalogView != null) {
            catalogView.scrollToOffer(offer);
        } else if (target instanceof CatalogComponent cat && categoryView != null) {
            categoryView.scrollToCategory(cat);
        } else if (moneyView != null) {
            moneyView.scrollToCurrency(target);
        }
    }

    /**
     * Открывает панель в её области или выбирает её вкладку, если она уже открыта.
     */
    public static void restoreOrFocusPane(String paneId) {
        if (shell == null || !PANEL_IDS.contains(paneId)) return;
        try {
            shell.openPanel(paneId);
        } catch (RuntimeException e) {
            restoreDefaultLayout();
        }
    }

    public static void restoreDefaultLayout() {
        if (shell != null) shell.applyLayout(DEFAULT_LAYOUT);
    }

    /**
     * Тема каркаса по умолчанию с переводом подписи меню Window: имя этого меню каркас задаёт сам.
     */
    private record LocalizedTheme(EditorTheme delegate) implements EditorTheme {
        @Override
        public MutableColor workspaceBackground() {
            return delegate.workspaceBackground();
        }

        @Override
        public void styleDock(DockingRoot dock) {
            delegate.styleDock(dock);
        }

        @Override
        public Widget separator() {
            return delegate.separator();
        }

        @Override
        public Button menuButton(String text) {
            return delegate.menuButton(
                    WINDOW_MENU.equals(text) ? I18n.get("shop.ui.editor.menu.window") : text);
        }

        @Override
        public Widget title(String text) {
            return delegate.title(text);
        }

        @Override
        public float menuBarHeight() {
            return delegate.menuBarHeight();
        }

        @Override
        public float toolbarHeight() {
            return delegate.toolbarHeight();
        }

        @Override
        public float statusBarHeight() {
            return delegate.statusBarHeight();
        }

        @Override
        public float menuWidth() {
            return delegate.menuWidth();
        }

        @Override
        public void styleMenu(ContextMenu menu) {
            delegate.styleMenu(menu);
        }

        @Override
        public void addMenuItem(
                ContextMenu menu, String text, String shortcut, boolean enabled, float width, Runnable action) {
            delegate.addMenuItem(menu, text, shortcut, enabled, width, action);
        }

        @Override
        public void addMenuSeparator(ContextMenu menu, float width) {
            delegate.addMenuSeparator(menu, width);
        }
    }
}
