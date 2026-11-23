package it.alessandrobasi.keepassmc.client.config.group;

import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.BooleanControllerBuilder;
import dev.isxander.yacl3.api.controller.StringControllerBuilder;
import it.alessandrobasi.keepassmc.client.config.Config;
import it.alessandrobasi.keepassmc.client.config.category.CategoryAnnotation;
import it.alessandrobasi.keepassmc.client.config.category.CategorySection;
import it.alessandrobasi.keepassmc.client.keepass.KeepassConnection;
import net.minecraft.network.chat.Component;

@CategoryAnnotation(categoria = CategorySection.General)
@GroupAnnotation(name = "Main settings", order = 0)
public class GeneralGroup extends AbstGroup {

    public GeneralGroup() {
        options.add(LabelOption.create(
            Component.nullToEmpty("KeePass Connection: %s \n"
                .formatted(
                    (KeepassConnection.getInstance().isAvailable()) ? "§aConnected§r": "§cNot connected§r"
                )
            )
        ));

        options.add(ButtonOption.createBuilder()
            .name(Component.nullToEmpty("Connect to KeePass"))
            .description(OptionDescription.of(Component.nullToEmpty("")))
            .action((yaclScreen, thisOption) -> KeepassConnection.getInstance().connect())
            .build()
        );

        options.add(Option.<Boolean>createBuilder()
            .name(Component.nullToEmpty("Auto submit login/register dialogs"))
            .description(OptionDescription.of(Component.nullToEmpty("After filling the password, press the confirm button of the server dialog automatically")))
            .binding(
                Config.HANDLER.defaults().autoSubmitDialog,
                () -> Config.HANDLER.instance().autoSubmitDialog,
                (z) -> Config.HANDLER.instance().autoSubmitDialog = z
            )
            .controller(BooleanControllerBuilder::create)
            .build()
        );

        options.add(Option.<String>createBuilder()
            .name(Component.nullToEmpty("KeePass folder"))
            .description(OptionDescription.of(Component.nullToEmpty("Folder where new passwords are saved, use / for subfolders (e.g. Games/Minecraft). Empty: KeePassXC default folder")))
            .binding(
                Config.HANDLER.defaults().keepassGroup,
                () -> Config.HANDLER.instance().keepassGroup,
                (z) -> Config.HANDLER.instance().keepassGroup = z
            )
            .controller(StringControllerBuilder::create)
            .build()
        );

        lists.add(ListOption.<String>createBuilder()
            .name(Component.nullToEmpty("Login commands"))
            .description(OptionDescription.of(Component.nullToEmpty("Commands that, when shown in chat after joining, trigger the login (e.g. /login). The first one is used by /keepassmc login")))
            .binding(
                Config.HANDLER.defaults().loginCommand,
                () -> Config.HANDLER.instance().loginCommand,
                (z) -> Config.HANDLER.instance().loginCommand = z
            )
            .controller(StringControllerBuilder::create)
            .initial("/")
            .build()
        );

        lists.add(ListOption.<String>createBuilder()
            .name(Component.nullToEmpty("Register commands"))
            .description(OptionDescription.of(Component.nullToEmpty("Commands that, when shown in chat after joining, trigger the registration (e.g. /register). The first one is used by /keepassmc register")))
            .binding(
                Config.HANDLER.defaults().registerCommand,
                () -> Config.HANDLER.instance().registerCommand,
                (z) -> Config.HANDLER.instance().registerCommand = z
            )
            .controller(StringControllerBuilder::create)
            .initial("/")
            .build()
        );
    }
}
