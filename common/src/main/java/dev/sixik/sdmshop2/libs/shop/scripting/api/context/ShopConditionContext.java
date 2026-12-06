package dev.sixik.sdmshop2.libs.shop.scripting.api.context;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.components.api.ConditionComponent;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Проверка скриптового условия ({@code sdm:condition_script}).
 * Вызывается на сервере перед покупкой и при показе товара игроку.
 */
public final class ShopConditionContext extends ShopOfferRef {

    private final Player player;
    private final String scriptId;
    private final ConditionComponent component;

    public ShopConditionContext(Player player, String scriptId, ConditionComponent component, @Nullable ShopOffer offer) {
        super(offer);
        this.player = player;
        this.scriptId = scriptId;
        this.component = component;
    }

    public Player getPlayer() {
        return player;
    }

    /** Id скрипта из настроек компонента. */
    public String getScriptId() {
        return scriptId;
    }

    public ConditionComponent getComponent() {
        return component;
    }
}
