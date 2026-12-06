package dev.sixik.sdmshop2.libs.shop.network;

import dev.sixik.sdmshop2.libs.platform.PlatformNetwork;
import dev.sixik.sdmshop2.SDMShop2;
import dev.sixik.sdmshop2.libs.sdmeconomy.CurrencyDraft;
import dev.sixik.sdmshop2.libs.shop.base.ObjectIdGetter;
import dev.sixik.sdmshop2.libs.shop.base.ShopEntity;
import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.base.limiter.ShopLimiterTable;
import dev.sixik.sdmshop2.libs.shop.base.limiter.ShopLimiterTableServer;
import dev.sixik.sdmshop2.libs.shop.client.SDMShopClient;
import dev.sixik.sdmshop2.libs.shop.components.api.ConditionComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.ShopComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.ShopComponentRegistry;
import dev.sixik.sdmshop2.libs.shop.network.packets.SendLimiterDataS2C;
import dev.sixik.sdmshop2.libs.shop.network.requests.*;
import dev.sixik.sdmshop2.utils.NetworkExtern;
import dev.sixik.sdmshop2.utils.exceptions.NotInitializedException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.CompletableFuture;

class ShopNetworkManagerNative {

    public static void sendNewComponent(ShopInstance shop, ShopEntity entity, ShopComponent newComponent, ServerPlayer... players) {
        sendNewComponent(shop, entity, newComponent, Arrays.asList(players));
    }

    public static void sendNewComponent(ShopInstance shop, ShopEntity entity, ShopComponent newComponent, Iterable<ServerPlayer> players) {
        if (!(entity instanceof ObjectIdGetter idGetter)) {
            SDMShop2.LOGGER.error("Entity {} is not instance of ObjectIdGetter", entity.getClass().getName());
            return;
        }

        final UUID uuid = idGetter.getUUID();
        for (ServerPlayer player : players) {
            final java.util.concurrent.CompletableFuture<Boolean> sameShop;
            try {
                sameShop = new ClientShopIdRequest(shop.getId()).send(player);
            } catch (IllegalStateException | UnsupportedOperationException noChannel) {
                continue; // У клиента нет мода: открытого магазина у него быть не может.
            }
            sameShop.thenAccept(equal -> {
                if (!Boolean.TRUE.equals(equal)) return;

                PlatformNetwork.trySend(
                        new NewComponentS2C(uuid, NetworkPayload.bytes(buf -> ShopComponentRegistry.toNetwork(buf, newComponent))),
                        player);
            });
        }
    }

    public static void sendShopDataAndOpen(ShopInstance shop, ServerPlayer... players) {
        sendShopDataAndOpen(shop, Arrays.asList(players));
    }

    public static void sendShopDataAndOpen(ShopInstance shop, Iterable<ServerPlayer> players) {
        broadcast(players, new ShopDataS2C(NetworkPayload.bytes(shop::serializeNetwork), true, null));
        sendLimiterData(players);
    }

    public static void sendShopData(ShopInstance shop, ServerPlayer... players) {
        sendShopData(shop, Arrays.asList(players));
    }

    public static void sendShopData(ShopInstance shop, Iterable<ServerPlayer> players) {
        sendShopData(shop, null, players);
    }

    public static void sendShopData(ShopInstance shop, @Nullable UUID updater, Iterable<ServerPlayer> players) {
        broadcast(players, new ShopDataS2C(NetworkPayload.bytes(shop::serializeNetwork), false, updater));
        sendLimiterData(players);
    }

    public static void sendLimiterData(ServerPlayer... players) {
        sendLimiterData(Arrays.asList(players));
    }

    public static void sendLimiterData(Iterable<ServerPlayer> players) {
        final ShopLimiterTable limiterTable;
        try {
            limiterTable = ShopLimiterTableServer.getInstance();
        } catch (NotInitializedException ignored) {
            return;
        }

        for (ServerPlayer player : players) {
            PlatformNetwork.trySend(SendLimiterDataS2C.of(player, limiterTable), player);
        }
    }

