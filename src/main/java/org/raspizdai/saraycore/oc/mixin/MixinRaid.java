package org.raspizdai.saraycore.oc.mixin;

import li.cil.oc.common.blockentity.Raid;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.raspizdai.saraycore.oc.block.RaidTier2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin for OC's {@code blockentity.Raid} to support {@link RaidTier2}.
 *
 * <p>Changes {@code getContainerSize} from 3 to 6 when the block is a
 * {@link RaidTier2}. The actual menu is opened by
 * {@link RaidTier2#openGui}, which creates a {@code RaidTier2Menu} directly —
 * so we no longer need to mixin {@code createMenu} (which has a covariant
 * return type + synthetic bridge, making injection ambiguous).</p>
 */
@Mixin(value = Raid.class, remap = false)
public class MixinRaid {

    @Inject(method = "getContainerSize", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$getContainerSize6(CallbackInfoReturnable<Integer> cir) {
        if (((BlockEntity) (Object) this).getBlockState().getBlock() instanceof RaidTier2) {
            cir.setReturnValue(6);
        }
    }
}
