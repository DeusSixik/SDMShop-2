package dev.sixik.sdmshop2.libs.shop.components.misc;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.components.api.IComponentType;
import dev.sixik.sdmshop2.libs.shop.components.api.ShopComponent;
import dev.sixik.sdmshop2.libs.shop.serializer.ComponentSerializer;
import dev.sixik.sdmshop2.libs.shop.serializer.SerializedComponentType;
import dev.sixik.sdmshop2.libs.shop.serializer.codec.FieldCodecs;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

/**
 * Owns the ordered list of category definitions of a shop and an index of offers per category.
 *
 * <p>Category definitions are persisted (JSON and network) independently of offers, so a category
 * without any offers survives save, reload and editor draft copies. Offers reference a category
 * through their own {@link CatalogComponent} "link"; definitions stored here are never the same
 * instances as those links.</p>
 *
 * <p>Shops saved before categories were persisted have no {@code categories} field; for them the
 * definitions are rebuilt from offer links during {@link #reindex()}.</p>
 */
public class ShopCategoriesContainerComponent extends ShopComponent {

    public static final IComponentType<ShopCategoriesContainerComponent> TYPE = new Type();

    /** Category definitions in display order, keyed by category UUID. */
    protected final Map<UUID, CatalogComponent> catalogComponentMap = new LinkedHashMap<>();

    /** Offers grouped by the UUID of the category they belong to. */
    protected final Map<UUID, List<ShopOffer>> indexedEntries = new HashMap<>();

    @Override
    public IComponentType<?> getType() {
        return TYPE;
    }

    @Override
    public boolean shouldSync() {
        return true;
    }

    @Override
    public void init() {
        reindex();
    }

    // ------------------------------------------------------------------ indexing

    /**
     * Rebuilds the offer index. Offers that reference an unknown category create a new
     * definition (copied from the offer's link), offer links are normalized to the
     * definition's UUID/id/order.
     */
    public synchronized void reindex() {
        if (getRoot() == null) return;
        Optional<ShopOffersContainerComponent> offers = getRoot().getComponent(ShopOffersContainerComponent.class);
        if (offers.isEmpty()) return;

        // Legacy shops: no persisted definitions, so restore their order from offer links.
        boolean rebuildFromOffers = catalogComponentMap.isEmpty();

        indexedEntries.clear();
        for (ShopOffer offer : offers.get().getEntryMap().values()) {
            offer.getComponent(CatalogComponent.class).ifPresent(link -> indexOffer(offer, link));
        }

        if (rebuildFromOffers && catalogComponentMap.size() > 1) {
            List<CatalogComponent> sorted = new ArrayList<>(catalogComponentMap.values());
            sorted.sort(Comparator.comparingInt(CatalogComponent::getOrder));
            replaceAll(sorted);
        }
        syncCategoryOrders();
    }

    private void indexOffer(ShopOffer offer, CatalogComponent link) {
        if (isBlank(link.getId())) return;

        CatalogComponent category = findCategory(link.getUuid(), link.getId());
        if (category == null) {
            // Copy: the definition must never alias the offer's own component.
            category = CatalogComponent.copyOf(link);
            if (category.getUuid() == null) {
                category.setUuid(UUID.randomUUID());
            }
            catalogComponentMap.put(category.getUuid(), category);
        }

        link.setUuid(category.getUuid());
        // Follow a rename, but never blank the link while a category id is being edited.
        if (!isBlank(category.getId())) {
            link.setId(category.getId());
        }
        indexedEntries.computeIfAbsent(category.getUuid(), id -> new ObjectArrayList<>()).add(offer);
    }

    // ------------------------------------------------------------------ mutation

    /**
     * Adds a category definition. If a category with the same id (case-insensitive) already
     * exists, its icon and order are updated instead and the existing definition is returned.
     *
     * @param category definition to add.
     * @return the definition actually stored in this container.
     */
    public synchronized CatalogComponent addCategory(CatalogComponent category) {
        Objects.requireNonNull(category, "category");
        if (category.getUuid() == null) {
            category.setUuid(UUID.randomUUID());
        }

        CatalogComponent existing = isBlank(category.getId()) ? null : findById(category.getId());
        if (existing != null && existing != category) {
            existing.copyIconFrom(category);
            existing.setOrder(category.getOrder());
            return existing;
        }

        catalogComponentMap.put(category.getUuid(), category);
        syncCategoryOrders();
        return category;
    }