    public static void broadcast(Iterable<ServerPlayer> players, ShopDataS2C packet) {
        for (ServerPlayer player : players) {
            PlatformNetwork.trySend(packet, player);
        }
    }

    public static void requestShop(ResourceLocation shopId) {
        new RequestShopC2S(shopId, false).send();
    }

    public static void requestShopAndOpen(ResourceLocation shopId) {
        new RequestShopC2S(shopId, true).send();
    }

    public static void requestConfiguredShopOpen() {
        new RequestConfiguredShopC2S().send();
    }

    public static CompletableFuture<Boolean> sendShopChanges(ShopInstance draftShop) {
        if (draftShop == null) {
            return CompletableFuture.completedFuture(false);
        }

        return new SaveShopRequest(NetworkPayload.bytes(draftShop::serializeNetwork)).send()
                .thenApply(Boolean.TRUE::equals);
    }

    public static CompletableFuture<Boolean> sendCurrencyChanges(Collection<CurrencyDraft> currencyDrafts) {
        if (currencyDrafts == null || currencyDrafts.isEmpty()) {
            return CompletableFuture.completedFuture(true);
        }

        return new SaveCurrenciesRequest(NetworkPayload.bytes(buf -> CurrencyDraft.writeList(buf, List.copyOf(currencyDrafts)))).send()
                .thenApply(Boolean.TRUE::equals);
    }

    /**
     * Запросить цену для одного товара по конкретной группе оплаты
     */
    public static CompletableFuture<Map<CostComponent, Double>> getOfferPrice(ShopOffer shopOffer, @Nullable String chosenGroupId) {
        return new OfferPricesRequest(NetworkPayload.bytes(buf -> {
            buf.writeResourceLocation(SDMShopClient.Shop.getId());
            buf.writeBoolean(false); // пакетный режим = false
            buf.writeUtf(chosenGroupId != null ? chosenGroupId : "");
            buf.writeUUID(shopOffer.getUUID());
        })).send().thenApply(payload -> payload.read(response -> {
            if (!response.isReadable()) {
                SDMShop2.LOGGER.warn("[ShopPriceClientApi] Received empty response from server!");
                return Collections.emptyMap();
            }

            UUID offerUUID = response.readUUID();
            ShopOffer localOffer = SDMShopClient.Shop.getEntries().getEntry(offerUUID);
            List<CostComponent> localCosts = localOffer != null ? localOffer.getComponents(CostComponent.class) : Collections.emptyList();
            return NetworkExtern.readMap(
                    response, localCosts, FriendlyByteBuf::readDouble, "ShopPriceClientApi"
            );
        }));
    }

    /**
     * Запросить цены для списка товаров (например, при открытии страницы магазина)
     */
    public static CompletableFuture<Map<UUID, Map<CostComponent, Double>>> getOffersPrice(Collection<ShopOffer> shopOffers, @Nullable String chosenGroupId) {
        return new OfferPricesRequest(NetworkPayload.bytes(buf -> {
            buf.writeResourceLocation(SDMShopClient.Shop.getId());
            buf.writeBoolean(true); // пакетный режим = true
            buf.writeUtf(chosenGroupId != null ? chosenGroupId : "");
            NetworkExtern.writeOffersUUIDs(buf, shopOffers);
        })).send().thenApply(payload -> payload.read(response -> {
            if (!response.isReadable()) {
                SDMShop2.LOGGER.warn("[ShopPriceClientApi] Received empty response from server!");
                return Collections.emptyMap();
            }

            Map<UUID, Map<CostComponent, Double>> result = new HashMap<>();
            int responseSize = response.readVarInt();
            for (int i = 0; i < responseSize; i++) {
                if (!response.isReadable()) {
                    SDMShop2.LOGGER.error("[ShopPriceClientApi] Malformed packet! Expected {} offers, but buffer ran out of bytes at index {}.", responseSize, i);
                    break;
                }

                UUID offerUUID = response.readUUID();
                ShopOffer localOffer = SDMShopClient.Shop.getEntries().getEntry(offerUUID);
                List<CostComponent> localCosts = localOffer != null ? localOffer.getComponents(CostComponent.class) : Collections.emptyList();

                Map<CostComponent, Double> prices = NetworkExtern.readMap(
                        response, localCosts, FriendlyByteBuf::readDouble, "ShopPriceClientApi"
                );
                result.put(offerUUID, prices);
            }
            if (response.isReadable()) {
                SDMShop2.LOGGER.warn("[ShopPriceClientApi] Packet had {} unread bytes left over!", response.readableBytes());
            }

            return result;
        }));
    }

