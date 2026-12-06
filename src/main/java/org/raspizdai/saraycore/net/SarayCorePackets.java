package org.raspizdai.saraycore.net;

import org.raspizdai.saraycore.SarayCore;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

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
}
