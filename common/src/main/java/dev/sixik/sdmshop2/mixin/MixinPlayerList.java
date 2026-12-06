package dev.sixik.sdmshop2.mixin;

import dev.sixik.sdmshop2.libs.platform.loader.PlatformEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Выход игрока для {@link PlatformEvents#onPlayerQuit} — в том же месте, что у Architectury {@code PLAYER_QUIT}.
 * {@code PlayerList.remove} вызывается и при остановке сервера ({@code removeAll}) — до события остановки,
 * поэтому аккаунты сохраняются раньше, чем экономика закрывает хранилище.
 */
@Mixin(PlayerList.class)
public class MixinPlayerList {

    @Inject(method = "remove", at = @At("HEAD"))
    private void sdmshop2$onRemove(ServerPlayer player, CallbackInfo ci) {
        PlatformEvents.firePlayerQuit(player);
    }
}
