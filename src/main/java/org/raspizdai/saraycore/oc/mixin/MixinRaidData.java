package org.raspizdai.saraycore.oc.mixin;

import li.cil.oc.common.datacomponents.OCComponents;
import li.cil.oc.common.item.data.RaidData;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.component.DataComponentType;
import net.neoforged.neoforge.common.MutableDataComponentHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fixes RAID disks being lost when a RAID is broken (most visible in
 * creative, where the block is dropped explicitly).
 *
 * <p>In this OpenComputers port {@code RaidData.saveData} writes the disk list
 * to {@code OCComponents.CONTENTS}, but {@code RaidData.loadData} reads it back
 * from {@code OCComponents.COMPONENTS}. The two component types are distinct,
 * so every loaded {@code RaidData} is empty: the dropped RAID loses its HDDs,
 * the extended tooltip lists nothing, and replacing the block restores no
 * disks. This affects both OC's normal RAID and SarayCore's RAID T2 (which
 * inherits the same drop/place logic).</p>
 *
 * <p>We keep OC's {@code CONTENTS} as the canonical location and mirror it to
 * {@code COMPONENTS} after saving so the existing loader finds it. On load we
 * also repair already-dropped items that only carry {@code CONTENTS}.</p>
 */
@Mixin(value = RaidData.class, remap = false)
public class MixinRaidData {

    /**
     * After {@code saveData} has written {@code CONTENTS} (and {@code LABEL}),
     * copy the disk list to {@code COMPONENTS} so {@code loadData} can read it.
     */
    @Inject(method = "saveData", at = @At("TAIL"), remap = false)
    private void saraycore$mirrorContentsToComponents(MutableDataComponentHolder holder, CallbackInfo ci) {
        DataComponentType contentsType = OCComponents.CONTENTS().get();
        DataComponentType componentsType = OCComponents.COMPONENTS().get();

        Object contents = holder.get(contentsType);
        if (contents != null) {
            holder.set(componentsType, contents);
        } else {
            holder.remove(componentsType);
        }
    }

    /**
     * Repairs RAIDs that were dropped by older builds: they have
     * {@code CONTENTS} but no {@code COMPONENTS}. Copy it over right before the
     * original {@code loadData} reads {@code COMPONENTS}.
     */
    @Inject(method = "loadData", at = @At("HEAD"), remap = false)
    private void saraycore$restoreContentsIntoComponents(DataComponentHolder holder, CallbackInfo ci) {
        if (!(holder instanceof MutableDataComponentHolder mutable)) {
            return;
        }
        DataComponentType componentsType = OCComponents.COMPONENTS().get();
        DataComponentType contentsType = OCComponents.CONTENTS().get();

        if (mutable.get(componentsType) == null) {
            Object contents = mutable.get(contentsType);
            if (contents != null) {
                mutable.set(componentsType, contents);
            }
        }
    }
}
