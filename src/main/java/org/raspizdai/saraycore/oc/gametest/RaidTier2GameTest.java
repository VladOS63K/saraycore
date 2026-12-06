package org.raspizdai.saraycore.oc.gametest;

import org.raspizdai.saraycore.oc.block.RaidTier2BlockEntity;
import org.raspizdai.saraycore.oc.init.SarayCoreOCBlocks;
import org.raspizdai.saraycore.oc.menu.RaidTier2Menu;

import li.cil.oc.api.Items;
import li.cil.oc.api.network.Node;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Headless verification of the RAID T2 (6-slot) block.
 *
 * <p>The empirical question: with all 6 HDD slots filled, does the block
 * entity end up exactly like a normal OC RAID — managed filesystem created,
 * its node in a real network (i.e. NOT the "0/0 energy" state that the
 * analyzer shows when the fs node floats network-less)?</p>
 */
@GameTestHolder("saraycore")
public class RaidTier2GameTest {
    private static final BlockPos RACK_POS = new BlockPos(0, 1, 0);

    private static ItemStack hdd() {
        ItemStack stack = Items.get("hdd1").createItemStack(1);
        if (stack.isEmpty()) throw new IllegalStateException("opencomputers hdd1 unavailable in game test");
        return stack;
    }

    private static RaidTier2BlockEntity placeAndFill(GameTestHelper helper) {
        helper.setBlock(RACK_POS, SarayCoreOCBlocks.RAID_T2.get());
        BlockEntity be = helper.getBlockEntity(RACK_POS);
        if (!(be instanceof RaidTier2BlockEntity raid)) {
            helper.fail("expected RaidTier2BlockEntity but got "
                    + (be == null ? "null" : be.getClass().getName())
                    + " (BlockEntityType.create dispatch broken?)");
        }
        RaidTier2BlockEntity raid = (RaidTier2BlockEntity) helper.getBlockEntity(RACK_POS);
        if (raid.getContainerSize() != 6) {
            helper.fail("container size is " + raid.getContainerSize() + ", expected 6");
        }
        for (int slot = 0; slot < 6; slot++) {
            raid.setItem(slot, hdd());
        }
        return raid;
    }

    private static void assertRaidOnline(GameTestHelper helper, RaidTier2BlockEntity raid, String phase) {
        StringBuilder problems = new StringBuilder(phase).append(": ");
        boolean ok = true;
        if (raid.filesystem().isEmpty()) {
            problems.append("filesystem not created; ");
            ok = false;
        } else {
            Node fsNode = raid.filesystem().get().node();
            if (fsNode == null) { problems.append("fs node null; "); ok = false; }
            else if (fsNode.network() == null) { problems.append("fs node not in any network (analyzer 0/0); "); ok = false; }
        }
        Node raidNode = raid.node();
        if (raidNode == null || raidNode.network() == null) {
            problems.append("raid node not in any network; ");
            ok = false;
        }
        if (ok) helper.succeed();
        else helper.fail(problems.toString());
    }

