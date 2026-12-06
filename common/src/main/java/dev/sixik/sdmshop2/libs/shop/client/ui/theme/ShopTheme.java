package dev.sixik.sdmshop2.libs.shop.client.ui.theme;

import dev.sixik.unigui.api.math.MutableColor;

/** Цветовые токены, скругления и размеры темы "Obsidian & Gold" для SDMShop-2. */
public final class ShopTheme {

    private ShopTheme() {}

    // --- Фоновые цвета ---
    public static final int BG_SCREEN = 0xD807090E;
    public static final int BG_SHELL = 0xFA0D1017;
    public static final int BG_SURFACE = 0xFF131620;
    public static final int BG_CARD = 0xFF181C27;
    public static final int BG_CARD_HOVER = 0xFF202534;
    public static final int BG_CARD_LOCKED = 0xFF141720;
    public static final int BG_SLOT = 0xFF10131C;
    public static final int BG_MODAL = 0xFF141824;
    public static final int BG_INPUT = 0xFF0B0E14;
    public static final int BG_PILL = 0xFF1E2433;

    // --- Границы и разделители ---
    public static final int BORDER_SUBTLE = 0xFF262D3F;
    public static final int BORDER_HOVER = 0xFF3E4863;
    public static final int BORDER_SLOT = 0xFF2E374D;
    public static final int BORDER_SEPARATOR = 0xFF222838;

    // --- Акцентные цвета (Золото) ---
    public static final int GOLD_PRIMARY = 0xFFD4AF37;
    public static final int GOLD_HOVER = 0xFFF6CF63;
    public static final int GOLD_MUTED = 0xFF7A6428;
    public static final int GOLD_ACTIVE = 0xFFFFD700;
    public static final int GOLD_SUBTLE_BG = 0x24D4AF37;

    // --- Статусные цвета и бейджи ---
    public static final int DISCOUNT_BADGE = 0xFFE11D48;
    public static final int DISCOUNT_BG = 0x2EE11D48;
    public static final int SURGE_BADGE = 0xFFD97706;
    public static final int SURGE_BG = 0x2ED97706;
    public static final int BUNDLE_BADGE = 0xFF6366F1;
    public static final int BUNDLE_BG = 0x2B6366F1;
    public static final int SUCCESS = 0xFF10B981;
    public static final int SUCCESS_BG = 0x2610B981;
    public static final int DANGER = 0xFFEF4444;
    public static final int DANGER_BG = 0x26EF4444;
    public static final int WARNING = 0xFFF59E0B;

    // --- Текстовые цвета ---
    public static final int TEXT_PRIMARY = 0xFFF1F5F9;
    public static final int TEXT_SECONDARY = 0xFF94A3B8;
    public static final int TEXT_MUTED = 0xFF64748B;
    public static final int TEXT_GOLD = 0xFFFCD34D;

    // --- Дополнительные токены главного окна ---
    /** Фон панели каталога: чуть темнее карточек, чтобы карточки "всплывали". */
    public static final int BG_CATALOG = 0xFF0E1118;
    /** Фон шапки секции (например, "Categories", "Your money"). */
    public static final int BG_SECTION_HEADER = 0xFF171C29;
    /** Фон активной кнопки покупки. */
    public static final int BUY_BG = 0xFF2B2412;
    public static final int BUY_BG_HOVER = 0xFF3E3318;
    public static final int BUY_BG_PRESSED = 0xFF5A4A1F;
    /** Неактивная / приглушённая кнопка покупки. */
    public static final int BUY_BG_DISABLED = 0xFF161A24;
    public static final int TEXT_DISABLED = 0xFF556278;
    /** Рамка выбранной/наведённой карточки. */
    public static final int BORDER_CARD_HOVER = 0xFF6B5828;

    // --- Скроллбары ---
    public static final int SCROLLBAR_TRACK = 0xFF10131C;
    public static final int SCROLLBAR_THUMB = 0xFF323A4F;

    // --- Отступы (единая сетка 4px) ---
    public static final float SPACE_XS = 2.0f;
    public static final float SPACE_S = 4.0f;
    public static final float SPACE_M = 6.0f;
    public static final float SPACE_L = 8.0f;

    // --- Скругления (Border Radius) ---
    public static final float RADIUS_CARD = 5.0f;

    /** Минимальная ширина карточки в адаптивных сетках (каталог, превью и рабочие области редактора), UI px. */
    public static final float GRID_CARD_MIN_WIDTH = 140.0f;
    /** Верхняя граница числа столбцов адаптивных сеток на очень широких экранах. */
    public static final int GRID_MAX_COLUMNS = 12;
    public static final float RADIUS_PANEL = 5.0f;
    public static final float RADIUS_SLOT = 3.0f;
    public static final float RADIUS_BUTTON = 3.0f;
    public static final float RADIUS_BADGE = 3.0f;
    public static final float RADIUS_MODAL = 6.0f;

    // --- Размеры рамок ---
    public static final float BORDER_WIDTH_THIN = 1.0f;
    public static final float BORDER_WIDTH_ACCENT = 1.5f;

    public static MutableColor color(int argb) {
        return MutableColor.fromArgb(argb);
    }
}
