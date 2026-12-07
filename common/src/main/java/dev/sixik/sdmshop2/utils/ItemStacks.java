package dev.sixik.sdmshop2.utils;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.ItemStack;
//? if >=1.20.5 {
/*import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.nbt.NbtOps;
*///?}

/**
 * Сериализация {@link ItemStack} одинаково на всех версиях Minecraft.
 * <p>
 * С 1.20.5 предметы хранят data components, и (де)сериализация требует доступа к реестрам.
 * Используются реестры текущего сервера; если сервера нет (клиент в меню, юнит-тесты) —
 * только встроенные реестры (без data-driven, например зачарований).
 */
public final class ItemStacks {

    private ItemStacks() {
    }

    /**
     * Полная форма предмета (NBT). Пустой предмет — пустой тег.
     */
    public static CompoundTag save(ItemStack stack) {
        ItemStack value = stack == null ? ItemStack.EMPTY : stack;
        //? if >=1.20.5 {
        /*if (value.isEmpty()) return new CompoundTag();
        Tag tag = ItemStack.CODEC.encodeStart(registries().createSerializationContext(NbtOps.INSTANCE), value)
                .result().orElse(null);
        return tag instanceof CompoundTag compound ? compound : new CompoundTag();
        *///?} else {
        CompoundTag tag = new CompoundTag();
        value.save(tag);
        return tag;
        //?}
    }

    /**
     * Обратная операция к {@link #save(ItemStack)}; некорректный тег даёт {@link ItemStack#EMPTY}.
     */
    public static ItemStack load(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return ItemStack.EMPTY;
        //? if >=1.20.5 {
        /*return ItemStack.CODEC.parse(registries().createSerializationContext(NbtOps.INSTANCE), tag).result().orElse(ItemStack.EMPTY);
        *///?} else {
        return ItemStack.of(tag);
        //?}
    }

    /** Ключ прочности внутри {@link #tag(ItemStack)}. */
    //? if >=1.20.5 {
    /*public static final String DAMAGE_KEY = "minecraft:damage";
    *///?} else {
    public static final String DAMAGE_KEY = "Damage";
    //?}

    /**
     * Дополнительные данные предмета относительно предмета по умолчанию: NBT-тег до 1.20.5,
     * NBT-форма патча data components начиная с 1.20.5. {@code null}, если данных нет.
     */
    public static CompoundTag tag(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        //? if >=1.20.5 {
        /*DataComponentPatch patch = stack.getComponentsPatch();
        if (patch.isEmpty()) return null;
        Tag tag = DataComponentPatch.CODEC.encodeStart(registries().createSerializationContext(NbtOps.INSTANCE), patch)
                .result().orElse(null);
        return tag instanceof CompoundTag compound && !compound.isEmpty() ? compound : null;
        *///?} else {
        return stack.getTag();
        //?}
    }

    /**
     * Применяет данные в форме {@link #tag(ItemStack)} к предмету.
     */
    public static void applyTag(ItemStack stack, CompoundTag tag) {
        if (stack == null || tag == null) return;
        //? if >=1.20.5 {
        /*DataComponentPatch.CODEC.parse(registries().createSerializationContext(NbtOps.INSTANCE), tag)
                .result().ifPresent(stack::applyComponents);
        *///?} else {
        stack.setTag(tag);
        //?}
    }

    /** Цвет редкости предмета (поле {@code Rarity.color} стало методом в 1.20.5). */
    public static ChatFormatting rarityColor(ItemStack stack) {
        //? if >=1.20.5 {
        /*return stack.getRarity().color();
        *///?} else {
        return stack.getRarity().color;
        //?}
    }

    public static void write(FriendlyByteBuf buf, ItemStack stack) {
        ItemStack value = stack == null ? ItemStack.EMPTY : stack;
        //? if >=1.20.5 {
        /*ItemStack.OPTIONAL_STREAM_CODEC.encode(wrap(buf), value);
        *///?} else {
        buf.writeItem(value);
        //?}
    }

    public static ItemStack read(FriendlyByteBuf buf) {
        //? if >=1.20.5 {
        /*return ItemStack.OPTIONAL_STREAM_CODEC.decode(wrap(buf));
        *///?} else {
        return buf.readItem();
        //?}
    }

    //? if >=1.20.5 {
    /*private static RegistryFriendlyByteBuf wrap(FriendlyByteBuf buf) {
        if (buf instanceof RegistryFriendlyByteBuf registryBuf) return registryBuf;
        return new RegistryFriendlyByteBuf(buf, (RegistryAccess) registries());
    }

    /^* Реестры текущего сервера (интегрированного или выделенного) или встроенные. *^/
    public static HolderLookup.Provider registries() {
        MinecraftServer server = RegistryContext.server();
        if (server != null) return server.registryAccess();
        RegistryAccess client = RegistryContext.client();
        if (client != null) return client;
        return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }
    *///?}
}
