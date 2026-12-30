package org.raspizdai.saraycore.net;

import org.raspizdai.saraycore.SarayCore;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.jetbrains.annotations.Nullable;

/**
 * Networking for SarayCore's OpenComputers tape-drive UX.
 *
 * <p>While a tape drive is rewinding/fast-forwarding, the server emits one
 * {@link TapeSeek} packet with {@code active=true} to nearby players and one
 * with {@code active=false} when the state ends — instead of re-firing the
 * 1.44 s rewind one-shot on a fixed cooldown (the clip length and the tick
 * cooldown drifted, causing the sound to overlap itself).</p>
 */
public final class SarayCorePackets {
    private SarayCorePackets() {
    }

    /** Start/stop signal for the client-side looped tape seek sound. */
    public record TapeSeek(BlockPos pos, boolean active) implements CustomPacketPayload {
        public static final Type<TapeSeek> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(SarayCore.MODID, "tape_seek"));

        public static final StreamCodec<FriendlyByteBuf, TapeSeek> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, TapeSeek::pos,
                ByteBufCodecs.BOOL, TapeSeek::active,
                TapeSeek::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Broadcasts a seek-sound state change to every player within earshot. */
    public static void sendTapeSeek(Level level, BlockPos pos, boolean active) {
        if (level instanceof ServerLevel serverLevel) {
            PacketDistributor.sendToPlayersNear(serverLevel, null,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 32.0,
                    new TapeSeek(pos, active));
        }
    }

    /**
     * Pushes a freshly applied dye color to nearby clients.
     *
     * <p>Block colors are baked into the chunk mesh, so updating only the block
     * entity is not enough: the section has to be re-rendered as well. Vanilla
     * does not re-mesh a section when a block update carries an unchanged
     * state, which is why the dye only showed up after a rejoin (chunk
     * reload). The client handler for this payload both stores the color and
     * marks the section dirty.</p>
     */
    public record BlockColor(BlockPos pos, int color) implements CustomPacketPayload {
        public static final Type<BlockColor> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(SarayCore.MODID, "block_color"));

        public static final StreamCodec<FriendlyByteBuf, BlockColor> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, BlockColor::pos,
                ByteBufCodecs.INT, BlockColor::color,
                BlockColor::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Sends a dye color update to every player who can see the block. */
    public static void sendBlockColor(Level level, BlockPos pos, int color) {
        if (level instanceof ServerLevel serverLevel) {
            PacketDistributor.sendToPlayersNear(serverLevel, null,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 64.0,
                    new BlockColor(pos, color));
        }
    }

    /**
     * Server tick-rate sample for the FPS/TPS HUD overlay.
     *
     * <p>The client has no way to measure how many ticks the server actually
     * completes, so {@code ServerTpsMeter} broadcasts this once per second and
     * the overlay shows the last value it received.</p>
     */
    public record ServerTps(float tps) implements CustomPacketPayload {
        public static final Type<ServerTps> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(SarayCore.MODID, "server_tps"));

        public static final StreamCodec<FriendlyByteBuf, ServerTps> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, ServerTps::tps,
                ServerTps::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Starts or stops the client-side half of the profiler.
     *
     * <p>When SarayCore is installed on the server, {@code /saraycore profiler}
     * is a server command, so the client half cannot be driven from the
     * client; the server sends this instead and the client records FPS, frame
     * times and its own render-thread samples.</p>
     */
    public record PerfToggle(boolean start, int seconds) implements CustomPacketPayload {
        public static final Type<PerfToggle> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(SarayCore.MODID, "perf_toggle"));

        public static final StreamCodec<FriendlyByteBuf, PerfToggle> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, PerfToggle::start,
                ByteBufCodecs.VAR_INT, PerfToggle::seconds,
                PerfToggle::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Sends the profiler control packet to one player, or to every player when
     * {@code target} is null. Connections that did not negotiate the channel
     * are skipped. Returns how many clients were actually reached.
     */
    public static int sendPerfToggle(MinecraftServer server, @Nullable ServerPlayer target,
            boolean start, int seconds) {
        PerfToggle payload = new PerfToggle(start, seconds);
        int sent = 0;
        for (ServerPlayer player : target != null ? java.util.List.of(target) : server.getPlayerList().getPlayers()) {
            if (NetworkRegistry.hasChannel(player.connection, PerfToggle.TYPE.id())) {
                PacketDistributor.sendToPlayer(player, payload);
                sent++;
            }
        }
        return sent;
    }
}
