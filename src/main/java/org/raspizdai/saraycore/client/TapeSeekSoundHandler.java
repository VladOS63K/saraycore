package org.raspizdai.saraycore.client;

import java.util.HashMap;
import java.util.Map;

import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.net.SarayCorePackets;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-side looped seek sound for OpenComputers tape drives.
 *
 * <p>The server sends one {@link SarayCorePackets.TapeSeek} packet when a
 * drive enters/leaves the rewinding or forwarding state (regardless of who
 * triggered it — GUI button, redstone, ...) and this handler turns it into a
 * looping positional sound that plays for the whole seek.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TapeSeekSoundHandler {
    private static final Map<BlockPos, SeekLoopSound> ACTIVE = new HashMap<>();

    private TapeSeekSoundHandler() {
    }

    @SubscribeEvent
    public static void onRegisterPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                SarayCorePackets.TapeSeek.TYPE,
                SarayCorePackets.TapeSeek.STREAM_CODEC,
                TapeSeekSoundHandler::handle);
    }

    private static void handle(SarayCorePackets.TapeSeek payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.getSoundManager() == null) {
                return;
            }
            if (payload.active()) {
                ACTIVE.computeIfAbsent(payload.pos(), pos -> {
                    SeekLoopSound sound = new SeekLoopSound(pos);
                    minecraft.getSoundManager().play(sound);
                    return sound;
                });
            } else {
                SeekLoopSound sound = ACTIVE.remove(payload.pos());
                if (sound != null) {
                    minecraft.getSoundManager().stop(sound);
                }
            }
        });
    }

    /** Drops every running loop (world unload / disconnect). */
    public static void stopAll() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getSoundManager() != null) {
            for (SeekLoopSound sound : ACTIVE.values()) {
                minecraft.getSoundManager().stop(sound);
            }
        }
        ACTIVE.clear();
    }

    /** Looped positional sound that ends when the server says the seek is over. */
    private static final class SeekLoopSound extends AbstractSoundInstance {
        SeekLoopSound(BlockPos pos) {
            super(org.raspizdai.saraycore.SarayCoreSounds.TAPE_REWIND.get(),
                    SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 1.0f;
            this.pitch = 1.0f;
            this.x = pos.getX() + 0.5;
            this.y = pos.getY() + 0.5;
            this.z = pos.getZ() + 0.5;
            this.attenuation = Attenuation.LINEAR;
            this.relative = false;
        }
    }
}
