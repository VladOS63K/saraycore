package org.raspizdai.saraycore.oc.gametest;

import li.cil.oc.common.InventorySlots;
import li.cil.oc.common.blockentity.AudioCable;
import org.raspizdai.saraycore.oc.audio.SarayCoreColored;
import org.raspizdai.saraycore.oc.init.SarayCoreOCBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Headless verification of the two OpenComputers integration fixes that are
 * easy to break silently:
 *
 * <ul>
 *   <li>the Max Case must have a real inventory layout (tier 6 / index 5) and
 *       report ten slots instead of OC's {@code 0} for out-of-range tiers;</li>
 *   <li>the audio cable's dye colour must persist and survive a client sync —
 *       {@code AudioCable} extends vanilla {@code BlockEntity} without
 *       declaring the persistence methods, so SarayCore's mixin has to add
 *       them rather than inject into inherited ones.</li>
 * </ul>
 */
@GameTestHolder("saraycore")
public class AudioCaseGameTest {

    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 40, batch = "audiocase")
    public static void maxCaseHasTenSlots(GameTestHelper helper) {
        var layouts = InventorySlots.computer();
        if (layouts.length != 6) {
            helper.fail("InventorySlots.computer() has " + layouts.length + " tiers, expected 6");
            return;
        }
        if (layouts[5] == null || layouts[5].length != 10) {
            helper.fail("Max Case layout has "
                    + (layouts[5] == null ? "no" : layouts[5].length) + " slots, expected 10");
            return;
        }

        var state = SarayCoreOCBlocks.MAX_CASE.get().defaultBlockState();
        var be = new li.cil.oc.common.blockentity.Case(BlockPos.ZERO, state, 5);
        if (be.getContainerSize() != 10) {
            helper.fail("Max Case reports " + be.getContainerSize() + " slots, expected 10");
            return;
        }
        helper.succeed();
    }

    /** The audio cable's colour round-trips through save/load/update-tag. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 40, batch = "audiocase")
    public static void audioCableColorPersistsAndSyncs(GameTestHelper helper) {
        var state = li.cil.oc.common.init.OCBlocks.AudioCable().get().defaultBlockState();
        var cable = new AudioCable(BlockPos.ZERO, state);
        if (!(cable instanceof SarayCoreColored colored)) {
            helper.fail("AudioCable does not implement SarayCoreColored");
            return;
        }
        int color = 0x12AB34;
        colored.setColor(color);

        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag tag = cable.getUpdateTag(registries);
        if (tag.getInt("saraycore_color") != color) {
            helper.fail("update tag does not carry the colour: " + tag);
            return;
        }

        var copy = new AudioCable(BlockPos.ZERO, state);
        copy.loadWithComponents(tag, registries);
        if (((SarayCoreColored) copy).getColor() != color) {
            helper.fail("colour did not survive load: " + ((SarayCoreColored) copy).getColor());
            return;
        }
        helper.succeed();
    }
}
