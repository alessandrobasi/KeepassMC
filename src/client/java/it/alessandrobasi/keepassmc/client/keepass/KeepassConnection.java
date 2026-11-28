package it.alessandrobasi.keepassmc.client.keepass;

import it.alessandrobasi.keepassmc.client.KeepassmcClient;
import it.alessandrobasi.keepassmc.client.config.Config;
import net.minecraft.network.Connection;
import org.purejava.KeepassProxyAccess;

import java.beans.PropertyChangeEvent;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

public class KeepassConnection {
    private static KeepassConnection instance = null;
    public static KeepassConnection getInstance() {
        if(!Objects.isNull(instance)) return instance;

        instance = new KeepassConnection();
        return instance;
    }

    // the library saves the association in %AppData%/keepass-proxy-access from propertyChange: override it to keep it in the mod config.
    // shortcut: relies on the library's "associated" event name (1.3.2), recheck when updating the library
    private final KeepassProxyAccess kpa = new KeepassProxyAccess() {
        @Override
        public void propertyChange(PropertyChangeEvent event) {
            if(!"associated".equals(event.getPropertyName())) return;

            Map<String, String> conn = exportConnection();
            Config.HANDLER.instance().KeePassID = conn.get("id");
            Config.HANDLER.instance().KeePassKey = conn.get("key");
            Config.HANDLER.save();
            toast("Keepass connected", "Have a nice game :D");
        }
    };

    // notify the user in case there are any problem with keepass integration
    public void connect() {
        // already connected and associated: skip kpa.connect(), it would open a second pipe
        if(!isAvailable()) {

            // test is the proxy can connect to keepassXC
            if(!kpa.connect()) {
                KeepassmcClient.LOGGER.warn("Keepass not open");
                toast("Keepass not started", "Please verify that KeePassXC is open");
                return;
            }

            // still not available after connecting: the association saved from a previous session isn't usable
            if(!isAvailable()) {

                // a locked database also fails testAssociate: don't ask for a new association the user already gave
                if(kpa.isDatabaseLocked()) {
                    KeepassmcClient.LOGGER.warn("Keepass database locked");
                    toast("KeePassXC database locked", "Unlock it, then press \"Connect to KeePass\" in KeepassMC settings");
                    return;
                }

                // first time (or association removed in keepassxc): ask the user to accept the new client.
                // associate() always returns false: the library reads the answer asynchronously (keepassxc issue #7099),
                // on success propertyChange saves the keys. The user has about 5s to accept
                KeepassmcClient.LOGGER.info("Keepass not associated, requesting association");
                kpa.associate();
                toast("Keepass association", "Accept the request in KeePassXC within 5 seconds");
                return;
            }
        }

        toast("Keepass connected", "Have a nice game :D");
    }

    // public function to test if the connection is ok or not
    public boolean isAvailable() {
        String id = Config.HANDLER.instance().KeePassID;
        String key = Config.HANDLER.instance().KeePassKey;
        return !id.isBlank() && !key.isBlank() && kpa.testAssociate(id, key);
    }

    private static List<Map<String, String>> keyMap() {
        return List.of(Map.of(
            "id", Config.HANDLER.instance().KeePassID,
            "key", Config.HANDLER.instance().KeePassKey
        ));
    }

    public void close() {
        kpa.shutdown();
    }

    // tell the user why isAvailable() failed. The library can't tell "not connected" from "locked"
    // (both make isDatabaseLocked true), but an unlocked database means the association is the problem
    public void notifyUnavailable() {
        if(kpa.isDatabaseLocked()) {
            KeepassmcClient.LOGGER.warn("Keepass closed or database locked");
            toast("KeePassXC not ready", "Open and unlock it, then retry (or reconnect from KeepassMC settings)");
            return;
        }
        KeepassmcClient.LOGGER.warn("No connection to Keepass");
        toast("No connection to Keepass", "Please open KeepassMC settings and perform a sync");
    }

    // get the password for the current server that the player is currently on
    public Optional<String> getServerPassword() {

        // check if connection is ok
        if(!isAvailable()){
            notifyUnavailable();
            return Optional.empty();
        }

        Optional<String> serverAddress = currentServer().map(server -> server.ip);
        serverAddress.ifPresent(KeepassmcClient.LOGGER::debug);

        // keepass may ask the user to allow access: pause the game meanwhile
        return serverAddress.flatMap(address -> withPauseScreen(() -> getPlayerEntry(address))).map(e -> (String) e.get("password"));
    }

