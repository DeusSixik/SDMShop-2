package dev.sixik.sdmshop2.neoforge;

import dev.sixik.sdmshop2.SDMShop2;
import dev.sixik.sdmshop2.libs.platform.loader.PlatformEvents;
import dev.sixik.sdmshop2.libs.shop.sound.ShopSounds;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(SDMShop2.MODID)
public final class SDMShop2NeoForge {

    public SDMShop2NeoForge(IEventBus modBus, Dist dist) {
        modBus.addListener(SDMShop2NeoForge::registerSounds);
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> PlatformEvents.fireServerAboutToStart(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> PlatformEvents.fireServerStopped(event.getServer()));
        NeoForge.EVENT_BUS.addListener(SDMShop2NeoForge::onLoggedIn);

        SDMShop2.init();

        if (dist.isClient()) {
            SDMShop2NeoForgeClient.init();
        }
    }

    private static void registerSounds(RegisterEvent event) {
        event.register(Registries.SOUND_EVENT, helper -> ShopSounds.registerAll(helper::register));
    }

    private static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlatformEvents.firePlayerJoin(player);
        }
    }
}
