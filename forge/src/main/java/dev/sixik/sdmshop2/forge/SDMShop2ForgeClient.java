package dev.sixik.sdmshop2.forge;

import dev.sixik.sdmshop2.libs.platform.loader.PlatformEvents;
import dev.sixik.sdmshop2.libs.shop.client.SDMShopClientKeybinds;
import dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiScreen;
import net.minecraft.client.Minecraft;
import net.minecraftforge.event.TickEvent;
//? if <26.1 {
import net.minecraftforge.common.MinecraftForge;
//?}

/** Клиентская инициализация Forge (класс загружается только на физическом клиенте). */
final class SDMShop2ForgeClient {

    private SDMShop2ForgeClient() {
    }

    static void init() {
        //? if >=26.1 {
        /*TickEvent.ClientTickEvent.Post.BUS.addListener(event -> PlatformEvents.fireClientTickEnd(Minecraft.getInstance()));
        *///?} else {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) {
                PlatformEvents.fireClientTickEnd(Minecraft.getInstance());
            }
        });
        //?}
        SDMShopClientKeybinds.init();
        ShopUiScreen.init();
    }
}
