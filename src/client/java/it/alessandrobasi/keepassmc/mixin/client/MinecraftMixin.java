package it.alessandrobasi.keepassmc.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftMixin {

    // connection during the configuration phase, before the world is loaded
    @Accessor("pendingConnection")
    @Nullable Connection keepassmc$getPendingConnection();

}
