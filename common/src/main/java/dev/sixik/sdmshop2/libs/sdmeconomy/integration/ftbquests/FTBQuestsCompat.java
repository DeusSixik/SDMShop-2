package dev.sixik.sdmshop2.libs.sdmeconomy.integration.ftbquests;

import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.sixik.sdmshop2.libs.sdmeconomy.ICurrency;
import dev.sixik.sdmshop2.libs.sdmeconomy.icons.CurrencyIcon;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
//? if >=26.1 {
/*import dev.ftb.mods.ftblibrary.platform.network.Server2PlayNetworking;
import dev.ftb.mods.ftbquests.net.NotifyRewardMessage;
*///?} else if >=1.21 {
/*import dev.architectury.networking.NetworkManager;
import dev.ftb.mods.ftbquests.net.NotifyRewardMessage;
*///?} else {
import dev.ftb.mods.ftbquests.net.DisplayRewardToastMessage;
//?}

/**
 * Места API FTB Quests / FTB Library, которые отличаются между версиями Minecraft
 * (иконки предметов, тост награды), чтобы классы задания и награды оставались одинаковыми.
 * <p>
 * Иконки возвращаются сырым типом {@link Icon}: в FTB Library 26.x он параметризован ({@code Icon<?>}).
 */
@SuppressWarnings({"rawtypes", "unchecked"})
final class FTBQuestsCompat {

    private FTBQuestsCompat() {
    }

    static Icon itemIcon(ItemStack stack) {
        //? if >=26.1 {
        /*return ItemIcon.ofItemStack(stack);
        *///?} else {
        return ItemIcon.getItemIcon(stack);
        //?}
    }

    static Icon itemIcon(Item item) {
        //? if >=26.1 {
        /*return ItemIcon.ofItem(item);
        *///?} else {
        return ItemIcon.getItemIcon(item);
        //?}
    }

    /** Иконка-текстура по id; {@code null}, если строка — не id ресурса. */
    static Icon textureIcon(Object texture) {
        if (texture instanceof ResourceLocation location) {
            return Icon.getIcon(location);
        }
        if (texture instanceof String location && ResourceLocation.tryParse(location) != null) {
            return Icon.getIcon(location);
        }
        return null;
    }

    /** Первый предмет ингредиента (для иконки валюты); пустой стак, если предметов нет. */
    static ItemStack firstStack(Ingredient ingredient) {
        //? if >=1.21.2 {
        /*return ingredient.items().findFirst().map(holder -> new ItemStack(holder)).orElse(ItemStack.EMPTY);
        *///?} else {
        ItemStack[] items = ingredient.getItems();
        return items.length == 0 ? ItemStack.EMPTY : items[0].copyWithCount(1);
        //?}
    }

    /** Иконка валюты по её {@link CurrencyIcon}; {@code fallback}, если иконку не получить. */
    static Icon currencyIcon(ICurrency currency, Icon fallback) {
        if (currency == null || currency.getIcon() == null) {
            return fallback;
        }

        CurrencyIcon icon = currency.getIcon();
        Object value = icon.icon();
        Icon result = switch (icon.type()) {
            case TEXTURE -> textureIcon(value);
            case ITEM -> {
                if (value instanceof Item item) yield itemIcon(item);
                if (value instanceof ItemStack stack && !stack.isEmpty()) yield itemIcon(stack.copyWithCount(1));
                if (value instanceof Ingredient ingredient) {
                    ItemStack stack = firstStack(ingredient);
                    yield stack.isEmpty() ? null : itemIcon(stack);
                }
                yield null;
            }
            default -> null;
        };
        return result == null ? fallback : result;
    }

    /** Тост «получена награда» у игрока. */
    static void notifyReward(ServerPlayer player, long rewardId, Component text, Icon icon) {
        //? if >=26.1 {
        /*Server2PlayNetworking.send(player, new NotifyRewardMessage(rewardId, text, icon, false));
        *///?} else if >=1.21 {
        /*NetworkManager.sendToPlayer(player, new NotifyRewardMessage(rewardId, text, icon, false));
        *///?} else {
        new DisplayRewardToastMessage(rewardId, text, icon).sendTo(player);
        //?}
    }
}
