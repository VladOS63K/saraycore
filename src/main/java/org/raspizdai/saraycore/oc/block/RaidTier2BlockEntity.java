package org.raspizdai.saraycore.oc.block;

import li.cil.oc.api.Driver;
import li.cil.oc.api.driver.DriverItem;
import li.cil.oc.common.blockentity.Raid;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.raspizdai.saraycore.SarayCore;

/**
 * Block entity for {@link RaidTier2}.
 *
 * <p>This is a 1:1 replica of OpenComputers' normal {@code blockentity.Raid},
 * only with {@link #getContainerSize()} returning 6 instead of 3. Everything
 * else (inventory allocation, {@code presence} array, {@code tryCreateRaid},
 * filesystem creation, network join, NBT/component persistence, redstone
 * output and menu opening) is inherited unchanged from OC.</p>
 *
 * <p>Why a subclass instead of the previous {@code MixinRaid}?</p>
 * <ul>
 *   <li>OC's {@code Raid} constructor does
 *       {@code presence = Array.fill(getContainerSize)(false)} and the
 *       {@code Inventory} trait does
 *       {@code lazy val inventory = Array.fill(getContainerSize)(EMPTY)}.
 *       Both are <em>virtual</em> calls, so a real override guarantees the
 *       arrays are sized 6 on <b>both</b> sides and at <b>construction
 *       time</b>. A HEAD injector depends on the block state being readable,
 *       which is fragile.</li>
 *   <li>Because the arrays actually have length 6, {@code tryCreateRaid}'s
 *       guard {@code items.count(!_.isEmpty) == items.length} becomes exactly
 *       the normal RAID check with a length of 6 — no special casing.</li>
 *   <li>The client and server both instantiate this class through
 *       {@link RaidTier2#newBlockEntity}, so the presence packet length always
 *       matches on both sides.</li>
 * </ul>
 */
public class RaidTier2BlockEntity extends Raid {

    /** Number of HDD slots: 2 rows of 3, double the normal RAID's 3. */
    public static final int SLOTS = 6;

    public RaidTier2BlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    /**
     * The only behavioural difference from the normal RAID. Called by OC during
     * construction (to size {@code presence}) and lazily by the inventory trait
     * (to size the item array), and at runtime by the renderer and the
     * {@code RaidStateChange} packet handler.
     */
    @Override
    public int getContainerSize() {
        return SLOTS;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    /**
     * OC derives the container title key from
     * {@code getClass().getSimpleName().toLowerCase()}, which would produce
     * the untranslated {@code "oc:container.raidtier2blockentity"} for this
     * subclass (the GUI title fell off). Pin an explicit key instead; its
     * translations live in SarayCore's lang files.
     */
    @Override
    public String inventoryName() {
        return "raid_t2";
    }

    /**
     * Mirrors OC's {@code Raid.canPlaceItem}, but always passes the base
     * {@link Raid} class to the driver lookup instead of {@code getClass()}
     * (which would be this subclass). HDD drivers are not host-aware today, but
     * this keeps the exact normal-RAID behaviour regardless.
     */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        DriverItem driver = Driver.driverFor(stack, Raid.class);
        return driver != null && "hdd".equals(driver.slot(stack));
    }

    /**
     * Same logic as OC's RAID (delegated to {@code super}), with a small
     * diagnostic line so a failing/working initialisation is visible in the
     * log without having to guess.
     */
    @Override
    public void tryCreateRaid(String id) {
        Level level = getLevel();
        if (level != null && !level.isClientSide) {
            int filled = 0;
            for (int i = 0; i < getContainerSize(); i++) {
                if (!getItem(i).isEmpty()) {
                    filled++;
                }
            }
            SarayCore.LOGGER.info(
                    "[SarayCore] RaidTier2.tryCreateRaid: filled {}/{}, existing filesystem={}",
                    filled, getContainerSize(), filesystem().isDefined());
        }
        super.tryCreateRaid(id);
        if (level != null && !level.isClientSide) {
            SarayCore.LOGGER.info(
                    "[SarayCore] RaidTier2.tryCreateRaid done: filesystem={}",
                    filesystem().isDefined());
        }
    }

    // ------------------------------------------------------------------
    // Disk-pull confirmation window (see RaidTier2Menu.clicked)
    // ------------------------------------------------------------------

    /**
     * 10 s in game ticks. Game time (not wall time) keeps the window stable
     * across pauses/dedicated-server lag.
     */
    private static final long PULL_CONFIRM_WINDOW_TICKS = 200;

    /**
     * Per-player timestamp of the last denied disk pull. Transient by
     * design: it is never persisted, and a rejoin simply starts a fresh
     * window. Lives on the block entity (server side) so the confirmation
     * survives the GUI being closed after the first attempt.
     */
    private final java.util.Map<java.util.UUID, Long> saraycore$pullConfirm = new java.util.HashMap<>();

    /**
     * Two-step confirmation for pulling a disk out of the RAID (server side
     * only). Returns {@code false} on the first attempt and records it;
     * returns {@code true} when the same player pulls again within
     * {@link #PULL_CONFIRM_WINDOW_TICKS} (and clears the record).
     */
    public boolean saraycore$confirmDiskPull(java.util.UUID playerId) {
        Level level = getLevel();
        if (level == null || level.isClientSide) {
            return false;
        }
        long now = level.getGameTime();
        Long last = saraycore$pullConfirm.get(playerId);
        if (last != null && now - last <= PULL_CONFIRM_WINDOW_TICKS) {
            saraycore$pullConfirm.remove(playerId);
            return true;
        }
        saraycore$pullConfirm.put(playerId, now);
        return false;
    }
}
