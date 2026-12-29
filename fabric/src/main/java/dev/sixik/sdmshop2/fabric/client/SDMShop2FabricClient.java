package dev.sixik.sdmshop2.fabric.client;

import dev.sixik.sdmshop2.libs.platform.loader.PlatformEvents;
import dev.sixik.sdmshop2.libs.shop.client.SDMShopClientKeybinds;
import dev.sixik.sdmshop2.libs.shop.client.ui.xaml.ShopUiScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class SDMShop2FabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(PlatformEvents::fireClientTickEnd);
        SDMShopClientKeybinds.init();
        ShopUiScreen.init();
    }
}