    /**
     * Запросить серверные условия для одного товара
     */
    public static CompletableFuture<Map<ConditionComponent, Boolean>> fetchServerCondition(ShopOffer shopOffer) {
        return new OfferConditionsRequest(NetworkPayload.bytes(buf -> {
            buf.writeResourceLocation(SDMShopClient.Shop.getId());
            buf.writeBoolean(false); // пакетный режим = false
            buf.writeUUID(shopOffer.getUUID());
        })).send().thenApply(payload -> payload.read(response -> {
            if (!response.isReadable()) {
                SDMShop2.LOGGER.warn("[ShopConditionClientApi] Received empty response from server!");
                return Collections.emptyMap();
            }

            UUID offerUUID = response.readUUID();
            ShopOffer localOffer = SDMShopClient.Shop.getEntries().getEntry(offerUUID);
            List<ConditionComponent> localConditions = localOffer != null ? localOffer.getComponents(ConditionComponent.class) : Collections.emptyList();

            return NetworkExtern.readMap(
                    response, localConditions, FriendlyByteBuf::readBoolean, "ShopConditionClientApi"
            );
        }));
    }

    public static CompletableFuture<Boolean> purchaseOffer(ShopOffer shopOffer, @Nullable String chosenGroupId, int amount) {
        if (shopOffer == null || amount <= 0) {
            return CompletableFuture.completedFuture(false);
        }

        return new PurchaseOfferRequest(SDMShopClient.Shop.getId(), shopOffer.getUUID(),
                chosenGroupId == null ? "" : chosenGroupId, amount).send()
                .thenApply(Boolean.TRUE::equals);
    }

    /**
     * Запросить серверные условия для списка товаров (батч)
     */
    public static CompletableFuture<Map<UUID, Map<ConditionComponent, Boolean>>> fetchServerConditions(Collection<ShopOffer> shopOffers) {
        return new OfferConditionsRequest(NetworkPayload.bytes(buf -> {
            buf.writeResourceLocation(SDMShopClient.Shop.getId());
            buf.writeBoolean(true); // пакетный режим = true
            NetworkExtern.writeOffersUUIDs(buf, shopOffers);
        })).send().thenApply(payload -> payload.read(response -> {
            if (!response.isReadable()) {
                SDMShop2.LOGGER.warn("[ShopConditionClientApi] Received empty response from server!");
                return Collections.emptyMap();
            }

            Map<UUID, Map<ConditionComponent, Boolean>> result = new HashMap<>();
            int responseSize = response.readVarInt();
            for (int i = 0; i < responseSize; i++) {
                if (!response.isReadable()) {
                    SDMShop2.LOGGER.error("[ShopConditionClientApi] Malformed packet! Expected {} offers, but buffer ran out of bytes at index {}.", responseSize, i);
                    break;
                }

                UUID offerUUID = response.readUUID();
                ShopOffer localOffer = SDMShopClient.Shop.getEntries().getEntry(offerUUID);

                List<ConditionComponent> localConditions = localOffer != null ? localOffer.getComponents(ConditionComponent.class) : Collections.emptyList();
                Map<ConditionComponent, Boolean> conditions = NetworkExtern.readMap(
                        response, localConditions, FriendlyByteBuf::readBoolean, "ShopConditionClientApi"
                );
                result.put(offerUUID, conditions);
            }

            if (response.isReadable()) {
                SDMShop2.LOGGER.warn("[ShopConditionClientApi] Packet had {} unread bytes left over!", response.readableBytes());
            }

            return result;
        }));
    }
}
