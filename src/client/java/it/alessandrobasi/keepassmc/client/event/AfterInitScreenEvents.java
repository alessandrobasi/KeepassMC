package it.alessandrobasi.keepassmc.client.event;

import it.alessandrobasi.keepassmc.client.KeepassmcClient;
import it.alessandrobasi.keepassmc.client.config.Config;
import it.alessandrobasi.keepassmc.client.keepass.KeepassConnection;
import it.alessandrobasi.keepassmc.mixin.client.DialogScreenMixin;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.Input;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.SimpleDialog;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.server.dialog.input.TextInput;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class AfterInitScreenEvents implements ScreenEvents.AfterInit {

    private Boolean initscreen = null;

    // afterInit runs again on window resize, handle each dialog only once
    // shortcut: after a resize the fields are rebuilt empty, refill them if users complain
    private Screen handledDialog = null;

    @Override
    public synchronized void afterInit(Minecraft client, Screen screen, int scaledWidth, int scaledHeight) {

        // title screen is called 2 times
        if (screen instanceof TitleScreen) {

            if(!Objects.isNull(initscreen)) return;

            Minecraft.getInstance().execute(() -> KeepassConnection.getInstance().connect());
            initscreen = true;

        }
        // register/login with Dialog Screen
        else if (screen instanceof DialogScreen<?> dialogScreen && screen != handledDialog) {

            List<TextInput> inputs = ((DialogScreenMixin) dialogScreen).keepassmc$getDialog().common().inputs().stream()
                .map(Input::control)
                .filter(TextInput.class::isInstance)
                .map(TextInput.class::cast)
                .toList();

            // login has 1 password field, register has 1 or 2 (password + confirmation)
            if(inputs.isEmpty() || inputs.size() > 2) return;

            handledDialog = screen;

            // the dialog handles login/register, ignore /login and /register messages in chat
            ServerJoinEvent.dialogHandled();

            // keepass calls block (the generator waits for the user), keep them off the render thread
            Thread threadDialog = new Thread(() -> processDialog(screen, inputs));
            threadDialog.setDaemon(true);
            threadDialog.start();
        }
    }

    private void processDialog(Screen screen, List<TextInput> inputs) {

        KeepassConnection kpc = KeepassConnection.getInstance();

        if(!kpc.isAvailable()) {
            KeepassmcClient.LOGGER.warn("No connection to Keepass");
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.toastManager().addToast(
                new SystemToast(SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.nullToEmpty("No connection to Keepass"),
                    Component.nullToEmpty("Please open KeepassMC settings and perform a sync"))));
            return;
        }

        // a confirmation field means register, a single field with a saved password means login
        Optional<String> pass = inputs.size() == 1 ? kpc.getServerPassword() : Optional.empty();

        // register: let the user generate a new password in keepass
        if(pass.isEmpty()) {
            if(!kpc.createPassword()) {
                KeepassmcClient.LOGGER.error("KeepassMC was unable to generate the password");
                Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.toastManager().addToast(
                    new SystemToast(SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                        Component.nullToEmpty("KeepassMC Error"),
                        Component.nullToEmpty("KeepassMC was unable to generate the password"))));
                return;
            }
            pass = kpc.getServerPassword();
        }

        if(pass.isEmpty()) {
            KeepassmcClient.LOGGER.error("KeepassMC was unable to retrive the password");
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.toastManager().addToast(
                new SystemToast(SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.nullToEmpty("KeepassMC Error"),
                    Component.nullToEmpty("KeepassMC was unable to retrive the password"))));
            return;
        }

        String password = pass.get();

        // the field would silently truncate it, registering a password different from the saved one
        if(inputs.stream().anyMatch(i -> password.length() > i.maxLength())) {
            KeepassmcClient.LOGGER.error("Password is longer than the dialog field");
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.toastManager().addToast(
                new SystemToast(SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.nullToEmpty("KeepassMC Error"),
                    Component.nullToEmpty("Password is longer than the server field allows"))));
            return;
        }

        Minecraft.getInstance().execute(() -> {
            if(Minecraft.getInstance().gui.screen() != screen) return;
            widgets(screen, EditBox.class).forEach(box -> box.setValue(password));

            if(!Config.HANDLER.instance().autoSubmitDialog) return;

            // press the button as the user would, so the dialog sends the input values itself
            confirmLabel(((DialogScreenMixin) screen).keepassmc$getDialog()).ifPresent(label ->
                widgets(screen, Button.class).stream()
                    .filter(b -> b.getMessage().equals(label))
                    .findFirst()
                    .ifPresent(b -> b.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0))));
        });
    }

    // label of the button that confirms the dialog, empty when it's ambiguous
    private static Optional<Component> confirmLabel(Dialog dialog) {
        return switch (dialog) {
            // confirmation: yes is first, notice: the only button
            case SimpleDialog d -> Optional.of(d.mainActions().getFirst().button().label());
            case MultiActionDialog d when d.actions().size() == 1 -> Optional.of(d.actions().getFirst().button().label());
            default -> Optional.empty();
        };
    }

    // dialog widgets are nested inside the scrollable body container
    private static <T> List<T> widgets(ContainerEventHandler parent, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (GuiEventListener child : parent.children()) {
            if (type.isInstance(child)) found.add(type.cast(child));
            else if (child instanceof ContainerEventHandler container) found.addAll(widgets(container, type));
        }
        return found;
    }
}
