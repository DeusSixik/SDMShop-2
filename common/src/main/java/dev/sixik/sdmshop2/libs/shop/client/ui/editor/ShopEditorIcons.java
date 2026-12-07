package dev.sixik.sdmshop2.libs.shop.client.ui.editor;

import dev.sixik.unigui.api.math.ColorView;
import dev.sixik.unigui.api.math.RectView;
import dev.sixik.unigui.api.render.DrawScope;
import dev.sixik.unigui.api.render.UiIcon;
import dev.sixik.unigui.editor.style.EditorIcons;
import dev.sixik.unigui.editor.style.EditorStyles;
import dev.sixik.unigui.editor.style.ToolButton;
import dev.sixik.unigui.widgets.display.CanvasWidget;

/**
 * Иконки редактора магазина. Общие значки (иерархия, инспектор, папка, плюс, крестик) берутся из
 * {@link EditorIcons} тулкита UniGUI Editor; здесь лежат только значки предметной области магазина,
 * которых в тулките нет: монета валюты, звезда избранного и тип объекта для строк иерархии.
 */
public final class ShopEditorIcons {
    /**
     * Монета: значок валют и вкладки Money.
     */
    public static final UiIcon COIN =
            (draw, x, y, size, tint) -> {
                float u = size / 16.0f;
                float stroke = Math.max(1.0f, size / 12.0f);
                draw.circleStroke(x + 2.0f * u, y + 2.0f * u, 12.0f * u, 12.0f * u, tint, stroke);
                draw.circleStroke(x + 5.0f * u, y + 5.0f * u, 6.0f * u, 6.0f * u, tint, stroke);
            };
    /**
     * Сетка 2×2: значок категорий и вкладки Category.
     */
    public static final UiIcon CATEGORY = EditorIcons.forWidget("grid");
    /**
     * Куб: значок товара.
     */
    public static final UiIcon OFFER = EditorIcons.forWidget("component");
    /**
     * Магазин: корень иерархии.
     */
    public static final UiIcon SHOP = EditorIcons.LOGO;

    private ShopEditorIcons() {
    }

    /**
     * Иконка для типа объекта.
     *
     * @param type тип объекта или {@code null}
     * @return иконка
     */
    public static UiIcon forType(ShopObjectType type) {
        if (type == null) return OFFER;
        return switch (type) {
            case SHOP -> SHOP;
            case CATEGORIES_FOLDER, OFFERS_FOLDER, CURRENCIES_FOLDER -> EditorIcons.PROJECT;
            case CATEGORY -> CATEGORY;
            case CURRENCY -> COIN;
            case OFFER -> OFFER;
        };
    }

    /**
     * Цвет иконки типа: папки приглушены, объекты подкрашены, чтобы строки различались с первого
     * взгляда.
     *
     * @param type тип объекта
     * @return цвет
     */
    public static ColorView colorFor(ShopObjectType type) {
        if (type == null) return EditorStyles.TEXT_LABEL;
        return switch (type) {
            case SHOP -> EditorStyles.TAB_ACCENT;
            case CATEGORIES_FOLDER, OFFERS_FOLDER, CURRENCIES_FOLDER -> EditorStyles.TEXT_MUTED;
            case CATEGORY -> EditorStyles.INFO_BLUE;
            case CURRENCY -> EditorStyles.WARNING_YELLOW;
            case OFFER -> EditorStyles.TEXT_LABEL;
        };
    }

    /**
     * Виджет-иконка фиксированного размера.
     *
     * @param icon иконка
     * @param size сторона
     * @param tint цвет
     * @return холст с иконкой
     */
    public static CanvasWidget iconWidget(UiIcon icon, float size, ColorView tint) {
        CanvasWidget canvas = new CanvasWidget();
        canvas.layout(style -> style.size(size, size).flexGrow(0.0f).flexShrink(0.0f));
        canvas.onDraw(
                context -> {
                    RectView b = canvas.layoutBounds();
                    icon.draw(new DrawScope(context, canvas.transform(), b), b.x(), b.y(), size, tint);
                });
        return canvas;
    }

    /**
     * Виджет-иконка типа объекта магазина.
     *
     * @param type тип
     * @param size сторона
     * @return холст с иконкой
     */
    public static CanvasWidget typeIcon(ShopObjectType type, float size) {
        return iconWidget(forType(type), size, colorFor(type));
    }

    /**
     * Кнопка закрытия окна или удаления строки: {@link ToolButton} тулкита с крестиком.
     *
     * @param onClick действие
     * @return кнопка
     */
    public static ToolButton closeButton(Runnable onClick) {
        ToolButton button = new ToolButton(EditorIcons.CLOSE, "Close");
        if (onClick != null) button.onClick(e -> onClick.run());
        return button;
    }

    /**
     * Рисует пятиконечную звезду избранного.
     *
     * @param draw   область рисования
     * @param cx     центр X
     * @param cy     центр Y
     * @param r      внешний радиус
     * @param color  цвет
     * @param filled залить ли середину
     */
    public static void drawStar(
            DrawScope draw, float cx, float cy, float r, ColorView color, boolean filled) {
        float innerR = r * 0.45f;
        float[] xs = new float[10];
        float[] ys = new float[10];
        for (int i = 0; i < 5; i++) {
            double aOuter = -Math.PI / 2.0 + i * 2.0 * Math.PI / 5.0;
            double aInner = aOuter + Math.PI / 5.0;
            xs[i * 2] = (float) (cx + r * Math.cos(aOuter));
            ys[i * 2] = (float) (cy + r * Math.sin(aOuter));
            xs[i * 2 + 1] = (float) (cx + innerR * Math.cos(aInner));
            ys[i * 2 + 1] = (float) (cy + innerR * Math.sin(aInner));
        }
        draw.pathClear();
        for (int i = 0; i < 10; i++) draw.pathLineTo(xs[i], ys[i]);
        draw.pathStroke(color, true, 1.2f);
        if (filled) {
            draw.circleFilled(
                    cx - innerR * 0.85f, cy - innerR * 0.85f, innerR * 1.7f, innerR * 1.7f, color);
        }
    }

    /**
     * Тип объекта магазина: определяет иконку строки иерархии и шапки инспектора.
     */
    public enum ShopObjectType {
        SHOP,
        CATEGORIES_FOLDER,
        CATEGORY,
        OFFERS_FOLDER,
        OFFER,
        CURRENCIES_FOLDER,
        CURRENCY
    }
}
