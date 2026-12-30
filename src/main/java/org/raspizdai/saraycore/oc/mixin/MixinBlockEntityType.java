package org.raspizdai.saraycore.oc.mixin;

import li.cil.oc.common.blockentity.BlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.raspizdai.saraycore.oc.block.MaxCase;
import org.raspizdai.saraycore.oc.block.RaidTier2;
import org.raspizdai.saraycore.oc.block.RaidTier2BlockEntity;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredHolder;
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
        Block block = state.getBlock();
        if (!(block instanceof MaxCase) && !(block instanceof RaidTier2)) {
            return;
        }
        BlockEntityType<?> self = (BlockEntityType<?>) (Object) this;
        if (block instanceof MaxCase && sameType(self, BlockEntityTypes.CASE)) {
            cir.setReturnValue(true);
        } else if (block instanceof RaidTier2 && sameType(self, BlockEntityTypes.RAID)) {
            cir.setReturnValue(true);
        }
    }

    /**
     * Compares against an OC holder that may not be bound yet.
     *
     * <p>Minecraft asks {@code isValid} long before the registries exist:
     * {@code BlockEntityWithoutLevelRenderer}'s static initialiser builds a
     * shulker box block entity, which validates its state. Reading the holder
     * there throws "Trying to access unbound value" and takes the client down
     * during startup, so the holder is only read once it is bound.</p>
     */
    private static boolean sameType(BlockEntityType<?> self, DeferredHolder<?, ?> holder) {
        return holder.isBound() && self == holder.get();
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
        if (!(state.getBlock() instanceof RaidTier2)) {
            return;
        }
        BlockEntityType<?> self = (BlockEntityType<?>) (Object) this;
        if (sameType(self, BlockEntityTypes.RAID)) {
            cir.setReturnValue(new RaidTier2BlockEntity(pos, state));
        }
    }
}
