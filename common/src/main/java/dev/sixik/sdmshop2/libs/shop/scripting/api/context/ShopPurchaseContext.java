package dev.sixik.sdmshop2.libs.shop.scripting.api.context;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.scripting.events.ShopScriptEvents.PurchaseFailureReason;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Этап покупки товара. Один класс для трёх событий:
 * <ul>
 *     <li>{@code beforePurchase} — до проверок и оплаты; {@link #cancel()} отменяет покупку;</li>
 *     <li>{@code afterPurchase} — после оплаты и выдачи наград;</li>
 *     <li>{@code purchaseFailed} — покупка не состоялась, причина в {@link #getReason()}.</li>
 * </ul>
 */
public final class ShopPurchaseContext extends ShopOfferRef {

    private final ServerPlayer player;
    private final String costGroup;
    private final int amount;
    private final boolean cancellable;
    @Nullable
    private final PurchaseFailureReason reason;
    private boolean cancelled;

    public ShopPurchaseContext(ShopOffer offer, ServerPlayer player, String costGroup, int amount,
                               boolean cancellable, @Nullable PurchaseFailureReason reason) {
        super(offer);
        this.player = player;
        this.costGroup = costGroup == null ? "" : costGroup;
        this.amount = amount;
        this.cancellable = cancellable;
        this.reason = reason;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    /** Выбранная группа оплаты; пустая строка — группа по умолчанию. */
    public String getCostGroup() {
        return costGroup;
    }

    /** Сколько единиц товара покупает игрок. */
    public int getAmount() {
        return amount;
    }

    /**
     * Причина отказа в {@code purchaseFailed} (например, {@code CANNOT_PAY}, {@code LIMIT_FAILED},
     * {@code SCRIPT_CANCELLED}); пустая строка в остальных событиях.
     */
    public String getReason() {
        return reason == null ? "" : reason.name();
    }

    /** Отменяет покупку. Работает только в {@code beforePurchase}, в остальных событиях ничего не делает. */
    public void cancel() {
        if (cancellable) {
            cancelled = true;
        }
    }

    public boolean isCancelled() {
        return cancelled;
    }

    /** Можно ли отменить покупку из этого события. */
    public boolean isCancellable() {
        return cancellable;
    }
}
