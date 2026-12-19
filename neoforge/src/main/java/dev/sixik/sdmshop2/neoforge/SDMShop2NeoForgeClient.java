package dev.sixik.sdmshop2.neoforge;

import dev.sixik.sdmshop2.libs.platform.loader.PlatformEvents;
import dev.sixik.sdmshop2.libs.shop.client.SDMShopClientKeybinds;
import dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiScreen;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Клиентская инициализация NeoForge (класс загружается только на физическом клиенте). */
final class SDMShop2NeoForgeClient {

    private SDMShop2NeoForgeClient() {
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> PlatformEvents.fireClientTickEnd(Minecraft.getInstance()));
        SDMShopClientKeybinds.init();
        ShopUiScreen.init();
    }
}
