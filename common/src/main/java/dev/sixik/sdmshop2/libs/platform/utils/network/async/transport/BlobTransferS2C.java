package dev.sixik.sdmshop2.libs.platform.utils.network.async.transport;

import dev.sixik.sdmal.api.network.Packet;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkPacket;
import dev.sixik.sdmshop2.libs.platform.utils.network.async.BlobTransfer;

/**
 * Фрагмент блоба сервер → клиент. Несёт сырой кадр протокола {@link BlobTransfer} (раньше — raw-канал Architectury).
 * Большие кадры SDMAL фрагментирует сам (до 32 МиБ).
 *
 * @param data байты кадра
 */
@NetworkPacket(id = "sdmshop2:blob_s2c", side = Side.CLIENT)
public record BlobTransferS2C(byte[] data) implements Packet {

    @Override
    public void handle(PacketContext context) {
        BlobTransfer.receive(data, context);
    }
}
