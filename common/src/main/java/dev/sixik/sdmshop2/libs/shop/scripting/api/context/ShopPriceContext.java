package dev.sixik.sdmshop2.libs.shop.scripting.api.context;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Расчёт цены товара: вызывается после акций, цены указаны за одну единицу товара.
 * Изменения через {@link ShopPriceEntry#setPrice(double)} и методы {@code *All} сразу попадают в итоговую цену;
 * отрицательные и нечисловые значения потом приводятся к нулю.
 */
public final class ShopPriceContext extends ShopOfferRef {

    @Nullable
    private final Player player;
    private final String costGroup;
    private final List<ShopPriceEntry> costs;

    public ShopPriceContext(ShopOffer offer, @Nullable Player player, String costGroup, Map<CostComponent, Double> prices) {
        super(offer);
        this.player = player;
        this.costGroup = costGroup == null ? "" : costGroup;
        List<ShopPriceEntry> entries = new ArrayList<>(prices.size());
        for (CostComponent cost : new ArrayList<>(prices.keySet())) {
            entries.add(new ShopPriceEntry(cost, prices));
        }
        this.costs = Collections.unmodifiableList(entries);
    }

    /** Покупатель; {@code null}, если цена считается без игрока (например, для показа в списке). */
    @Nullable
    public Player getPlayer() {
        return player;
    }

    /** Выбранная группа оплаты; пустая строка — группа по умолчанию. */
    public String getCostGroup() {
        return costGroup;
    }

    /** Все стоимости выбранной группы оплаты. */
    public List<ShopPriceEntry> getCosts() {
        return costs;
    }

    /** Умножает все цены на {@code factor} (например, {@code 0.9} — скидка 10%). */
    public void multiplyAll(double factor) {
        for (ShopPriceEntry entry : costs) entry.multiply(factor);
    }

    /** Прибавляет {@code value} ко всем ценам (отрицательное значение уменьшает цену). */
    public void addAll(double value) {
        for (ShopPriceEntry entry : costs) entry.add(value);
    }

    /** Устанавливает всем стоимостям одну цену. */
    public void setAll(double price) {
        for (ShopPriceEntry entry : costs) entry.setPrice(price);
    }
}
