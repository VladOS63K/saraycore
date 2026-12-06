package org.raspizdai.saraycore.oc.mixin;

import li.cil.oc.common.block.Case;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin for OC's {@code block.Case} (the block, not the block entity).
 *
 * <p>OC's {@code block.Case.energyThroughput} calls
 * {@code Settings.get.caseRate(tier)}. The {@code caseRate} array only has 5
 * entries (indices 0-4), but {@link org.raspizdai.saraycore.oc.block.MaxCase}
 * uses tier&nbsp;5 (Tier.Six). This throws
 * {@code ArrayIndexOutOfBoundsException} when the game builds the creative-tab
 * search tree ({@code SessionSearchTrees} → tooltip →
 * {@code PowerAcceptor.tooltipTail} → {@code energyThroughput}).</p>
 *
 * <p>This mixin short-circuits {@code energyThroughput} for any case block
 * whose tier is {@code >= 5}, returning a high throughput value. The
 * companion {@code MixinCase} handles the block-entity side.</p>
 */
@Mixin(value = Case.class, remap = false)
public class MixinCaseBlock {

    @Shadow
    public int tier() {
        throw new AssertionError();
    }

    @Inject(method = "energyThroughput", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$maxCaseBlockEnergyThroughput(CallbackInfoReturnable<Double> cir) {
        if (tier() >= 5) {
            // Settings.caseRate only has 5 entries (indices 0-4); tier 5 would
            // IOOBE. Provide a high throughput so the case can draw plenty of
            // power from the network — but it still has to be supplied.
            cir.setReturnValue(9001.0);
        }
    }
}
