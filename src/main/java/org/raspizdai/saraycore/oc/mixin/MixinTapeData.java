package org.raspizdai.saraycore.oc.mixin;

import java.util.concurrent.ConcurrentHashMap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import li.cil.oc.common.blockentity.TapeData$;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.raspizdai.saraycore.oc.init.SarayCoreOCDataComponents;

/**
 * In-memory tape cache, ported from AudioPerf.
 *
 * <p>OpenComputers' {@code TapeData.bytes} decompresses the whole {@code .dsk}
 * file on every {@code read}, {@code write}, {@code setLabel} and playback
 * call. A script doing byte-at-a-time reads therefore re-reads a megabyte from
 * disk per call. Cache the decompressed bytes by the tape's storage UUID and
 * invalidate on save.</p>
 */
@Mixin(targets = "li.cil.oc.common.blockentity.TapeData$", remap = false)
public abstract class MixinTapeData {
    @Unique private static final ConcurrentHashMap<String, byte[]> SARAYCORE$CACHE = new ConcurrentHashMap<>();

    @Inject(method = "bytes", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$readCachedBytes(ItemStack stack, CallbackInfoReturnable<byte[]> cir) {
        String id = saraycore$storageId(stack);
        if (id != null) {
            byte[] cached = SARAYCORE$CACHE.get(id);
            if (cached != null) {
                cir.setReturnValue(cached);
            }
        }
    }

    @Inject(method = "bytes", at = @At("RETURN"), remap = false)
    private void saraycore$cacheLoadedBytes(ItemStack stack, CallbackInfoReturnable<byte[]> cir) {
        String id = saraycore$storageId(stack);
        if (id != null) {
            SARAYCORE$CACHE.put(id, cir.getReturnValue());
        }
    }

    @Inject(method = "save", at = @At("HEAD"), remap = false)
    private void saraycore$invalidateBeforeSave(ItemStack stack, byte[] bytes, String label, CallbackInfo ci) {
        String id = saraycore$storageId(stack);
        if (id != null) {
            SARAYCORE$CACHE.remove(id);
        }
    }

    @Inject(method = "save", at = @At("RETURN"), remap = false)
    private void saraycore$cacheSavedBytes(ItemStack stack, byte[] bytes, String label, CallbackInfo ci) {
        String id = saraycore$storageId(stack);
        if (id != null) {
            SARAYCORE$CACHE.put(id, bytes);
        }
        // Mirror the label into our network-synced component: OC's is stored in
        // custom data, which vanilla never sends to clients (see
        // SarayCoreOCDataComponents). Every label change goes through save().
        SarayCoreOCDataComponents.setTapeLabel(stack, label);
    }

    @Unique
    private static String saraycore$storageId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        try {
            CompoundTag tag = TapeData$.MODULE$.tag(stack);
            String key = TapeData$.MODULE$.Storage();
            return tag.contains(key) ? tag.getString(key) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
