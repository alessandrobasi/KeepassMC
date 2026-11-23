package it.alessandrobasi.keepassmc.mixin.client;

import it.alessandrobasi.keepassmc.client.keepass.KeepassConnection;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.Connection;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerImplMixin {

    @Shadow @Final protected Connection connection;
    @Shadow @Final protected @Nullable ServerData serverData;

    // remote servers have no Minecraft.pendingConnection (singleplayer only) and getCurrentServer is null
    // during the configuration phase: remember the connection of every new listener (configuration, play)
    @Inject(method = "<init>", at = @At("RETURN"))
    private void keepassmc$trackConnection(CallbackInfo ci) {
        KeepassConnection.trackConnection(connection, serverData);
    }

}
