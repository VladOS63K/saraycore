package org.raspizdai.saraycore.femboy.menu;

import org.raspizdai.saraycore.femboy.GarmentColors;
import org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.raspizdai.saraycore.femboy.init.FemboycraftMenus;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu for the Dyeing Loom.
 *
 * <p>The two chosen colours are kept in {@link ContainerData} so the server is
 * authoritative and the client swatch highlights stay in sync. All 16 dye
 * colours are directly selectable; the selected pair is stored on the garment
 * when {@link #BUTTON_APPLY} arrives via {@code clickMenuButton}, which is
 * vanilla's standard menu-button channel (no custom packet needed).</p>
 */
public class DyeingLoomMenu extends AbstractContainerMenu {

    /** Menu button id that repaints the garment in the slot. */
    public static final int BUTTON_APPLY = 100;
    /** Menu button id that resets the selection to black/white. */
    public static final int BUTTON_RESET = 101;

    /**
     * Button ids 0..15 select the primary colour (dye id), 16..31 the
     * secondary colour.
     */
    private static final int SECONDARY_OFFSET = 16;

    private final Container container;
    /** Server-authoritative colour selection, synced through the data slots. */
    private final ContainerData colors;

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
            ContainerData colors) {
        super(FemboycraftMenus.DYEING_LOOM.get(), id);
        this.container = container;
        this.colors = colors;

        // Garment input slot, top-centre of the window.
        this.addSlot(new Slot(container, DyeingLoomBlockEntity.GARMENT_SLOT, 66, 18) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return DyeingLoomBlockEntity.isGarment(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Dye slot to its right: when filled it overrides the swatch selection.
        this.addSlot(new Slot(container, DyeingLoomBlockEntity.DYE_SLOT, 94, 18) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return DyeingLoomBlockEntity.isDye(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        this.addPlayerSlots(playerInventory);
        this.addDataSlots(colors);
        // Default selection: the classic black/white palette.
        colors.set(0, GarmentColors.DEFAULT.primary());
        colors.set(1, GarmentColors.DEFAULT.secondary());
    }

    private void addPlayerSlots(Inventory playerInventory) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 118 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 172));
        }
    }

    public int primaryColor() {
        return this.colors.get(0);
    }

    public int secondaryColor() {
        return this.colors.get(1);
    }

    /** Server-side colour update; the data slots then sync to the client. */
    private void setPrimary(int argb) {
        this.colors.set(0, argb);
    }

    private void setSecondary(int argb) {
        this.colors.set(1, argb);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id >= 0 && id < DyeColor.values().length) {
            this.setPrimary(GarmentColors.opaque(DyeColor.byId(id)));
            this.broadcastChanges();
            return true;
        }
        if (id >= SECONDARY_OFFSET && id < SECONDARY_OFFSET + DyeColor.values().length) {
            this.setSecondary(GarmentColors.opaque(DyeColor.byId(id - SECONDARY_OFFSET)));
            this.broadcastChanges();
            return true;
        }
        if (id == BUTTON_RESET) {
            this.setPrimary(GarmentColors.DEFAULT.primary());
            this.setSecondary(GarmentColors.DEFAULT.secondary());
            this.broadcastChanges();
            return true;
        }
        if (id == BUTTON_APPLY) {
            this.saraycore$applyToSlot();
            return true;
        }
        return false;
    }

    /**
     * Writes the chosen palette onto the garment in the slot.
     *
     * <p>A dye placed in the dye slot wins over the swatch selection: its
     * colour becomes the primary stripe colour and the dye is consumed. The
     * secondary colour keeps whatever the swatches hold, so a dye can be
     * combined with a hand-picked accent (or with the default white).</p>
     */
    private void saraycore$applyToSlot() {
        ItemStack stack = this.container.getItem(DyeingLoomBlockEntity.GARMENT_SLOT);
        if (stack.isEmpty() || !DyeingLoomBlockEntity.isGarment(stack)) {
            return;
        }
        int primary = this.primaryColor();
        ItemStack dye = this.container.getItem(DyeingLoomBlockEntity.DYE_SLOT);
        if (!dye.isEmpty() && dye.getItem() instanceof net.minecraft.world.item.DyeItem dyeItem) {
            primary = GarmentColors.opaque(dyeItem.getDyeColor());
            dye.shrink(1);
            this.container.setChanged();
        }
        GarmentColors colors = new GarmentColors(primary, this.secondaryColor());
        GarmentColors.set(stack, colors);
        if (colors.isDefault()) {
            // Repainting with the stock palette must produce a stack identical
            // to a freshly crafted one: no colours, name or lore left behind.
            stack.remove(DataComponents.CUSTOM_NAME);
            stack.remove(DataComponents.LORE);
        } else {
            stack.set(DataComponents.CUSTOM_NAME, saraycore$customName(stack, colors));
            stack.set(DataComponents.LORE, new ItemLore(saraycore$lore(colors), List.of()));
        }
        this.container.setChanged();
        this.broadcastChanges();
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

    /** Two lore lines showing the exact palette, including hex codes. */
    private static List<Component> saraycore$lore(GarmentColors colors) {
        List<Component> lines = new ArrayList<>(2);
        lines.add(saraycore$swatchLine("gui.saraycore.dyeing_loom.primary", colors.primary()));
        lines.add(saraycore$swatchLine("gui.saraycore.dyeing_loom.secondary", colors.secondary()));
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
        // Slots 0/1 are the garment and dye inputs; the rest is the player
        // inventory. Shift-click routes each item to the slot that accepts it.
        int playerStart = DyeingLoomBlockEntity.SLOT_COUNT;
        if (index < playerStart) {
            if (!this.moveItemStackTo(stack, playerStart, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (DyeingLoomBlockEntity.isGarment(stack)) {
            if (!this.moveItemStackTo(stack, DyeingLoomBlockEntity.GARMENT_SLOT,
                    DyeingLoomBlockEntity.GARMENT_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (DyeingLoomBlockEntity.isDye(stack)) {
            if (!this.moveItemStackTo(stack, DyeingLoomBlockEntity.DYE_SLOT,
                    DyeingLoomBlockEntity.DYE_SLOT + 1, false)) {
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