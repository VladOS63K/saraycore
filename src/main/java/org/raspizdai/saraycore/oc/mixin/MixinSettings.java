package org.raspizdai.saraycore.oc.mixin;

import li.cil.oc.Settings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Example mixin into OpenComputers internals.
 *
 * <p>{@code Settings.rTreeMaxEntries} is normally {@code 10}. This mixin
 * raises it to {@code 20} to demonstrate the "change a value" use case.
 * OpenComputers classes are already named (Mojang mappings) in the dev
 * environment, so {@code remap = false} is used on the mixin and injector.</p>
 *
 * <p>Uses a plain {@code @Inject(HEAD, cancellable)} instead of MixinExtras'
 * {@code @ModifyReturnValue} so it works without the mixin annotation
 * processor generating MixinExtras metadata.</p>
 */
@Mixin(value = Settings.class, remap = false)
public class MixinSettings {
    @Inject(method = "rTreeMaxEntries", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$rTreeMaxEntries(CallbackInfoReturnable<Integer> cir) {
        // original == 10; return whatever you want the value to be.
        cir.setReturnValue(20);
    }
}