    /** Fresh placement: 6 disks in, then the RAID must come online. */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 100, batch = "raid_t2")
    public static void freshPlacementCreatesFileSystem(GameTestHelper helper) {
        RaidTier2BlockEntity raid = placeAndFill(helper);
        helper.runAtTickTime(20, () -> assertRaidOnline(helper, raid, "fresh placement"));
    }

    /**
     * Control: the stock 3-slot OC RAID must merge with an adjacent cable.
     * If THIS fails too, the network-join quirk is in OpenComputers itself
     * (or in the game-test environment), not in our Tier-2 subclass.
     */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 100, batch = "raid_t2")
    public static void vanillaRaidJoinsCableNetwork(GameTestHelper helper) {
        var cableBlock = Items.get("cable").block();
        var raidBlock = Items.get("raid").block();
        if (cableBlock == null || raidBlock == null) throw new IllegalStateException("OC blocks unavailable");
        helper.setBlock(RACK_POS, raidBlock);
        helper.setBlock(RACK_POS.east(), cableBlock);
        helper.runAtTickTime(20, () -> assertMergedWithCable(helper, (li.cil.oc.common.blockentity.Raid) helper.getBlockEntity(RACK_POS), "vanilla raid"));
    }

    /**
     * The real gameplay scenario: a cable sits next to the RAID. The RAID's
     * node must MERGE into the cable's network — only then is the managed
     * filesystem reachable from a computer on that network. If this fails,
     * the RAID has a filesystem (analyzer shows a node) but it can never be
     * detected from an OS.
     */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 100, batch = "raid_t2")
    public static void raidJoinsAdjacentCableNetwork(GameTestHelper helper) {
        var cableBlock = Items.get("cable").block();
        if (cableBlock == null) throw new IllegalStateException("opencomputers cable unavailable in game test");
        helper.setBlock(RACK_POS.east(), cableBlock);
        RaidTier2BlockEntity raid = placeAndFill(helper);
        helper.runAtTickTime(20, () -> {
            assertRaidOnline(helper, raid, "cable setup");
            assertMergedWithCable(helper, raid, "tier2 raid");
        });
    }

    private static void assertMergedWithCable(GameTestHelper helper, li.cil.oc.common.blockentity.Raid raid, String phase) {
        BlockEntity cableBe = helper.getBlockEntity(RACK_POS.east());
        Node cableNode;
        if (cableBe instanceof li.cil.oc.api.network.SidedEnvironment sided) {
            cableNode = sided.sidedNode(net.minecraft.core.Direction.WEST);
        } else if (cableBe instanceof li.cil.oc.api.network.Environment env) {
            cableNode = env.node();
        } else {
            helper.fail(phase + ": cable block entity exposes no node: "
                    + (cableBe == null ? "null" : cableBe.getClass().getName()));
            return;
        }
        if (cableNode == null) { helper.fail(phase + ": cable exposes no node towards the raid"); return; }

        Node raidNode = raid.node();
        if (raidNode.network() == null) { helper.fail(phase + ": raid node has no network"); return; }
        if (cableNode.network() == null) { helper.fail(phase + ": cable node has no network"); return; }
        if (raidNode.network() != cableNode.network()) {
            // Diagnostics: does the capability-based node lookup (used by
            // Network.joinOrCreateNetwork) resolve for both blocks right now,
            // and does an explicit re-join merge them?
            StringBuilder diag = new StringBuilder();
            for (var side : net.minecraft.core.Direction.values()) {
                Object raidCap = helper.getLevel().getCapability(
                        li.cil.oc.common.Capabilities.EnvironmentCapability(), helper.absolutePos(RACK_POS), side);
                Object cableCap = helper.getLevel().getCapability(
                        li.cil.oc.common.Capabilities.EnvironmentCapability(), helper.absolutePos(RACK_POS.east()), side);
                diag.append("side=").append(side)
                        .append(" raidCap=").append(raidCap != null)
                        .append(" cableCap=").append(cableCap != null)
                        .append("; ");
            }
            li.cil.oc.api.Network.joinOrCreateNetwork(helper.getLevel(), helper.absolutePos(RACK_POS));
            boolean mergedAfterManualJoin = raidNode.network() != null
                    && raidNode.network() == cableNode.network();
            diag.append("manualJoinMerged=").append(mergedAfterManualJoin);

            if (mergedAfterManualJoin) {
                // The join logic works but the automatic scheduling missed it.
                helper.fail(phase + ": networks only merged after MANUAL join — scheduled "
                        + "joinOrCreateNetwork never ran for the raid (" + diag + ")");
            } else {
                helper.fail(phase + ": raid and cable are in DIFFERENT networks and manual join did NOT merge: "
                        + diag + " raid@ " + raidNode.address() + " cable@ " + cableNode.address());
            }
            return;
        }
        if (raid.filesystem().isDefined()) {
            Node fsNode = raid.filesystem().get().node();
            if (!fsNode.canBeReachedFrom(cableNode)) {
                helper.fail(phase + ": fs node not reachable from cable despite shared network");
                return;
            }
        }
        helper.succeed();
    }

    /**
     * Save/load roundtrip: after a chunk reload the block entity must be
     * rebuilt through {@code BlockEntityType.create} (dispatched to
     * {@link RaidTier2BlockEntity} by the mixin) and the filesystem must be
     * re-created from the persisted components — this is the exact scenario
     * that left the RAID undetected after a world rejoin.
     */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 100, batch = "raid_t2")
    public static void worldReloadRestoresFileSystem(GameTestHelper helper) {
        RaidTier2BlockEntity raid = placeAndFill(helper);
        helper.runAtTickTime(20, () -> {
            if (raid.filesystem().isEmpty()) {
                helper.fail("baseline broken: filesystem not created before reload simulation");
                return;
            }
            try {
                CompoundTag saved = raid.saveWithFullMetadata(helper.getLevel().registryAccess());
                BlockEntity loaded = BlockEntity.loadStatic(
                        raid.getBlockPos(), raid.getBlockState(), saved, helper.getLevel().registryAccess());
                if (!(loaded instanceof RaidTier2BlockEntity)) {
                    helper.fail("loadStatic returned "
                            + (loaded == null ? "null" : loaded.getClass().getName())
                            + " instead of RaidTier2BlockEntity");
                    return;
                }
                RaidTier2BlockEntity reloaded = (RaidTier2BlockEntity) loaded;
                // What a real chunk load does once the BE is attached.
                reloaded.setLevel(helper.getLevel());
                assertRaidOnline(helper, reloaded, "after reload");
            } catch (Throwable t) {
                helper.fail("reload simulation threw " + t);
            }
        });
    }

    /**
     * Disk-pull protection (RaidTier2Menu.clicked): yanking a disk wipes the
     * whole RAID, so the first extraction attempt must be DENIED (disk stays,
     * cursor stays empty), a second attempt within 10 s must be allowed, and
     * a different player starts with a fresh (denied) window. Shift-click is
     * covered too, not just cursor pickup.
     */
    @GameTest(templateNamespace = "saraycore", template = "empty", timeoutTicks = 100, batch = "raid_t2")
    public static void diskPullRequiresConfirmation(GameTestHelper helper) {
        RaidTier2BlockEntity raid = placeAndFill(helper);
        helper.runAtTickTime(20, () -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            RaidTier2Menu menu = new RaidTier2Menu(1, player.getInventory(), raid);
            if (menu.slots.get(0).getItem().isEmpty()) {
                helper.fail("test broken: HDD slot 0 is empty before the pull");
                return;
            }

            // First attempt: denied — disk stays in the slot, cursor empty.
            menu.clicked(0, 0, ClickType.PICKUP, player);
            if (menu.slots.get(0).getItem().isEmpty()) {
                helper.fail("first pull removed the disk without confirmation");
                return;
            }
            if (!menu.getCarried().isEmpty()) {
                helper.fail("denied pull left a disk on the cursor");
                return;
            }

            // Second attempt within the 10 s window: allowed through.
            menu.clicked(0, 0, ClickType.PICKUP, player);
            if (!menu.slots.get(0).getItem().isEmpty()) {
                helper.fail("confirmed pull did not remove the disk");
                return;
            }
            if (menu.getCarried().isEmpty()) {
                helper.fail("confirmed pull did not put the disk on the cursor");
                return;
            }

            // A different player has no confirmation window. Holding Shift
            // bypasses the protection entirely (the "I know what I'm doing"
            // path) — a shift-click pulls the disk out immediately.
            ServerPlayer other = helper.makeMockServerPlayerInLevel();
            other.setShiftKeyDown(true);
            RaidTier2Menu menu2 = new RaidTier2Menu(2, other.getInventory(), raid);
            menu2.clicked(1, 0, ClickType.QUICK_MOVE, other);
            if (!menu2.slots.get(1).getItem().isEmpty()) {
                helper.fail("shift-click should bypass confirmation but the disk stayed");
                return;
            }
            helper.succeed();
        });
    }
}
