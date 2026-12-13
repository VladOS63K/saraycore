package org.raspizdai.saraycore.oc.mixin;

import li.cil.oc.common.InventorySlots.InventorySlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends OC's {@code InventorySlots.computer} array with a sixth entry
 * (index&nbsp;5, corresponding to {@code Tier.Six == 5}) used by
 * {@link org.raspizdai.saraycore.oc.block.MaxCase}.
 *
 * <p>Instead of rebuilding the whole array (which risked drifting from OC's
 * real layouts for tiers 0-4), the original array is taken at {@code RETURN}
 * and copied into a one-entry-longer array. Everything OC already provides
 * stays byte-for-byte identical; only the Max Case layout is appended.</p>
 *
 * <p>The Max Case layout mirrors the creative/tier-4 layout (10 slots:
 * 3&nbsp;Card, 2&nbsp;Memory, 2&nbsp;HDD, 1&nbsp;Floppy, 1&nbsp;CPU,
 * 1&nbsp;EEPROM) but every slot's tier is set to {@code 1000}, so components
 * up to tier&nbsp;1000 can be installed.</p>
 *
 * <p>The target is the Scala singleton {@code InventorySlots$} (accessed via
 * string target since Java cannot import a class with a trailing {@code $}).</p>
 */
@Mixin(targets = "li.cil.oc.common.InventorySlots$", remap = false)
public class MixinInventorySlots {

    @Unique
    private static InventorySlot[][] saraycore$extendedComputer;

    @Inject(method = "computer", at = @At("RETURN"), cancellable = true, remap = false)
    private void saraycore$extendComputer(CallbackInfoReturnable<InventorySlot[][]> cir) {
        InventorySlot[][] original = cir.getReturnValue();
        if (original == null || original.length > 5) {
            return;
        }
        if (saraycore$extendedComputer == null) {
            InventorySlot[][] extended = new InventorySlot[6][];
            System.arraycopy(original, 0, extended, 0, original.length);
            // Tier 6 / Max (10 slots, tier 1000 — accepts everything)
            extended[5] = new InventorySlot[]{
                    new InventorySlot("card", 1000),
                    new InventorySlot("card", 1000),
                    new InventorySlot("card", 1000),
                    new InventorySlot("memory", 1000),
                    new InventorySlot("memory", 1000),
                    new InventorySlot("hdd", 1000),
                    new InventorySlot("hdd", 1000),
                    new InventorySlot("floppy", 1000),
                    new InventorySlot("cpu", 1000),
                    new InventorySlot("eeprom", 1000),
            };
            saraycore$extendedComputer = extended;
        }
        cir.setReturnValue(saraycore$extendedComputer);
    }
}
