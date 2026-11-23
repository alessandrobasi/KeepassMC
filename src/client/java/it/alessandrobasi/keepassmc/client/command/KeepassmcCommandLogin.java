package it.alessandrobasi.keepassmc.client.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import it.alessandrobasi.keepassmc.client.config.Config;
import it.alessandrobasi.keepassmc.client.event.ChatReceiveMsgEvent;
import it.alessandrobasi.keepassmc.client.event.ServerJoinEvent;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

@FabricAnnotationCommand(name="login", description="Log in with the password saved in KeePassXC")
public class KeepassmcCommandLogin implements KeepassmcFabricCommand {

    public LiteralArgumentBuilder<FabricClientCommandSource> init() {
        return ClientCommands.literal("login")
            .executes(this::execute);
    }

    public int execute(CommandContext<FabricClientCommandSource> context) {
        // manual login: the automatic chat flow must not send a second one
        ServerJoinEvent.cancel();

        // read on the render thread: on the worker it may be null if the player left meanwhile
        ClientPacketListener handler = Minecraft.getInstance().getConnection();

        // keepass calls block (access confirmation), keep them off the render thread
        Thread thread = new Thread(() -> ChatReceiveMsgEvent.processLogin(handler,
            ChatReceiveMsgEvent.defaultCommand(Config.HANDLER.instance().loginCommand, "login"), true));
        thread.setDaemon(true);
        thread.start();
        return Command.SINGLE_SUCCESS;
    }
}
