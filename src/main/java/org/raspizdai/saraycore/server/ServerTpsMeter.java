package org.raspizdai.saraycore.server;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.net.SarayCorePackets;

/**
 * Measures the server's ticks per second and pushes the value to clients for
 * the FPS/TPS HUD overlay.
 *
 * <p>TPS is derived from the server's own rolling 100-tick duration window
 * ({@link MinecraftServer#getTickTimesNanos()}): a tick that takes at most
 * 50 ms keeps the 20 TPS cap, anything slower lowers the rate proportionally.
 * Measuring durations instead of counting ticks per wall-clock second means a
 * paused or stalled server does not fabricate a low sample when ticking
 * resumes, and the 100-tick window is already smooth.</p>
 *
 * <p>The value is sampled and broadcast once per second. The client cannot
 * measure the server's tick rate itself, so the overlay shows the last sample
 * it received. Running on the game bus covers the integrated server too, so
 * singleplayer goes through the same path.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID)
public final class ServerTpsMeter {
    private static final long SEND_INTERVAL_NANOS = 1_000_000_000L;
    private static final double NANOS_PER_MILLI = 1_000_000.0;
    /** A 50 ms tick is exactly 20 TPS; shorter ticks cannot go above the cap. */
    private static final double TARGET_TICK_MILLIS = 50.0;
    private static final float MAX_TPS = 20.0f;

    private static MinecraftServer trackedServer;
    private static long nextSendNanos;

    private ServerTpsMeter() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long now = System.nanoTime();
        if (server != trackedServer) {
            // Fresh world (or a server restart): start a new one-second interval.
            trackedServer = server;
            nextSendNanos = now + SEND_INTERVAL_NANOS;
            return;
        }
        if (now < nextSendNanos) {
            return;
        }
        nextSendNanos = now + SEND_INTERVAL_NANOS;

        SarayCorePackets.ServerTps payload = new SarayCorePackets.ServerTps(measure(server));
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            // Sending a payload a connection has not negotiated throws; skip
            // vanilla clients and clients running an older SarayCore.
            if (NetworkRegistry.hasChannel(player.connection, SarayCorePackets.ServerTps.TYPE.id())) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    /** Current TPS from the average tick duration over the server's 100-tick window. */
    private static float measure(MinecraftServer server) {
        long total = 0L;
        int count = 0;
        for (long nanoseconds : server.getTickTimesNanos()) {
            if (nanoseconds > 0L) {
                total += nanoseconds;
                count++;
            }
        }
        if (count == 0) {
            return MAX_TPS;
        }
        double averageMillis = total / (double) count / NANOS_PER_MILLI;
        return (float) Math.min(MAX_TPS, 1_000.0 / Math.max(averageMillis, TARGET_TICK_MILLIS));
    }
}