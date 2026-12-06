package org.raspizdai.saraycore.oc.mixin;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.raspizdai.saraycore.oc.audio.SarayCoreColored;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes the audio-cable block entity dye-paintable.
 *
 * <p>{@code AudioCable} extends vanilla {@code BlockEntity}, so we hook the
 * vanilla {@code saveAdditional} / {@code loadAdditional} (disk + update tag)
 * and {@code getUpdateTag} (RETURN, fallback) for client sync.</p>
 */
@Mixin(targets = "li.cil.oc.common.blockentity.AudioCable", remap = false)
public abstract class MixinColoredAudioCable implements SarayCoreColored {

    @Unique
    private int saraycore$color = SarayCoreColored.DEFAULT_COLOR;

    @Override
    public int getColor() {
        return saraycore$color;
    }

    @Override
    public void setColor(int color) {
        if (color != saraycore$color) {
            saraycore$color = color;
            BlockEntity self = (BlockEntity) (Object) this;
            self.setChanged();
            Level level = self.getLevel();
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendBlockUpdated(self.getBlockPos(),
                        self.getBlockState(), self.getBlockState(), 3);
            }
        }
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"), require = 0, remap = false)
    private void saraycore$saveColor(CompoundTag nbt, HolderLookup.Provider provider, CallbackInfo ci) {
        nbt.putInt("saraycore_color", saraycore$color);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"), require = 0, remap = false)
    private void saraycore$loadColor(CompoundTag nbt, HolderLookup.Provider provider, CallbackInfo ci) {
        if (nbt.contains("saraycore_color")) {
            saraycore$color = nbt.getInt("saraycore_color");
        }
    }

    @Inject(method = "getUpdateTag", at = @At("RETURN"), require = 0, remap = false)
    private void saraycore$writeColorToUpdateTag(HolderLookup.Provider provider,
                                                  CallbackInfoReturnable<CompoundTag> cir) {
        cir.getReturnValue().putInt("saraycore_color", saraycore$color);
    }
}
