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
 * <p>The custom layout mirrors the creative/tier-4 layout (10 slots: 3&nbsp;Card,
 * 2&nbsp;Memory, 2&nbsp;HDD, 1&nbsp;Floppy, 1&nbsp;CPU, 1&nbsp;EEPROM) but every
 * slot's tier is set to {@code 1000}, so components up to tier&nbsp;1000 can be
 * installed.</p>
 *
 * <p>This single mixin makes every code path in OC that calls
 * {@code InventorySlots.computer(tier)} work for tier&nbsp;5 — including
 * {@code blockentity.Case.getContainerSize}, {@code canPlaceItem},
 * {@code onItemAdded}, {@code onItemRemoved}, and the {@code menu.Case}
 * constructor.</p>
 *
 * <p>Uses a plain {@code @Inject(HEAD, cancellable)} instead of MixinExtras'
 * {@code @ModifyReturnValue} so it works even if the mixin annotation
 * processor doesn't generate MixinExtras metadata.</p>
 *
 * <p>The target is the Scala singleton {@code InventorySlots$} (accessed via
 * string target since Java cannot import a class with a trailing {@code $}).</p>
 */
@Mixin(targets = "li.cil.oc.common.InventorySlots$", remap = false)
public class MixinInventorySlots {

    @Unique
    private static InventorySlot[][] saraycore$extendedComputer;

    @Inject(method = "computer", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$extendComputer(CallbackInfoReturnable<InventorySlot[][]> cir) {
        if (saraycore$extendedComputer != null) {
            cir.setReturnValue(saraycore$extendedComputer);
            return;
        }
        // Build the extended array lazily on first access. We can't see the
        // original return value at HEAD, so we reconstruct the full 6-entry
        // array with OC's canonical layouts for indices 0..4 and our Max Case
        // layout at index 5. This avoids needing MixinExtras' @ModifyReturnValue.
        cir.setReturnValue(saraycore$buildExtended());
    }

    @Unique
    private InventorySlot[][] saraycore$buildExtended() {
        // Rebuild the full 6-entry array. Indices 0..4 mirror OC's canonical
        // computer layouts (Tier.One..Tier.Four). Index 5 is the Max Case
        // layout (10 slots, tier 1000 each). This avoids needing to read the
        // original return value (which would require MixinExtras).
        InventorySlot[][] extended = new InventorySlot[6][];
        // Tier 1 (7 slots)
        extended[0] = new InventorySlot[]{
                new InventorySlot("card", 0),
                new InventorySlot("card", 0),
                new InventorySlot("memory", 0),
                new InventorySlot("hdd", 0),
                new InventorySlot("cpu", 0),
                new InventorySlot("memory", 0),
                new InventorySlot("eeprom", Integer.MAX_VALUE),
        };
        // Tier 2 (8 slots)
        extended[1] = new InventorySlot[]{
                new InventorySlot("card", 1),
                new InventorySlot("card", 0),
                new InventorySlot("memory", 1),
                new InventorySlot("memory", 1),
                new InventorySlot("hdd", 1),
                new InventorySlot("hdd", 0),
                new InventorySlot("cpu", 1),
                new InventorySlot("eeprom", Integer.MAX_VALUE),
        };
        // Tier 3 (10 slots)
        extended[2] = new InventorySlot[]{
                new InventorySlot("card", 2),
                new InventorySlot("card", 1),
                new InventorySlot("card", 1),
                new InventorySlot("memory", 2),
                new InventorySlot("memory", 2),
                new InventorySlot("hdd", 2),
                new InventorySlot("hdd", 1),
                new InventorySlot("floppy", 0),
                new InventorySlot("cpu", 2),
                new InventorySlot("eeprom", Integer.MAX_VALUE),
        };
        // Tier 4 (10 slots)
        extended[3] = new InventorySlot[]{
                new InventorySlot("card", 3),
                new InventorySlot("card", 2),
                new InventorySlot("card", 2),
                new InventorySlot("memory", 3),
                new InventorySlot("memory", 3),
                new InventorySlot("hdd", 3),
                new InventorySlot("hdd", 2),
                new InventorySlot("floppy", 0),
                new InventorySlot("cpu", 3),
                new InventorySlot("eeprom", Integer.MAX_VALUE),
        };
        // Tier 5 / Creative (10 slots)
        extended[4] = new InventorySlot[]{
                new InventorySlot("card", 3),
                new InventorySlot("card", 3),
                new InventorySlot("card", 3),
                new InventorySlot("memory", 3),
                new InventorySlot("memory", 3),
                new InventorySlot("hdd", 3),
                new InventorySlot("hdd", 3),
                new InventorySlot("floppy", 0),
                new InventorySlot("cpu", 3),
                new InventorySlot("eeprom", Integer.MAX_VALUE),
        };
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
        return extended;
    }
}
