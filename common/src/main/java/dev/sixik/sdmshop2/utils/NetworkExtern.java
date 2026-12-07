package dev.sixik.sdmshop2.utils;

import dev.sixik.sdmshop2.SDMShop2;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.components.api.ShopComponent;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

public class NetworkExtern {

    public static void writeOffersUUIDs(FriendlyByteBuf buf, Collection<ShopOffer> offers) {
        buf.writeVarInt(offers.size());
        for (ShopOffer offer : offers) {
            buf.writeUUID(offer.getUUID());
        }
    }

    public static <ComponentType extends ShopComponent, ValueType> Map<ComponentType, ValueType> readMap(
            FriendlyByteBuf buf, List<ComponentType> getterList, Function<? super FriendlyByteBuf, ValueType> valueReader
    ) {
        return readMap(buf, getterList, valueReader, "ShopNetworkApi");
    }

    public static <ComponentType extends ShopComponent, ValueType> Map<ComponentType, ValueType> readMap(
            FriendlyByteBuf buf, List<ComponentType> getterList, Function<? super FriendlyByteBuf, ValueType> valueReader, String debugLabel
    ) {
        // Тот же формат, что FriendlyByteBuf.readMap: VarInt размер, затем пары ключ/значение.
        int size = buf.readVarInt();
        Map<ComponentType, ValueType> map = new Object2ObjectOpenHashMap<>(Math.max(16, (int) (size / 0.75F) + 1));
        for (int i = 0; i < size; i++) {
            int index = buf.readVarInt();
            ComponentType key = null;
            if (index < 0 || index >= getterList.size()) {
                SDMShop2.LOGGER.error("[{}] Desync! Component index {} out of bounds.", debugLabel, index);
            } else {
                key = getterList.get(index);
            }
            map.put(key, valueReader.apply(buf));
        }
        return map;
    }

    public static <ComponentType extends ShopComponent, ValueType> void writeMap(
            FriendlyByteBuf buf, Map<ComponentType, ValueType> inMap, List<ComponentType> indexList, BiConsumer<? super FriendlyByteBuf, ValueType> valueWriter
    ) {
        buf.writeVarInt(inMap.size());
        for (Map.Entry<ComponentType, ValueType> entry : inMap.entrySet()) {
            int componentIndex = indexList.indexOf(entry.getKey());
            buf.writeVarInt(componentIndex);
            valueWriter.accept(buf, entry.getValue());
        }
    }
}
