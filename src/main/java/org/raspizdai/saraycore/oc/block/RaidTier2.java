package org.raspizdai.saraycore.oc.block;

import li.cil.oc.common.block.Raid;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.raspizdai.saraycore.oc.menu.RaidTier2Menu;

/**
 * "RAID (Tier 2)" — a 6-slot RAID (double the original 3 slots) with
 * HDD slot tier +1 (Tier.Eight = 7 instead of Tier.Seven = 6).
 *
 * <p>Subclasses OC's {@link Raid} block. The block entity is
 * {@link RaidTier2BlockEntity}, a 1:1 replica of OC's {@code blockentity.Raid}
 * whose only difference is {@code getContainerSize() == 6} (still stored with
 * OC's {@code BlockEntityTypes.RAID}; {@code MixinBlockEntityType} lets that
 * type validate this block). This guarantees the inventory and the
 * {@code presence} array are actually allocated with 6 entries on both sides,
 * so OC's unchanged {@code tryCreateRaid} initialises the filesystem exactly
 * like a normal RAID.</p>
 *
 * <p>We override {@link #openGui} to open our own {@link RaidTier2Menu}
 * (6 HDD slots) instead of OC's 3-slot menu. This avoids mixin-ing the
 * {@code createMenu} bridge method (which has a covariant return type and
 * a synthetic bridge, making injection ambiguous).</p>
 *
 * <p>The renderer ({@code MixinRaidRenderer}) renders 6 indicator lights
 * on the front face (2 rows of 3) using the
 * {@code saraycore:block/overlay/raid_t2_front_error} and
 * {@code saraycore:block/overlay/raid_t2_front_activity} overlay textures.</p>
 */
public class RaidTier2 extends Raid {
    public RaidTier2(BlockBehaviour.Properties props) {
        super(props);
    }

    /**
     * Creates {@link RaidTier2BlockEntity} instead of the plain OC RAID block
     * entity. That subclass is a 1:1 replica of OC's RAID with
     * {@code getContainerSize() == 6}, so the inventory, the {@code presence}
     * array and {@code tryCreateRaid} all behave exactly like a normal RAID
     * (just with twice the disks).
     */
    @Override
    public RaidTier2BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RaidTier2BlockEntity(pos, state);
    }

    // See MaxCase.getDescriptionId for why this override is needed.
    @Override
    public String getDescriptionId() {
        return "block.saraycore.raid_t2";
    }

    @Override
    public void openGui(ServerPlayer player, Level world, BlockPos pos) {
        BlockEntity te = world.getBlockEntity(pos);
        if (te instanceof li.cil.oc.common.blockentity.Raid raid) {
            player.openMenu(new MenuProvider() {
                @Override
                public Component getDisplayName() {
                    return raid.getDisplayName();
                }

                @Override
                public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player p) {
                    return new RaidTier2Menu(id, playerInventory, raid);
                }
            });
        }
    }
}
