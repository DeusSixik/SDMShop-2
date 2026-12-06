package dev.sixik.sdmshop2.libs.shop.network.requests;

import dev.sixik.sdmal.api.network.AsyncRequest;
import dev.sixik.sdmal.api.network.AsyncResponder;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkRequest;
import dev.sixik.sdmshop2.libs.shop.network.async.AsyncServerTasks;

/**
 * Клиент → сервер: итоговые цены одного товара или пачки товаров (формат — {@link AsyncServerTasks#offerPrices}).
 *
 * @param data запрос
 */
@NetworkRequest(id = "sdmshop2:offer_prices", side = Side.SERVER, response = NetworkPayload.class)
public record OfferPricesRequest(byte[] data) implements AsyncRequest<NetworkPayload> {

    @Override
    public void handle(PacketContext context, AsyncResponder<NetworkPayload> responder) {
        responder.complete(NetworkPayload.of(NetworkPayload.read(data, buf -> AsyncServerTasks.offerPrices(buf, context))));
    }
}
