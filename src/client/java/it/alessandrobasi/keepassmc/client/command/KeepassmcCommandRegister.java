package it.alessandrobasi.keepassmc.client.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import it.alessandrobasi.keepassmc.client.config.Config;
import it.alessandrobasi.keepassmc.client.event.ChatReceiveMsgEvent;
import it.alessandrobasi.keepassmc.client.event.ServerJoinEvent;
import it.alessandrobasi.keepassmc.client.keepass.KeepassConnection;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

@FabricAnnotationCommand(name="register", usage="[single|double]", description="Generate a password in KeePassXC and register (double: sends it twice)")
public class KeepassmcCommandRegister implements KeepassmcFabricCommand {

    public LiteralArgumentBuilder<FabricClientCommandSource> init() {
        // literals: chat suggests "single"/"double" and rejects anything else
        return ClientCommands.literal("register")
            .executes(this::execute)
            .then(ClientCommands.literal("single").executes(ctx -> register(false)))
            .then(ClientCommands.literal("double").executes(ctx -> register(true)));
    }

    // no argument: "double", the most common form ("/register <pass> <pass>")
    public int execute(CommandContext<FabricClientCommandSource> context) {
        return register(true);
    }

    private int register(boolean confirm) {
        // manual register: the automatic chat flow must not send a second one
        ServerJoinEvent.cancel();

        // read on the render thread: on the worker it may be null if the player left meanwhile
        ClientPacketListener handler = Minecraft.getInstance().getConnection();

        String command = ChatReceiveMsgEvent.defaultCommand(Config.HANDLER.instance().registerCommand, "register");

        // the password generator waits for the user, keep it off the render thread
        Thread thread = new Thread(() -> KeepassConnection.getInstance().createPassword().ifPresent(pass ->
            ChatReceiveMsgEvent.sendCommand(handler,
                confirm ? "%s %s %s".formatted(command, pass, pass) : "%s %s".formatted(command, pass))));
        thread.setDaemon(true);
        thread.start();
        return Command.SINGLE_SUCCESS;
    }
}
