package it.alessandrobasi.keepassmc.client.event;

import it.alessandrobasi.keepassmc.client.KeepassmcClient;
import it.alessandrobasi.keepassmc.client.config.Config;
import it.alessandrobasi.keepassmc.client.keepass.KeepassConnection;
import it.alessandrobasi.keepassmc.client.util.StrArgChecker;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import java.util.*;

public class ChatReceiveMsgEvent implements ClientReceiveMessageEvents.Game {


    @Override
    public void onReceiveGameMessage(Component message, boolean overlay) {


        if(!ServerJoinEvent.isNewlyjoined()) return;


        // split on any whitespace, a double space would give empty words
        List<String> msg_list = List.of(message.getString().trim().split("\\s+"));

        // compare without trailing punctuation so "/login." still matches, keep msg_list intact for the arguments
        // the lookbehind makes the match start only at the beginning of the trailing run: linear on server-controlled text
        List<String> words = msg_list.stream().map(w -> w.replaceAll("(?<!\\p{Punct})\\p{Punct}+$", "")).toList();

        KeepassmcClient.LOGGER.debug("{}", msg_list);

        // position in the message of the first login/register command from the config, -1 if none
        int loginIndex = indexOfAny(words, Config.HANDLER.instance().loginCommand);
        int registerIndex = indexOfAny(words, Config.HANDLER.instance().registerCommand);

        if(loginIndex < 0 && registerIndex < 0) return;

        ServerJoinEvent.cancel();

        ClientPacketListener handler = Minecraft.getInstance().getConnection();
        assert handler != null;

        // keepass calls block (access confirmation, password generator), keep them off the render thread
        Thread threadPasswordPrompt = new Thread(() -> {

            // a message with both commands: a saved password means the account already exists
            // reply with the command the server printed (e.g. "/l"), not a fixed "login"
            if(loginIndex >= 0 && processLogin(handler, commandName(words.get(loginIndex)), registerIndex < 0)) return;

            if(registerIndex >= 0) processRegister(handler, msg_list, registerIndex, commandName(words.get(registerIndex)));

        });

        threadPasswordPrompt.setDaemon(true);
        threadPasswordPrompt.start();

    }


    private static int indexOfAny(List<String> words, List<String> commands) {
        for(int i = 0; i < words.size(); i++) {
            if(commands.contains(words.get(i))) return i;
        }
        return -1;
    }

    // "/login" -> "login": sendCommand wants it without the slash
    private static String commandName(String word) {
        return word.startsWith("/") ? word.substring(1) : word;
    }

    // command used when there is no server hint (/keepassmc login|register): the first one in the config list
    public static String defaultCommand(List<String> commands, String fallback) {
        return commands.isEmpty() ? fallback : commandName(commands.getFirst());
    }

    // return true if the login command was sent
    public static boolean processLogin(ClientPacketListener handler, String command, boolean notifyMissing) {

        Optional<String> pass = KeepassConnection.getInstance().getServerPassword();

        if(pass.isEmpty()) {
            if(!notifyMissing) return false;
            KeepassmcClient.LOGGER.error("KeepassMC was unable to retrive the password");
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.toastManager().addToast(
                new SystemToast(SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.nullToEmpty("KeepassMC Error"),
                    Component.nullToEmpty("KeepassMC was unable to retrive the password"))));
            return false;
        }

        sendCommand(handler, "%s %s".formatted(command, pass.get()));
        return true;

    }

    // generates and saves a new password in keepass (blocking, the game is paused meanwhile), empty on error or rejection
    public static Optional<String> generatePassword() {
        // one pause for generator + read: the nested calls see the menu open and leave it alone, no close/reopen flicker
        return KeepassConnection.withPauseScreen(ChatReceiveMsgEvent::generateAndRead);
    }

    private static Optional<String> generateAndRead() {

        if(!KeepassConnection.getInstance().createPassword()) {
            KeepassmcClient.LOGGER.error("KeepassMC was unable to generate the password");
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.toastManager().addToast(
                new SystemToast(SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.nullToEmpty("KeepassMC Error"),
                    Component.nullToEmpty("KeepassMC was unable to generate the password"))));
            return Optional.empty();
        }

        Optional<String> pass = KeepassConnection.getInstance().getServerPassword();

        if(pass.isEmpty()) {
            KeepassmcClient.LOGGER.error("KeepassMC was unable to retrive the password");
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.toastManager().addToast(
                new SystemToast(SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.nullToEmpty("KeepassMC Error"),
                    Component.nullToEmpty("KeepassMC was unable to retrive the password"))));
        }
        return pass;
    }

    private void processRegister(ClientPacketListener handler, List<String> msg_list, int command_index, String command) {

        Optional<String> pass = generatePassword();
        if(pass.isEmpty()) return;

        String single = "%s %s".formatted(command, pass.get());
        String twice = "%s %s %s".formatted(command, pass.get(), pass.get());

        // no arguments shown: format unknown, send both
        if(command_index + 1 >= msg_list.size()) {
            sendCommand(handler, twice);
            return;
        }

        // only one argument shown, e.g. "/register <password>"
        if(command_index + 2 >= msg_list.size()) {
            sendCommand(handler, single);
            return;
        }

        String param1 = msg_list.get(command_index + 1);
        String param2 = msg_list.get(command_index + 2);

        sendCommand(handler, StrArgChecker.check(param1, param2) == StrArgChecker.Result.FIRST_ARG ? single : twice);
    }

    public static void sendCommand(ClientPacketListener handler, String command) {
        // keepass may answer after the player left the server
        Minecraft.getInstance().execute(() -> {
            if(handler.getConnection().isConnected()) handler.sendCommand(command);
        });
    }
}
