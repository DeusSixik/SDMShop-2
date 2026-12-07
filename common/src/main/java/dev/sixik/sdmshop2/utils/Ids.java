package dev.sixik.sdmshop2.utils;

import net.minecraft.resources.ResourceLocation;

/**
 * Создание {@link ResourceLocation} одинаково на всех версиях Minecraft (публичный конструктор
 * закрыт с 1.21, а имя класса — {@code Identifier} с 1.21.11). Как и конструктор, бросает
 * исключение на некорректном идентификаторе.
 */
public final class Ids {

    private Ids() {
    }

    public static ResourceLocation of(String namespace, String path) {
        //? if >=1.21 {
        /*return ResourceLocation.fromNamespaceAndPath(namespace, path);
        *///?} else {
        return new ResourceLocation(namespace, path);
        //?}
    }

    public static ResourceLocation parse(String id) {
        //? if >=1.21 {
        /*return ResourceLocation.parse(id);
        *///?} else {
        return new ResourceLocation(id);
        //?}
    }
}
