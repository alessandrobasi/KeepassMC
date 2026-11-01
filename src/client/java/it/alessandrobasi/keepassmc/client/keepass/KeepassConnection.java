package it.alessandrobasi.keepassmc.client.keepass;

import it.alessandrobasi.keepassmc.client.KeepassmcClient;
import it.alessandrobasi.keepassmc.client.config.Config;
import it.alessandrobasi.keepassmc.mixin.client.ClientCommonPacketListenerImplMixin;
import it.alessandrobasi.keepassmc.mixin.client.MinecraftMixin;
import net.minecraft.network.Connection;
import org.purejava.KeepassProxyAccess;

import java.beans.PropertyChangeEvent;
import java.util.*;
import net.minecraft.client.Minecraft;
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
        // already connected and associated, avoid opening a second pipe
        if(isAvailable()) {
            toast("Keepass connected", "Have a nice game :D");
            return;
        }

        // test is the proxy can connect to keepassXC
        if(!kpa.connect()) {
            KeepassmcClient.LOGGER.warn("Keepass not open");
            toast("Keepass not started", "Please verfy that keepass is open");
            return;
        }

        // association saved from a previous session is still valid
        if(isAvailable()) {
            toast("Keepass connected", "Have a nice game :D");
            return;
        }

        // first time (or association removed in keepassxc): ask the user to accept the new client.
        // associate() always returns false: the library reads the answer asynchronously (keepassxc issue #7099),
        // on success propertyChange saves the keys. The user has about 5s to accept
        KeepassmcClient.LOGGER.info("Keepass not associated, requesting association");
        kpa.associate();
        toast("Keepass association", "Accept the request in KeePassXC within 5 seconds");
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

    // get the password for the current server that the player is currently on
    public Optional<String> getServerPassword() {

        // check if connection is ok
        if(!isAvailable()){
            KeepassmcClient.LOGGER.warn("No connection to Keepass");
            toast("No connection to Keepass", "Please open KeepassMC settings and perform a sync");
            return Optional.empty();
        }

        Optional<String> serverAddress = currentServer().map(server -> server.ip);
        serverAddress.ifPresent(KeepassmcClient.LOGGER::debug);

        return serverAddress.flatMap(this::getPlayerEntry).map(e -> (String) e.get("password"));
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

    // return true if a new password is generated  and can continue with login
    public boolean createPassword() {

        Optional<ServerData> current = currentServer();
        if(current.isEmpty()) return false;
        ServerData server = current.get();

        // get server address (dns/ip)
        String serverAddress = server.ip;
        String serverName = "%s %s".formatted(server.name, serverAddress);

        // create password
        String newPassword = kpa.generatePassword();

        // user rejected password
        if(Objects.equals(newPassword, "")) {
            return false;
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
            return false;
        }
        return true;
    }

    // current multiplayer server, notify the user when not in one
    private Optional<ServerData> currentServer() {
        ServerData server = Minecraft.getInstance().getCurrentServer();

        // configuration phase (e.g. a login dialog before the world loads): getCurrentServer is still null
        if(Objects.isNull(server)
            && ((MinecraftMixin) Minecraft.getInstance()).keepassmc$getPendingConnection() instanceof Connection pending
            && pending.getPacketListener() instanceof ClientCommonPacketListenerImplMixin listener) {
            server = listener.keepassmc$getServerData();
        }

        if(Objects.isNull(server)) {
            KeepassmcClient.LOGGER.warn("Not in a multiplayer server");
            toast("Not in a multiplayer server", "Please use this function to a multiplayer server");
        }
        return Optional.ofNullable(server);
    }

    private static void toast(String title, String description) {
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.toastManager().addToast(
            new SystemToast(SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                Component.nullToEmpty(title),
                Component.nullToEmpty(description))));
    }

}
