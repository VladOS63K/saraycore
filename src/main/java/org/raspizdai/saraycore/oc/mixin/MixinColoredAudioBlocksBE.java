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
 * Makes the tape-drive and speaker block entities dye-paintable by
 * implementing {@link SarayCoreColored} and persisting/syncing a color value.
 *
 * <p><b>Persistence:</b> {@code @Inject} into {@code saveForServer} /
 * {@code loadForServer} (OC BaseBlockEntity) for disk save/load.</p>
 *
 * <p><b>Client sync:</b> Two layers for robustness across OC builds:
 * <ul>
 *   <li>{@code saveForClient} / {@code loadForClient} — OC's own sync path
 *       (may not match if Scala signatures drift between dev builds).</li>
 *   <li>{@code getUpdateTag} (RETURN) / {@code loadAdditional} (TAIL) —
 *       vanilla overrides that are stable across all OC versions. These
 *       act as a fallback so the color always reaches the client.</li>
 * </ul></p>
 *
 * <p>{@code setColor} calls {@code sendBlockUpdated} (flags=3) which both
 * marks the BE dirty and pushes the update packet to tracking players.</p>
 */
@Mixin(targets = {
        "li.cil.oc.common.blockentity.TapeDrive",
        "li.cil.oc.common.blockentity.Speaker"
}, remap = false)
public abstract class MixinColoredAudioBlocksBE implements SarayCoreColored {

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
                org.raspizdai.saraycore.net.SarayCorePackets.sendBlockColor(level, self.getBlockPos(), color);
            }
        }
    }

    // --- OC persistence hooks (disk) ---

    @Inject(method = "saveForServer", at = @At("TAIL"), require = 0, remap = false)
    private void saraycore$saveColorServer(CompoundTag nbt, HolderLookup.Provider provider, CallbackInfo ci) {
        nbt.putInt("saraycore_color", saraycore$color);
    }

    @Inject(method = "loadForServer", at = @At("TAIL"), require = 0, remap = false)
    private void saraycore$loadColorServer(CompoundTag nbt, HolderLookup.Provider provider, CallbackInfo ci) {
        if (nbt.contains("saraycore_color")) {
            saraycore$color = nbt.getInt("saraycore_color");
        }
    }

    // --- OC client sync hooks (may not match on all dev builds) ---

    @Inject(method = "saveForClient", at = @At("TAIL"), require = 0, remap = false)
    private void saraycore$saveColorClient(CompoundTag nbt, HolderLookup.Provider provider, CallbackInfo ci) {
        nbt.putInt("saraycore_color", saraycore$color);
    }

    @Inject(method = "loadForClient", at = @At("TAIL"), require = 0, remap = false)
    private void saraycore$loadColorClient(CompoundTag nbt, HolderLookup.Provider provider, CallbackInfo ci) {
        if (nbt.contains("saraycore_color")) {
            saraycore$color = nbt.getInt("saraycore_color");
        }
    }

    // --- Vanilla fallback hooks (stable across OC versions) ---

    @Inject(method = "getUpdateTag", at = @At("RETURN"), require = 0, remap = false)
    private void saraycore$writeColorToUpdateTag(HolderLookup.Provider provider,
                                                  CallbackInfoReturnable<CompoundTag> cir) {
        cir.getReturnValue().putInt("saraycore_color", saraycore$color);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"), require = 0, remap = false)
    private void saraycore$readColorFromLoad(CompoundTag nbt, HolderLookup.Provider provider, CallbackInfo ci) {
        if (nbt.contains("saraycore_color")) {
            saraycore$color = nbt.getInt("saraycore_color");
        }
    }
}
