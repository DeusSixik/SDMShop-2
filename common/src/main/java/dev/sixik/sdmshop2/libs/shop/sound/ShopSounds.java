package dev.sixik.sdmshop2.libs.shop.sound;

import dev.sixik.sdmshop2.SDMShop2;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Звуки магазина.
 * <p>
 * В SDM-Advanced-Library нет регистрации {@link SoundEvent}, поэтому регистрацию выполняет модуль
 * лоадера в своё время регистрации через {@link #registerAll(BiConsumer)}; здесь — только идентификаторы
 * и ленивый доступ к зарегистрированным экземплярам.
 */
public final class ShopSounds {

    public static final ResourceLocation BUY_SUCCESS_ID = SDMShop2.resource("buy_success");
    public static final ResourceLocation BUY_FAIL_ID = SDMShop2.resource("buy_fail");

    public static final Supplier<SoundEvent> BUY_SUCCESS = lookup(BUY_SUCCESS_ID);
    public static final Supplier<SoundEvent> BUY_FAIL = lookup(BUY_FAIL_ID);

    private static final List<ResourceLocation> ALL = List.of(BUY_SUCCESS_ID, BUY_FAIL_ID);

    private ShopSounds() {
    }

    /**
     * Передаёт регистратору лоадера каждый звук мода.
     *
     * @param registrar получает идентификатор и созданный {@link SoundEvent}
     */
    public static void registerAll(BiConsumer<ResourceLocation, SoundEvent> registrar) {
        for (ResourceLocation id : ALL) {
            registrar.accept(id, SoundEvent.createVariableRangeEvent(id));
        }
    }

    private static Supplier<SoundEvent> lookup(ResourceLocation id) {
        return () -> {
            //? if >=1.21.2 {
            /*return BuiltInRegistries.SOUND_EVENT.getValue(id);
            *///?} else {
            return BuiltInRegistries.SOUND_EVENT.get(id);
            //?}
        };
    }
}
