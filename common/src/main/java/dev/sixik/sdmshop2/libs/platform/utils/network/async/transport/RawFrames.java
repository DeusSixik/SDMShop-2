package dev.sixik.sdmshop2.libs.platform.utils.network.async.transport;

import dev.sixik.sdmal.api.network.Packet;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Function;

/**
 * Преобразование кадров между {@link FriendlyByteBuf} и {@code byte[]}-пакетами SDMAL.
 */
public final class RawFrames {

    private RawFrames() {
    }

    /**
     * Копирует читаемые байты буфера и освобождает его (буфер передан во владение отправке).
     */
    public static byte[] drain(FriendlyByteBuf buf) {
        try {
            byte[] bytes = new byte[buf.readableBytes()];
            buf.getBytes(buf.readerIndex(), bytes);
            return bytes;
        } finally {
            buf.release();
        }
    }

    public static FriendlyByteBuf wrap(byte[] data) {
        return new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
    }

    /** Отправляет кадр на сервер. */
    public static void toServer(FriendlyByteBuf buf, Function<byte[], ? extends Packet> packet) {
        packet.apply(drain(buf)).send();
    }

    /** Отправляет кадр игроку. */
    public static void toPlayer(ServerPlayer player, FriendlyByteBuf buf, Function<byte[], ? extends Packet> packet) {
        packet.apply(drain(buf)).send(player);
    }
}
