package it.alessandrobasi.keepassmc.client.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import it.alessandrobasi.keepassmc.client.config.category.CategorySection;
import it.alessandrobasi.keepassmc.client.config.group.AbstGroup;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;


public class ModMenuIntegration implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {

        // Crea il primo config
        if(!Config.HANDLER.load())
            Config.HANDLER.save();


        // mod menu calls this method only once at game start: build the screen when it opens,
        // otherwise options like the keepass connection label keep the startup values
        return parentScreen -> {
            List<CategorySection> categories = Arrays.stream(CategorySection.values())
                .sorted(Comparator.comparingInt(CategorySection::getOrdinal))
                .toList();

            YetAnotherConfigLib.Builder builder = YetAnotherConfigLib.createBuilder()
                .title(Component.translatable("keepassmc.config.title"))
                .save(Config.HANDLER::save);

            // iterate through Enum category
            for (CategorySection category : categories) {

                // create a category builder
                ConfigCategory.Builder catbuilder = category.getCategoryBuilder();

                // get group options
                List<Class<AbstGroup>> orderedGroup = category.getGroups();

                // for each ordered group create the instance and insert it in the current category
                for (Class<AbstGroup> aClass : orderedGroup) {

                    try {
                        AbstGroup group = aClass.newInstance();
                        catbuilder.group(group);
                        group.getLists().forEach(catbuilder::group);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }

                // add the category in the main builder
                builder.category(catbuilder.build());
            }

            return builder.build().generateScreen(parentScreen);
        };
    }
}
