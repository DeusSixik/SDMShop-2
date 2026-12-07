package dev.sixik.sdmshop2.libs.shop.scripting.api.context;

import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;

import java.util.Map;

/**
 * Одна стоимость товара в {@link ShopPriceContext}: компонент оплаты и его текущая цена за единицу товара.
 */
public final class ShopPriceEntry {

    private final CostComponent cost;
    private final Map<CostComponent, Double> prices;

    ShopPriceEntry(CostComponent cost, Map<CostComponent, Double> prices) {
        this.cost = cost;
        this.prices = prices;
    }

    public CostComponent getCost() {
        return cost;
    }

    /** Тип стоимости, например {@code sdm:cost_currency}. */
    public String getType() {
        return cost.getType() == null || cost.getType().getId() == null ? "" : cost.getType().getId().toString();
    }

    /** Цена из настроек товара, без акций и скриптов. */
    public double getBasePrice() {
        return cost.getBaseAmount();
    }

    /** Текущая цена с учётом акций и предыдущих обработчиков. */
    public double getPrice() {
        Double price = prices.get(cost);
        return price == null ? 0D : price;
    }

    public void setPrice(double price) {
        prices.put(cost, price);
    }

    public void multiply(double factor) {
        setPrice(getPrice() * factor);
    }

    public void add(double value) {
        setPrice(getPrice() + value);
    }
}
