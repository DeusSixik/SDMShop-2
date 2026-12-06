package dev.sixik.sdmshop2.libs.shop.network.requests;

import dev.sixik.sdmal.api.network.Packet;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkPacket;
import dev.sixik.sdmshop2.libs.shop.network.async.AsyncServerTasks;
import net.minecraft.resources.ResourceLocation;

/**
 * Клиент → сервер: прислать данные магазина (и открыть его).
 *
 * @param shopId магазин
 * @param open   открыть экран магазина после получения
 */
@NetworkPacket(id = "sdmshop2:request_shop", side = Side.SERVER)
public record RequestShopC2S(ResourceLocation shopId, boolean open) implements Packet {

    @Override
    public void handle(PacketContext context) {
        AsyncServerTasks.requestShop(shopId, open, context);
    }
}
