package org.raspizdai.saraycore.oc.gametest;

import java.util.Arrays;

import org.raspizdai.saraycore.oc.mixin.MixinTapeDriveAccessor;

import li.cil.oc.api.Items;
import li.cil.oc.common.blockentity.TapeDrive;
import li.cil.oc.internal.scalalib.Option;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Headless verification of tape-drive playback plumbing.
 *
 * <p>The historical bug: with the audio card removed, the tape drive never
 * started streaming — the play button and the component {@code play()}
 * silently did nothing. This test drives the private {@code playTape} (the
 * method both code paths end in), asserts the streaming session starts with
 * NO players online (the drive itself is the audio output now) and that the
 * GUI-synced state follows the transitions.</p>
 */
@GameTestHolder("saraycore")
public class TapeDriveGameTest {
    private static final BlockPos DRIVE_POS = new BlockPos(0, 1, 0);

    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 100, batch = "tape")
    public static void playThenStopTransitions(GameTestHelper helper) {
        var driveBlock = Items.get("tape_drive").block();
        if (driveBlock == null) throw new IllegalStateException("OC tape drive block unavailable");
        helper.setBlock(DRIVE_POS, driveBlock);

        ItemStack tape = Items.get("tape").createItemStack(1);
        if (tape.isEmpty()) throw new IllegalStateException("OC tape item unavailable");
        // 1.5 s of 1x audio so the tape cannot reach its end while we pry.
        byte[] audio = new byte[9000];
        Arrays.fill(audio, (byte) 0x55);
        li.cil.oc.common.blockentity.TapeData$.MODULE$.save(tape, audio, "selftest");

        BlockEntity be = helper.getBlockEntity(DRIVE_POS);
        if (!(be instanceof TapeDrive drive)) {
            helper.fail("no tape drive block entity at " + DRIVE_POS);
            return;
        }
        drive.setItem(0, tape);

        helper.runAtTickTime(10, () -> {
            MixinTapeDriveAccessor accessor = (MixinTapeDriveAccessor) drive;
            Option<ItemStack> inserted = accessor.saraycore$tape();
            if (inserted == null || inserted.isEmpty()) {
                helper.fail("tape not visible to the drive");
                return;
            }
            byte[] bytes = accessor.saraycore$data(inserted.get());
            if (bytes.length != audio.length) {
                helper.fail("tape data roundtrip broken: expected " + audio.length + " bytes, got " + bytes.length);
                return;
            }

            boolean started = accessor.saraycore$playTape();
            if (!started) {
                helper.fail("playTape did not start streaming (the dead play button)");
                return;
            }
            if (drive.guiState() != 1) {
                helper.fail("gui state after play is " + drive.guiState() + ", expected 1 (playing)");
                return;
            }

            helper.runAtTickTime(20, () -> {
                if (drive.guiState() != 1) {
                    helper.fail("playback stopped early, gui state " + drive.guiState());
                    return;
                }
                accessor.saraycore$stopTape();
                if (drive.guiState() != 0) {
                    helper.fail("gui state after stop is " + drive.guiState() + ", expected 0 (stopped)");
                    return;
                }
                helper.succeed();
            });
        });
    }
}
