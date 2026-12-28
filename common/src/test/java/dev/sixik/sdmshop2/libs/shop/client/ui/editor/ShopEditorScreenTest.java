package dev.sixik.sdmshop2.libs.shop.client.ui.editor;

import dev.sixik.sdmshop2.utils.Ids;
import dev.sixik.sdmshop2.libs.sdmeconomy.CurrencyDraft;
import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.cache.ClientCache;
import dev.sixik.sdmshop2.libs.shop.client.cache.ShopClientCache;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
import dev.sixik.sdmshop2.libs.shop.components.misc.NameComponent;
import dev.sixik.sdmshop2.libs.shop.editor.ShopEditSession;
import dev.sixik.sdmshop2.libs.shop.register.ShopRegister;
import dev.sixik.unigui.api.screen.UniScreen;
import dev.sixik.unigui.api.widget.Widget;
import dev.sixik.unigui.editor.EditorContext;
import dev.sixik.unigui.editorkit.EditorShell;
import dev.sixik.unigui.editor.style.ToolButton;
import dev.sixik.unigui.widgets.containers.StackPanel;
import dev.sixik.unigui.widgets.docking.DockingRoot;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.client.resources.language.I18n;

public class ShopEditorScreenTest {

    private ShopInstance shop;

    @BeforeAll
    static void initAll() {
        ShopRegister.init();
        Path testCachePath = Path.of("build/tmp/test_client_cache_editor.json");
        ShopClientCache.setCache(ClientCache.load(testCachePath));
    }

    @AfterAll
    static void tearDownAll() {
        ShopClientCache.setCache(null);
    }

    @BeforeEach
    void setUp() {
        shop = ShopInstance.createManager(Ids.of("sdm", "test_editor_shop"), true);
        ShopEditSession session = ShopEditSession.forShop(shop, UUID.randomUUID());
        ShopEditorState.get().startSession(session, shop);
    }

    @AfterEach
    void tearDown() {
        ShopEditorScreen.close();
    }

    @Test
    void testCreateScreenInitializesPanesAndToolbar() {
        UniScreen screen = ShopEditorScreen.createScreen();
        assertNotNull(screen);

        DockingRoot dockingRoot = ShopEditorScreen.getDockingRoot();
        assertNotNull(dockingRoot);

        EditorShell shell = ShopEditorScreen.getShell();
        assertNotNull(shell);
        assertEquals(ShopEditorScreen.PANEL_IDS,
                shell.panels().stream().map(EditorShell.Panel::id).toList());

        for (String id : ShopEditorScreen.PANEL_IDS) {
            assertNotNull(dockingRoot.findPane(id), "Pane must be open in the default layout: " + id);
        }
    }

    @Test
    void testToolbarHasFileWindowMenusAndActions() {
        UniScreen screen = ShopEditorScreen.createScreen();
        Widget root = screen.root();
        assertTrue(root instanceof StackPanel);
        assertNotNull(ShopEditorScreen.getActiveOverlay());

        EditorContext context = ShopEditorScreen.editorContext();
        assertNotNull(context);
        assertTrue(context.commands().menus().contains(I18n.get("shop.ui.editor.menu.file")),
                "Menu bar must contain the File menu");
        assertTrue(context.commands().menus().contains("Window"),
                "Menu bar must contain the Window menu");
        for (String id : ShopEditorScreen.PANEL_IDS) {
            assertTrue(context.commands().find("window.open." + id).isPresent(),
                    "Window menu must open pane " + id);
        }

        Map<String, ToolButton> buttons = new HashMap<>();
        collectToolButtons(root, buttons);
        ToolButton send = buttons.get("toolbar.file.send_changes");
        ToolButton reset = buttons.get("toolbar.file.reset_session");
        ToolButton close = buttons.get("toolbar.file.close");
        assertNotNull(send, "Toolbar must contain 'Send Changes' button");
        assertNotNull(reset, "Toolbar must contain 'Reset Session' button");
        assertNotNull(close, "Toolbar must contain 'Close' button");
        assertEquals(I18n.get("shop.ui.tool_panel.button.send_changes"), send.text());
        assertEquals(I18n.get("shop.ui.tool_panel.button.reset_session"), reset.text());
        assertEquals(I18n.get("shop.ui.common.close"), close.text());
        assertNotNull(buttons.get("toolbar.create"), "Toolbar must contain the create (+) button");
    }

