package org.raspizdai.saraycore.oc.mixin;

import li.cil.oc.common.blockentity.Case;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.raspizdai.saraycore.oc.block.MaxCase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin for OC's {@code blockentity.Case} to support {@link MaxCase}.
 *
 * <p>With tier&nbsp;5 (Tier.Six), {@code isCreative} (tier == Tier.Five) is
 * naturally {@code false} — the isCreative mixin below is kept as a safety
 * net. The main purpose of this mixin is to provide
 * {@code energyThroughput}: OC's {@code Settings.caseRate} array only has 5
 * entries (indices 0-4), so accessing index&nbsp;5 would throw
 * {@code ArrayIndexOutOfBoundsException}. We short-circuit the method for
 * MaxCase blocks, returning a high throughput value.</p>
 */
@Mixin(value = Case.class, remap = false)
public class MixinCase {
    @Inject(method = "isCreative", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$isCreative(CallbackInfoReturnable<Boolean> cir) {
        BlockState state = ((BlockEntity) (Object) this).getBlockState();
        if (state.getBlock() instanceof MaxCase) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "energyThroughput", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$maxCaseEnergyThroughput(CallbackInfoReturnable<Double> cir) {
        BlockState state = ((BlockEntity) (Object) this).getBlockState();
        if (state.getBlock() instanceof MaxCase) {
            // Settings.caseRate only has 5 entries (indices 0-4); tier 5 would
            // IOOBE. Provide a high throughput so the case can draw plenty of
            // power from the network — but it still has to be supplied.
            cir.setReturnValue(9001.0);
        }
    }
}
