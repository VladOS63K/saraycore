package org.raspizdai.saraycore.oc.menu;

import li.cil.oc.api.network.EnvironmentHost;
import li.cil.oc.common.blockentity.Raid;
import li.cil.oc.common.menu.AbstractMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.raspizdai.saraycore.oc.block.RaidTier2BlockEntity;
import org.raspizdai.saraycore.oc.init.SarayCoreOCMenuTypes;

/**
 * Menu for the 6-slot RAID Tier 2.
 *
 * <p>Extends OC's {@link AbstractMenu} with 6 HDD slots (2 rows of 3) at
 * Tier.Eight (7), one tier higher than the original RAID's Tier.Seven (6).</p>
 */
public class RaidTier2Menu extends AbstractMenu {

    public RaidTier2Menu(int id, Inventory playerInventory, Container raid) {
        super(SarayCoreOCMenuTypes.RAID_T2.get(), id, playerInventory, raid);

        // Top row: 3 HDD slots at y=23 (same as original OC layout)
        addSlotToContainer(60, 23, "hdd", 7);
        addSlotToContainer(80, 23, "hdd", 7);
        addSlotToContainer(100, 23, "hdd", 7);

        // Bottom row: 3 more HDD slots at y=50 (fits inside the original
        // 176x166 window's background gap, no GUI enlargement needed)
        addSlotToContainer(60, 50, "hdd", 7);
        addSlotToContainer(80, 50, "hdd", 7);
        addSlotToContainer(100, 50, "hdd", 7);

        // Player inventory at the original position (no shift)
        addPlayerInventorySlots(8, 84);
    }

    @Override
    public Class<? extends EnvironmentHost> getHostClass() {
        return Raid.class;
    }

    /**
     * Disk-pull protection. Yanking a disk out of the RAID wipes the whole
     * array, so the first extraction attempt on HDD slots 0..5 is denied:
     * the GUI closes and the player gets a private red chat warning. A
     * second attempt within 10 seconds is allowed through (the confirm
     * window lives on the block entity, so it survives the GUI closing).
     * Every extraction gesture is covered: cursor pickup, swap, shift-click,
     * Q-throw, number-key swap and double-click gather.
     *
     * <p>Holding Shift bypasses the confirmation entirely — it's the "I know
     * what I'm doing" path. (Shift+click is {@link ClickType#QUICK_MOVE}, so
     * that always bypasses; a plain left-click still asks first.)</p>
     */
    @Override
    public void clicked(int slotId, int dragType, ClickType clickType, Player player) {
        if (saraycore$isDiskPull(slotId, clickType) && !player.isShiftKeyDown()) {
            boolean allow = false;
            if (player instanceof ServerPlayer serverPlayer
                    && otherInventory() instanceof RaidTier2BlockEntity raid) {
                if (raid.saraycore$confirmDiskPull(serverPlayer.getUUID())) {
                    allow = true;
                } else {
                    serverPlayer.displayClientMessage(Component.translatable(
                            "chat.saraycore.raid_t2.confirm_pull").withStyle(ChatFormatting.RED), false);
                    serverPlayer.closeContainer();
                }
            }
            if (!allow) {
                // Denied on both sides (client denies too, so there is no
                // ghost disk on the cursor); the server already warned.
                return;
            }
        }
        super.clicked(slotId, dragType, clickType, player);
    }

    /** Would this click take a disk out of the HDD slots (indices 0..5)? */
    private boolean saraycore$isDiskPull(int slotId, ClickType clickType) {
        if (slotId < 0 || slotId > 5) {
            return false;
        }
        Slot slot = this.slots.get(slotId);
        if (!slot.hasItem()) {
            return false;
        }
        return switch (clickType) {
            // Left/right click: with an empty cursor the disk is picked up;
            // with a non-mergeable stack on the cursor it's a swap that
            // pulls the disk out. (Mergeable same-item stacks only insert.)
            case PICKUP -> {
                ItemStack carried = getCarried();
                if (carried.isEmpty()) {
                    yield true;
                }
                ItemStack inSlot = slot.getItem();
                yield !ItemStack.isSameItemSameComponents(carried, inSlot)
                        || inSlot.getCount() >= inSlot.getMaxStackSize();
            }
            // Shift-click moves the disk to the player inventory.
            case QUICK_MOVE -> true;
            // Q / Ctrl-Q throws the disk out of the slot.
            case THROW -> true;
            // Number-key swap with a hotbar slot.
            case SWAP -> true;
            // Double-click with a matching disk on the cursor would gather
            // this slot's disk onto the cursor.
            case PICKUP_ALL -> {
                ItemStack carried = getCarried();
                yield !carried.isEmpty() && ItemStack.isSameItemSameComponents(carried, slot.getItem());
            }
            // CLONE (creative middle-click) copies without removing;
            // QUICK_CRAFT drag-splits never fire on a max-stack-1 slot.
            default -> false;
        };
    }
}
