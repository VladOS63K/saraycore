package org.raspizdai.saraycore.oc.mixin;

import org.objectweb.asm.Opcodes;
import org.raspizdai.saraycore.SarayCore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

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
 */
@Mixin(value = li.cil.oc.client.audio.AudioSession.class, remap = false)
public class MixinAudioSession {

    @Unique
    private static boolean saraycore$loggedAudioRedirect;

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
