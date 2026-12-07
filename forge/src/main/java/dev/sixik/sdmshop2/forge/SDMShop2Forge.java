package dev.sixik.sdmshop2.forge;

import dev.sixik.sdmshop2.SDMShop2;
import dev.sixik.sdmshop2.libs.platform.loader.PlatformEvents;
import dev.sixik.sdmshop2.libs.shop.sound.ShopSounds;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.RegisterEvent;
//? if <26.1 {
import net.minecraftforge.common.MinecraftForge;
//?}

@Mod(SDMShop2.MODID)
public final class SDMShop2Forge {

    public SDMShop2Forge(FMLJavaModLoadingContext context) {
        //? if >=26.1 {
        /*RegisterEvent.getBus(context.getModBusGroup()).addListener(SDMShop2Forge::registerSounds);
        ServerAboutToStartEvent.BUS.addListener(event -> PlatformEvents.fireServerAboutToStart(event.getServer()));
        ServerStoppedEvent.BUS.addListener(event -> PlatformEvents.fireServerStopped(event.getServer()));
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(SDMShop2Forge::onLoggedIn);
        *///?} else {
        context.getModEventBus().addListener(SDMShop2Forge::registerSounds);
        MinecraftForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> PlatformEvents.fireServerAboutToStart(event.getServer()));
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> PlatformEvents.fireServerStopped(event.getServer()));
        MinecraftForge.EVENT_BUS.addListener(SDMShop2Forge::onLoggedIn);
        //?}

        SDMShop2.init();

        if (FMLEnvironment.dist.isClient()) {
            SDMShop2ForgeClient.init();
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
