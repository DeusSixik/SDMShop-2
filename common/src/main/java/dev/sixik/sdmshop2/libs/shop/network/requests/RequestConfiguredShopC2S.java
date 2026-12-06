package dev.sixik.sdmshop2.libs.shop.network.requests;

import dev.sixik.sdmal.api.network.Packet;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkPacket;
import dev.sixik.sdmshop2.libs.shop.network.async.AsyncServerTasks;

/**
 * Клиент → сервер: открыть магазин, назначенный клавише в конфиге сервера.
 */
@NetworkPacket(id = "sdmshop2:request_configured_shop", side = Side.SERVER)
public record RequestConfiguredShopC2S() implements Packet {

    @Override
    public void handle(PacketContext context) {
        AsyncServerTasks.requestConfiguredShop(context);
    }
}
