package org.raspizdai.saraycore.oc.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.item.ItemStack;

/**
 * Disables the outdated OpenComputers audio card component.
 *
 * <p>The item is also hidden from catalogues (see {@link MixinContentVisibility});
 * this makes already-crafted cards inert instead of letting them keep the old
 * PCM API. Tape playback no longer depends on it because
 * {@link MixinTapeDrive} drives the DFPWM packet stream directly.</p>
 */
@Mixin(targets = "li.cil.oc.integration.opencomputers.DriverAudioCard$", remap = false)
public class MixinDriverAudioCard {
    @Inject(method = "worksWith(Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$disableAudioCard(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }

    @Inject(method = "worksWith(Lnet/minecraft/world/item/ItemStack;Ljava/lang/Class;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$disableHostAwareAudioCard(
            ItemStack stack, Class<?> host, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
