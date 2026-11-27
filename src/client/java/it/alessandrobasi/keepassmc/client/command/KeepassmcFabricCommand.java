package it.alessandrobasi.keepassmc.client.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

public interface KeepassmcFabricCommand {

    LiteralArgumentBuilder<FabricClientCommandSource> init();

    int execute(CommandContext<FabricClientCommandSource> context);

}
