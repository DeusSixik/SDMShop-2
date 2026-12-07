package dev.sixik.sdmshop2.libs.shop.client;

import dev.sixik.sdmal.api.content.client.RegisteredKeyMappings;
import dev.sixik.sdmshop2.libs.platform.loader.PlatformEvents;
import dev.sixik.sdmshop2.libs.shop.network.ShopNetworkManager;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Обработка клавиш магазина на клиенте. Саму клавишу регистрирует SDMAL ({@link OpenShopKeyMapping}).
 */
public final class SDMShopClientKeybinds {

    public static final String CATEGORY = "key.categories.sdmshop2";

    private static boolean initialized;

    private SDMShopClientKeybinds() {
    }

    /**
     * Вызывается клиентской точкой входа лоадера.
     */
    public static void init() {
        if (initialized) {
            return;
        }

        initialized = true;
        PlatformEvents.onClientTickEnd(SDMShopClientKeybinds::onClientTick);
    }

    private static void onClientTick(Minecraft minecraft) {
        KeyMapping openShop = RegisteredKeyMappings.get(OpenShopKeyMapping.class);
        while (openShop.consumeClick()) {
            if (minecraft.player == null || minecraft.getConnection() == null) {
                continue;
            }

            ShopNetworkManager.requestConfiguredShopOpen();
        }
    }
}
