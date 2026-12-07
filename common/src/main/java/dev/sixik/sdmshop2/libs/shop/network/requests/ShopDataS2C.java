package dev.sixik.sdmshop2.libs.shop.network.requests;

import dev.sixik.sdmal.api.network.Packet;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkPacket;
import dev.sixik.sdmshop2.libs.shop.network.async.AsyncClientTasks;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Сервер → клиент: данные магазина.
 *
 * @param shopData {@code ShopInstance#serializeNetwork}
 * @param open     открыть экран магазина
 * @param updater  игрок, изменивший магазин в редакторе, или {@code null}
 */
@NetworkPacket(id = "sdmshop2:shop_data", side = Side.CLIENT)
public record ShopDataS2C(byte[] shopData, boolean open, @Nullable UUID updater) implements Packet {

    @Override
    public void handle(PacketContext context) {
        AsyncClientTasks.acceptShop(this);
    }
}
