package dev.sixik.sdmshop2.libs.shop.network.requests;

import dev.sixik.sdmal.api.network.AsyncRequest;
import dev.sixik.sdmal.api.network.AsyncResponder;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkRequest;
import dev.sixik.sdmshop2.libs.shop.network.async.AsyncServerTasks;

/**
 * Клиент (редактор) → сервер: применить изменения валют; ответ — все ли изменения применены.
 *
 * @param drafts {@code CurrencyDraft#writeList}
 */
@NetworkRequest(id = "sdmshop2:save_currencies", side = Side.SERVER, response = Boolean.class)
public record SaveCurrenciesRequest(byte[] drafts) implements AsyncRequest<Boolean> {

    @Override
    public void handle(PacketContext context, AsyncResponder<Boolean> responder) {
        responder.complete(NetworkPayload.read(drafts, buf -> AsyncServerTasks.saveCurrencies(buf, context)));
    }
}
