package it.alessandrobasi.keepassmc.client.event;

import it.alessandrobasi.keepassmc.client.KeepassmcClient;
import lombok.Getter;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import java.util.Timer;
import java.util.TimerTask;

public class ServerJoinEvent implements ClientPlayConnectionEvents.Join {

    // written by the timer thread, read by the render thread
    @Getter
    private static volatile boolean newlyjoined = false;

    // kept alive for the whole game: a cancelled Timer or an already used TimerTask can't be scheduled again
    private static final Timer timer = new Timer(true);

    private static TimerTask task = null;

    @Override
    public void onPlayReady(ClientPacketListener handler, PacketSender sender, Minecraft client) {

        KeepassmcClient.LOGGER.warn("new join server");
        cancel();
        newlyjoined = true;
        task = new TimerTask() {
            @Override
            public void run() {
                KeepassmcClient.LOGGER.warn("task finished");
                newlyjoined = false;
            }
        };
        timer.schedule(task, 8000); // schedule task with delay of 8000ms

    }

    public static void cancel() {
        newlyjoined = false;
        if(task != null) task.cancel();
    }
}
