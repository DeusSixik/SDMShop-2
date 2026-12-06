package dev.sixik.sdmshop2.libs.sdmeconomy.integration.ftbquests;

import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.reward.Reward;
import dev.ftb.mods.ftbquests.quest.reward.RewardType;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyServiceClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
//? if >=26.1 {
/*import de.marhali.json5.Json5Object;
import dev.ftb.mods.ftblibrary.client.config.EditableConfigGroup;
import dev.ftb.mods.ftblibrary.json5.Json5Util;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
*///?} else if >=1.21 {
/*import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
*///?} else {
import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
//?}

import java.math.BigDecimal;

/**
 * Награда FTB Quests: начисляет валюту SDM Economy (фиксированная сумма плюс случайный бонус).
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public class SDMEconomyCurrencyReward extends Reward {

    public static RewardType TYPE;

    private ResourceLocation currencyId = SDMEconomyFTBQuestCurrencySupport.defaultCurrencyId();
    private long value = 1L;
    private int randomBonus = 0;

    public SDMEconomyCurrencyReward(long id, Quest quest) {
        super(id, quest);
    }

    @Override
    public RewardType getType() {
        return TYPE;
    }

    // ---------------------------------------------------------------- сохранение

    //? if >=26.1 {
    /*@Override
    public void writeData(Json5Object json, HolderLookup.Provider provider) {
        super.writeData(json, provider);
        json.addProperty(SDMEconomyFTBQuestCurrencySupport.CURRENCY_ID_KEY, currencyId.toString());
        json.addProperty(SDMEconomyFTBQuestCurrencySupport.VALUE_KEY, value);
        if (randomBonus > 0) {
            json.addProperty(SDMEconomyFTBQuestCurrencySupport.RANDOM_BONUS_KEY, randomBonus);
        }
    }

    @Override
    public void readData(Json5Object json, HolderLookup.Provider provider) {
        super.readData(json, provider);
        currencyId = SDMEconomyFTBQuestCurrencySupport.normalizeCurrencyId(Json5Util.getString(json, SDMEconomyFTBQuestCurrencySupport.CURRENCY_ID_KEY)
                .map(ResourceLocation::tryParse).orElse(null));
        value = Math.max(1L, Json5Util.getLong(json, SDMEconomyFTBQuestCurrencySupport.VALUE_KEY)
                .or(() -> Json5Util.getLong(json, SDMEconomyFTBQuestCurrencySupport.LEGACY_REWARD_VALUE_KEY))
                .orElse(1L));
        randomBonus = normalizeRandomBonus(Json5Util.getInt(json, SDMEconomyFTBQuestCurrencySupport.RANDOM_BONUS_KEY).orElse(0));
    }
    *///?} else if >=1.21 {
    /*@Override
    public void writeData(CompoundTag nbt, HolderLookup.Provider provider) {
        super.writeData(nbt, provider);
        writeNbt(nbt);
    }

    @Override
    public void readData(CompoundTag nbt, HolderLookup.Provider provider) {
        super.readData(nbt, provider);
        readNbt(nbt);
    }
    *///?} else {
    @Override
    public void writeData(CompoundTag nbt) {
        super.writeData(nbt);
        writeNbt(nbt);
    }

    @Override
    public void readData(CompoundTag nbt) {
        super.readData(nbt);
        readNbt(nbt);
    }
    //?}

    //? if <26.1 {
    private void writeNbt(CompoundTag nbt) {
        nbt.putString(SDMEconomyFTBQuestCurrencySupport.CURRENCY_ID_KEY, currencyId.toString());
        nbt.putLong(SDMEconomyFTBQuestCurrencySupport.VALUE_KEY, value);

        if (randomBonus > 0) {
            nbt.putInt(SDMEconomyFTBQuestCurrencySupport.RANDOM_BONUS_KEY, randomBonus);
        }
    }

    private void readNbt(CompoundTag nbt) {
        currencyId = nbt.contains(SDMEconomyFTBQuestCurrencySupport.CURRENCY_ID_KEY)
                ? SDMEconomyFTBQuestCurrencySupport.normalizeCurrencyId(
                ResourceLocation.tryParse(nbt.getString(SDMEconomyFTBQuestCurrencySupport.CURRENCY_ID_KEY))
        )
                : SDMEconomyFTBQuestCurrencySupport.defaultCurrencyId();

        if (nbt.contains(SDMEconomyFTBQuestCurrencySupport.VALUE_KEY)) {
            value = Math.max(1L, nbt.getLong(SDMEconomyFTBQuestCurrencySupport.VALUE_KEY));
        } else {
            value = Math.max(1L, nbt.getLong(SDMEconomyFTBQuestCurrencySupport.LEGACY_REWARD_VALUE_KEY));
        }
        randomBonus = normalizeRandomBonus(nbt.getInt(SDMEconomyFTBQuestCurrencySupport.RANDOM_BONUS_KEY));
    }
    //?}

    @Override
    //? if >=1.21 {
    /*public void writeNetData(RegistryFriendlyByteBuf buffer) {
    *///?} else {
    public void writeNetData(FriendlyByteBuf buffer) {
    //?}
        super.writeNetData(buffer);
        buffer.writeResourceLocation(SDMEconomyFTBQuestCurrencySupport.normalizeCurrencyId(currencyId));
        buffer.writeVarLong(value);
        buffer.writeVarInt(randomBonus);
    }

    @Override
    //? if >=1.21 {
    /*public void readNetData(RegistryFriendlyByteBuf buffer) {
    *///?} else {
    public void readNetData(FriendlyByteBuf buffer) {
    //?}
        super.readNetData(buffer);
        currencyId = SDMEconomyFTBQuestCurrencySupport.normalizeCurrencyId(buffer.readResourceLocation());
        value = Math.max(1L, buffer.readVarLong());
        randomBonus = normalizeRandomBonus(buffer.readVarInt());
    }

    @Override
    //? if >=26.1 {
    /*public void fillConfigGroup(EditableConfigGroup config) {
    *///?} else {
    public void fillConfigGroup(ConfigGroup config) {
    //?}
        super.fillConfigGroup(config);
        SDMEconomyFTBQuestCurrencyClientSupport.writeCurrencyConfig(config, currencyId, value -> currencyId = value);
        SDMEconomyFTBQuestCurrencyClientSupport.writeValueConfig(config, value, v -> value = v);
        SDMEconomyFTBQuestCurrencyClientSupport.writeRandomBonusConfig(config, randomBonus, v -> randomBonus = v);
    }

    // ---------------------------------------------------------------- выдача

    @Override
    //? if >=1.21 {
    /*public boolean claim(ServerPlayer player, boolean notify) {
    *///?} else {
    public void claim(ServerPlayer player, boolean notify) {
    //?}
        long bonus = randomBonus <= 0 ? 0L : player.getRandom().nextInt(randomBonus + 1);
        long amount = safeAdd(value, bonus);
        BigDecimal rewardAmount = SDMEconomyFTBQuestCurrencySupport.amount(amount);

        if (!SDMEconomyFTBQuestCurrencySupport.deposit(player, currencyId, rewardAmount)) {
            //? if >=1.21 {
            /*return false;
            *///?} else {
            return;
            //?}
        }

        if (notify) {
            FTBQuestsCompat.notifyReward(
                    player,
                    id,
                    Component.literal(SDMEconomyFTBQuestCurrencySupport.formatAmount(currencyId, rewardAmount)),
                    getToastIcon()
            );
        }
        //? if >=1.21 {
        /*return true;
        *///?}
    }

    // ---------------------------------------------------------------- отображение

    @Override
    public Component getAltTitle() {
        Component currencyName = SDMEconomyFTBQuestCurrencyClientSupport.clientCurrencyDisplayName(currencyId);
        if (randomBonus > 0) {
            return Component.empty()
                    .append(currencyName)
                    .append(": ")
                    .append(SDMEconomyFTBQuestCurrencyClientSupport.formatClientAmount(currencyId, value))
                    .append(" - ")
                    .append(SDMEconomyFTBQuestCurrencyClientSupport.formatClientAmount(currencyId, getMaxRewardValue()))
                    .withStyle(ChatFormatting.GOLD);
        }

        return Component.empty()
                .append(currencyName)
                .append(": ")
                .append(SDMEconomyFTBQuestCurrencyClientSupport.formatClientAmount(currencyId, value))
                .withStyle(ChatFormatting.GOLD);
    }

    @Override
    public Icon getAltIcon() {
        return SDMEconomyFTBQuestCurrencyClientSupport.clientCurrencyIcon(currencyId);
    }

    @Override
    public String getButtonText() {
        if (randomBonus > 0) {
            return SDMEconomyFTBQuestCurrencyClientSupport.formatClientAmount(currencyId, value)
                    + "-"
                    + SDMEconomyFTBQuestCurrencyClientSupport.formatClientAmount(currencyId, getMaxRewardValue());
        }

        return SDMEconomyFTBQuestCurrencyClientSupport.formatClientAmount(currencyId, value);
    }

    private Icon getToastIcon() {
        return FTBQuestsCompat.currencyIcon(
                SDMEconomyServiceClient.getAllExternalCurrencies().get(currencyId),
                SDMEconomyFTBQuestsIntegration.defaultIcon()
        );
    }

    private long getMaxRewardValue() {
        return safeAdd(value, randomBonus);
    }

    private static long safeAdd(long left, long right) {
        if (right > 0L && left > Long.MAX_VALUE - right) {
            return Long.MAX_VALUE;
        }

        return left + right;
    }

    private static int normalizeRandomBonus(int value) {
        return Math.max(0, Math.min(Integer.MAX_VALUE - 1, value));
    }
}
