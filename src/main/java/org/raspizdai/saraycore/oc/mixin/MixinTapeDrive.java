package org.raspizdai.saraycore.oc.mixin;

import java.util.List;

import org.raspizdai.saraycore.SarayCoreSounds;
import org.raspizdai.saraycore.oc.audio.TapeAudioStream;
import org.raspizdai.saraycore.oc.init.SarayCoreOCDataComponents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import li.cil.oc.api.network.EnvironmentHost;
import li.cil.oc.common.blockentity.TapeData$;
import li.cil.oc.common.blockentity.TapeDrive;
import li.cil.oc.common.blockentity.traits.Environment;
import li.cil.oc.internal.scalalib.Option;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Replaces OpenComputers' whole-tape playback burst with AudioPerf-style
 * streaming, and ports its tape-drive quality-of-life sounds.
 *
 * <p>The original {@code playTape} called {@code AudioRouter.playDfpwm} which
 * sent every remaining byte, then {@code sendAudioPlay}. The client therefore
 * held the whole tape in its pending queue, so stop/rewind appeared laggy.
 * Here we send a pre-buffer, start playback, and keep ~0.7 s of encoded audio
 * queued from {@code updateEntity} while the drive's cursor advances.</p>
 */
@Mixin(value = TapeDrive.class, remap = false)
public abstract class MixinTapeDrive {
    @Unique private static final String SARAYCORE$PLAYING = "playing";
    @Unique private static final String SARAYCORE$REWINDING = "rewinding";
    @Unique private static final String SARAYCORE$FORWARDING = "forwarding";

    @Shadow private int cursor;
    @Shadow private String state;
    @Shadow private double speed;
    @Shadow private double volume;

    @Unique private final TapeAudioStream saraycore$stream = new TapeAudioStream();
    @Unique private boolean saraycore$hadTape;
    @Unique private boolean saraycore$tapeInitialized;
    @Unique private boolean saraycore$seeking;
    @Unique private int saraycore$seekHeartbeat;

    @Inject(method = "playTape", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$startStreamingPlayback(CallbackInfoReturnable<Boolean> cir) {
        MixinTapeDriveAccessor accessor = (MixinTapeDriveAccessor) (Object) this;
        Option<ItemStack> tape = accessor.saraycore$tape();
        if (tape == null || tape.isEmpty()) {
            cir.setReturnValue(false);
            return;
        }

        ItemStack stack = tape.get();
        byte[] bytes = accessor.saraycore$data(stack);
        if (cursor < 0 || cursor >= bytes.length) {
            cir.setReturnValue(false);
            return;
        }

        // Stream from the drive itself. The audio card is gone, so
        // AudioRouter.outputs resolves to nothing; routing directly still
        // emits the sound at the drive's position for every player in range.
        // Resolve speaker endpoints through adjacent audio cables so that
        // sound relayed via cables still works (mirrors AudioRouter.outputs).
        List<EnvironmentHost> hosts = org.raspizdai.saraycore.oc.audio.TapeAudioRouting.outputs((BlockEntity) (Object) this);

        boolean started = saraycore$stream.start(
                hosts,
                bytes,
                cursor,
                (int) (48000.0 * speed),
                (float) volume);
        // Reflect the pressed play button even if nobody is in range; the
        // cursor still advances.
        state = SARAYCORE$PLAYING;
        cir.setReturnValue(started);
    }

    @Inject(method = "updateEntity", at = @At("HEAD"), remap = false)
    private void saraycore$tickStreamingAndSounds(CallbackInfo ci) {
        if (SARAYCORE$PLAYING.equals(state)) {
            saraycore$stream.tick(cursor);
        } else {
            // Natural end: all bytes were sent, let the client drain its queue
            // instead of cutting the tail off with an AudioStop packet.
            saraycore$stream.discardIfComplete();
        }

        BlockEntity self = (BlockEntity) (Object) this;
        if (self.getLevel() == null || self.getLevel().isClientSide) {
            return;
        }
        // Tell nearby clients to start/stop the looped seek sound on state
        // transitions instead of re-firing the 1.44 s one-shot every ~29
        // ticks (the clip and the cooldown drifted, which produced audible
        // overlaps).
        boolean seeking = SARAYCORE$REWINDING.equals(state) || SARAYCORE$FORWARDING.equals(state);
        if (seeking != saraycore$seeking) {
            saraycore$seeking = seeking;
            saraycore$seekHeartbeat = 0;
            org.raspizdai.saraycore.net.SarayCorePackets.sendTapeSeek(self.getLevel(), self.getBlockPos(), seeking);
        } else if (seeking && ++saraycore$seekHeartbeat >= 10) {
            // Heartbeat: the client watchdog stops the loop when it is not
            // refreshed, so a missed stop packet can never strand the audio.
            saraycore$seekHeartbeat = 0;
            org.raspizdai.saraycore.net.SarayCorePackets.sendTapeSeek(self.getLevel(), self.getBlockPos(), true);
        }
        // Insert/eject sounds. Insertion/removal can happen through many
        // paths (crouch-interact, the GUI menu, hoppers) — crouch drops via
        // removeItem, GUI moves via the container — so detect the
        // transition here instead of hooking any one entry point.
        Option<ItemStack> tapeStack = ((MixinTapeDriveAccessor) (Object) this).saraycore$tape();
        boolean hasTape = tapeStack != null && !tapeStack.isEmpty();
        if (!saraycore$tapeInitialized) {
            // First tick after placement/chunk load: adopt the persisted
            // state silently so reloading the world doesn't ding.
            saraycore$tapeInitialized = true;
            saraycore$hadTape = hasTape;
            saraycore$mirrorLabel(tapeStack);
        } else if (hasTape != saraycore$hadTape) {
            saraycore$hadTape = hasTape;
            self.getLevel().playSound(null, self.getBlockPos(),
                    hasTape ? SarayCoreSounds.TAPE_INSERT.get() : SarayCoreSounds.TAPE_EJECT.get(),
                    SoundSource.BLOCKS, 1.0f, 1.0f);
            if (hasTape) {
                saraycore$mirrorLabel(tapeStack);
            }
        }
    }

    /**
     * Copies OC's custom-data label onto our network-synced component. Needed
     * for tapes that were labelled before this feature existed (and for any
     * other path that puts a tape into the drive): the label otherwise only
     * reaches clients through chunk NBT, and any container sync drops it.
     */
    @Unique
    private static void saraycore$mirrorLabel(Option<ItemStack> tape) {
        if (tape == null || tape.isEmpty()) {
            return;
        }
        ItemStack stack = tape.get();
        String label = TapeData$.MODULE$.tag(stack).getString(TapeData$.MODULE$.Label());
        if (!label.equals(SarayCoreOCDataComponents.tapeLabel(stack))) {
            SarayCoreOCDataComponents.setTapeLabel(stack, label);
        }
    }

    @Inject(method = "setRemoved", at = @At("HEAD"), remap = false)
    private void saraycore$stopSeekOnRemove(CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (saraycore$seeking && self.getLevel() != null && !self.getLevel().isClientSide) {
            saraycore$seeking = false;
            org.raspizdai.saraycore.net.SarayCorePackets.sendTapeSeek(self.getLevel(), self.getBlockPos(), false);
        }
    }

    @Inject(method = "stopTape", at = @At("HEAD"), remap = false)
    private void saraycore$stopStreamingPlayback(CallbackInfo ci) {
        saraycore$stream.stop();
    }
}
