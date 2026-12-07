package dev.sixik.sdmshop2.libs.shop.base;

import dev.sixik.sdmshop2.utils.Ids;
import com.google.gson.JsonObject;
import dev.sixik.sdmshop2.libs.shop.components.misc.CatalogComponent;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ShopInstanceOfferPropagationTest {

    @Test
    void offerWithoutComponentsInitializesDefaultCatalog() {
        ShopOffer offer = ShopOffer.create(UUID.randomUUID(), false);

        offer.deserialize(new JsonObject());

        assertTrue(offer.hasComponent(CatalogComponent.class));
    }

    @Test
    void offerUpdateReindexesParentShopCategories() {
        ShopInstance shop = ShopInstance.createManager(Ids.of("sdm", "propagation_test"), true);
        ShopOffer offer = ShopOffer.create(UUID.randomUUID(), true);
        CatalogComponent catalog = offer.getComponent(CatalogComponent.class).orElseThrow();
        UUID oldCatalogId = catalog.getUuid();
        CatalogComponent target = shop.getCategories().addCategory(new CatalogComponent("target_category"));
        UUID newCatalogId = target.getUuid();

        shop.getEntries().addEntry(offer);

        assertSame(shop, offer.getParentShop());
        assertTrue(shop.getCategories().getCatalogsEntry(oldCatalogId).contains(offer));

        // The editor moves an offer by changing the id of its catalog link.
        catalog.setId("target_category");
        catalog.invokeUpdate();

        assertFalse(shop.getCategories().getCatalogsEntry(oldCatalogId).contains(offer));
        assertTrue(shop.getCategories().getCatalogsEntry(newCatalogId).contains(offer));
        assertEquals(newCatalogId, catalog.getUuid());
        assertNotSame(target, catalog);
    }
}
