package org.raspizdai.saraycore.oc.mixin;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import li.cil.oc.common.init.OCItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Removes the audio card from every item catalogue (OC's creative tab, JEI and
 * EMI). It stays registered so existing worlds and item stacks keep loading,
 * but it is no longer obtainable through normal browsing.
 */
@Mixin(targets = "li.cil.oc.common.ContentVisibility$", remap = false)
public class MixinContentVisibility {
    @Inject(method = "isHidden(Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$hideAudioCardStack(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack != null && !stack.isEmpty() && stack.getItem() == OCItems.AudioCardTier1().get()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "isHidden(Lnet/minecraft/world/item/Item;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$hideAudioCardItem(Item item, CallbackInfoReturnable<Boolean> cir) {
        if (item == OCItems.AudioCardTier1().get()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "hiddenItems", at = @At("RETURN"), cancellable = true, remap = false)
    private void saraycore$addAudioCardToHiddenItems(CallbackInfoReturnable<Set<Item>> cir) {
        Set<Item> hidden = new HashSet<>(cir.getReturnValue());
        hidden.add(OCItems.AudioCardTier1().get());
        cir.setReturnValue(Collections.unmodifiableSet(hidden));
    }
}
