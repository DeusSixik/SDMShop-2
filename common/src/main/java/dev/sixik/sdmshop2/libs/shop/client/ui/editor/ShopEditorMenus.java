package dev.sixik.sdmshop2.libs.shop.client.ui.editor;

import dev.sixik.unigui.editor.ContextMenus;
import dev.sixik.unigui.editor.EditorContext;
import dev.sixik.unigui.widgets.feedback.ContextMenu;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;

import java.util.List;

/**
 * Контекстные меню редактора магазина. Меню строит и оформляет {@link ContextMenus} тулкита по теме
 * редактора; здесь только следим, чтобы одновременно было открыто одно меню.
 */
public final class ShopEditorMenus {
    private static ContextMenu active;

    private ShopEditorMenus() {
    }

    /**
     * Открывает меню в точке окна, закрывая предыдущее.
     *
     * @param x       X в координатах окна
     * @param y       Y в координатах окна
     * @param entries пункты; пустой список ничего не открывает
     */
    public static void open(float x, float y, List<ContextMenus.Entry> entries) {
        EditorContext context = ShopEditorScreen.editorContext();
        if (context == null || entries.isEmpty()) return;
        closeActive();
        OverlayLayer overlay = context.require(OverlayLayer.class);
        ContextMenu menu = ContextMenus.build(context, entries);
        overlay.addOverlay(menu);
        overlay.applyQueuedMutations();
        menu.openAt(x, y);
        active = menu;
    }

    /**
     * Закрывает открытое меню, если оно есть.
     */
    public static void closeActive() {
        ContextMenu menu = active;
        active = null;
        if (menu == null) return;
        try {
            menu.close();
        } catch (RuntimeException ignored) {
        }
        EditorContext context = ShopEditorScreen.editorContext();
        OverlayLayer overlay = context == null ? null : context.service(OverlayLayer.class).orElse(null);
        if (overlay != null) {
            try {
                overlay.removeOverlay(menu);
            } catch (RuntimeException ignored) {
            }
        }
    }
}