    // keepass entry of the current player for the server, the same server can have several accounts
    @SuppressWarnings("unchecked")
    private Optional<Map<String, Object>> getPlayerEntry(String serverAddress) {

        // empty map when keepass has no logins or on error
        Map<String, Object> pass = kpa.getLogins("minecraft://"+serverAddress, "", false, keyMap());

        if(!(pass.get("entries") instanceof List<?> entries)) return Optional.empty();

        String playerName = Minecraft.getInstance().getGameProfile().name();

        return entries.stream()
            .map(e -> (Map<String, Object>) e)
            .filter(e -> playerName.equals(e.get("login")))
            .findFirst();
    }

    // one generator at a time: chat, dialog and /keepassmc register can overlap
    private final AtomicBoolean generating = new AtomicBoolean(false);

    // generates a new password in keepass and saves it for the current server (blocking, the game is paused meanwhile).
    // Returns it, empty on error or rejection (the user is notified)
    public Optional<String> createPassword() {
        if(!generating.compareAndSet(false, true)) {
            toast("KeepassMC busy", "A password generation is already in progress");
            return Optional.empty();
        }
        try {
            // one pause for the whole generate + save
            Optional<String> pass = withPauseScreen(this::generateAndSave);
            if(pass.isEmpty()) {
                KeepassmcClient.LOGGER.error("KeepassMC was unable to generate the password");
                toast("KeepassMC Error", "KeepassMC was unable to generate the password");
            }
            return pass;
        } finally {
            generating.set(false);
        }
    }

    private Optional<String> generateAndSave() {

        Optional<ServerData> current = currentServer();
        if(current.isEmpty()) return Optional.empty();
        ServerData server = current.get();

        // get server address (dns/ip)
        String serverAddress = server.ip;
        String serverName = "%s %s".formatted(server.name, serverAddress);

        String newPassword = kpa.generatePassword();

        // user rejected password
        if(Objects.equals(newPassword, "")) {
            return Optional.empty();
        }

        String playerName = Minecraft.getInstance().getGameProfile().name();

        // blank group name: keepass default group
        String groupName = Config.HANDLER.instance().keepassGroup.isBlank() ? null : Config.HANDLER.instance().keepassGroup;

        // returns the existing group if already there, empty map on error (keepass default group)
        String groupUuid = Objects.isNull(groupName) ? null : kpa.createNewGroup(groupName).get("uuid");

        // update the player's entry instead of adding a duplicate
        String entryUuid = getPlayerEntry(serverAddress).map(e -> (String) e.get("uuid")).orElse(null);

        if(!kpa.setLogin("minecraft://"+serverAddress, "", serverName, playerName, newPassword, groupName, groupUuid, entryUuid)) {
            KeepassmcClient.LOGGER.error("KeepassMC was unable to save the password");
            return Optional.empty();
        }
        return Optional.of(newPassword);
    }

    // opens the pause menu (as ESC does) for the duration of a blocking keepass call, then closes it.
    // Skipped when a screen is already open: replacing a login DialogScreen would break the dialog flow.
    // In multiplayer the world keeps running: like ESC, the menu only stops the player's input
    private static <T> T withPauseScreen(Supplier<T> keepassCall) {
        Minecraft mc = Minecraft.getInstance();

        // wait for the menu before calling keepass, runs inline if already on the render thread
        Screen pause = mc.submit(() -> {
            if(mc.gui.screen() != null) return null;
            mc.pauseGame(false);
            return mc.gui.screen();
        }).join();

        try {
            return keepassCall.get();
        } finally {
            // the user may have closed it (or opened another screen) meanwhile
            if(pause != null) mc.execute(() -> {
                if(mc.gui.screen() == pause) mc.gui.setScreen(null);
            });
        }
    }

    // last connection/server seen by ClientCommonPacketListenerImplMixin, the connection survives configuration -> play
    private static Connection trackedConnection = null;
    private static ServerData trackedServer = null;

    public static void trackConnection(Connection connection, ServerData server) {
        trackedConnection = connection;
        trackedServer = server;
    }

    // connection to the server we are on (also in the configuration phase), null when disconnected
    public static Connection currentConnection() {
        Connection connection = trackedConnection;
        return connection != null && connection.isConnected() ? connection : null;
    }

    // current multiplayer server, notify the user when not in one
    private Optional<ServerData> currentServer() {
        ServerData server = Minecraft.getInstance().getCurrentServer();

        // configuration phase (e.g. a login dialog before the world loads): getCurrentServer is still null
        if(Objects.isNull(server) && currentConnection() != null) {
            server = trackedServer;
        }

        if(Objects.isNull(server)) {
            KeepassmcClient.LOGGER.warn("Not in a multiplayer server");
            toast("Not in a multiplayer server", "Please use this function to a multiplayer server");
        }
        return Optional.ofNullable(server);
    }

    public static void toast(String title, String description) {
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.toastManager().addToast(
            new SystemToast(SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                Component.nullToEmpty(title),
                Component.nullToEmpty(description))));
    }

}
