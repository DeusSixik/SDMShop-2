package dev.sixik.sdmshop2.libs.shop.scripting.api.context;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.components.api.RewardComponent;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Выдача скриптовой награды ({@code sdm:reward_script}) после успешной оплаты.
 * Исключение в обработчике отменяет покупку и возвращает игроку оплату.
 */
public final class ShopRewardContext extends ShopOfferRef {

    private final ServerPlayer player;
    private final int amount;
    private final String scriptId;
    private final RewardComponent component;

    public ShopRewardContext(ServerPlayer player, int amount, String scriptId, RewardComponent component, @Nullable ShopOffer offer) {
        super(offer);
        this.player = player;
        this.amount = amount;
        this.scriptId = scriptId;
        this.component = component;
    }

    public ServerPlayer getPlayer() {
        return player;
    }

    /** Сколько единиц товара купил игрок. */
    public int getAmount() {
        return amount;
    }

    /** Id скрипта из настроек компонента. */
    public String getScriptId() {
        return scriptId;
    }

    public RewardComponent getComponent() {
        return component;
    }
}
