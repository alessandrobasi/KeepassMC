package it.alessandrobasi.keepassmc.client.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

import java.util.Comparator;

@FabricAnnotationCommand(name="help", description="Show this list")
public class KeepassmcCommandHelp implements KeepassmcFabricCommand{

    public LiteralArgumentBuilder<FabricClientCommandSource> init() {
        return ClientCommands.literal("help")
            .executes(this::execute);
    }

    // built from the annotations, new commands show up here without touching this class
    public int execute(CommandContext<FabricClientCommandSource> context) {
        context.getSource().sendFeedback(Component.literal("§6KeePassMC commands:"));
        KeepassmcCommand.subcommands.stream()
            .map(sub -> sub.getClass().getAnnotation(FabricAnnotationCommand.class))
            .sorted(Comparator.comparing(FabricAnnotationCommand::name))
            .forEach(ann -> context.getSource().sendFeedback(Component.literal(
                "§e/keepassmc %s%s§r - %s".formatted(ann.name(), ann.usage().isBlank() ? "" : " " + ann.usage(), ann.description()))));
        return Command.SINGLE_SUCCESS;
    }

}
