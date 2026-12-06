package org.raspizdai.saraycore.oc.mixin;

import org.objectweb.asm.Opcodes;
import org.raspizdai.saraycore.SarayCore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Allows OpenComputers' client audio session to accept DFPWM chunks after
 * {@code play()} has been called, so that {@code TapeAudioStream}'s streamed
 * chunks (sent every ~250 ms during playback) actually reach the OpenAL
 * buffer queue instead of being silently dropped.
 *
 * <p>{@code AudioSession.append} is gated on {@code !isPlayCalled}: once
 * {@code play()} flips that flag, every later {@code append} returns without
 * queuing. That is fine for OC's original burst mode (the whole tape is sent
 * before the play packet), but breaks SarayCore's streaming playback — only
 * the initial pre-buffer (~1.37 s) would ever play, then the source runs dry
 * and is cleaned up. This mixin forces the guard to always read {@code false}
 * inside {@code append} so streamed chunks are decoded and queued into
 * {@code pendingBuffers}, where {@code refillProcessedBuffers} picks them up.
 *
 * <p>Scala compiles {@code @volatile var isPlayCalled} to a private field
 * <em>plus</em> a private accessor method {@code isPlayCalled()}. The
 * {@code append} bytecode reads it via <b>the accessor INVOKE</b> (dev.429)
 * — a plain {@code GETFIELD} redirect never matched, which is why streaming
 * was broken. We redirect the INVOKE and also keep a GETFIELD fallback
 * ({@code require = 0} each) so the mixin survives either compiler output
 * across OC dev builds without crashing.</p>
 *
 * <p>Also pauses the OpenAL source while a singleplayer game is paused.
 * {@code Minecraft.pauseGame} only pauses vanilla's own channels, so the tape
 * keeps draining its ~1.4 s streamed buffer behind the pause menu and then
 * runs dry. OC's session cannot recover from a dry source: {@code append}
 * still fills {@code pendingBuffers} (see above) but {@code refillProcessedBuffers}
 * only re-queues buffers the source has already processed, and a stopped
 * source has none — the data sits in the queue forever and playback only comes
 * back when a new {@code AudioStart} rebuilds the session (i.e. after
 * restarting the drive). Pausing the source keeps the queued audio intact so
 * playback resumes seamlessly, exactly like vanilla pauses music while
 * paused.</p>
 */
@Mixin(value = li.cil.oc.client.audio.AudioSession.class, remap = false)
public class MixinAudioSession {

    @Unique
    private static boolean saraycore$loggedAudioRedirect;

    @Unique
    private boolean saraycore$gamePaused;

    /**
     * Mirrors the game's pause state onto this session's source. Reacts only
     * to transitions (the client tick still runs while paused, so this runs
     * within a tick of the pause menu opening) and skips the whole update
     * while paused: letting {@code update} run would recompute
     * {@code finished} once the buffer drains and have the session dropped by
     * {@code PacketHandler.update}.
     */
    @Inject(method = "update", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$followGamePause(CallbackInfo ci) {
        boolean paused = net.minecraft.client.Minecraft.getInstance().isPaused();
        if (paused == saraycore$gamePaused) {
            if (paused) {
                ci.cancel();
            }
            return;
        }
        saraycore$gamePaused = paused;
        li.cil.oc.client.audio.AudioSession self = (li.cil.oc.client.audio.AudioSession) (Object) this;
        if (paused) {
            self.pause();
            ci.cancel();
        } else {
            self.resume();
        }
    }

    @Redirect(
            method = "append",
            at = @At(value = "INVOKE",
                    target = "Lli/cil/oc/client/audio/AudioSession;isPlayCalled()Z"),
            require = 0,
            remap = false)
    private boolean saraycore$forceNotPlayedInvoke(li.cil.oc.client.audio.AudioSession self) {
        saraycore$logOnce();
        return false;
    }

    @Redirect(
            method = "append",
            at = @At(value = "FIELD",
                    target = "Lli/cil/oc/client/audio/AudioSession;isPlayCalled:Z",
                    opcode = Opcodes.GETFIELD),
            require = 0,
            remap = false)
    private boolean saraycore$forceNotPlayedField(li.cil.oc.client.audio.AudioSession self) {
        saraycore$logOnce();
        return false;
    }

    @Unique
    private static void saraycore$logOnce() {
        if (!saraycore$loggedAudioRedirect) {
            saraycore$loggedAudioRedirect = true;
            SarayCore.LOGGER.info("[SarayCore] MixinAudioSession active: append() accepts streaming chunks after play()");
        }
    }
}
