package dev.sixik.sdmshop2.libs.shop.network.requests;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Бинарная полезная нагрузка запросов/пакетов SDMAL, которую мод пишет своими
 * {@code toNetwork/fromNetwork(FriendlyByteBuf)} (магазин, компоненты, цены). Сам транспорт, корреляцию
 * запрос–ответ, таймауты и фрагментацию больших данных (до 32 МиБ) выполняет SDMAL.
 *
 * <p>Используется и как тип ответа {@code @NetworkRequest}: пустой массив означает «нет данных».</p>
 *
 * @param data байты нагрузки
 */
public record NetworkPayload(byte[] data) {

    private static final byte[] EMPTY = new byte[0];

    public NetworkPayload {
        data = data == null ? EMPTY : data;
    }

    /**
     * @return пустой ответ
     */
    public static NetworkPayload empty() {
        return new NetworkPayload(EMPTY);
    }

    /**
     * @param writer запись в буфер
     * @return байты, записанные {@code writer}
     */
    public static byte[] bytes(Consumer<FriendlyByteBuf> writer) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            writer.accept(buf);
            return drain(buf);
        } finally {
            buf.release();
        }
    }

    /**
     * @return нагрузка из байтов, записанных {@code writer}
     */
    public static NetworkPayload write(Consumer<FriendlyByteBuf> writer) {
        return new NetworkPayload(bytes(writer));
    }

    /**
     * @param buf буфер ответа или {@code null}; освобождается
     * @return нагрузка с читаемыми байтами буфера
     */
    public static NetworkPayload of(FriendlyByteBuf buf) {
        if (buf == null) {
            return empty();
        }
        try {
            return new NetworkPayload(drain(buf));
        } finally {
            buf.release();
        }
    }

    /**
     * Читает байты через временный буфер.
     */
    public static <R> R read(byte[] data, Function<FriendlyByteBuf, R> reader) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(data == null ? EMPTY : data));
        try {
            return reader.apply(buf);
        } finally {
            buf.release();
        }
    }

    /**
     * Читает эту нагрузку через временный буфер.
     */
    public <R> R read(Function<FriendlyByteBuf, R> reader) {
        return read(data, reader);
    }

    private static byte[] drain(FriendlyByteBuf buf) {
        byte[] bytes = new byte[buf.readableBytes()];
        buf.getBytes(buf.readerIndex(), bytes);
        return bytes;
    }
}
