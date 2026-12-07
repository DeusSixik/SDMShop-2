package dev.sixik.sdmshop2.libs.shop.network.packets;

import dev.sixik.sdmal.api.network.Packet;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkPacket;
import dev.sixik.sdmshop2.SDMShop2;
import dev.sixik.sdmshop2.libs.shop.base.limiter.ShopLimiterTable;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/**
 * Синхронизирует счётчики лимитеров с клиентом и обновляет видимый UI товаров.
 *
 * @param limiterData сериализованные {@link ShopLimiterTable#toNetwork} данные игрока
 */
@NetworkPacket(id = "sdmshop2:send_limiter_data", side = Side.CLIENT)
public record SendLimiterDataS2C(byte[] limiterData) implements Packet {

    private static final String CLIENT_HANDLER_CLASS = "dev.sixik.sdmshop2.libs.shop.client.network.ClientLimiterDataHandler";

    public static SendLimiterDataS2C of(ServerPlayer player, ShopLimiterTable limiterTable) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            limiterTable.toNetwork(player.getUUID(), buf);
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return new SendLimiterDataS2C(data);
        } finally {
            buf.release();
        }
    }

    @Override
    public void handle(PacketContext context) {
        try {
            Class<?> handlerClass = Class.forName(CLIENT_HANDLER_CLASS);
            handlerClass.getMethod("handle", byte[].class).invoke(null, (Object) limiterData);
        } catch (ReflectiveOperationException | LinkageError exception) {
            SDMShop2.LOGGER.error("Failed to dispatch limiter synchronization packet to client handler!", exception);
        }
    }
}
