package it.alessandrobasi.keepassmc.client.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import it.alessandrobasi.keepassmc.client.KeepassmcClient;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandBuildContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class KeepassmcCommand implements ClientCommandRegistrationCallback {

    private static final String PACKAGE = KeepassmcCommand.class.getPackageName();

    // scanned once: the callback fires on every join/reload. Static so help can list them
    static final List<KeepassmcFabricCommand> subcommands = scan();

    @Override
    public void register(CommandDispatcher<FabricClientCommandSource> dispatcher, CommandBuildContext buildContext) {
        LiteralArgumentBuilder<FabricClientCommandSource> cmd = ClientCommands.literal("keepassmc");
        subcommands.forEach(sub -> cmd.then(sub.init()));
        dispatcher.register(cmd);
    }

    /** Finds every class in this package annotated with {@link FabricAnnotationCommand} and instantiates it. */
    private static List<KeepassmcFabricCommand> scan() {
        List<KeepassmcFabricCommand> found = new ArrayList<>();
        String dir = PACKAGE.replace('.', '/');

        // root paths are folders in dev and the jar (zipfs) in production
        for (Path root : FabricLoader.getInstance().getModContainer(KeepassmcClient.MOD_ID).orElseThrow().getRootPaths()) {
            Path pkg = root.resolve(dir);
            if (!Files.isDirectory(pkg)) continue;

            try (Stream<Path> files = Files.list(pkg)) {
                files.map(p -> p.getFileName().toString())
                    .filter(f -> f.endsWith(".class") && !f.contains("$"))
                    .map(f -> PACKAGE + "." + f.substring(0, f.length() - ".class".length()))
                    .forEach(name -> load(name, found));
            } catch (IOException e) {
                KeepassmcClient.LOGGER.error("Cannot scan commands in {}", pkg, e);
            }
        }
        return found;
    }

    private static void load(String className, List<KeepassmcFabricCommand> found) {
        try {
            Class<?> clazz = Class.forName(className, false, KeepassmcCommand.class.getClassLoader());
            FabricAnnotationCommand ann = clazz.getAnnotation(FabricAnnotationCommand.class);
            if (ann == null) return;
            if (!KeepassmcFabricCommand.class.isAssignableFrom(clazz)) {
                KeepassmcClient.LOGGER.error("{} is annotated with @FabricAnnotationCommand but does not implement KeepassmcFabricCommand", className);
                return;
            }
            // asSubclass turns Class<?> into Class<? extends KeepassmcFabricCommand>: no unchecked cast
            found.add(clazz.asSubclass(KeepassmcFabricCommand.class).getDeclaredConstructor().newInstance());
            KeepassmcClient.LOGGER.debug("Registered subcommand /keepassmc {}", ann.name());
        } catch (ReflectiveOperationException e) {
            KeepassmcClient.LOGGER.error("Cannot load command {}", className, e);
        }
    }
}
