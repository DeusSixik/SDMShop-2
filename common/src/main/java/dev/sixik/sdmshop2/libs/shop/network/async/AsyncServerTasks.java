package dev.sixik.sdmshop2.libs.shop.network.async;

import dev.sixik.sdmshop2.utils.McCompat;

import dev.sixik.sdmshop2.SDMShop2;
import dev.sixik.sdmal.api.network.PacketContext;
import dev.sixik.sdmshop2.libs.shop.network.requests.PurchaseOfferRequest;
import dev.sixik.sdmshop2.libs.sdmeconomy.CurrencyDraft;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyCurrencyRegistry;
import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.base.ShopTable;
import dev.sixik.sdmshop2.libs.shop.components.api.ConditionComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.network.ShopNetworkManager;
import dev.sixik.sdmshop2.libs.shop.processors.ShopTransactionProcessor;
import dev.sixik.sdmshop2.utils.NetworkExtern;
import dev.sixik.sdmshop2.utils.ShopUtils;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AsyncServerTasks {

    /*
     * Обработчики серверной стороны для запросов и пакетов SDMAL из
     * dev.sixik.sdmshop2.libs.shop.network.requests (регистрирует их сам SDMAL по аннотациям).
     */

    /**
     * Цены товара: запрос {@code shopId, batch, groupId, (offerId | count, offerIds...)}.
     *
     * @return ответ или {@code null}, если магазин/товар не найден
     */
    public static FriendlyByteBuf offerPrices(FriendlyByteBuf request, PacketContext ctx) {
        if (!request.isReadable()) return null;

        final ResourceLocation shopId = request.readResourceLocation();
        final boolean isBatch = request.readBoolean();
        final String chosenGroupId = request.readUtf();

        final ShopInstance shopInstance = ShopTable.Instance.getShop(shopId);
        if (shopInstance == null) return null;

        final MinecraftServer server = ShopTable.Instance.getServer();
        final Player player = ctx.player();

        FriendlyByteBuf reply = new FriendlyByteBuf(Unpooled.buffer());

        if (isBatch) {
            final int shopOffersCount = request.readVarInt();
            final UUID[] in_data = new UUID[shopOffersCount];
            for (int i = 0; i < shopOffersCount; i++) {
                in_data[i] = request.readUUID();
            }

            final ShopOffer[] offers = new ShopOffer[shopOffersCount];
            shopInstance.getEntries().getEntries(in_data, offers);

            Map<UUID, Map<CostComponent, Double>> outMap = new HashMap<>();
            for (int i = 0; i < offers.length; i++) {
                if (offers[i] != null) {
                    outMap.put(in_data[i], ShopTransactionProcessor.calculateFinalCosts(offers[i], server, player, chosenGroupId));
                }
            }

            reply.writeVarInt(outMap.size());
            for (int i = 0; i < in_data.length; i++) {
                UUID offerUuid = in_data[i];
                ShopOffer offer = offers[i];

                if (offer == null || !outMap.containsKey(offerUuid)) continue;

                Map<CostComponent, Double> prices = outMap.get(offerUuid);
                getPricesForOfferWriteOfferData(reply, offerUuid, offer, prices);
            }
        }
        else {
            final UUID offerId = request.readUUID();
            final ShopOffer offer = shopInstance.getEntries().getEntry(offerId);

            if (offer == null) {
                reply.release();
                return null;
            }

            Map<CostComponent, Double> prices = ShopTransactionProcessor
                    .calculateFinalCosts(offer, server, player, chosenGroupId);
            getPricesForOfferWriteOfferData(reply, offerId, offer, prices);
        }
        return reply;
    }

    /**
     * Серверные условия товара: запрос {@code shopId, batch, (offerId | count, offerIds...)}.
     *
     * @return ответ или {@code null}, если магазин/товар не найден
     */
    public static FriendlyByteBuf offerConditions(FriendlyByteBuf request, PacketContext ctx) {
        if (!request.isReadable()) return null;

        final ResourceLocation shopId = request.readResourceLocation();
        final boolean isBatch = request.readBoolean();

        final ShopInstance shopInstance = ShopTable.Instance.getShop(shopId);
        if (shopInstance == null) return null;

        final Player player = ctx.player();

        if (isBatch) {
            final int shopOffersCount = request.readVarInt();
            final UUID[] in_data = new UUID[shopOffersCount];
            for (int i = 0; i < shopOffersCount; i++) {
                in_data[i] = request.readUUID();
            }

            final ShopOffer[] offers = new ShopOffer[shopOffersCount];
            shopInstance.getEntries().getEntries(in_data, offers);

            Map<UUID, Map<ConditionComponent, Boolean>> outMap = new HashMap<>();
            for (int i = 0; i < offers.length; i++) {
                if (offers[i] != null) {
                    Map<ConditionComponent, Boolean> conditionMap = new HashMap<>();
                    final List<ConditionComponent> components = offers[i].getComponents(ConditionComponent.class);
                    for (int j = 0; j < components.size(); j++) {
                        ConditionComponent conditionComponent = components.get(j);
                        if (conditionComponent.verifiedOnClient()) continue;
                        conditionMap.put(conditionComponent, conditionComponent.isChecked(player));
                    }
                    outMap.put(in_data[i], conditionMap);
                }
            }

            FriendlyByteBuf reply = new FriendlyByteBuf(Unpooled.buffer());
            reply.writeVarInt(outMap.size());

            for (int i = 0; i < in_data.length; i++) {
                UUID offerUuid = in_data[i];
                ShopOffer offer = offers[i];

                if (offer == null || !outMap.containsKey(offerUuid)) continue;

                Map<ConditionComponent, Boolean> conditionMap = outMap.get(offerUuid);
                final List<ConditionComponent> components = offer.getComponents(ConditionComponent.class);

                getConditionForOfferWriteOfferData(offerUuid, conditionMap, components, reply);
            }
            return reply;
        }
        else {
            final UUID offerId = request.readUUID();
            final ShopOffer offer = shopInstance.getEntries().getEntry(offerId);

            if (offer == null) {
                return null;
            }

            Map<ConditionComponent, Boolean> conditionMap = new HashMap<>();
            final List<ConditionComponent> components = offer.getComponents(ConditionComponent.class);
            for (int i = 0; i < components.size(); i++) {
                ConditionComponent conditionComponent = components.get(i);
                if (conditionComponent.verifiedOnClient()) continue;
                conditionMap.put(conditionComponent, conditionComponent.isChecked(player));
            }

            FriendlyByteBuf reply = new FriendlyByteBuf(Unpooled.buffer());
            getConditionForOfferWriteOfferData(offerId, conditionMap, components, reply);
            return reply;
        }
    }

    public static boolean purchaseOffer(PurchaseOfferRequest request, PacketContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player) || request.shopId() == null || request.offerId() == null) {
            return false;
        }

        final ShopInstance shopInstance = ShopTable.Instance.getShop(request.shopId());
        final ShopOffer offer = shopInstance == null ? null : shopInstance.getEntries().getEntry(request.offerId());
        final String chosenGroupId = request.groupId() == null ? "" : request.groupId();
        final boolean success = offer != null && ShopTransactionProcessor.executePlayerPurchase(offer, player, chosenGroupId, request.amount());
        if (!success && offer != null) {
            ShopNetworkManager.sendLimiterData(player);
        }
        return success;
    }

    public static void requestShop(ResourceLocation shopId, boolean open, PacketContext ctx) {
        if (shopId == null || !(ctx.player() instanceof ServerPlayer player)) return;
        final ShopInstance shopInstance = ShopTable.Instance.getShop(shopId);
        if (shopInstance == null) return;

        if (open) ShopNetworkManager.sendShopDataAndOpen(shopInstance, player);
        else      ShopNetworkManager.sendShopData(shopInstance, player);
    }

    public static void requestConfiguredShop(PacketContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) {
            return;
        }

        ResourceLocation shopId = parseConfiguredOpenShopId();
        if (shopId == null) {
            return;
        }

        final ShopInstance shopInstance = ShopTable.Instance.getShop(shopId);
        if (shopInstance == null) {
            SDMShop2.LOGGER.warn("Configured keybind shop '{}' was requested by {}, but it does not exist.", shopId, player.getScoreboardName());
            return;
        }

        ShopNetworkManager.sendShopDataAndOpen(shopInstance, player);
    }

    public static boolean saveShop(FriendlyByteBuf request, PacketContext ctx) {
        if (request.isReadable() && ctx.player() instanceof ServerPlayer player && ShopUtils.isPlayerAdmin(player)) {
            ShopInstance draftShop = ShopInstance.fromNetwork(request);
            ShopTable.Instance.save(draftShop);
            ShopNetworkManager.sendShopData(draftShop, player.getUUID(), McCompat.server(player).getPlayerList().getPlayers());
            return true;
        }
        return false;
    }

    public static boolean saveCurrencies(FriendlyByteBuf request, PacketContext ctx) {
        boolean success = false;
        if (request.isReadable() && ctx.player() instanceof ServerPlayer player && ShopUtils.isPlayerAdmin(player)) {
            List<CurrencyDraft> drafts = CurrencyDraft.readList(request);
            success = true;
            for (CurrencyDraft draft : drafts) {
                if (draft.kind() == CurrencyDraft.Kind.DELETE) {
                    success &= SDMEconomyCurrencyRegistry.deleteCurrency(draft.id());
                } else if (draft.kind() == CurrencyDraft.Kind.ITEM) {
                    success &= SDMEconomyCurrencyRegistry.registerAndSaveCurrency(draft.toExternalCurrency());
                } else {
                    success &= SDMEconomyCurrencyRegistry.registerAndSaveStoredCurrency(draft.toStoredCurrency());
                }
            }
        }
        return success;
    }

    private static ResourceLocation parseConfiguredOpenShopId() {
        String raw = SDMShop2.getConfig().openShopKeybindShopId;
        if (raw == null || raw.isBlank()) {
            return null;
        }

        raw = raw.trim();
        return raw.contains(":") ? ResourceLocation.tryParse(raw) : ResourceLocation.tryBuild("sdm", raw);
    }

    private static void getConditionForOfferWriteOfferData(UUID offerId, Map<ConditionComponent, Boolean> conditionMap, List<ConditionComponent> components, FriendlyByteBuf reply) {
        reply.writeUUID(offerId);
        NetworkExtern.writeMap(reply, conditionMap, components, FriendlyByteBuf::writeBoolean);
    }

    private static void getPricesForOfferWriteOfferData(FriendlyByteBuf reply, UUID offerId, ShopOffer offer, Map<CostComponent, Double> prices) {
        reply.writeUUID(offerId);
        NetworkExtern.writeMap(reply, prices, offer.getComponents(CostComponent.class), FriendlyByteBuf::writeDouble);
    }


}
