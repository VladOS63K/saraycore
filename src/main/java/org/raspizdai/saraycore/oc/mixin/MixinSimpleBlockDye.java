package org.raspizdai.saraycore.oc.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.raspizdai.saraycore.oc.audio.SarayCoreColored;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets players dye the audio block entities (tape drive, audio cable,
 * speaker) that SarayCore makes {@link SarayCoreColored}.
 *
 * <p>OC's {@code SimpleBlock.useItemOn} handles dye for BEs implementing
 * OC's own {@code Colored} trait (cable/screen/case). Our audio BEs implement
 * only {@link SarayCoreColored}, so OC's pattern match misses them. This HEAD
 * inject runs first: when the held stack is a vanilla {@link DyeItem} and the
 * BE is {@link SarayCoreColored}, it applies the color (white dye resets to
 * the default), consumes one dye (unless creative) and short-circuits.</p>
 */
@Mixin(value = li.cil.oc.common.block.SimpleBlock.class, remap = false)
public abstract class MixinSimpleBlockDye {

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$handleDye(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult,
            CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (stack.isEmpty()) return;
        if (!(stack.getItem() instanceof DyeItem dye)) return;
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof SarayCoreColored colored)) return;

        if (!level.isClientSide) {
            int color = dye.getDyeColor() == net.minecraft.world.item.DyeColor.WHITE
                    ? SarayCoreColored.DEFAULT_COLOR
                    : dye.getDyeColor().getTextureDiffuseColor() & 0xFFFFFF;
            if (colored.getColor() != color) {
                colored.setColor(color);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
            }
        }
        cir.setReturnValue(ItemInteractionResult.sidedSuccess(level.isClientSide));
    }
}
