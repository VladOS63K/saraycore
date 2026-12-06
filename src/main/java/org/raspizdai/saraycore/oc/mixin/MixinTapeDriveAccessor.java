package org.raspizdai.saraycore.oc.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import li.cil.oc.common.blockentity.TapeDrive;
import li.cil.oc.internal.scalalib.Option;
import net.minecraft.world.item.ItemStack;

/** Accessor for the private tape lookup helpers used by the streaming mixin. */
@Mixin(value = TapeDrive.class, remap = false)
public interface MixinTapeDriveAccessor {
    @Invoker("tape")
    Option<ItemStack> saraycore$tape();

    @Invoker("data")
    byte[] saraycore$data(ItemStack stack);

    @Invoker("playTape")
    boolean saraycore$playTape();

    @Invoker("stopTape")
    void saraycore$stopTape();
}
