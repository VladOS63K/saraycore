package org.raspizdai.saraycore.femboy.block;

import org.raspizdai.saraycore.femboy.FemboycraftItems;
import org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.raspizdai.saraycore.femboy.init.FemboycraftBlocks;

/**
 * Block entity for the Dyeing Loom.
 *
 * <p>Persists the garment being customised, the two dye inputs and a material
 * slot. The material slot is bidirectional: wool/string is consumed from it
 * when the garment is grown, and white wool is deposited into it when the
 * garment is shrunk (the cut-off fabric). The palette itself is never stored
 * on the loom — it is written onto the garment when the result is taken.</p>
 */
public class DyeingLoomBlockEntity extends BlockEntity implements Container, MenuProvider {

    /**
     * Slot indices. The two dye slots sit next to the primary and secondary
     * palettes respectively, so each can override one half of the stripes.
     */
    public static final int GARMENT_SLOT = 0;
    public static final int PRIMARY_DYE_SLOT = 1;
    public static final int SECONDARY_DYE_SLOT = 2;
    public static final int MATERIAL_SLOT = 3;
    public static final int SLOT_COUNT = 4;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);

    public DyeingLoomBlockEntity(BlockPos pos, BlockState state) {
        super(FemboycraftBlocks.DYEING_LOOM_BE.get(), pos, state);
    }

    // --- Container ---------------------------------------------------------

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        return this.items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < SLOT_COUNT ? this.items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(this.items, slot, amount);
        if (!result.isEmpty()) {
            this.setChanged();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SLOT_COUNT) {
            return;
        }
        this.items.set(slot, stack);
        this.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
        this.setChanged();
    }

    // --- NBT ---------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items.clear();
        ContainerHelper.loadAllItems(tag, this.items, registries);
    }

    // --- MenuProvider ------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.saraycore.dyeing_loom");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new DyeingLoomMenu(id, playerInventory, this);
    }

    /** Only garments go in the garment slot. */
    public static boolean isGarment(ItemStack stack) {
        return stack.is(FemboycraftItems.PROGRAMMING_SOCKS.get())
                || stack.is(FemboycraftItems.MITTENS.get());
    }

    /** Only dyes go in the dye slot. */
    public static boolean isDye(ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.DyeItem;
    }

    /** Material (any wool or string) feeds the length-grow / shrink exchange. */
    public static boolean isMaterial(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(net.minecraft.tags.ItemTags.WOOL)
                || stack.is(net.minecraft.world.item.Items.STRING);
    }
}