package dev.sixik.sdmshop2.libs.shop.commands;

import com.mojang.brigadier.CommandDispatcher;
import dev.sixik.sdmal.api.content.CommandContent;
import dev.sixik.sdmal.api.content.annotations.RegisterContent;
import dev.sixik.sdmshop2.libs.sdmeconomy.commands.SDMEconomyCommands;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/**
 * Регистрирует серверные команды экономики и магазина через SDM-Advanced-Library
 * (замена Architectury {@code CommandRegistrationEvent}).
 */
@RegisterContent(id = "sdmshop2:commands")
public final class SDMShopCommandContent implements CommandContent {

    @Override
    public void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext registries,
                         Commands.CommandSelection environment) {
        SDMEconomyCommands.registerCommands(dispatcher, registries, environment);
        SDMShopCommands.registerCommands(dispatcher, registries, environment);
    }
}
