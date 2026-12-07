package org.raspizdai.saraycore.oc.mixin;

import org.raspizdai.saraycore.oc.init.SarayCoreOCDataComponents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import li.cil.oc.common.blockentity.TapeData$;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Fixes the tape-drive GUI buttons appearing pressed merely because the
 * cursor hovers them. The original {@code renderBg} selected the pressed
 * texture with {@code pressed || isButtonHovered(...)}, so all four transport
 * buttons looked active on hover. Only the real transport state may select
 * the pressed texture; hover feedback is intentionally dropped because the
 * atlas only has normal and pressed variants.
 *
 * <p>{@code renderLabels} additionally restores the tape label from
 * {@link SarayCoreOCDataComponents#TAPE_LABEL} before OC reads it: OC keeps the
 * label in {@code minecraft:custom_data}, which vanilla never syncs, so the
 * client-side stack that the window title is built from arrives without it and
 * the drive showed "Unnamed Tape" until the chunk was reloaded.</p>
 */
@Mixin(value = li.cil.oc.client.gui.TapeDrive.class, remap = false)
public class MixinTapeDriveGui {
    @Redirect(
            method = "renderBg",
            at = @At(
                    value = "INVOKE",
                    target = "Lli/cil/oc/client/gui/TapeDrive;isButtonHovered(III)Z"),
            remap = false)
    private boolean saraycore$ignoreHoverForPressedTexture(
            li.cil.oc.client.gui.TapeDrive self, int button, int mouseX, int mouseY) {
        return false;
    }

    /**
     * Feeds the network-synced label back into the stack the GUI renders, in
     * place, so OC's own title/truncation logic (and the tape tooltip, which
     * reads the same stack) keeps working unchanged.
     */
    @Redirect(
            method = "renderLabels",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/Container;getItem(I)Lnet/minecraft/world/item/ItemStack;"),
            remap = false)
    private ItemStack saraycore$restoreLabel(Container container, int slot) {
        ItemStack stack = container.getItem(slot);
        String label = SarayCoreOCDataComponents.tapeLabel(stack);
        if (label.isEmpty()) {
            return stack;
        }
        String key = TapeData$.MODULE$.Label();
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!label.equals(tag.getString(key))) {
            tag.putString(key, label);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return stack;
    }
}
