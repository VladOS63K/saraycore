package org.raspizdai.saraycore.femboy.menu;

import org.raspizdai.saraycore.femboy.GarmentColors;
import org.raspizdai.saraycore.femboy.GarmentLength;
import org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.raspizdai.saraycore.femboy.init.FemboycraftMenus;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu for the Dyeing Loom, laid out like a crafting table.
 *
 * <p>Three input slots — garment, primary dye, secondary dye — feed a fourth
 * <em>result</em> slot that holds a live preview of the customised garment.
 * The preview is recomputed every tick from the current inputs and the length
 * bar, so adding a dye or dragging the bar updates it instantly with no
 * "Apply" button. Taking the result out consumes one garment and one of each
 * dye that is present (empty dye slots cost nothing and keep that half of the
 * existing colours).</p>
 *
 * <p>When a garment is placed in the input slot the length bar automatically
 * adopts its stored {@link GarmentLength} lengths, so editing an
 * already-customised garment starts from its current lengths instead of the
 * default.</p>
 *
 * <p>Ids {@code LENGTH_BUTTON_BASE_LEFT + n} and
 * {@code LENGTH_BUTTON_BASE_RIGHT + n} (n = 0..100) set the left / right
 * length bar to {@code n}; they are driven by the screen's draggable bars,
 * not by visible buttons.</p>
 */
public class DyeingLoomMenu extends AbstractContainerMenu {

    /** Index of the read-only result slot in this menu's slot list. */
    public static final int RESULT_SLOT = 4;

    /** Button ids for the left and right length bars (n = 0..100 each). */
    public static final int LENGTH_BUTTON_BASE_LEFT = 200;
    public static final int LENGTH_BUTTON_BASE_RIGHT = 400;
    public static final int LENGTH_BUTTON_COUNT = GarmentLength.MAX - GarmentLength.MIN + 1;
    public static final int LENGTH_BUTTON_LEFT_LAST = LENGTH_BUTTON_BASE_LEFT + LENGTH_BUTTON_COUNT - 1;
    public static final int LENGTH_BUTTON_RIGHT_LAST = LENGTH_BUTTON_BASE_RIGHT + LENGTH_BUTTON_COUNT - 1;

    /** One material item covers this many percent of length growth (per side). */
    public static final int MATERIAL_PER_STEP_PERCENT = GarmentLength.STEP;

    private static final int DATA_LEFT = 0;
    private static final int DATA_RIGHT = 1;

    private final Container container;
    /** Ephemeral 1-slot inventory backing the result slot — never persisted. */
    private final SimpleContainer resultInventory = new SimpleContainer(1);
    /** Server-authoritative left/right length, synced through the data slots. */
    private final ContainerData data;

    // --- dirty tracking for the live preview --------------------------------
    private ItemStack saraycore$lastGarment = ItemStack.EMPTY;
    private boolean saraycore$lastPrimaryEmpty = true;
    private boolean saraycore$lastSecondaryEmpty = true;
    private int saraycore$lastLeft = GarmentLength.DEFAULT;
    private int saraycore$lastRight = GarmentLength.DEFAULT;
    private ItemStack saraycore$lastResult = ItemStack.EMPTY;

    /** Server-side constructor. */
    public DyeingLoomMenu(int id, Inventory playerInventory, DyeingLoomBlockEntity loom) {
        this(id, playerInventory, loom, new SimpleContainerData(2));
    }

    /** Client-side constructor (NeoForge menu factory) — a dummy container. */
    public DyeingLoomMenu(int id, Inventory playerInventory) {
        this(id, playerInventory, new SimpleContainer(DyeingLoomBlockEntity.SLOT_COUNT),
                new SimpleContainerData(2));
    }

