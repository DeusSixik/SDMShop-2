package dev.sixik.sdmshop2.libs.shop.scripting.api.context;

import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import org.jetbrains.annotations.Nullable;

/**
 * Общие для контекстов сведения о товаре: сам товар и его идентификаторы в виде строк,
 * удобных для сравнения в скриптах.
 */
public abstract class ShopOfferRef {

    @Nullable
    protected final ShopOffer offer;

    protected ShopOfferRef(@Nullable ShopOffer offer) {
        this.offer = offer;
    }

    /** Товар; {@code null}, если компонент не привязан к товару. */
    @Nullable
    public ShopOffer getOffer() {
        return offer;
    }

    /** UUID товара строкой (так же, как в {@code SDMShopAPI.resetOfferLimits}); пустая строка без товара. */
    public String getOfferId() {
        return offer == null || offer.getUUID() == null ? "" : offer.getUUID().toString();
    }

    /** Id магазина товара (например, {@code sdm:default}); пустая строка, если магазин неизвестен. */
    public String getShopId() {
        if (offer == null) return "";
        ShopInstance shop = offer.getParentShop();
        return shop == null || shop.getId() == null ? "" : shop.getId().toString();
    }
}
