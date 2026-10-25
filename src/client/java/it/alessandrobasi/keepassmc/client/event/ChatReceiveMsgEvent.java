package it.alessandrobasi.keepassmc.client.event;

import it.alessandrobasi.keepassmc.client.KeepassmcClient;
import it.alessandrobasi.keepassmc.client.config.Config;
import it.alessandrobasi.keepassmc.client.keepass.KeepassConnection;
import it.alessandrobasi.keepassmc.client.util.StrArgChecker;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.PauseScreen;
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
        List<String> words = msg_list.stream().map(w -> w.replaceAll("\\p{Punct}+$", "")).toList();

        KeepassmcClient.LOGGER.debug(msg_list.toString());

        boolean matchlogin = words.stream().anyMatch(Config.HANDLER.instance().loginCommand::contains);
        boolean matchregister = words.stream().anyMatch(Config.HANDLER.instance().registerCommand::contains);


        if(!matchlogin && !matchregister) return;

        ServerJoinEvent.cancel();

        ClientPacketListener handler = Minecraft.getInstance().getConnection();
        assert handler != null;

        // keepass calls block (access confirmation, password generator), keep them off the render thread
        Thread threadPasswordPrompt = new Thread(() -> {

            // a message with both commands: a saved password means the account already exists
            if(matchlogin && processLogin(handler, !matchregister)) return;

            if(matchregister) processRegister(handler, msg_list, words);

        });

        threadPasswordPrompt.setDaemon(true);
        threadPasswordPrompt.start();

    }


    // return true if the login command was sent
    private boolean processLogin(ClientPacketListener handler, boolean notifyMissing) {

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

        sendCommand(handler, "login %s".formatted(pass.get()));
        return true;

    }

    private void processRegister(ClientPacketListener handler, List<String> msg_list, List<String> words) {

        Minecraft.getInstance().execute(() -> Minecraft.getInstance().pauseGame(false));

        if(!KeepassConnection.getInstance().createPassword()) {
            KeepassmcClient.LOGGER.error("KeepassMC was unable to generate the password");
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.toastManager().addToast(
                new SystemToast(SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.nullToEmpty("KeepassMC Error"),
                    Component.nullToEmpty("KeepassMC was unable to generate the password"))));
            return;
        }

        Optional<String> pass = KeepassConnection.getInstance().getServerPassword();

        if(pass.isEmpty()) {
            KeepassmcClient.LOGGER.error("KeepassMC was unable to retrive the password");
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.toastManager().addToast(
                new SystemToast(SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.nullToEmpty("KeepassMC Error"),
                    Component.nullToEmpty("KeepassMC was unable to retrive the password"))));
            return;
        }

        Minecraft.getInstance().execute(() -> {
            if(Minecraft.getInstance().gui.screen() instanceof PauseScreen) {
                Minecraft.getInstance().gui.setScreen(null);
            }
        });

        List<String> regcommand = Config.HANDLER.instance().registerCommand;

        List<Integer> command_indexes = regcommand.stream()
            .map(words::indexOf)
            .filter(i -> i >=0)
            .toList();

        // fallback
        if(regcommand.isEmpty()) {
            sendCommand(handler, "register %s %s".formatted(pass.get(), pass.get()));
            return;
        }

        int command_index = command_indexes.get(0);

        // no arguments shown: format unknown, send both
        if(command_index + 1 >= msg_list.size()) {
            sendCommand(handler, "register %s %s".formatted(pass.get(), pass.get()));
            return;
        }

        // only one argument shown, e.g. "/register <password>"
        if(command_index + 2 >= msg_list.size()) {
            sendCommand(handler, "register %s".formatted(pass.get()));
            return;
        }

        String param1 = msg_list.get(command_index + 1);
        String param2 = msg_list.get(command_index + 2);

        if(StrArgChecker.check(param1, param2).equals(StrArgChecker.Result.FIRST_ARG)) {
            sendCommand(handler, "register %s".formatted(pass.get()));
            return;
        }

        sendCommand(handler, "register %s %s".formatted(pass.get(), pass.get()));

    }

    private static void sendCommand(ClientPacketListener handler, String command) {
        Minecraft.getInstance().execute(() -> handler.sendCommand(command));
    }
}
