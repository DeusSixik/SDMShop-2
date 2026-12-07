package dev.sixik.sdmshop2.utils;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
//? if >=1.21.11 {
/*import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
*///?}

import java.util.Optional;

/**
 * Небольшие обёртки над API Minecraft, которое менялось между поддерживаемыми версиями
 * (права команд, реестры, разбор SNBT, время мира). Вызывающий код остаётся одинаковым.
 */
public final class McCompat {

    private McCompat() {
    }

    /** Есть ли у источника команды уровень прав {@code level} (0–4). */
    public static boolean hasPermission(CommandSourceStack source, int level) {
        //? if >=1.21.11 {
        /*return source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.byId(level)));
        *///?} else {
        return source.hasPermission(level);
        //?}
    }

    /** Есть ли у игрока уровень прав {@code level} (0–4). */
    public static boolean hasPermission(Player player, int level) {
        //? if >=1.21.11 {
        /*return player.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.byId(level)));
        *///?} else {
        return player.hasPermissions(level);
        //?}
    }

    /** Копия источника команды с уровнем прав {@code level}. */
    public static CommandSourceStack withPermission(CommandSourceStack source, int level) {
        //? if >=1.21.11 {
        /*return source.withPermission(LevelBasedPermissionSet.forLevel(PermissionLevel.byId(level)));
        *///?} else {
        return source.withPermission(level);
        //?}
    }

    /** Сервер, на котором находится сущность; {@code null} на клиенте. */
    public static MinecraftServer server(Entity entity) {
        return entity.level().getServer();
    }

    /** Предмет по id; неизвестный id даёт {@link Items#AIR}. */
    public static Item item(ResourceLocation id) {
        if (id == null) return Items.AIR;
        //? if >=1.21.2 {
        /*return BuiltInRegistries.ITEM.getValue(id);
        *///?} else {
        return BuiltInRegistries.ITEM.get(id);
        //?}
    }

    /** Содержимое тега предметов, если тег существует. */
    public static Optional<HolderSet.Named<Item>> itemTag(TagKey<Item> tag) {
        //? if >=1.21.2 {
        /*return BuiltInRegistries.ITEM.get(tag);
        *///?} else {
        return BuiltInRegistries.ITEM.getTag(tag);
        //?}
    }

    /** Разбор SNBT-строки в {@link CompoundTag}. */
    public static CompoundTag parseNbt(String snbt) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        //? if >=1.21.5 {
        /*return TagParser.parseCompoundFully(snbt);
        *///?} else {
        return TagParser.parseTag(snbt);
        //?}
    }

    /** Есть ли перевод для ключа в текущем языке (замена {@code I18n.exists}, удалённого в 26.3). */
    public static boolean hasTranslation(String key) {
        return net.minecraft.locale.Language.getInstance().has(key);
    }

    /** Выбросить предмет из инвентаря игрока на сервере. */
    public static void drop(Player player, net.minecraft.world.item.ItemStack stack) {
        //? if >=26.3 {
        /*player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        *///?} else {
        player.drop(stack, false);
        //?}
    }

    /** Белая шерсть (в 26.3 цветные предметы собраны в {@code Items.WOOL}). */
    public static Item whiteWool() {
        //? if >=26.3 {
        /*return Items.WOOL.white();
        *///?} else {
        return Items.WHITE_WOOL;
        //?}
    }

    /** Время суток мира (тики). */
    public static long dayTime(Level level) {
        //? if >=26.1 {
        /*return level.getOverworldClockTime();
        *///?} else {
        return level.getDayTime();
        //?}
    }
}
