package it.alessandrobasi.keepassmc.client.config.category;

import dev.isxander.yacl3.api.ConfigCategory;
import it.alessandrobasi.keepassmc.client.config.group.AbstGroup;
import it.alessandrobasi.keepassmc.client.config.group.GeneralGroup;
import it.alessandrobasi.keepassmc.client.config.group.GroupAnnotation;
import lombok.AllArgsConstructor;
import lombok.Getter;
import net.minecraft.network.chat.Component;
import java.util.Comparator;
import java.util.List;

@AllArgsConstructor
public enum CategorySection {
    General("keepassmc.config.category.general", "keepassmc.config.category.general.tooltip", 0),

    Not_sorted("keepassmc.config.category.other", "keepassmc.config.category.other.tooltip",999);



    @Getter
    private final String name;
    @Getter
    private final String tooltip;
    @Getter
    private final int ordinal;


    public ConfigCategory.Builder getCategoryBuilder() {
        return ConfigCategory.createBuilder()
            .name(Component.translatable(this.getName()))
            .tooltip(Component.translatable(this.getTooltip()));
    }

    // every config group, add new ones here
    private static final List<Class<? extends AbstGroup>> GROUPS = List.of(
        GeneralGroup.class
    );

    public List<Class<AbstGroup>> getGroups() {

        return GROUPS.stream()
            .filter(
                group -> group.getAnnotation(CategoryAnnotation.class).categoria().equals(this))
            .map(cl -> (Class<AbstGroup>) cl)
            .sorted(
                Comparator.comparingInt(cl -> cl.getAnnotation(GroupAnnotation.class).order())
            )
            .toList();
    }


    @Override
    public String toString() {
        return this.getName();
    }
}
