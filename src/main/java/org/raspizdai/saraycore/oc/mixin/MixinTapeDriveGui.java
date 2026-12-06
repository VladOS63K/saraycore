package org.raspizdai.saraycore.oc.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Fixes the tape-drive GUI buttons appearing pressed merely because the
 * cursor hovers them. The original {@code renderBg} selected the pressed
 * texture with {@code pressed || isButtonHovered(...)}, so all four transport
 * buttons looked active on hover. Only the real transport state may select
 * the pressed texture; hover feedback is intentionally dropped because the
 * atlas only has normal and pressed variants.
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
}
