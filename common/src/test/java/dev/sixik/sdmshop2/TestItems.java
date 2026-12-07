package dev.sixik.sdmshop2;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
//? if >=1.20.5 {
/*import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
*///?}

/** Версионно-независимые операции с данными предмета для тестов. */
public final class TestItems {

    private TestItems() {
    }

    /** Кладёт произвольные данные в предмет (NBT-тег до 1.20.5, компонент custom_data после). */
    public static ItemStack withData(ItemStack stack, CompoundTag tag) {
        //? if >=1.20.5 {
        /*stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        *///?} else {
        stack.setTag(tag);
        //?}
        return stack;
    }

    public static boolean hasData(ItemStack stack) {
        //? if >=1.20.5 {
        /*return !stack.getComponentsPatch().isEmpty();
        *///?} else {
        return stack.hasTag();
        //?}
    }

    public static boolean sameItemSameData(ItemStack first, ItemStack second) {
        //? if >=1.20.5 {
        /*return ItemStack.isSameItemSameComponents(first, second);
        *///?} else {
        return ItemStack.isSameItemSameTags(first, second);
        //?}
    }
}
