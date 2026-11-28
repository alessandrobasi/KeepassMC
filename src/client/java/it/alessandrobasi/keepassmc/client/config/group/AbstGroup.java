package it.alessandrobasi.keepassmc.client.config.group;

import com.google.common.collect.ImmutableList;
import dev.isxander.yacl3.api.ListOption;
import dev.isxander.yacl3.api.Option;
import lombok.Getter;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

public abstract class AbstGroup implements OptionGroup {
    List<Option<?>> options = new ArrayList<>();

    // yacl list options are groups themselves: ModMenuIntegration adds them to the category after this group
    @Getter
    List<ListOption<?>> lists = new ArrayList<>();

    @Override
    public Component name() {
        return Component.translatable(this.getClass().getAnnotation(GroupAnnotation.class).name());
    }

    @Override
    public OptionDescription description() {
        return OptionDescription.of(Component.translatable(this.getClass().getAnnotation(GroupAnnotation.class).description()));
    }

    @Override
    public Component tooltip() {
        return Component.translatable(this.getClass().getAnnotation(GroupAnnotation.class).tooltip());
    }

    @Override
    public boolean collapsed() {
        return this.getClass().getAnnotation(GroupAnnotation.class).collapsed();
    }

    @Override
    public boolean isRoot() {
        return this.getClass().getAnnotation(GroupAnnotation.class).isRoot();
    }

    @Override
    public @NotNull ImmutableList<Option<?>> options() {
        return ImmutableList.copyOf(options);
    }

}
