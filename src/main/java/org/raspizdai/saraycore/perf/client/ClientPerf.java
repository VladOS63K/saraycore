package org.raspizdai.saraycore.perf.client;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.perf.PerfReport;
import org.raspizdai.saraycore.perf.StackSampler;

/**
 * Client-side half of the SarayCore profiler.
 *
 * <p>Records frame times (and how much of a frame is spent inside the frame
 * render call), client tick times, and a stack-sampling profile of the render
 * thread, then writes the same text report the server writes — into the
 * client's own {@code logs/} folder.</p>
 *
 * <p>Started either by the {@code perf_toggle} packet when the server runs
 * SarayCore, or by the client-local {@code /saraycore profiler start} command
 * when the server does not (that command is only registered in that case, so
 * the two never fight over the same name).</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, value = Dist.CLIENT)
public final class ClientPerf {
    public static final int DEFAULT_SECONDS = 120;
    public static final int MAX_SECONDS = 1800;
    private static final long SAMPLE_INTERVAL_NANOS = 10_000_000L;

    private static ClientPerf active;

    private final LocalDateTime startedAt = LocalDateTime.now();
    private final long startedNanos = System.nanoTime();
    private final int limitSeconds;

    private final List<Long> frameNanos = new ArrayList<>();
    private final List<Long> renderNanos = new ArrayList<>();
    private final List<Long> tickNanos = new ArrayList<>();

    private long lastFrameStartNanos;
    private long frameStartNanos;
    private long tickStartNanos;
    private StackSampler sampler;

    private ClientPerf(int limitSeconds) {
        this.limitSeconds = Math.max(1, Math.min(MAX_SECONDS, limitSeconds));
    }

    /** Starts a session, replacing any running one. */
    public static ClientPerf start(int seconds) {
        ClientPerf session = new ClientPerf(seconds);
        active = session;
        return session;
    }

    public static boolean running() {
        return active != null;
    }

    public static ClientPerf current() {
        return active;
    }

    public double elapsedSeconds() {
        return (System.nanoTime() - startedNanos) / 1_000_000_000.0;
    }

    public int limitSeconds() {
        return limitSeconds;
    }

    /** Chat feedback for the player, or nothing when no world is loaded. */
    public static void notifyPlayer(net.minecraft.network.chat.Component message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.sendSystemMessage(message);
        }
    }

    /** Drops a session without writing a report (world unloaded). */
    public static void abort() {
        ClientPerf session = active;
        if (session == null) {
            return;
        }
        active = null;
        if (session.sampler != null) {
            session.sampler.close();
        }
    }

    /** Stops the session and writes the report; returns the file, or null. */
    public static Path stopAndReport() {
        ClientPerf session = active;
        if (session == null) {
            return null;
        }
        active = null;
        return session.finish();
    }

    private Path finish() {
        if (sampler != null) {
            sampler.close();
        }
        List<String> lines = new ArrayList<>();
        lines.addAll(PerfReport.header("CLIENT", startedAt, elapsedSeconds()));
        lines.addAll(frameSection());
        lines.addAll(PerfReport.tickSection("client tick timing", tickNanos));
        if (sampler != null) {
            lines.addAll(PerfReport.samplerSection(sampler));
        }
        lines.addAll(countsSection());
        try {
            Path out = PerfReport.write("saraycore-profiler-client", lines);
            SarayCore.LOGGER.info("SarayCore client profiler report written to {}", out);
            return out;
        } catch (IOException e) {
            SarayCore.LOGGER.error("Could not write the SarayCore client profiler report", e);
            return null;
        }
    }

    private List<String> frameSection() {
        List<String> lines = new ArrayList<>();
        lines.add("--- frame timing ---");
        Minecraft mc = Minecraft.getInstance();
        if (frameNanos.isEmpty()) {
            lines.add("no frames were recorded (was the world paused or still loading?)");
            lines.add("");
            return lines;
        }
        long[] sorted = new long[frameNanos.size()];
        long total = 0L;
        for (int i = 0; i < sorted.length; i++) {
            sorted[i] = frameNanos.get(i);
            total += sorted[i];
        }
        java.util.Arrays.sort(sorted);
        double avgMs = total / (double) sorted.length / 1_000_000.0;
        lines.add(String.format(Locale.ROOT,
                "frames: %d   avg %.2f ms (%.1f FPS)   median %.2f   p95 %.2f   p99 %.2f   max %.2f",
                sorted.length, avgMs, 1000.0 / Math.max(avgMs, 0.001),
                sorted[sorted.length / 2] / 1_000_000.0,
                sorted[(int) Math.min(sorted.length - 1, Math.round(sorted.length * 0.95))] / 1_000_000.0,
                sorted[(int) Math.min(sorted.length - 1, Math.round(sorted.length * 0.99))] / 1_000_000.0,
                sorted[sorted.length - 1] / 1_000_000.0));
        if (!renderNanos.isEmpty()) {
            long renderTotal = 0L;
            long renderMax = 0L;
            for (long value : renderNanos) {
                renderTotal += value;
                renderMax = Math.max(renderMax, value);
            }
            lines.add(String.format(Locale.ROOT,
                    "inside GameRenderer.render: avg %.2f ms   max %.2f ms   (rest of the frame is vsync/swap)",
                    renderTotal / (double) renderNanos.size() / 1_000_000.0,
                    renderMax / 1_000_000.0));
        }
        lines.add("fps reported by the client at the end of the session: " + mc.getFps());
        lines.add("");
        return lines;
    }

    private List<String> countsSection() {
        List<String> lines = new ArrayList<>();
        lines.add("--- client state ---");
        Runtime rt = Runtime.getRuntime();
        lines.add("heap used: " + ((rt.totalMemory() - rt.freeMemory()) / (1024 * 1024))
                + " MB / " + (rt.maxMemory() / (1024 * 1024)) + " MB");
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            lines.add("no level loaded at the end of the session");
            lines.add("");
            return lines;
        }
        lines.add(String.format(Locale.ROOT,
                "render distance: %d   simulation distance: %s   loaded chunks: %d   particles: %s",
                mc.options.renderDistance().get(),
                mc.getSingleplayerServer() != null
                        ? String.valueOf(mc.getSingleplayerServer().getPlayerList().getSimulationDistance())
                        : "server-controlled",
                level.getChunkSource().getLoadedChunksCount(),
                mc.particleEngine == null ? "?" : mc.particleEngine.countParticles()));
        Map<String, Integer> entities = new HashMap<>();
        int total = 0;
        for (Entity entity : level.entitiesForRendering()) {
            entities.merge(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(), 1, Integer::sum);
            total++;
        }
        lines.add("entities known to the client: " + total);
        lines.add("");
        lines.addAll(PerfReport.countRows("client entities by type", entities, 30));
        return lines;
    }

    // ------------------------------------------------------------------
    // Event hooks
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        ClientPerf session = active;
        if (session == null) {
            return;
        }
        long now = System.nanoTime();
        if (session.lastFrameStartNanos != 0L) {
            session.frameNanos.add(now - session.lastFrameStartNanos);
        }
        session.lastFrameStartNanos = now;
        session.frameStartNanos = now;
    }

    @SubscribeEvent
    public static void onRenderFramePost(RenderFrameEvent.Post event) {
        ClientPerf session = active;
        if (session == null) {
            return;
        }
        session.renderNanos.add(System.nanoTime() - session.frameStartNanos);
    }

    @SubscribeEvent
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        ClientPerf session = active;
        if (session == null) {
            return;
        }
        // The first tick runs on the render thread, which is the thread the
        // sampler has to watch; starting it here avoids depending on which
        // thread the command or the packet handler happened to run on.
        if (session.sampler == null) {
            session.sampler = new StackSampler("render thread", Thread.currentThread(), SAMPLE_INTERVAL_NANOS);
        }
        session.tickStartNanos = System.nanoTime();
    }

    @SubscribeEvent
    public static void onClientTickPost(ClientTickEvent.Post event) {
        ClientPerf session = active;
        if (session == null) {
            return;
        }
        session.tickNanos.add(System.nanoTime() - session.tickStartNanos);
        if (session.elapsedSeconds() >= session.limitSeconds) {
            Path out = stopAndReport();
            notifyPlayer(net.minecraft.network.chat.Component.translatable(
                    "command.saraycore.profiler.stopped",
                    out == null ? "(failed to write)" : out.toAbsolutePath().toString()));
        }
    }
}
