package dev.sixik.sdmshop2.libs.shop.network.requests;

import dev.sixik.sdmal.api.network.AsyncRequest;
import dev.sixik.sdmal.api.network.AsyncResponder;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkRequest;
import dev.sixik.sdmshop2.libs.shop.network.async.AsyncClientTasks;
import net.minecraft.resources.ResourceLocation;

/**
 * Сервер → клиент: открыт ли у клиента магазин {@code shopId}.
 *
 * @param shopId магазин
 */
@NetworkRequest(id = "sdmshop2:client_shop_id", side = Side.CLIENT, response = Boolean.class)
public record ClientShopIdRequest(ResourceLocation shopId) implements AsyncRequest<Boolean> {

    @Override
    public void handle(PacketContext context, AsyncResponder<Boolean> responder) {
        responder.complete(AsyncClientTasks.isCurrentShop(shopId));
    }
}
