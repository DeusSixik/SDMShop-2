package dev.sixik.sdmshop2.libs.sdmeconomy.integration.ftbquests;

import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.ISingleLongValueTask;
import dev.ftb.mods.ftbquests.quest.task.Task;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.sixik.sdmshop2.libs.sdmeconomy.SDMEconomyServiceClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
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

/**
 * Задание FTB Quests: внести указанную сумму валюты SDM Economy (списывается с баланса по мере сдачи).
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public class SDMEconomyCurrencyTask extends Task implements ISingleLongValueTask {

    public static TaskType TYPE;

    private ResourceLocation currencyId = SDMEconomyFTBQuestCurrencySupport.defaultCurrencyId();
    private long value = 1L;

    public SDMEconomyCurrencyTask(long id, Quest quest) {
        super(id, quest);
    }

    @Override
    public TaskType getType() {
        return TYPE;
    }

    @Override
    public long getMaxProgress() {
        return value;
    }

    @Override
    public String formatMaxProgress() {
        return SDMEconomyFTBQuestCurrencySupport.formatAmount(currencyId, value);
    }

    @Override
    public String formatProgress(TeamData teamData, long progress) {
        return SDMEconomyFTBQuestCurrencySupport.formatAmount(currencyId, progress);
    }

    @Override
    public void setValue(long value) {
        this.value = Math.max(1L, value);
    }

    // ---------------------------------------------------------------- сохранение

    //? if >=26.1 {
    /*@Override
    public void writeData(Json5Object json, HolderLookup.Provider provider) {
        super.writeData(json, provider);
        json.addProperty(SDMEconomyFTBQuestCurrencySupport.CURRENCY_ID_KEY, currencyId.toString());
        json.addProperty(SDMEconomyFTBQuestCurrencySupport.VALUE_KEY, value);
    }

    @Override
    public void readData(Json5Object json, HolderLookup.Provider provider) {
        super.readData(json, provider);
        currencyId = SDMEconomyFTBQuestCurrencySupport.normalizeCurrencyId(Json5Util.getString(json, SDMEconomyFTBQuestCurrencySupport.CURRENCY_ID_KEY)
                .map(ResourceLocation::tryParse).orElse(null));
        value = Math.max(1L, Json5Util.getLong(json, SDMEconomyFTBQuestCurrencySupport.VALUE_KEY).orElse(1L));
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
    }

    private void readNbt(CompoundTag nbt) {
        currencyId = nbt.contains(SDMEconomyFTBQuestCurrencySupport.CURRENCY_ID_KEY)
                ? SDMEconomyFTBQuestCurrencySupport.normalizeCurrencyId(
                ResourceLocation.tryParse(nbt.getString(SDMEconomyFTBQuestCurrencySupport.CURRENCY_ID_KEY))
        )
                : SDMEconomyFTBQuestCurrencySupport.defaultCurrencyId();

        value = Math.max(1L, nbt.getLong(SDMEconomyFTBQuestCurrencySupport.VALUE_KEY));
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
    }

    @Override
    //? if >=26.1 {
    /*public void fillConfigGroup(EditableConfigGroup config) {
    *///?} else {
    public void fillConfigGroup(ConfigGroup config) {
    //?}
        super.fillConfigGroup(config);
        SDMEconomyFTBQuestCurrencyClientSupport.writeCurrencyConfig(config, currencyId, value -> currencyId = value);
        SDMEconomyFTBQuestCurrencyClientSupport.writeValueConfig(config, value, this::setValue);
    }

    // ---------------------------------------------------------------- отображение

    @Override
    public Component getAltTitle() {
        return Component.empty()
                .append(SDMEconomyFTBQuestCurrencyClientSupport.clientCurrencyDisplayName(currencyId))
                .append(": ")
                .append(SDMEconomyFTBQuestCurrencyClientSupport.formatClientAmount(currencyId, value))
                .withStyle(ChatFormatting.GOLD);
    }

    @Override
    public Icon getAltIcon() {
        return FTBQuestsCompat.currencyIcon(
                SDMEconomyServiceClient.getAllExternalCurrencies().get(currencyId),
                SDMEconomyFTBQuestsIntegration.defaultIcon()
        );
    }

    @Override
    public boolean consumesResources() {
        return true;
    }

    @Override
    public void addMouseOverText(TooltipList list, TeamData teamData) {
        super.addMouseOverText(list, teamData);
        list.add(Component.translatable(SDMEconomyFTBQuestCurrencySupport.BALANCE_NAME_KEY)
                .append(": ")
                .append(Component.literal(SDMEconomyFTBQuestCurrencyClientSupport.formatClientAmount(
                        currencyId,
                        SDMEconomyFTBQuestCurrencyClientSupport.getClientBalance(currencyId)
                )))
                .withStyle(ChatFormatting.GRAY));
    }

    // ---------------------------------------------------------------- сдача

    @Override
    public void submitTask(TeamData teamData, ServerPlayer player, ItemStack craftedItem) {
        if (!checkTaskSequence(teamData)) {
            return;
        }

        long remaining = value - teamData.getProgress(this);
        long amount = SDMEconomyFTBQuestCurrencySupport.payableWholeAmount(player, currencyId, remaining);

        if (amount <= 0L) {
            return;
        }

        if (SDMEconomyFTBQuestCurrencySupport.withdraw(player, currencyId, SDMEconomyFTBQuestCurrencySupport.amount(amount))) {
            teamData.addProgress(this, amount);
        }
    }
}
