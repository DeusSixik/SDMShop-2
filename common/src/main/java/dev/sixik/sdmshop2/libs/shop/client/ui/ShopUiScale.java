package dev.sixik.sdmshop2.libs.shop.client.ui;

import dev.sixik.sdmshop2.libs.shop.client.cache.ClientCacheKeys;
import dev.sixik.sdmshop2.libs.shop.client.cache.ShopClientCache;
import dev.sixik.sdmshop2.libs.shop.serializer.codec.FieldCodecs;
import dev.sixik.unigui.api.core.MutableUIScaleProvider;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/**
 * Пользовательский масштаб окна магазина (не редактора).
 * <p>
 * Окно магазина масштабируется вместе с GUI Scale Minecraft, а этот множитель применяется поверх:
 * при GUI Scale 5 и множителе 60% магазин рисуется как при GUI Scale 3. Значение хранится в клиентском
 * кэше ({@code config/sdm/shop/client_cache.json}) и сохраняется между сессиями.
 */
public final class ShopUiScale {

    public static final float MIN = 0.5f;
    public static final float MAX = 1.5f;
    public static final float STEP = 0.05f;
    public static final float DEFAULT = 1.0f;

    /** Общий для всех окон магазина источник масштаба: изменение сразу перестраивает открытое окно. */
    private static MutableUIScaleProvider provider;
    private static final List<Runnable> LISTENERS = new ArrayList<>();

    private ShopUiScale() {
    }

    /** Источник масштаба для контекста UniGui окна магазина. */
    public static synchronized MutableUIScaleProvider provider() {
        if (provider == null) {
            provider = new MutableUIScaleProvider(load());
        }
        return provider;
    }

    /** Текущий множитель (1.0 — как GUI Scale Minecraft). */
    public static float get() {
        return provider().scale();
    }

    /**
     * Устанавливает множитель: значение ограничивается диапазоном {@link #MIN}–{@link #MAX}
     * и округляется до шага {@link #STEP}, затем сохраняется.
     */
    public static void set(float value) {
        float normalized = normalize(value);
        if (Float.compare(normalized, get()) == 0) return;

        provider().scale(normalized);
        ShopClientCache.get().set(ClientCacheKeys.SHOP_UI_SCALE, FieldCodecs.FLOAT, normalized);
        ShopClientCache.saveAsync();
        for (Runnable listener : List.copyOf(LISTENERS)) listener.run();
    }

    /** Подписка на изменение масштаба; возвращает действие для отписки. */
    public static Runnable onChanged(Runnable listener) {
        LISTENERS.add(listener);
        return () -> LISTENERS.remove(listener);
    }

    /** Множитель в процентах для подписи, например «80%». */
    public static String percent(float value) {
        return Math.round(normalize(value) * 100.0f) + "%";
    }

    /** Текущий GUI Scale Minecraft (для подсказки, во сколько в итоге рисуется магазин). */
    public static double minecraftGuiScale() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null || minecraft.getWindow() == null ? 1.0 : minecraft.getWindow().getGuiScale();
    }

    static float normalize(float value) {
        if (!Float.isFinite(value)) return DEFAULT;
        float clamped = Math.max(MIN, Math.min(MAX, value));
        return Math.round(clamped / STEP) * STEP;
    }

    private static float load() {
        Float stored = ShopClientCache.get().get(ClientCacheKeys.SHOP_UI_SCALE, FieldCodecs.FLOAT, DEFAULT);
        return normalize(stored == null ? DEFAULT : stored);
    }
}
