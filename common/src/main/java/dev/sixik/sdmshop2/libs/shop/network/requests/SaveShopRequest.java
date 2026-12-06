package dev.sixik.sdmshop2.libs.shop.network.requests;

import dev.sixik.sdmal.api.network.AsyncRequest;
import dev.sixik.sdmal.api.network.AsyncResponder;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkRequest;
import dev.sixik.sdmshop2.libs.shop.network.async.AsyncServerTasks;

/**
 * Клиент (редактор) → сервер: сохранить изменённый магазин; ответ — принято ли.
 *
 * @param shopData {@code ShopInstance#serializeNetwork}
 */
@NetworkRequest(id = "sdmshop2:save_shop", side = Side.SERVER, response = Boolean.class)
public record SaveShopRequest(byte[] shopData) implements AsyncRequest<Boolean> {

    @Override
    public void handle(PacketContext context, AsyncResponder<Boolean> responder) {
        responder.complete(NetworkPayload.read(shopData, buf -> AsyncServerTasks.saveShop(buf, context)));
    }
}
