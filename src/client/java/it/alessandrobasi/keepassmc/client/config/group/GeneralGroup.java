package it.alessandrobasi.keepassmc.client.config.group;

import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.BooleanControllerBuilder;
import dev.isxander.yacl3.api.controller.StringControllerBuilder;
import it.alessandrobasi.keepassmc.client.config.Config;
import it.alessandrobasi.keepassmc.client.config.category.CategoryAnnotation;
import it.alessandrobasi.keepassmc.client.config.category.CategorySection;
import it.alessandrobasi.keepassmc.client.keepass.KeepassConnection;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

@CategoryAnnotation(categoria = CategorySection.General)
@GroupAnnotation(name = "keepassmc.config.group.main", order = 0)
public class GeneralGroup extends AbstGroup {

    public GeneralGroup() {
        // colors in code, not in the lang file: translators only see the words
        boolean connected = KeepassConnection.getInstance().isAvailable();
        options.add(LabelOption.create(
            Component.translatable("keepassmc.config.status", connected
                ? Component.translatable("keepassmc.config.status.connected").withStyle(ChatFormatting.GREEN)
                : Component.translatable("keepassmc.config.status.disconnected").withStyle(ChatFormatting.RED))
        ));

        options.add(ButtonOption.createBuilder()
            .name(Component.translatable("keepassmc.config.connect"))
            .description(OptionDescription.of(Component.translatable("keepassmc.config.connect.description")))
            .action((yaclScreen, thisOption) -> KeepassConnection.getInstance().connect())
            .build()
        );

        options.add(Option.<Boolean>createBuilder()
            .name(Component.translatable("keepassmc.config.auto_submit"))
            .description(OptionDescription.of(Component.translatable("keepassmc.config.auto_submit.description")))
            .binding(
                Config.HANDLER.defaults().autoSubmitDialog,
                () -> Config.HANDLER.instance().autoSubmitDialog,
                (z) -> Config.HANDLER.instance().autoSubmitDialog = z
            )
            .controller(BooleanControllerBuilder::create)
            .build()
        );

        options.add(Option.<String>createBuilder()
            .name(Component.translatable("keepassmc.config.keepass_group"))
            .description(OptionDescription.of(Component.translatable("keepassmc.config.keepass_group.description")))
            .binding(
                Config.HANDLER.defaults().keepassGroup,
                () -> Config.HANDLER.instance().keepassGroup,
                (z) -> Config.HANDLER.instance().keepassGroup = z
            )
            .controller(StringControllerBuilder::create)
            .build()
        );

        lists.add(ListOption.<String>createBuilder()
            .name(Component.translatable("keepassmc.config.login_commands"))
            .description(OptionDescription.of(Component.translatable("keepassmc.config.login_commands.description")))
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
            .name(Component.translatable("keepassmc.config.register_commands"))
            .description(OptionDescription.of(Component.translatable("keepassmc.config.register_commands.description")))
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
