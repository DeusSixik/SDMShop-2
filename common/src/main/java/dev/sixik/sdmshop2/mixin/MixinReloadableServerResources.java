package dev.sixik.sdmshop2.mixin;

import dev.sixik.sdmshop2.libs.platform.SDMPlatform;
import net.minecraft.server.ReloadableServerResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Уведомляет платформу о (пере)загрузке серверных ресурсов: первичная загрузка мира и {@code /reload}.
 * <p>
 * Срабатывает после применения ресурсов. В начале {@code loadResources} (поток загрузки) новые теги ещё
 * не применены, а с 1.21.2 у предметов ещё не привязаны компоненты: {@code Item#getDefaultInstance()}
 * падает, и чтение валют-предметов при старте сыпет ошибками. Метод применения сервер вызывает при
 * старте и после {@code /reload}, в серверном потоке.
 */
@Mixin(ReloadableServerResources.class)
public class MixinReloadableServerResources {

    //? if >=26.1 {
    /*@Inject(method = "updateComponentsAndStaticRegistryTags", at = @At("TAIL"))
    *///?} else if >=1.20.5 {
    /*@Inject(method = "updateRegistryTags()V", at = @At("TAIL"))
    *///?} else {
    @Inject(method = "updateRegistryTags(Lnet/minecraft/core/RegistryAccess;)V", at = @At("TAIL"))
    //?}
    private void sdmshop2$afterResourcesApplied(CallbackInfo ci) {
        SDMPlatform.onReload();
    }
}
