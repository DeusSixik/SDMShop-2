package dev.sixik.sdmshop2.fabric;

import dev.sixik.sdmshop2.SDMShop2;
import dev.sixik.sdmshop2.libs.platform.loader.PlatformEvents;
import dev.sixik.sdmshop2.libs.shop.sound.ShopSounds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class SDMShop2Fabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ShopSounds.registerAll((id, sound) -> Registry.register(BuiltInRegistries.SOUND_EVENT, id, sound));

        // SERVER_STARTING — до загрузки миров; SERVER_STOPPED — после PlayerList.removeAll (выход игроков — MixinPlayerList).
        ServerLifecycleEvents.SERVER_STARTING.register(PlatformEvents::fireServerAboutToStart);
        ServerLifecycleEvents.SERVER_STOPPED.register(PlatformEvents::fireServerStopped);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> PlatformEvents.firePlayerJoin(handler.player));

        SDMShop2.init();
    }
}
