package dev.sixik.sdmshop2.libs.sdmeconomy.network.packets;

import dev.sixik.sdmal.api.network.Packet;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmal.api.network.Side;
import dev.sixik.sdmal.api.network.annotations.NetworkPacket;
import dev.sixik.sdmal.core.repository.NbtDocuments;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyCurrencyRegistry;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyService;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyServiceClient;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopScreenController;
import net.minecraft.nbt.CompoundTag;

/**
 * Синхронизирует валюты сервера (внешние и хранимые) с клиентом.
 *
 * @param nbt NBT валют в форме {@link NbtDocuments} (несжатый NbtIo, до 16 МиБ)
 */
@NetworkPacket(id = "sdmshop2:send_dynamic_currencies", side = Side.CLIENT)
public record SendDynamicCurrencyS2C(byte[] nbt) implements Packet {

    /** Пакет с текущими валютами реестра. */
    public static SendDynamicCurrencyS2C current() {
        return of(SDMEconomyCurrencyRegistry.serializeCurrencies());
    }

    public static SendDynamicCurrencyS2C of(CompoundTag nbt) {
        return new SendDynamicCurrencyS2C(NbtDocuments.encode(nbt));
    }

    @Override
    public void handle(PacketContext context) {
        final CompoundTag nbt = NbtDocuments.decode(this.nbt);
        SDMEconomyServiceClient.CURRENCIES = SDMEconomyCurrencyRegistry.deserializeCurrencies(nbt);
        SDMEconomyServiceClient.STORED_CURRENCIES = SDMEconomyCurrencyRegistry.deserializeStoredCurrencies(nbt);
        ShopScreenController.invokeRefreshCurrencies();
        SDMEconomyService.LOGGER.info(
                "Accepted Custom Currencies from server ! External: {}, Stored: {}",
                SDMEconomyServiceClient.CURRENCIES.size(),
                SDMEconomyServiceClient.STORED_CURRENCIES.size()
        );
    }
}
