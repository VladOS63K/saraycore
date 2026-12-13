package org.raspizdai.saraycore.oc.mixin;

import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.oc.component.InternetCardTier4;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Future;

/**
 * Re-implements {@code HTTPRequest.read} to block until data is available,
 * restoring OpenComputers 1.12.2 synchronous behavior so that Lua loops
 * without {@code os.sleep} (notably Comptronics' {@code tape.lua}
 * {@code repeat ... tape.write(file:read(2048)) until not bytes}) can stream
 * a whole file onto a tape instead of aborting after the first 2048-byte
 * chunk.
 *
 * <p>OC 1.21.1's {@code read} drains a queue that an <em>async</em>
 * {@code readMore} task fills on a thread pool; when the queue is empty
 * {@code read} triggers {@code readMore} but returns {@code 0} bytes
 * immediately. A tight Lua read loop then spins on empty results and is
 * killed by "too long without yielding" after the very first queued chunk.
 * This injection keeps {@code readMore} async but, after triggering it,
 * <b>blocks on {@code reader.get()}</b> so {@code read} only returns once
 * the chunk has actually been read into the queue. Blocking in Java does
 * not advance the Lua instruction counter, so the yield budget is not
 * consumed while waiting on the network.</p>
 *
 * <p>This must be an {@code @Inject} into {@code HEAD} rather than an
 * {@code @Overwrite}: Mixin's overwrite path drops the target method and adds
 * the mixin's method in its place, taking the target's annotations with it.
 * OC exposes a component's Lua API purely from the {@code @Callback}
 * annotations on its methods, so an {@code @Overwrite} of {@code read} silently
 * removed {@code read} from the card's Lua API — {@code req.read(2048)} failed
 * with "attempt to call a nil value (field 'read')" while the untouched
 * {@code finishConnect}/{@code response} kept working. Injecting at the head
 * and cancelling leaves the annotated original in place and only swaps the
 * body's behaviour.</p>
 *
 * <p>Also folds in the Tier-4 internet-card read-buffer boost (3x
 * {@code maxReadBuffer}), previously done via {@code @ModifyArg} on this
 * same method in {@link MixinInternetCardRead} — which is now narrowed to
 * {@code TCPSocket} only to avoid an {@code @Inject}/{@code @ModifyArg}
 * conflict on {@code read}.</p>
 *
 * <p>Field/method access uses {@code @Shadow} for the structural private
 * methods ({@code checkResponse}, {@code readMore}, {@code reader},
 * {@code eof}) and reflection for the queue accessor (its name contains
 * Scala {@code $} mangling and could shift between dev builds). All
 * reflection is cached per instance and falls back gracefully.</p>
 */
@Mixin(targets = "li.cil.oc.server.component.InternetCard$HTTPRequest", remap = false)
public abstract class MixinHTTPRequestRead {

    @Shadow
    abstract boolean checkResponse();

    @Shadow
    abstract void readMore();

    @Shadow
    abstract Future<?> reader();

    @Shadow
    abstract boolean eof();

    @Unique
    private Boolean saraycore$isT4Card;

    @Unique
    private static boolean saraycore$loggedInjection;

    @Unique
    private ConcurrentLinkedQueue<Object> saraycore$queue() {
        try {
            Field f = saraycore$queueField;
            if (f == null) {
                // The queue field name is Scala-mangled (li$cil$oc$...$$queue)
                // and may shift between dev builds. Locate it by type instead.
                Class<?> c = this.getClass();
                while (c != null) {
                    for (Field candidate : c.getDeclaredFields()) {
                        if (candidate.getType() == ConcurrentLinkedQueue.class) {
                            candidate.setAccessible(true);
                            saraycore$queueField = candidate;
                            break;
                        }
                    }
                    if (saraycore$queueField != null) break;
                    c = c.getSuperclass();
                }
                if (saraycore$queueField == null) {
                    throw new IllegalStateException("ConcurrentLinkedQueue field not found on " + this.getClass());
                }
                f = saraycore$queueField;
            }
            @SuppressWarnings("unchecked")
            ConcurrentLinkedQueue<Object> q = (ConcurrentLinkedQueue<Object>) f.get(this);
            return q;
        } catch (Exception e) {
            throw new RuntimeException("[SarayCore] failed to access HTTPRequest queue", e);
        }
    }

    @Unique
    private static Field saraycore$queueField;

    @Inject(method = "read", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$read(li.cil.oc.api.machine.Context context, li.cil.oc.api.machine.Arguments args,
            CallbackInfoReturnable<Object[]> cir) {
        int maxReadBuffer = li.cil.oc.Settings.get().maxReadBuffer();
        int requested = args.optInteger(0, Integer.MAX_VALUE);
        int n = Math.min(maxReadBuffer, Math.max(0, requested));

        Boolean isT4 = saraycore$isT4Card;
        if (isT4 == null) {
            isT4 = saraycore$detectTier4Card();
            saraycore$isT4Card = isT4;
            if (!saraycore$loggedInjection) {
                saraycore$loggedInjection = true;
                SarayCore.LOGGER.info(
                        "[SarayCore] MixinHTTPRequestRead @Inject active; T4 detected={}, maxReadBuffer {} -> {}",
                        isT4, n, isT4 ? n * 3 : n);
            }
        }
        if (isT4) {
            n = Math.min(maxReadBuffer * 3, Math.max(0, requested));
        }

        if (!checkResponse()) {
            cir.setReturnValue(new Object[]{new byte[0]});
            return;
        }

        ConcurrentLinkedQueue<Object> queue = saraycore$queue();
        if (eof() && queue.isEmpty()) {
            // No more data: return nil (empty vararg) so Lua `until not bytes` ends.
            cir.setReturnValue(new Object[0]);
            return;
        }

        ByteBuffer buffer = ByteBuffer.allocate(n);
        int read = saraycore$drain(queue, buffer, n);

        // For a T4 card keep reading until the whole boosted buffer is full
        // (or the response ends); otherwise OC's behaviour is preserved and
        // we only wait until *some* data is available.
        int target = isT4 ? n : 1;
        while (read < target && !eof()) {
            readMore();
            Future<?> r = reader();
            if (r != null) {
                try {
                    r.get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    cir.setReturnValue(new Object[0]);
                    return;
                } catch (java.util.concurrent.ExecutionException e) {
                    // The background read failed (connection reset, timeout, ...).
                    // Rethrow so the machine reports it to Lua instead of looping
                    // forever on a reader that instantly fails every retry.
                    throw new RuntimeException("failed to read HTTP response", e.getCause());
                }
            }
            read = saraycore$drain(queue, buffer, n);
        }

        cir.setReturnValue(new Object[]{Arrays.copyOf(buffer.array(), read)});
    }

    @Unique
    private static int saraycore$drain(ConcurrentLinkedQueue<Object> queue, ByteBuffer buffer, int n) {
        int read = 0;
        while (!queue.isEmpty() && read < n) {
            Object b = queue.poll();
            if (b == null) break;
            buffer.put(((Byte) b).byteValue());
            read++;
        }
        return read;
    }

    /**
     * Detects whether this request belongs to an {@link InternetCardTier4}
     * by scanning every field for an {@code Option} holding one. Robust
     * against OC dev-builds that rename or move the {@code owner} field.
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
            if (!(boolean) isDefined.invoke(option)) return false;
            Method get = option.getClass().getMethod("get");
            return get.invoke(option) instanceof InternetCardTier4;
        } catch (Exception e) {
            return false;
        }
    }
}
