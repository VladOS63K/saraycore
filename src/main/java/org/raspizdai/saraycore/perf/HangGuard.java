package org.raspizdai.saraycore.perf;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.raspizdai.saraycore.Config;
import org.raspizdai.saraycore.SarayCore;

/**
 * Watches the server tick and reacts when one tick never finishes.
 *
 * <p>Vanilla kills the server through {@code ServerHangWatchdog} after 60
 * seconds of a stalled tick, and the stack the watchdog prints is one random
 * sample taken when it fires. This guard takes its own samples every second
 * from a side thread and writes them to {@code logs/saraycore-hang-*.txt}
 * together with a full thread dump, so the next hang shows the exact loop.</p>
 *
 * <p>It also attempts one cheap repair: the only hang seen so far was a
 * leashed fox stuck in {@code Leashable.tickLeash → dropLeash}, so when the
 * stalled thread is inside leash handling every entity's leash data is cleared
 * (plain field write, no item spawn, no packets). A Java thread cannot be
 * forced out of a pure CPU loop — {@code Thread.stop} is gone — but a loop
 * that keeps re-reading world state stops once that state changes.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID)
public final class HangGuard {
    private static final long POLL_NANOS = 500_000_000L;
    private static final int SAMPLES = 4;
    private static final long SAMPLE_GAP_NANOS = 1_000_000_000L;

    private static volatile long lastTickNanos;
    private static volatile MinecraftServer server;
    private static volatile boolean reported;
    private static Thread guard;

    private HangGuard() {
    }

    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        server = event.getServer();
        lastTickNanos = System.nanoTime();
        reported = false;
        if (guard == null) {
            startGuard();
        }
    }

    private static synchronized void startGuard() {
        if (guard != null && guard.isAlive()) {
            return;
        }
        guard = new Thread(HangGuard::loop, "saraycore-hang-guard");
        guard.setDaemon(true);
        guard.start();
    }

    private static void loop() {
        while (true) {
            LockSupport.parkNanos(POLL_NANOS);
            double limitSeconds = guardSeconds();
            MinecraftServer current = server;
            long last = lastTickNanos;
            if (limitSeconds <= 0.0 || current == null || last == 0L || reported || !current.isRunning()) {
                continue;
            }
            long stalled = System.nanoTime() - last;
            if (stalled < (long) (limitSeconds * 1_000_000_000.0)) {
                continue;
            }
            reported = true;
            report(current, stalled);
        }
    }

    private static void report(MinecraftServer current, long stalledNanos) {
        List<String> lines = new ArrayList<>();
        lines.add("SarayCore hang guard: the server tick has not finished for "
                + String.format(java.util.Locale.ROOT, "%.1f", stalledNanos / 1_000_000_000.0) + " s");
        lines.add("server tick: " + current.getTickCount());
        lines.add("");
        for (int i = 0; i < SAMPLES; i++) {
            if (i > 0) {
                LockSupport.parkNanos(SAMPLE_GAP_NANOS);
            }
            lines.add("--- server thread sample " + (i + 1) + " ---");
            for (StackTraceElement frame : current.getRunningThread().getStackTrace()) {
                lines.add("    at " + frame);
            }
            lines.add("");
        }
        lines.add("--- all threads ---");
        for (Map.Entry<Thread, StackTraceElement[]> entry : Thread.getAllStackTraces().entrySet()) {
            Thread thread = entry.getKey();
            lines.add("\"" + thread.getName() + "\" " + thread.getState());
            for (StackTraceElement frame : entry.getValue()) {
                lines.add("    at " + frame);
            }
            lines.add("");
        }
        try {
            Path out = PerfReport.write("saraycore-hang", lines);
            SarayCore.LOGGER.error("SarayCore hang guard: tick stalled for {} s, dump written to {}",
                    String.format(java.util.Locale.ROOT, "%.1f", stalledNanos / 1_000_000_000.0), out);
        } catch (IOException e) {
            SarayCore.LOGGER.error("SarayCore hang guard: could not write the hang dump", e);
        }
        if (repairEnabled()) {
            repair(current);
        }
    }

    /** Best-effort state change for the hangs seen so far (leash handling). */
    private static void repair(MinecraftServer current) {
        boolean leashFrames = false;
        for (StackTraceElement frame : current.getRunningThread().getStackTrace()) {
            if (frame.getClassName().contains("Leashable")) {
                leashFrames = true;
                break;
            }
        }
        if (!leashFrames) {
            SarayCore.LOGGER.warn("SarayCore hang guard: stalled outside leash handling, no repair attempted");
            return;
        }
        int cleared = 0;
        try {
            for (ServerLevel level : current.getAllLevels()) {
                for (Entity entity : level.getAllEntities()) {
                    if (entity instanceof Leashable leashable && leashable.getLeashData() != null) {
                        // Field write only: dropLeash would spawn an item and broadcast,
                        // and both are unsafe from a second thread.
                        leashable.setLeashData(null);
                        cleared++;
                    }
                }
            }
        } catch (Throwable t) {
            SarayCore.LOGGER.warn("SarayCore hang guard: leash repair stopped: {}", t.toString());
        }
        SarayCore.LOGGER.warn("SarayCore hang guard: cleared leash data on {} entities", cleared);
    }

    private static double guardSeconds() {
        try {
            return Config.HANG_GUARD_SECONDS.getAsDouble();
        } catch (Throwable ignored) {
            return 10.0;
        }
    }

    private static boolean repairEnabled() {
        try {
            return Config.HANG_GUARD_REPAIR.getAsBoolean();
        } catch (Throwable ignored) {
            return true;
        }
    }
}
