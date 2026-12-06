package dev.sixik.sdmshop2.libs.shop.network;

import dev.sixik.sdmshop2.libs.platform.loader.PlatformHooks;
import dev.sixik.sdmshop2.libs.shop.network.async.AsyncClientTasks;
import dev.sixik.sdmshop2.libs.shop.network.async.AsyncServerTasks;

public class SDMShopNetwork {

    // S2C-пакеты (например, SendLimiterDataS2C) регистрирует SDMAL по @NetworkPacket.

    public static void init() {
        AsyncServerTasks.init();

        if (PlatformHooks.get().isPhysicalClient()) {
            AsyncClientTasks.init();
        }
    }
}