    /**
     * Removes a category definition and any other definition sharing its id.
     *
     * @param categoryId UUID of the category to remove.
     * @return true when a definition was removed.
     */
    public synchronized boolean removeCategory(UUID categoryId) {
        if (categoryId == null) return false;
        CatalogComponent removed = catalogComponentMap.remove(categoryId);
        indexedEntries.remove(categoryId);
        if (removed == null) return false;

        if (!isBlank(removed.getId())) {
            Iterator<Map.Entry<UUID, CatalogComponent>> it = catalogComponentMap.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, CatalogComponent> entry = it.next();
                if (removed.getId().equalsIgnoreCase(entry.getValue().getId())) {
                    indexedEntries.remove(entry.getKey());
                    it.remove();
                }
            }
        }
        syncCategoryOrders();
        return true;
    }

    public synchronized boolean moveCategoryToIndex(UUID categoryId, int targetIndex) {
        int currentIndex = indexOf(categoryId);
        if (currentIndex < 0) return false;

        List<CatalogComponent> list = new ArrayList<>(catalogComponentMap.values());
        int clamped = Math.max(0, Math.min(list.size() - 1, targetIndex));
        if (currentIndex == clamped) return false;

        list.add(clamped, list.remove(currentIndex));
        replaceAll(list);
        syncCategoryOrders();
        return true;
    }

    public synchronized boolean moveCategory(UUID categoryId, int offset) {
        int currentIndex = indexOf(categoryId);
        return currentIndex >= 0 && moveCategoryToIndex(categoryId, currentIndex + offset);
    }

    // ------------------------------------------------------------------ queries

    public synchronized ObjectArrayList<UUID> getCatalogsEntry() {
        return new ObjectArrayList<>(indexedEntries.keySet());
    }

    public synchronized ObjectArrayList<CatalogComponent> getCatalogsComponents() {
        return new ObjectArrayList<>(catalogComponentMap.values());
    }

    public synchronized ObjectArrayList<ShopOffer> getCatalogsEntry(UUID categoryId) {
        List<ShopOffer> offers = indexedEntries.get(categoryId);
        return offers == null ? new ObjectArrayList<>() : new ObjectArrayList<>(offers);
    }

    /**
     * Checks whether a category with the given id exists (case-insensitive).
     *
     * @param id category id.
     * @return true when the id is already used.
     */
    public synchronized boolean hasCategoryId(String id) {
        return !isBlank(id) && findById(id) != null;
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Resolves the definition an offer link points to. The id wins, because that is what the
     * offer editor changes when an offer is moved to another category; the UUID is the fallback
     * that keeps offers attached to a category after the category itself was renamed.
     */
    private CatalogComponent findCategory(UUID uuid, String id) {
        CatalogComponent byId = findById(id);
        if (byId != null) return byId;
        return uuid == null ? null : catalogComponentMap.get(uuid);
    }

    private CatalogComponent findById(String id) {
        if (id == null) return null;
        for (CatalogComponent existing : catalogComponentMap.values()) {
            if (id.equalsIgnoreCase(existing.getId())) {
                return existing;
            }
        }
        return null;
    }

    private int indexOf(UUID categoryId) {
        if (categoryId == null) return -1;
        int i = 0;
        for (UUID uuid : catalogComponentMap.keySet()) {
            if (uuid.equals(categoryId)) return i;
            i++;
        }
        return -1;
    }

    private void replaceAll(List<CatalogComponent> ordered) {
        catalogComponentMap.clear();
        for (CatalogComponent category : ordered) {
            catalogComponentMap.put(category.getUuid(), category);
        }
    }

    /** Assigns sequential order to definitions and mirrors it into the linked offers. */
    private void syncCategoryOrders() {
        int idx = 0;
        for (CatalogComponent category : catalogComponentMap.values()) {
            int order = idx++;
            category.setOrder(order);
            List<ShopOffer> offers = indexedEntries.get(category.getUuid());
            if (offers == null) continue;
            for (ShopOffer offer : offers) {
                offer.getComponent(CatalogComponent.class).ifPresent(link -> link.setOrder(order));
            }
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    // ------------------------------------------------------------------ serialization

    /** Persisted view: deep copies of the definitions in display order. */
    private synchronized List<CatalogComponent> getDefinitionsForSerialization() {
        List<CatalogComponent> copy = new ArrayList<>(catalogComponentMap.size());
        for (CatalogComponent category : catalogComponentMap.values()) {
            copy.add(CatalogComponent.copyOf(category));
        }
        return copy;
    }

    /** Replaces definitions from persisted data, skipping invalid and duplicate entries. */
    private synchronized void setDefinitionsFromSerialization(List<CatalogComponent> definitions) {
        catalogComponentMap.clear();
        indexedEntries.clear();
        if (definitions == null) return;

        for (CatalogComponent category : definitions) {
            if (category == null || isBlank(category.getId()) || findById(category.getId()) != null) {
                continue;
            }
            if (category.getUuid() == null || catalogComponentMap.containsKey(category.getUuid())) {
                category.setUuid(UUID.randomUUID());
            }
            catalogComponentMap.put(category.getUuid(), category);
        }
        syncCategoryOrders();
    }

    private static class Type extends SerializedComponentType<ShopCategoriesContainerComponent> {

        public static final ResourceLocation ID = ResourceLocation.tryBuild("sdm", "categories_manager");
        private static final ComponentSerializer<ShopCategoriesContainerComponent> SERIALIZER =
                ComponentSerializer.<ShopCategoriesContainerComponent>create()
                        .add(
                                "categories",
                                FieldCodecs.list(CatalogComponent.CODEC),
                                ShopCategoriesContainerComponent::getDefinitionsForSerialization,
                                ShopCategoriesContainerComponent::setDefinitionsFromSerialization
                        );

        private Type() {
            super(ShopCategoriesContainerComponent::new, SERIALIZER);
        }

        @Override
        public ResourceLocation getId() {
            return ID;
        }

        @Override
        public boolean showInEditor() {
            return false;
        }
    }
}
