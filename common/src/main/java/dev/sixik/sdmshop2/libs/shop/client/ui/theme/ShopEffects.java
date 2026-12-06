package dev.sixik.sdmshop2.libs.shop.client.ui.theme;

import dev.sixik.unigui.api.math.MutableColor;
import dev.sixik.unigui.api.render.DrawScope;

/**
 * Procedural depth effects for the shop UI: soft drop shadows, radial glows and top-edge
 * highlights drawn with plain {@link DrawScope} primitives.
 *
 * <p>All effects are recorded as regular draw commands of the owning widget, so they work with the
 * continuous render policy of the shop screen and never require offscreen targets. Methods are
 * intended to be called on the render thread only; they reuse a single scratch color to avoid
 * per-frame allocations.
 */
public final class ShopEffects {
    /**
     * Reusable color for layered primitives (render thread only).
     */
    private static final MutableColor SCRATCH = MutableColor.fromArgb(0);

    /**
     * Prevents instantiation.
     */
    private ShopEffects() {
    }

    /**
     * Draws a soft drop shadow as concentric rounded rectangles with decreasing alpha.
     *
     * <p>Each of the {@code spread} layers extends one pixel further and uses alpha {@code
     * a·(1.6/n)·(1 - i/(n+1))}, so the accumulated density fades smoothly from the surface edge
     * outwards.
     *
     * @param draw    target scope.
     * @param x       surface left edge.
     * @param y       surface top edge.
     * @param width   surface width.
     * @param height  surface height.
     * @param radius  surface corner radius.
     * @param argb    shadow color; its alpha is the peak density.
     * @param spread  blur extent in UI pixels (number of layers).
     * @param offsetY vertical shadow offset in UI pixels.
     */
    public static void shadow(
            DrawScope draw,
            float x,
            float y,
            float width,
            float height,
            float radius,
            int argb,
            float spread,
            float offsetY) {
        int steps = Math.round(spread);
        if (steps <= 0 || ((argb >>> 24) & 0xFF) == 0) return;
        float perLayer = 1.6f / steps;
        for (int i = steps; i >= 1; i--) {
            float falloff = 1.0f - (float) i / (steps + 1);
            SCRATCH.setArgb(ShopTheme.withAlpha(argb, perLayer * falloff));
            draw.roundedRectFilled(
                    x - i, y - i + offsetY, width + 2.0f * i, height + 2.0f * i, radius + i, SCRATCH);
        }
    }

    /**
     * Draws a radial glow as concentric filled circles, densest in the center.
     *
     * @param draw    target scope.
     * @param centerX glow center X.
     * @param centerY glow center Y.
     * @param radius  outer glow radius.
     * @param argb    glow color; its alpha is applied per ring.
     * @param rings   number of rings.
     */
    public static void radialGlow(
            DrawScope draw, float centerX, float centerY, float radius, int argb, int rings) {
        if (rings <= 0 || radius <= 0.0f) return;
        SCRATCH.setArgb(argb);
        for (int i = 0; i < rings; i++) {
            float r = radius * (1.0f - (float) i / rings);
            draw.circleFilled(centerX - r, centerY - r, r * 2.0f, r * 2.0f, SCRATCH);
        }
    }

    /**
     * Draws a one-pixel light line along the top edge, inset by the corner radius.
     *
     * @param draw   target scope.
     * @param x      surface left edge.
     * @param y      surface top edge.
     * @param width  surface width.
     * @param radius surface corner radius.
     * @param argb   highlight color.
     */
    public static void topHighlight(
            DrawScope draw, float x, float y, float width, float radius, int argb) {
        float inset = Math.max(1.0f, radius * 0.8f);
        if (width <= inset * 2.0f) return;
        SCRATCH.setArgb(argb);
        draw.rectFilled(x + inset, y + 1.0f, width - inset * 2.0f, 1.0f, SCRATCH);
    }
}
