package dev.sixik.sdmshop2.libs.shop.network.requests;

import dev.sixik.sdmal.api.network.Packet;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkPacket;
import dev.sixik.sdmshop2.libs.shop.network.async.AsyncClientTasks;

import java.util.UUID;

/**
 * Сервер → клиент: новый компонент товара открытого магазина.
 *
 * @param offerId       товар
 * @param componentData {@code ShopComponentRegistry#toNetwork}
 */
@NetworkPacket(id = "sdmshop2:new_component", side = Side.CLIENT)
public record NewComponentS2C(UUID offerId, byte[] componentData) implements Packet {

    @Override
    public void handle(PacketContext context) {
        AsyncClientTasks.acceptNewComponent(this);
    }
}