    private DyeingLoomMenu(int id, Inventory playerInventory, Container container,
            ContainerData data) {
        super(FemboycraftMenus.DYEING_LOOM.get(), id);
        this.container = container;
        this.data = data;

        // Garment input slot.
        this.addSlot(new Slot(container, DyeingLoomBlockEntity.GARMENT_SLOT, 8, 18) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return DyeingLoomBlockEntity.isGarment(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // One dye slot per stripe colour. Only dyes may go in; one is consumed
        // when the result is taken (if that slot has a dye).
        this.addSlot(new DyeSlot(container, DyeingLoomBlockEntity.PRIMARY_DYE_SLOT, 26, 18));
        this.addSlot(new DyeSlot(container, DyeingLoomBlockEntity.SECONDARY_DYE_SLOT, 44, 18));

        // Material slot: wool/string in to grow the garment, white wool out
        // when it is shrunk. Settled when the result is taken.
        this.addSlot(new Slot(container, DyeingLoomBlockEntity.MATERIAL_SLOT, 62, 18) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return DyeingLoomBlockEntity.isMaterial(stack);
            }
        });

        // Read-only result slot: the live preview of the customised garment.
        this.addSlot(new Slot(resultInventory, 0, 80, 18) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                // Never let a stale preview be taken once the garment is gone
                // (closes the race between the input being cleared and the next
                // broadcastChanges recomputing the slot).
                ItemStack garment = DyeingLoomMenu.this.container
                        .getItem(DyeingLoomBlockEntity.GARMENT_SLOT);
                if (garment.isEmpty() || !DyeingLoomBlockEntity.isGarment(garment)) {
                    return false;
                }
                // Growing the garment costs material; refuse if there is not
                // enough wool/string in the material slot.
                return saraycore$materialShortfall(garment) <= 0;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                saraycore$onResultTaken(stack.getCount());
            }
        });

        this.addPlayerSlots(playerInventory);
        this.addDataSlots(data);
        GarmentLength.Lengths lengths = GarmentLength.of(container.getItem(DyeingLoomBlockEntity.GARMENT_SLOT));
        this.data.set(DATA_LEFT, lengths.left());
        this.data.set(DATA_RIGHT, lengths.right());
        this.saraycore$lastGarment = container.getItem(DyeingLoomBlockEntity.GARMENT_SLOT).copy();
        this.saraycore$recomputeResult();
    }

    /** Slot that only accepts dyes, one at a time. */
    private static final class DyeSlot extends Slot {
        private DyeSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return DyeingLoomBlockEntity.isDye(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    private void addPlayerSlots(Inventory playerInventory) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 85 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 143));
        }
    }

    /** Currently selected left length, 0..100. */
    public int leftLength() {
        return GarmentLength.clamp(this.data.get(DATA_LEFT));
    }

    /** Currently selected right length, 0..100. */
    public int rightLength() {
        return GarmentLength.clamp(this.data.get(DATA_RIGHT));
    }

    private void setLengths(int left, int right) {
        this.data.set(DATA_LEFT, GarmentLength.clamp(left));
        this.data.set(DATA_RIGHT, GarmentLength.clamp(right));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id >= LENGTH_BUTTON_BASE_LEFT && id <= LENGTH_BUTTON_LEFT_LAST) {
            this.data.set(DATA_LEFT, GarmentLength.MIN + (id - LENGTH_BUTTON_BASE_LEFT));
            this.saraycore$recomputeResult();
            return true;
        }
        if (id >= LENGTH_BUTTON_BASE_RIGHT && id <= LENGTH_BUTTON_RIGHT_LAST) {
            this.data.set(DATA_RIGHT, GarmentLength.MIN + (id - LENGTH_BUTTON_BASE_RIGHT));
            this.saraycore$recomputeResult();
            return true;
        }
        return false;
    }

    /**
     * Keeps the result slot in sync with the inputs and the length bar, and
     * auto-loads the length of a freshly placed garment.
     */
    @Override
    public void broadcastChanges() {
        ItemStack garment = this.container.getItem(DyeingLoomBlockEntity.GARMENT_SLOT);
        boolean primaryEmpty = this.container.getItem(DyeingLoomBlockEntity.PRIMARY_DYE_SLOT).isEmpty();
        boolean secondaryEmpty = this.container.getItem(DyeingLoomBlockEntity.SECONDARY_DYE_SLOT).isEmpty();

        // When the garment identity changes, adopt its stored lengths so the
        // bars start at the garment's current sizes.
        boolean garmentChanged = !ItemStack.matches(garment, this.saraycore$lastGarment);
        if (garmentChanged) {
            this.saraycore$lastGarment = garment.copy();
            if (!garment.isEmpty()) {
                GarmentLength.Lengths stored = GarmentLength.of(garment);
                this.data.set(DATA_LEFT, stored.left());
                this.data.set(DATA_RIGHT, stored.right());
            }
        }

        int left = this.leftLength();
        int right = this.rightLength();
        boolean changed = garmentChanged
                || primaryEmpty != this.saraycore$lastPrimaryEmpty
                || secondaryEmpty != this.saraycore$lastSecondaryEmpty
                || left != this.saraycore$lastLeft
                || right != this.saraycore$lastRight;
        this.saraycore$lastPrimaryEmpty = primaryEmpty;
        this.saraycore$lastSecondaryEmpty = secondaryEmpty;
        this.saraycore$lastLeft = left;
        this.saraycore$lastRight = right;

        if (changed) {
            this.saraycore$recomputeResult();
        }
        super.broadcastChanges();
    }

    /**
     * Recomputes the preview from the current inputs and writes it into the
     * result slot (only when it actually changes, to avoid re-syncing every
     * tick).
     */
    private void saraycore$recomputeResult() {
        ItemStack result = saraycore$computeResult();
        if (!ItemStack.matches(result, this.saraycore$lastResult)) {
            this.saraycore$lastResult = result.copy();
            this.getSlot(RESULT_SLOT).set(result);
        }
    }

    /**
     * Builds the preview stack: a copy of the garment with the dye overrides
     * applied and the selected length written on it. Empty dye slots keep the
     * garment's existing colour for that half.
     */
    private ItemStack saraycore$computeResult() {
        ItemStack garment = this.container.getItem(DyeingLoomBlockEntity.GARMENT_SLOT);
        if (garment.isEmpty() || !DyeingLoomBlockEntity.isGarment(garment)) {
            return ItemStack.EMPTY;
        }
        GarmentColors current = GarmentColors.of(garment);
        int primary = saraycore$dyeColor(DyeingLoomBlockEntity.PRIMARY_DYE_SLOT, current.primary());
        int secondary = saraycore$dyeColor(DyeingLoomBlockEntity.SECONDARY_DYE_SLOT, current.secondary());
        GarmentColors colors = new GarmentColors(primary, secondary);
        int left = this.leftLength();
        int right = this.rightLength();

        ItemStack result = garment.copy();
        result.setCount(1);
        GarmentColors.set(result, colors);
        GarmentLength.set(result, left, right);

        boolean plain = colors.isDefault() && left == GarmentLength.DEFAULT && right == GarmentLength.DEFAULT;
        if (plain) {
            // The stock palette must produce a stack identical to a freshly
            // crafted one: no colours, name or lore left behind.
            result.remove(DataComponents.CUSTOM_NAME);
            result.remove(DataComponents.LORE);
        } else {
            result.set(DataComponents.CUSTOM_NAME, saraycore$customName(result, colors));
            result.set(DataComponents.LORE, new ItemLore(saraycore$lore(colors, left, right), List.of()));
        }
        return result;
    }

    /** Colour a dye in the slot would paint, or the current colour if empty. */
    private int saraycore$dyeColor(int dyeSlot, int currentColor) {
        ItemStack dye = this.container.getItem(dyeSlot);
        if (!dye.isEmpty() && dye.getItem() instanceof net.minecraft.world.item.DyeItem dyeItem) {
            return GarmentColors.opaque(dyeItem.getDyeColor());
        }
        return currentColor;
    }

    /**
     * Consumes one garment, one of each dye that is present, and the material
     * needed to grow the garment (or deposits the cut-off as white wool when
     * shrinking) after the result is taken, then refreshes the preview.
     */
    private void saraycore$onResultTaken(int taken) {
        if (taken <= 0) {
            return;
        }
        ItemStack garment = this.container.getItem(DyeingLoomBlockEntity.GARMENT_SLOT);
        if (!garment.isEmpty()) {
            int growth = saraycore$growthSteps(garment);
            int shrink = saraycore$shrinkSteps(garment);
            saraycore$settleMaterial(growth * taken, shrink * taken);
            garment.shrink(taken);
            this.container.setChanged();
        }
        ItemStack primary = this.container.getItem(DyeingLoomBlockEntity.PRIMARY_DYE_SLOT);
        if (!primary.isEmpty()) {
            primary.shrink(taken);
            this.container.setChanged();
        }
        ItemStack secondary = this.container.getItem(DyeingLoomBlockEntity.SECONDARY_DYE_SLOT);
        if (!secondary.isEmpty()) {
            secondary.shrink(taken);
            this.container.setChanged();
        }
        this.saraycore$lastResult = ItemStack.EMPTY;
        this.getSlot(RESULT_SLOT).set(ItemStack.EMPTY);
        this.saraycore$recomputeResult();
        this.broadcastChanges();
    }

    /**
     * Material items still needed in the material slot to cover the growth
     * implied by the current bar selection. {@code <= 0} means there is
     * enough (or the garment is being shrunk, which needs no input).
     */
    private int saraycore$materialShortfall(ItemStack garment) {
        return saraycore$growthSteps(garment) - saraycore$materialAvailable();
    }

    /** Total material items sitting in the material slot. */
    private int saraycore$materialAvailable() {
        ItemStack mat = this.container.getItem(DyeingLoomBlockEntity.MATERIAL_SLOT);
        return mat.getCount();
    }

    /**
     * How many {@link #MATERIAL_PER_STEP_PERCENT} steps the current selection
     * grows the garment by, summed over both sides (never negative).
     */
    private int saraycore$growthSteps(ItemStack garment) {
        GarmentLength.Lengths old = GarmentLength.of(garment);
        int dl = Math.max(0, this.leftLength() - old.left());
        int dr = Math.max(0, this.rightLength() - old.right());
        return (dl + dr) / MATERIAL_PER_STEP_PERCENT;
    }

    /** Steps the selection shrinks the garment by (never negative). */
    private int saraycore$shrinkSteps(ItemStack garment) {
        GarmentLength.Lengths old = GarmentLength.of(garment);
        int dl = Math.max(0, old.left() - this.leftLength());
        int dr = Math.max(0, old.right() - this.rightLength());
        return (dl + dr) / MATERIAL_PER_STEP_PERCENT;
    }

    /**
     * Consumes {@code needed} material items from the material slot (any
     * wool/string) and deposits {@code surplus} white wool into it, capping
     * both at what actually fits.
     */
    private void saraycore$settleMaterial(int needed, int surplus) {
        if (needed > 0) {
            ItemStack mat = this.container.getItem(DyeingLoomBlockEntity.MATERIAL_SLOT);
            int take = Math.min(mat.getCount(), needed);
            if (take > 0) {
                mat.shrink(take);
                this.container.setChanged();
            }
        }
        if (surplus > 0) {
            ItemStack mat = this.container.getItem(DyeingLoomBlockEntity.MATERIAL_SLOT);
            ItemStack output = new ItemStack(net.minecraft.world.item.Items.WHITE_WOOL, surplus);
            if (mat.isEmpty()) {
                this.container.setItem(DyeingLoomBlockEntity.MATERIAL_SLOT, output);
            } else if (mat.is(net.minecraft.world.item.Items.WHITE_WOOL)) {
                int room = mat.getMaxStackSize() - mat.getCount();
                int add = Math.min(room, surplus);
                if (add > 0) {
                    mat.grow(add);
                    this.container.setChanged();
                }
            }
            // If the slot holds a non-white-wool material, the cut-off is
            // discarded — the player chose to feed it coloured wool.
        }
    }

    /**
     * The name is a gradient of the two chosen colours plus a "✦" marker at
     * both ends, so a customised garment is instantly recognisable in an
     * inventory full of default ones.
     */
    private static Component saraycore$customName(ItemStack stack, GarmentColors colors) {
        Component base = stack.getItem().getName(stack);
        // Sanitise the base name so a previously customised stack doesn't nest.
        base = base.copy().withStyle(Style.EMPTY.withItalic(false));
        MutableComponent name = Component.empty();
        name.append(Component.literal("✦ ").withStyle(Style.EMPTY
                .withColor(GarmentColors.readable(colors.primary())).withItalic(false)));
        List<Component> gradient = saraycore$gradient(base.getString(), colors);
        gradient.forEach(name::append);
        name.append(Component.literal(" ✦").withStyle(Style.EMPTY
                .withColor(GarmentColors.readable(colors.secondary())).withItalic(false)));
        return name;
    }

    /** Per-character gradient from the primary to the secondary colour. */
    private static List<Component> saraycore$gradient(String text, GarmentColors colors) {
        int length = text.length();
        List<Component> chars = new ArrayList<>(length);
        for (int i = 0; i < length; i++) {
            float t = length <= 1 ? 0.0F : (float) i / (length - 1);
            int color = saraycore$mix(colors.primary(), colors.secondary(), t);
            chars.add(Component.literal(String.valueOf(text.charAt(i)))
                    .withStyle(Style.EMPTY.withColor(GarmentColors.readable(color)).withItalic(false)));
        }
        return chars;
    }

    private static int saraycore$mix(int from, int to, float t) {
        int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Lore lines showing the palette (when customised) and the two lengths. */
    private static List<Component> saraycore$lore(GarmentColors colors, int left, int right) {
        List<Component> lines = new ArrayList<>(4);
        if (!colors.isDefault()) {
            lines.add(saraycore$swatchLine("gui.saraycore.dyeing_loom.primary", colors.primary()));
            lines.add(saraycore$swatchLine("gui.saraycore.dyeing_loom.secondary", colors.secondary()));
        }
        if (left != GarmentLength.DEFAULT || right != GarmentLength.DEFAULT) {
            lines.add(Component.translatable("tooltip.saraycore.garment_length", left, right)
                    .withStyle(Style.EMPTY.withItalic(false)));
        }
        return lines;
    }

    private static Component saraycore$swatchLine(String key, int argb) {
        String hex = String.format("#%06X", argb & 0xFFFFFF);
        return Component.translatable(key).withStyle(Style.EMPTY
                .withColor(GarmentColors.readable(argb)).withItalic(false))
                .append(Component.literal(" " + hex).withStyle(Style.EMPTY
                        .withColor(GarmentColors.readable(argb)).withItalic(false)));
    }

    // --- boilerplate -------------------------------------------------------

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        int playerStart = RESULT_SLOT + 1;
        if (index == RESULT_SLOT) {
            // Move the preview into the player inventory; taking it consumes
            // the inputs (see onTake / saraycore$onResultTaken).
            if (!this.moveItemStackTo(stack, playerStart, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
            int moved = copy.getCount() - stack.getCount();
            if (moved > 0) {
                this.saraycore$onResultTaken(moved);
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            return copy;
        }
        if (index < playerStart) {
            // From an input slot back to the player inventory.
            if (!this.moveItemStackTo(stack, playerStart, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (DyeingLoomBlockEntity.isGarment(stack)) {
            if (!this.moveItemStackTo(stack, DyeingLoomBlockEntity.GARMENT_SLOT,
                    DyeingLoomBlockEntity.GARMENT_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (DyeingLoomBlockEntity.isDye(stack)) {
            // Prefer the primary dye slot, then the secondary one.
            if (!this.moveItemStackTo(stack, DyeingLoomBlockEntity.PRIMARY_DYE_SLOT,
                    DyeingLoomBlockEntity.PRIMARY_DYE_SLOT + 1, false)
                    && !this.moveItemStackTo(stack, DyeingLoomBlockEntity.SECONDARY_DYE_SLOT,
                            DyeingLoomBlockEntity.SECONDARY_DYE_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (DyeingLoomBlockEntity.isMaterial(stack)) {
            if (!this.moveItemStackTo(stack, DyeingLoomBlockEntity.MATERIAL_SLOT,
                    DyeingLoomBlockEntity.MATERIAL_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }
}
