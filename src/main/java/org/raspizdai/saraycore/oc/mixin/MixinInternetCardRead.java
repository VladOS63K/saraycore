package org.raspizdai.saraycore.oc.mixin;

import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.oc.component.InternetCardTier4;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Triples the read buffer (download speed) for {@link InternetCardTier4}.
 *
 * <p>OC's {@code InternetCard.TCPSocket.read} and
 * {@code InternetCard.HTTPRequest.read} both cap the number of bytes per call
 * at {@code Settings.get.maxReadBuffer} via {@code math.min(maxReadBuffer, n)}.
 * This mixin intercepts that {@code math.min} call and multiplies the
 * {@code maxReadBuffer} argument by 3 when the owning card is an
 * {@link InternetCardTier4}.</p>
 *
 * <p>The owning card is held in a {@code private var owner: Option[InternetCard]}
 * field. OC dev builds keep reshuffling the inner-class layout (dev.440 moved
 * it off the exact {@code HTTPRequest} class), and with {@code remap = false}
 * + no refMap a {@code @Shadow} hard-fails the whole mixin apply when the
 * field owner changes. Reading the field reflectively with a class-hierarchy
 * walk survives any such reshuffle — if the field can't be located we simply
 * skip the 3x boost instead of crashing the HTTP request path.</p>
 */
// NOTE: HTTPRequest is handled by MixinHTTPRequestRead, which @Overwrites
// `read` to block until data is available (1.12.2-style) and folds in the
// T4 buffer boost. An @ModifyArg here would conflict with that @Overwrite,
// so this mixin now covers TCPSocket only.
@Mixin(targets = "li.cil.oc.server.component.InternetCard$TCPSocket", remap = false)
public abstract class MixinInternetCardRead {

    @Unique
    private Boolean saraycore$isT4Card;

    @Unique
    private static boolean saraycore$logged;

    @ModifyArg(
            method = "read",
            at = @At(value = "INVOKE",
                    target = "Lli/cil/oc/internal/scalalib/math/package$;min(II)I"),
            index = 0,
            require = 0,
            remap = false
    )
    private int saraycore$tripleReadBuffer(int original) {
        Boolean isT4 = saraycore$isT4Card;
        if (isT4 == null) {
            isT4 = saraycore$detectTier4Card();
            saraycore$isT4Card = isT4;
            if (!saraycore$logged) {
                saraycore$logged = true;
                SarayCore.LOGGER.info(
                        "[SarayCore] MixinInternetCardRead active on {} (read buffer hook matched); T4 detected={}, maxReadBuffer arg {} -> {}",
                        this.getClass().getSimpleName(), isT4, original, isT4 ? original * 3 : original);
            }
        }
        if (isT4) {
            // maxReadBuffer defaults to 2048; triple it for the T4 card so a
            // single read (and the paired tape.write) moves 6144 bytes, not
            // 2048. Stays under the 8192 network-packet cap so this also
            // works when the tape drive is on a remote node.
            return original * 3;
        }
        return original;
    }

    /**
     * Detects whether this socket/request belongs to an
     * {@link InternetCardTier4} by scanning every field of the inner class
     * (and its supers) for an {@code Option} holding one. Robust against OC
     * dev-builds that rename or move the {@code owner} field — which broke
     * the previous {@code @Shadow} and name-based reflection lookups.
     * Result is cached per instance.
     */
    @Unique
    private boolean saraycore$detectTier4Card() {
        Class<?> c = this.getClass();
        while (c != null) {
            for (Field f : c.getDeclaredFields()) {
                try {
                    f.setAccessible(true);
                    Object v = f.get(this);
                    if (v != null && saraycore$isTier4Option(v)) {
                        return true;
                    }
                } catch (Exception ignored) {
                    // Not the owner field, or inaccessible — keep scanning.
                }
            }
            c = c.getSuperclass();
        }
        return false;
    }

    @Unique
    private static boolean saraycore$isTier4Option(Object option) {
        try {
            Method isDefined = option.getClass().getMethod("isDefined");
            if (!(boolean) isDefined.invoke(option)) {
                return false;
            }
            Method get = option.getClass().getMethod("get");
            return get.invoke(option) instanceof InternetCardTier4;
        } catch (Exception e) {
            return false;
        }
    }
}
