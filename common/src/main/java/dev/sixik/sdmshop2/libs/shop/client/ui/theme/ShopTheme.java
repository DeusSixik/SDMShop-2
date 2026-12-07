package dev.sixik.sdmshop2.libs.shop.client.ui.theme;

import dev.sixik.unigui.api.math.MutableColor;

/**
 * Цветовые токены, скругления и размеры темы "Obsidian & Gold" для SDMShop-2.
 *
 * <p>Палитра построена на глубоких сине-графитовых поверхностях с тёплым золотым акцентом.
 * Поверхности различаются по светлоте ("elevation"): фон экрана → оболочка → панели → карточки →
 * наведённые карточки, а мягкие тени ({@link #SHADOW}) и подсветки ({@link #HIGHLIGHT_TOP})
 * дополняют глубину.
 */
public final class ShopTheme {

    // --- Фоновые цвета ---
    public static final int BG_SCREEN = 0xC4050609;
    public static final int BG_SHELL = 0xF50B0D13;
    public static final int BG_SURFACE = 0xFF11141C;
    public static final int BG_CARD = 0xFF161A24;
    public static final int BG_CARD_HOVER = 0xFF1C2130;
    public static final int BG_CARD_LOCKED = 0xFF131620;
    public static final int BG_SLOT = 0xFF0D1017;
    public static final int BG_MODAL = 0xFF131722;
    public static final int BG_INPUT = 0xFF0A0C12;
    public static final int BG_PILL = 0xFF1A1F2C;
    // --- Границы и разделители ---
    public static final int BORDER_SUBTLE = 0xFF222939;
    public static final int BORDER_HOVER = 0xFF39435C;
    public static final int BORDER_SLOT = 0xFF283044;
    public static final int BORDER_SEPARATOR = 0xFF1D2331;
    // --- Акцентные цвета (Золото) ---
    public static final int GOLD_PRIMARY = 0xFFE3B341;
    public static final int GOLD_HOVER = 0xFFF5CB5C;
    public static final int GOLD_MUTED = 0xFF7A6428;
    public static final int GOLD_ACTIVE = 0xFFFFD866;
    public static final int GOLD_SUBTLE_BG = 0x26E3B341;
    /**
     * Полупрозрачная золотая рамка активных элементов навигации.
     */
    public static final int GOLD_SOFT_BORDER = 0x66E3B341;
    /**
     * Мягкое золотое свечение вокруг наведённой карточки.
     */
    public static final int GOLD_GLOW = 0x40E3B341;
    // --- Статусные цвета и бейджи ---
    public static final int DISCOUNT_BADGE = 0xFFE5484D;
    public static final int DISCOUNT_BG = 0x2EE5484D;
    public static final int SURGE_BADGE = 0xFFE08A1E;
    public static final int SURGE_BG = 0x2EE08A1E;
    public static final int BUNDLE_BADGE = 0xFF6E6AF2;
    public static final int BUNDLE_BG = 0x2B6E6AF2;
    public static final int SUCCESS = 0xFF22C58B;
    public static final int SUCCESS_BG = 0x2622C58B;
    public static final int DANGER = 0xFFEF5350;
    public static final int DANGER_BG = 0x26EF5350;
    /**
     * Полупрозрачная красная рамка (например, цена, которую игрок не может оплатить).
     */
    public static final int DANGER_SOFT_BORDER = 0x80EF5350;
    public static final int WARNING = 0xFFF59E0B;
    // --- Текстовые цвета ---
    public static final int TEXT_PRIMARY = 0xFFF1F4F9;
    public static final int TEXT_SECONDARY = 0xFF9AA6BA;
    public static final int TEXT_MUTED = 0xFF657189;
    public static final int TEXT_GOLD = 0xFFF8D373;
    /**
     * Тёмный текст поверх золотой кнопки призыва к действию.
     */
    public static final int TEXT_ON_GOLD = 0xFF241A04;
    /**
     * Фон панели каталога: чуть темнее карточек, чтобы карточки "всплывали".
     */
    public static final int BG_CATALOG = 0xFF0D1016;

    // --- Дополнительные токены главного окна ---
    /**
     * Фон шапки секции (например, "Categories", "Your money").
     */
    public static final int BG_SECTION_HEADER = 0xFF151A26;
    /**
     * Фон активной кнопки покупки (золотой CTA).
     */
    public static final int BUY_BG = 0xFFE3B341;
    public static final int BUY_BG_HOVER = 0xFFF5CB5C;
    public static final int BUY_BG_PRESSED = 0xFFC2952F;
    /**
     * Неактивная / приглушённая кнопка покупки.
     */
    public static final int BUY_BG_DISABLED = 0xFF161A24;
    public static final int TEXT_DISABLED = 0xFF556278;
    /**
     * Рамка выбранной/наведённой карточки.
     */
    public static final int BORDER_CARD_HOVER = 0xFF8A6F2C;
    /**
     * Базовый цвет мягкой тени (альфа задаёт максимальную плотность).
     */
    public static final int SHADOW = 0x66000000;

    // --- Глубина: тени и подсветки ---
    /**
     * Тонкая светлая линия по верхней кромке поверхностей ("стеклянный" край).
     */
    public static final int HIGHLIGHT_TOP = 0x14FFFFFF;
    /**
     * Светлая кромка золотой кнопки.
     */
    public static final int HIGHLIGHT_GOLD = 0x59FFF3C4;
    /**
     * Мягкое свечение позади предмета на витрине карточки.
     */
    public static final int SHOWCASE_GLOW = 0x07E3B341;
    // --- Скроллбары ---
    public static final int SCROLLBAR_TRACK = 0x00000000;
    public static final int SCROLLBAR_THUMB = 0xFF2C3447;
    // --- Отступы (единая сетка 4px) ---
    public static final float SPACE_XS = 2.0f;
    public static final float SPACE_S = 4.0f;
    public static final float SPACE_M = 6.0f;
    public static final float SPACE_L = 8.0f;
    public static final float SPACE_XL = 10.0f;
    // --- Скругления (Border Radius) ---
    public static final float RADIUS_CARD = 7.0f;
    /**
     * Минимальная ширина карточки в адаптивных сетках (каталог, превью и рабочие области редактора), UI px.
     */
    public static final float GRID_CARD_MIN_WIDTH = 140.0f;
    /**
     * Верхняя граница числа столбцов адаптивных сеток на очень широких экранах.
     */
    public static final int GRID_MAX_COLUMNS = 12;
    public static final float RADIUS_PANEL = 8.0f;
    public static final float RADIUS_SLOT = 5.0f;
    public static final float RADIUS_BUTTON = 5.0f;
    public static final float RADIUS_BADGE = 4.0f;
    public static final float RADIUS_MODAL = 9.0f;
    public static final float RADIUS_PILL = 7.0f;
    // --- Размеры рамок ---
    public static final float BORDER_WIDTH_THIN = 1.0f;
    public static final float BORDER_WIDTH_ACCENT = 1.5f;
    // --- Анимации (секунды) ---
    public static final float ANIM_FAST = 0.12f;
    public static final float ANIM_NORMAL = 0.18f;
    private ShopTheme() {
    }

    public static MutableColor color(int argb) {
        return MutableColor.fromArgb(argb);
    }

    /**
     * Returns the color with its alpha channel multiplied by the given factor.
     *
     * @param argb   source ARGB color.
     * @param factor alpha multiplier in [0, 1].
     * @return ARGB color with scaled alpha.
     */
    public static int withAlpha(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int scaled = Math.max(0, Math.min(255, Math.round(a * factor)));
        return (scaled << 24) | (argb & 0x00FFFFFF);
    }
}
