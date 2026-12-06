package dev.sixik.sdmshop2.libs.sdmeconomy.network.packets;

import dev.sixik.sdmal.api.network.Packet;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkPacket;
import dev.sixik.sdmal.core.repository.NbtDocuments;
import dev.sixik.sdmshop2.libs.sdmeconomy.BankAccount;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyService;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyServiceClient;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopScreenController;
import net.minecraft.server.level.ServerPlayer;

/**
 * Синхронизирует банковский аккаунт игрока с клиентом.
 *
 * @param accountNbt NBT аккаунта в форме {@link NbtDocuments} (несжатый NbtIo, до 16 МиБ)
 */
@NetworkPacket(id = "sdmshop2:send_player_account", side = Side.CLIENT)
public record SendPlayerAccountS2C(byte[] accountNbt) implements Packet {

    public static SendPlayerAccountS2C of(ServerPlayer player) {
        final BankAccount data = SDMEconomyService.getInstance().getAccount(player.getUUID());
        return new SendPlayerAccountS2C(NbtDocuments.encode(data.serializeNbt()));
    }

    @Override
    public void handle(PacketContext context) {
        try {
            SDMEconomyServiceClient.getInstanceClient().getBankAccount().deserializeNbt(NbtDocuments.decode(accountNbt));
            ShopScreenController.invokeRefreshCurrencies();
            SDMEconomyService.LOGGER.info("Accepted synchronization packet for Account!");
        } catch (Exception e) {
            SDMEconomyService.LOGGER.error("When accept synchronization packet for Account!", e);
        }
    }
}
