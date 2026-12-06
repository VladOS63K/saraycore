package org.raspizdai.saraycore.oc.audio;

import li.cil.oc.api.network.EnvironmentHost;
import li.cil.oc.common.blockentity.AudioCable;
import li.cil.oc.common.blockentity.Speaker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

/**
 * Resolves the audio output endpoints reachable from a tape drive through
 * connected audio cables, mirroring OpenComputers' {@code AudioRouter.outputs}
 * BFS but with paint-color connectivity (after AudioPerf).
 *
 * <p>Cables and speakers only carry audio when their paint color matches the
 * source (or either side is the default/uncolored sentinel). This lets players
 * isolate audio routes by color. If no speakers are found the source itself is
 * returned so the drive still plays locally.</p>
 */
public final class TapeAudioRouting {
    /** Matches AudioRouter.MaxCables. */
    private static final int MAX_CABLES = 64;

    private TapeAudioRouting() {
    }

    /**
     * @param source the drive block entity (must be a {@link BlockEntity} and
     *               an {@link EnvironmentHost}, i.e. OC's TapeDrive)
     * @return the speaker endpoints to stream to, or the source itself when no
     *         speakers are reachable
     */
    public static List<EnvironmentHost> outputs(BlockEntity source) {
        Level level = source.getLevel();
        if (level == null || level.isClientSide) {
            return Collections.singletonList((EnvironmentHost) source);
        }

        int sourceColor = source instanceof SarayCoreColored sc ? sc.getColor() : SarayCoreColored.DEFAULT_COLOR;

        BlockPos origin = source.getBlockPos();
        Queue<BlockPos> pending = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        List<EnvironmentHost> speakers = new ArrayList<>();
        pending.add(origin);
        visited.add(origin);

        while (!pending.isEmpty() && visited.size() <= MAX_CABLES) {
            BlockPos current = pending.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (visited.contains(next)) continue;
                BlockEntity be = level.getBlockEntity(next);
                if (be instanceof AudioCable cable) {
                    if (colorsConnect(sourceColor, cable instanceof SarayCoreColored sc ? sc.getColor() : SarayCoreColored.DEFAULT_COLOR)) {
                        visited.add(next);
                        pending.add(next);
                    }
                } else if (be instanceof Speaker speaker) {
                    if (colorsConnect(sourceColor, speaker instanceof SarayCoreColored sc ? sc.getColor() : SarayCoreColored.DEFAULT_COLOR)) {
                        visited.add(next);
                        speakers.add((Speaker) be);
                    }
                }
            }
        }

        if (speakers.isEmpty()) {
            return Collections.singletonList((EnvironmentHost) source);
        }
        return speakers;
    }

    /**
     * Two colors connect when they're equal or either is the default
     * (unpainted) sentinel — so unpainted blocks always pass audio.
     */
    private static boolean colorsConnect(int a, int b) {
        return a == b || a == SarayCoreColored.DEFAULT_COLOR || b == SarayCoreColored.DEFAULT_COLOR;
    }
}
