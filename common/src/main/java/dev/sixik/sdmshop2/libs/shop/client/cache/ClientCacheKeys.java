package dev.sixik.sdmshop2.libs.shop.client.cache;

public final class ClientCacheKeys {

    public static final String FAVORITES = "favorites";
    public static final String COMPONENT_FAVORITES = "component_favorites";
    public static final String EDITOR_HISTORY = "editor_history";
    public static final String EDIT_SESSION = "edit_session";
    public static final String OFFER_PRESETS = "offer_presets";
    /** Множитель масштаба окна магазина поверх GUI Scale Minecraft (см. {@code ShopUiScale}). */
    public static final String SHOP_UI_SCALE = "shop_ui_scale";
    /** Открывать магазин экраном из UI-пака {@code sdmshop2:shop} вместо встроенного (см. {@code ShopUiScreen}). */
    public static final String SHOP_CUSTOM_UI = "shop_custom_ui";

    private ClientCacheKeys() {
    }
}
