package dev.sixik.sdmshop2.libs.shop.client.ui.widgets;

import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopStyles;
import dev.sixik.sdmshop2.libs.shop.client.ui.theme.ShopTheme;
import dev.sixik.unigui.widgets.feedback.OverlayLayer;
import dev.sixik.unigui.widgets.feedback.Toast;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Short purchase/sale feedback notifications shown in the bottom-right corner of a shop window.
 */
public final class ShopToasts {
    /**
     * Last toast per window overlay, replaced when a new notification arrives.
     */
    private static final Map<OverlayLayer, Toast> ACTIVE = new WeakHashMap<>();

    /**
     * Prevents instantiation.
     */
    private ShopToasts() {
    }

    /**
     * Shows a themed notification, replacing the previous one in the same overlay.
     *
     * @param layer   window overlay; null or a closed window silently skips the notification.
     * @param text    message text.
     * @param success true for the green success style, false for the red failure style.
     */
    public static void show(@Nullable OverlayLayer layer, String text, boolean success) {
        if (layer == null || text == null || text.isBlank()) return;
        try {
            Toast previous = ACTIVE.remove(layer);
            if (previous != null) {
                layer.removeOverlay(previous);
                previous.dispose();
            }
            Toast toast = new Toast((success ? "✔ " : "✖ ") + text);
            int accent = success ? ShopTheme.SUCCESS : ShopTheme.DANGER;
            ShopStyles.surface(
                    toast,
                    ShopTheme.BG_MODAL,
                    ShopTheme.withAlpha(accent, 0.7f),
                    ShopTheme.RADIUS_PILL);
            toast.preferredSize(230.0f, 24.0f).margin(14.0f).duration(3.0f);
            layer.addOverlay(toast);
            ACTIVE.put(layer, toast);
            toast.show();
        } catch (RuntimeException ignored) {
            // The window was closed while the server answered; feedback is best-effort.
        }
    }
}
