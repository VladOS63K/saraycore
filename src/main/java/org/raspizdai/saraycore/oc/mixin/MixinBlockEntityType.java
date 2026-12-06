package org.raspizdai.saraycore.oc.mixin;

import li.cil.oc.common.blockentity.BlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.raspizdai.saraycore.oc.block.MaxCase;
import org.raspizdai.saraycore.oc.block.RaidTier2;
import org.raspizdai.saraycore.oc.block.RaidTier2BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * OC's block entity types only validate OC's own blocks. SarayCore's
 * {@link MaxCase} and {@link RaidTier2} are separate blocks that need the
 * existing CASE / RAID block entity types to validate them, otherwise the
 * block entity would be rejected and the block would be dead.
 */
@Mixin(BlockEntityType.class)
public class MixinBlockEntityType {
    @Inject(method = "isValid", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$allowCustomBlocks(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        BlockEntityType<?> self = (BlockEntityType<?>) (Object) this;
        if (self == BlockEntityTypes.CASE.get() && state.getBlock() instanceof MaxCase) {
            cir.setReturnValue(true);
        }
        if (self == BlockEntityTypes.RAID.get() && state.getBlock() instanceof RaidTier2) {
            cir.setReturnValue(true);
        }
    }

    /**
     * When a chunk is reloaded, Minecraft creates block entities through
     * {@link BlockEntityType#create} using the factory that was registered for
     * the type. OC's RAID type always creates a plain {@code Raid} (3 slots)
     * and the block's {@code newBlockEntity} is only used for freshly placed
     * blocks. Without this dispatch, a RAID T2 that was placed earlier comes
     * back as a 3-slot RAID after a world reload, so
     * {@code tryCreateRaid}'s "all slots filled" check never passes and the
     * computer no longer sees a filesystem.
     */
    @Inject(method = "create", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$createRaidTier2(BlockPos pos, BlockState state,
                                            CallbackInfoReturnable<BlockEntity> cir) {
        BlockEntityType<?> self = (BlockEntityType<?>) (Object) this;
        if (self == BlockEntityTypes.RAID.get() && state.getBlock() instanceof RaidTier2) {
            cir.setReturnValue(new RaidTier2BlockEntity(pos, state));
        }
    }
}
