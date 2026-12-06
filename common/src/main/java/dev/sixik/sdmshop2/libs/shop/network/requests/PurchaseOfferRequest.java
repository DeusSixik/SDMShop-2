package dev.sixik.sdmshop2.libs.shop.network.requests;

import dev.sixik.sdmal.api.network.AsyncRequest;
import dev.sixik.sdmal.api.network.AsyncResponder;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkRequest;
import dev.sixik.sdmshop2.libs.shop.network.async.AsyncServerTasks;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * Клиент → сервер: покупка товара; ответ — успешна ли покупка.
 *
 * @param shopId  магазин
 * @param offerId товар
 * @param groupId выбранная группа оплаты ({@code ""} — по умолчанию)
 * @param amount  количество
 */
@NetworkRequest(id = "sdmshop2:purchase_offer", side = Side.SERVER, response = Boolean.class)
public record PurchaseOfferRequest(ResourceLocation shopId, UUID offerId, String groupId, int amount)
        implements AsyncRequest<Boolean> {

    @Override
    public void handle(PacketContext context, AsyncResponder<Boolean> responder) {
        responder.complete(AsyncServerTasks.purchaseOffer(this, context));
    }
}
