package org.raspizdai.saraycore.perf;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.raspizdai.saraycore.SarayCore;

/**
 * Server-side half of the SarayCore profiler.
 *
 * <p>While a session is running this records, per tick: the wall time of the
 * server tick, every level tick and every entity tick (attributed to the
 * entity type), plus a stack-sampling profile of the server thread at 10 ms
 * intervals. On stop it dumps everything as text into {@code logs/}.</p>
 *
 * <p>Everything here is passive — it only reads state and measures time, so it
 * cannot change the behaviour of the world. Nothing is registered while no
 * session is running except the event hooks themselves, which check a single
 * static field and return immediately.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID)
public final class ServerPerf {
    /** Session length when the command is used without an explicit duration. */
    public static final int DEFAULT_SECONDS = 120;
    /** Upper bound so a forgotten session cannot sample forever. */
    public static final int MAX_SECONDS = 1800;
    private static final long SAMPLE_INTERVAL_NANOS = 10_000_000L;

    private static ServerPerf active;

    private final MinecraftServer server;
    private final LocalDateTime startedAt = LocalDateTime.now();
    private final long startedNanos = System.nanoTime();
    private final int limitSeconds;
    private final ServerPlayer starter;

    private final List<Long> tickNanos = new ArrayList<>();
    private final PerfReport.Totals entityTicks = new PerfReport.Totals();
    private final PerfReport.Totals levelTicks = new PerfReport.Totals();
    /** entity id -> start nanos of its current tick, cleared every tick. */
    private final Map<Integer, Long> entityTickStart = new HashMap<>();

    private long tickStartNanos;
    private long levelStartNanos;
    private StackSampler sampler;

    private ServerPerf(MinecraftServer server, int limitSeconds, ServerPlayer starter) {
        this.server = server;
        this.limitSeconds = limitSeconds;
        this.starter = starter;
    }

    /** Whether a server-side session is currently recording. */
    public static boolean running() {
        return active != null;
    }

    public static ServerPerf current() {
        return active;
    }

    /** Starts a session; returns null when one is already running. */
    public static ServerPerf start(MinecraftServer server, int seconds, ServerPlayer starter) {
        if (active != null) {
            return null;
        }
        ServerPerf session = new ServerPerf(server, Math.max(1, Math.min(MAX_SECONDS, seconds)), starter);
        session.sampler = new StackSampler("server thread", server.getRunningThread(), SAMPLE_INTERVAL_NANOS);
        active = session;
        return session;
    }

    public int limitSeconds() {
        return limitSeconds;
    }

    public double elapsedSeconds() {
        return (System.nanoTime() - startedNanos) / 1_000_000_000.0;
    }

    /**
     * Stops the session and writes the report. Returns the written file, or
     * null when nothing was running.
     */
    public static Path stopAndReport() {
        ServerPerf session = active;
        if (session == null) {
            return null;
        }
        active = null;
        return session.finish();
    }

    private Path finish() {
        sampler.close();
        List<String> lines = new ArrayList<>();
        lines.addAll(PerfReport.header("SERVER", startedAt, elapsedSeconds()));
        lines.addAll(PerfReport.tickSection("server tick timing", tickNanos));
        lines.addAll(levelTicks.rows("level tick per dimension", 20, false));
        lines.addAll(entityTicks.rows("entity tick per type", 40, false));
        lines.addAll(PerfReport.samplerSection(sampler));
        lines.addAll(countsSection());
        try {
            Path out = PerfReport.write("saraycore-profiler-server", lines);
            SarayCore.LOGGER.info("SarayCore profiler report written to {}", out);
            return out;
        } catch (IOException e) {
            SarayCore.LOGGER.error("Could not write the SarayCore profiler report", e);
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Event hooks
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void onServerTickPre(ServerTickEvent.Pre event) {
        ServerPerf session = active;
        if (session == null) {
            return;
        }
        session.tickStartNanos = System.nanoTime();
        session.entityTickStart.clear();
    }

    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        ServerPerf session = active;
        if (session == null) {
            return;
        }
        // The session was started from inside a tick (command, packet, test),
        // so the tick that is running right now has no Pre timestamp yet: skip
        // it instead of measuring from zero.
        if (session.tickStartNanos == 0L) {
            return;
        }
        session.tickNanos.add(System.nanoTime() - session.tickStartNanos);
        session.tickStartNanos = 0L;
        if (session.elapsedSeconds() >= session.limitSeconds) {
            Path out = stopAndReport();
            notifyAutoStop(session, out);
        }
    }

    @SubscribeEvent
    public static void onLevelTickPre(LevelTickEvent.Pre event) {
        if (active != null && event.getLevel() instanceof ServerLevel) {
            active.levelStartNanos = System.nanoTime();
        }
    }

    @SubscribeEvent
    public static void onLevelTickPost(LevelTickEvent.Post event) {
        ServerPerf session = active;
        if (session == null || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (session.levelStartNanos == 0L) {
            return;
        }
        session.levelTicks.add(level.dimension().location().toString(),
                System.nanoTime() - session.levelStartNanos);
        session.levelStartNanos = 0L;
    }

    @SubscribeEvent
    public static void onEntityTickPre(EntityTickEvent.Pre event) {
        ServerPerf session = active;
        if (session == null || !(event.getEntity().level() instanceof ServerLevel)) {
            return;
        }
        session.entityTickStart.put(event.getEntity().getId(), System.nanoTime());
    }

    @SubscribeEvent
    public static void onEntityTickPost(EntityTickEvent.Post event) {
        ServerPerf session = active;
        if (session == null || !(event.getEntity().level() instanceof ServerLevel)) {
            return;
        }
        Entity entity = event.getEntity();
        Long startNanos = session.entityTickStart.remove(entity.getId());
        if (startNanos == null) {
            return;
        }
        session.entityTicks.add(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(),
                System.nanoTime() - startNanos);
    }

    private static void notifyAutoStop(ServerPerf session, Path out) {
        // The client half was told to record by the same command, so it has to
        // be told the session ended too.
        org.raspizdai.saraycore.net.SarayCorePackets.sendPerfToggle(session.server, false, 0);
        if (session.starter == null || session.server == null) {
            return;
        }
        ServerPlayer player = session.server.getPlayerList().getPlayer(session.starter.getUUID());
        if (player != null) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "SarayCore profiler: " + session.limitSeconds + " s reached, report saved to "
                            + (out == null ? "(failed to write)" : out.toString())));
        }
    }

    // ------------------------------------------------------------------
    // State snapshot
    // ------------------------------------------------------------------

    private List<String> countsSection() {
        List<String> lines = new ArrayList<>();
        Runtime rt = Runtime.getRuntime();
        lines.add("--- world state ---");
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        lines.add("heap used: " + usedMb + " MB / " + (rt.maxMemory() / (1024 * 1024)) + " MB");
        int sim = server.getPlayerList().getSimulationDistance();
        lines.add(String.format(Locale.ROOT, "players: %d   simulation distance: %d   view distance: %d",
                server.getPlayerList().getPlayerCount(), sim, server.getPlayerList().getViewDistance()));

        Map<String, Integer> entities = new HashMap<>();
        Map<String, Integer> blockEntities = new HashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            String dim = level.dimension().location().toString();
            lines.add(String.format(Locale.ROOT, "dimension %s: loaded chunks %d, entities %d",
                    dim, level.getChunkSource().getLoadedChunksCount(), countEntities(level)));
            for (Entity entity : level.getAllEntities()) {
                entities.merge(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(), 1, Integer::sum);
            }
            countBlockEntities(level, sim, blockEntities);
        }
        lines.add("");
        lines.addAll(PerfReport.countRows("entities by type (server)", entities, 30));
        lines.addAll(PerfReport.countRows("block entities by type (within simulation distance of a player)",
                blockEntities, 30));
        return lines;
    }

    private static int countEntities(ServerLevel level) {
        int count = 0;
        for (Entity ignored : level.getAllEntities()) {
            count++;
        }
        return count;
    }

    /**
     * Block entities have no tick event to hang a timer on, so the report
     * counts them instead: whatever is ticking in bulk shows up here next to
     * its share in the sampling profile.
     */
    private static void countBlockEntities(ServerLevel level, int simulationDistance, Map<String, Integer> out) {
        Set<Long> visited = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            ChunkPos center = player.chunkPosition();
            for (int dx = -simulationDistance; dx <= simulationDistance; dx++) {
                for (int dz = -simulationDistance; dz <= simulationDistance; dz++) {
                    int cx = center.x + dx;
                    int cz = center.z + dz;
                    if (!visited.add(ChunkPos.asLong(cx, cz))) {
                        continue;
                    }
                    LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk == null) {
                        continue;
                    }
                    for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                        BlockPos pos = blockEntity.getBlockPos();
                        if (pos == null) {
                            continue;
                        }
                        out.merge(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType()).toString(),
                                1, Integer::sum);
                    }
                }
            }
        }
    }
}