    private static void collectToolButtons(Widget widget, Map<String, ToolButton> out) {
        if (widget instanceof dev.sixik.unigui.widgets.containers.ChildContainer panel) panel.applyQueuedMutations();
        if (widget instanceof ToolButton button && button.id() != null) out.put(button.id(), button);
        for (Widget child : widget.children()) collectToolButtons(child, out);
    }

    @Test
    void testRestoreDefaultLayout() {
        ShopEditorScreen.createScreen();
        DockingRoot dockingRoot = ShopEditorScreen.getDockingRoot();
        assertNotNull(dockingRoot);

        // Call restoreDefaultLayout
        ShopEditorScreen.restoreDefaultLayout();

        assertNotNull(dockingRoot.findPane("hierarchy"));
        assertNotNull(dockingRoot.findPane("catalog"));
        assertNotNull(dockingRoot.findPane("category"));
        assertNotNull(dockingRoot.findPane("money"));
        assertNotNull(dockingRoot.findPane("inspector"));
    }

    @Test
    void testTogglePaneTurnsWindowsOffAndOn() {
        ShopEditorScreen.createScreen();
        DockingRoot dockingRoot = ShopEditorScreen.getDockingRoot();
        assertNotNull(dockingRoot);

        // Initially Inspector is open
        assertNotNull(dockingRoot.findPane("inspector"));

        // Toggle turns it off
        ShopEditorScreen.togglePane("inspector");
        assertNull(dockingRoot.findPane("inspector"), "Inspector should be closed after toggle");

        // Toggle again turns it on
        ShopEditorScreen.togglePane("inspector");
        assertNotNull(dockingRoot.findPane("inspector"), "Inspector should be restored after second toggle");
    }

    @Test
    void testNavigateToAndAutoReopenPane() {
        ShopEditorScreen.createScreen();
        DockingRoot dockingRoot = ShopEditorScreen.getDockingRoot();
        assertNotNull(dockingRoot);

        ShopOffer offer = ShopEditorState.get().createNewOffer();
        assertNotNull(offer);

        // Close catalog pane
        ShopEditorScreen.togglePane("catalog");
        assertNull(dockingRoot.findPane("catalog"));

        // Navigate to offer should reopen catalog pane and select it
        ShopEditorScreen.navigateTo(offer);

        assertNotNull(dockingRoot.findPane("catalog"), "Catalog pane should be automatically reopened by navigateTo");
        assertEquals(offer, ShopEditorState.get().getSelectedTarget());
    }

    @Test
    void testDuplicateAndDeleteCategoryAndCurrency() {
        CatalogComponent cat = ShopEditorState.get().createNewCategory();
        assertNotNull(cat);

        CatalogComponent copyCat = ShopEditorState.get().duplicateCategory(cat);
        assertNotNull(copyCat);
        assertEquals(cat.getId() + "_copy", copyCat.getId());
        assertNotEquals(cat.getUuid(), copyCat.getUuid());

        ShopEditorState.get().deleteCategory(copyCat);
        assertFalse(ShopEditorState.get().getDraftShop().getCategories().getCatalogsComponents().contains(copyCat));

        CurrencyDraft draft = ShopEditorState.get().createNewCurrency();
        assertNotNull(draft);

        CurrencyDraft copyDraft = ShopEditorState.get().duplicateCurrency(draft);
        assertNotNull(copyDraft);
        assertTrue(copyDraft.id().getPath().endsWith("_copy"));

        ShopEditorState.get().deleteCurrency(copyDraft);
        assertFalse(ShopEditorState.get().getSession().currencyDrafts().contains(copyDraft));
    }
}
