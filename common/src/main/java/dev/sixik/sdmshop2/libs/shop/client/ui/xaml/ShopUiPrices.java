package dev.sixik.sdmshop2.libs.shop.client.ui.xaml;

import dev.sixik.sdmshop2.libs.shop.base.ShopOffer;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferPresentation;
import dev.sixik.sdmshop2.libs.shop.client.ui.api.ShopOfferView.CostGroup;
import dev.sixik.sdmshop2.libs.shop.components.api.CostComponent;
import dev.sixik.sdmshop2.libs.shop.network.ShopNetworkManager;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Цены, которые подтвердил сервер. Клиент считает акции сам ({@link ShopOfferPresentation#resolveUnitPrices}), но
 * часть условий (триггеры, время сервера) знает только сервер, поэтому экран запрашивает итоговые цены и хранит их
 * здесь до следующего обновления магазина.
 */
public final class ShopUiPrices {
    /**
     * Цены по товару и группе оплаты.
     */
    private static final Map<UUID, Map<String, Map<CostComponent, Double>>> PRICES = new HashMap<>();
    /**
     * Номер запроса: ответы на устаревшие запросы отбрасываются.
     */
    private static long generation;

    private ShopUiPrices() {
    }

    /**
     * @param offer товар
     * @param group группа оплаты
     * @return цены сервера или {@code null}, если ответа ещё нет
     */
    public static synchronized @Nullable Map<CostComponent, Double> get(ShopOffer offer, String group) {
        Map<String, Map<CostComponent, Double>> groups = PRICES.get(offer.getUUID());
        return groups == null ? null : groups.get(group);
    }

    /**
     * Забывает все цены, например когда пришёл новый магазин.
     */
    public static synchronized void clear() {
        PRICES.clear();
        generation++;
    }

    /**
     * Запрашивает цены всех групп оплаты; по приходу ответа вызывает {@code onUpdated} на клиентском потоке.
     *
     * @param offers    товары
     * @param onUpdated вызывается после каждого принятого ответа
     */
    public static void request(Collection<ShopOffer> offers, Runnable onUpdated) {
        if (offers.isEmpty()) return;
        Minecraft mc;
        try {
            mc = Minecraft.getInstance();
        } catch (RuntimeException | LinkageError headless) {
            return;
        }
        if (mc == null || mc.getConnection() == null) return;
        long requested;
        synchronized (ShopUiPrices.class) {
            requested = ++generation;
        }
        Set<String> groups = new LinkedHashSet<>();
        for (ShopOffer offer : offers) {
            for (CostGroup group : ShopOfferPresentation.resolveCostGroups(offer)) groups.add(group.groupId());
        }
        List<ShopOffer> snapshot = List.copyOf(offers);
        for (String group : groups) {
            ShopNetworkManager.getOffersPrice(snapshot, group).thenAccept(prices -> {
                if (prices == null || prices.isEmpty()) return;
                mc.execute(() -> {
                    synchronized (ShopUiPrices.class) {
                        if (requested != generation) return;
                        prices.forEach((offerId, costs) -> {
                            if (costs != null && !costs.isEmpty()) {
                                PRICES.computeIfAbsent(offerId, id -> new HashMap<>()).put(group, Map.copyOf(costs));
                            }
                        });
                    }
                    onUpdated.run();
                });
            });
        }
    }
}
