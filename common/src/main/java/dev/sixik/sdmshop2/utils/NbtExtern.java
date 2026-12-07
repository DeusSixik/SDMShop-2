package dev.sixik.sdmshop2.utils;

import dev.sixik.sdmshop2.utils.exceptions.NbtKeyNotFoundException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

public class NbtExtern {

    public static <T> T getOrThrow(CompoundTag nbt, String key) {
        throwIsNoKey(nbt, key);
        return (T) nbt.get(key);
    }

    public static void throwIsNoKey(CompoundTag nbt, String key) {
        if (!nbt.contains(key))
            throw new NbtKeyNotFoundException(key);
    }

    /**
     * Строка по ключу; отсутствующий ключ или другой тип даёт пустую строку (как в 1.20.1).
     */
    public static String getString(CompoundTag nbt, String key) {
        //? if >=1.21.5 {
        /*return nbt.getStringOr(key, "");
         *///?} else {
        return nbt.getString(key);
        //?}
    }

    /**
     * Вложенный тег по ключу; отсутствующий ключ даёт пустой тег.
     */
    public static CompoundTag getCompound(CompoundTag nbt, String key) {
        //? if >=1.21.5 {
        /*return nbt.getCompoundOrEmpty(key);
         *///?} else {
        return nbt.getCompound(key);
        //?}
    }

    /**
     * Элемент списка как {@link CompoundTag}; другой тип даёт пустой тег.
     */
    public static CompoundTag getCompound(ListTag list, int index) {
        //? if >=1.21.5 {
        /*return list.getCompoundOrEmpty(index);
         *///?} else {
        return list.getCompound(index);
        //?}
    }
}
