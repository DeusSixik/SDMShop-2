package dev.sixik.sdmshop2.libs.shop.network.async;

import dev.sixik.sdmshop2.libs.shop.base.ShopInstance;
import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.SDMShopClient;
import dev.sixik.sdmshop2.libs.shop.client.ui.ShopScreenController;
import dev.sixik.sdmshop2.libs.shop.components.api.ShopComponent;
import dev.sixik.sdmshop2.libs.shop.components.api.ShopComponentRegistry;
import dev.sixik.sdmshop2.libs.shop.network.requests.NetworkPayload;
import dev.sixik.sdmshop2.libs.shop.network.requests.NewComponentS2C;
import dev.sixik.sdmshop2.libs.shop.network.requests.ShopDataS2C;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

import static dev.sixik.sdmshop2.libs.shop.client.SDMShopClient.ACCEPT_NEW_COMPONENT_DATA_EVENT;
import static dev.sixik.sdmshop2.libs.shop.client.SDMShopClient.ACCEPT_SHOP_EVENT;

public class AsyncClientTasks {

    /*
     * Обработчики клиентской стороны для пакетов и запросов SDMAL из
     * dev.sixik.sdmshop2.libs.shop.network.requests (регистрирует их сам SDMAL по аннотациям).
     */

    public static void acceptShop(ShopDataS2C packet) {
        if (packet.open()) {
            SDMShopClient.Shop = NetworkPayload.read(packet.shopData(), ShopInstance::fromNetwork);
            ACCEPT_SHOP_EVENT.invoker().onAcceptShopEvent(SDMShopClient.Shop);
            SDMShopClient.openShopGui();
            return;
        }

        ShopInstance previousShop = SDMShopClient.Shop;
        SDMShopClient.Shop = NetworkPayload.read(packet.shopData(), ShopInstance::fromNetwork);
        warnExternalShopUpdate(previousShop, SDMShopClient.Shop, packet.updater());
        ACCEPT_SHOP_EVENT.invoker().onAcceptShopEvent(SDMShopClient.Shop);
        ShopScreenController.invokeRefreshAll();
    }

    public static boolean isCurrentShop(ResourceLocation shopId) {
        return shopId != null && SDMShopClient.Shop != null && shopId.equals(SDMShopClient.Shop.getId());
    }

    public static void acceptNewComponent(NewComponentS2C packet) {
        final UUID entityId = packet.offerId();
        final ShopInstance shop = SDMShopClient.Shop;
        if (entityId == null || shop == null) return;

        final ShopOffer entity = shop.getEntries().getEntry(entityId);
        if (entity == null) return;

        final ShopComponent component = NetworkPayload.read(packet.componentData(), ShopComponentRegistry::fromNetwork);
        entity.addComponent(component);
        component.init();
        ACCEPT_NEW_COMPONENT_DATA_EVENT.invoker().onAcceptNewComponentDataEvent(shop, entity, component);
        ShopScreenController.invokeRefreshOffer(entityId);
    }

    private static void warnExternalShopUpdate(ShopInstance previousShop, ShopInstance newShop, UUID updater) {
        if (updater == null || previousShop == null || newShop == null || previousShop.getId() == null || newShop.getId() == null) {
            return;
        }
        if (!previousShop.getId().equals(newShop.getId())) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && updater.equals(minecraft.player.getUUID())) {
            return;
        }

        dev.sixik.sdmshop2.libs.shop.client.ui.editor.ShopToastHelper.warning(Component.literal("Shop was updated by another editor. Your view has been refreshed."));
    }
}
