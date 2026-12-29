package org.raspizdai.saraycore.femboy.client;

import javax.annotation.Nullable;

import org.lwjgl.glfw.GLFW;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.femboy.FemboycraftItems;
import org.raspizdai.saraycore.femboy.GarmentColors;
import org.raspizdai.saraycore.femboy.GarmentLength;
import org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity;
import org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Screen for the Dyeing Loom, sized like a standard chest (176×166).
 *
 * <p>Three input slots (garment + two dyes) feed a read-only result slot that
 * shows a live preview. Two draggable length bars set the left and right limb
 * lengths independently (left sock / right sock, or left mitten / right
 * mitten), snapped to 5%. A 3D {@link ArmorStand} wearing the preview garment
 * is rendered on the right, like the player model in the inventory screen, so
 * the length and colour changes are visible without equipping the item.</p>
 */
public class DyeingLoomScreen extends AbstractContainerScreen<DyeingLoomMenu> {

    /** Plain panel, no slot wells baked in. */
    private static final ResourceLocation PANEL = ResourceLocation.fromNamespaceAndPath(
            SarayCore.MODID, "textures/gui/dyeing_loom.png");

    /** Vanilla container sheet — source of the 18x18 slot well sprite. */
    private static final ResourceLocation VANILLA_CONTAINER =
            ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");

    private static final int WELL_U = 7;
    private static final int WELL_V = 17;
    private static final int WELL_SIZE = 18;

    // --- layout (kept in sync with the menu) --------------------------------
    private static final int WIDTH = 176;
    private static final int HEIGHT = 166;

    // Both bars span the left half, stacked.
    private static final int BAR_X = 8;
    private static final int BAR_WIDTH = 84;
    private static final int BAR_HEIGHT = 8;
    private static final int LEFT_BAR_Y = 40;
    private static final int RIGHT_BAR_Y = 52;
    private static final int BAR_LABEL_X = BAR_X + BAR_WIDTH + 2;

    // 3D armor-stand preview on the right half.
    private static final int PREVIEW_X = 100;
    private static final int PREVIEW_Y = 14;
    private static final int PREVIEW_W = 68;
    private static final int PREVIEW_H = 60;
    private static final int PREVIEW_SCALE = 28;

    private static final int LABEL_COLOR = 0x404040;

    private static final int TRACK_COLOR = 0xFF373737;
    private static final int TRACK_INNER_COLOR = 0xFF8B8B8B;
    private static final int LEFT_FILL = 0xFFB45AE0;
    private static final int RIGHT_FILL = 0xFF7A4FB0;
    private static final int FILL_OUTLINE = 0xFFE7C6F5;
    private static final int KNOB_COLOR = 0xFFF7F1FB;

    /** 0 = none, 1 = left bar, 2 = right bar. */
    private int dragging;
    private int lastSentLeft = -1;
    private int lastSentRight = -1;

    /** Cached armor stand for the preview, re-equipped when the result changes. */
    private ArmorStand previewStand;
    private ItemStack previewStack = ItemStack.EMPTY;

    public DyeingLoomScreen(DyeingLoomMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = WIDTH;
        this.imageHeight = HEIGHT;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        // 1.21.1 container screens no longer render slot tooltips from inside
        // render(), so surface them here — our renderTooltip adds the empty-
        // slot / bar hints on top of the vanilla item tooltip.
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    /** Widget clicks go through vanilla's container-button channel. */
    private void saraycore$sendButton(int id) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(PANEL, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        this.saraycore$drawSlotWells(graphics);
        this.saraycore$drawLengthBars(graphics);
        this.saraycore$drawPreview(graphics);
    }

    /** One vanilla well per menu slot, positioned from the slot itself. */
    private void saraycore$drawSlotWells(GuiGraphics graphics) {
        for (Slot slot : this.menu.slots) {
            graphics.blit(VANILLA_CONTAINER,
                    this.leftPos + slot.x - 1, this.topPos + slot.y - 1,
                    WELL_U, WELL_V, WELL_SIZE, WELL_SIZE);
        }
    }

    private void saraycore$drawLengthBars(GuiGraphics graphics) {
        this.saraycore$drawBar(graphics, LEFT_BAR_Y, this.menu.leftLength(), LEFT_FILL, "L");
        this.saraycore$drawBar(graphics, RIGHT_BAR_Y, this.menu.rightLength(), RIGHT_FILL, "R");
    }

    private void saraycore$drawBar(GuiGraphics graphics, int barY, int length, int fillColor, String tag) {
        int x = this.leftPos + BAR_X;
        int y = this.topPos + barY;
        graphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, TRACK_COLOR);
        graphics.fill(x + 1, y + 1, x + BAR_WIDTH - 1, y + BAR_HEIGHT - 1, TRACK_INNER_COLOR);

        int filled = Math.round((BAR_WIDTH - 4) * (length / (float) GarmentLength.MAX));
        if (filled > 0) {
            graphics.fill(x + 2, y + 2, x + 2 + filled, y + BAR_HEIGHT - 2, fillColor);
            graphics.fill(x + 2, y + 2, x + 2 + filled, y + 3, FILL_OUTLINE);
        }
        int knobX = x + 2 + filled;
        graphics.fill(knobX - 1, y - 1, knobX + 2, y + BAR_HEIGHT + 1, 0xFF2B2B2B);
        graphics.fill(knobX, y, knobX + 1, y + BAR_HEIGHT, KNOB_COLOR);

        graphics.drawString(this.font, tag, this.leftPos + BAR_LABEL_X, y, LABEL_COLOR, false);
    }

    /** Length value (snapped to 5%) for a mouse X inside a bar. */
    private int saraycore$lengthAt(double mouseX) {
        double fraction = (mouseX - (this.leftPos + BAR_X + 2)) / (BAR_WIDTH - 4);
        int raw = (int) Math.round(fraction * GarmentLength.MAX);
        return GarmentLength.snap(raw);
    }

    private boolean saraycore$isOverBar(double mouseX, double mouseY, int barY) {
        return mouseX >= this.leftPos + BAR_X && mouseX < this.leftPos + BAR_X + BAR_WIDTH
                && mouseY >= this.topPos + barY - 2
                && mouseY < this.topPos + barY + BAR_HEIGHT + 2;
    }

    private void saraycore$sendLeft(int length) {
        if (length == this.lastSentLeft) {
            return;
        }
        this.lastSentLeft = length;
        this.saraycore$sendButton(DyeingLoomMenu.LENGTH_BUTTON_BASE_LEFT
                + (length - GarmentLength.MIN));
    }

    private void saraycore$sendRight(int length) {
        if (length == this.lastSentRight) {
            return;
        }
        this.lastSentRight = length;
        this.saraycore$sendButton(DyeingLoomMenu.LENGTH_BUTTON_BASE_RIGHT
                + (length - GarmentLength.MIN));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (this.saraycore$isOverBar(mouseX, mouseY, LEFT_BAR_Y)) {
                this.dragging = 1;
                this.saraycore$sendLeft(this.saraycore$lengthAt(mouseX));
                return true;
            }
            if (this.saraycore$isOverBar(mouseX, mouseY, RIGHT_BAR_Y)) {
                this.dragging = 2;
                this.saraycore$sendRight(this.saraycore$lengthAt(mouseX));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.dragging == 1) {
            this.saraycore$sendLeft(this.saraycore$lengthAt(mouseX));
            return true;
        }
        if (this.dragging == 2) {
            this.saraycore$sendRight(this.saraycore$lengthAt(mouseX));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && this.dragging != 0) {
            this.dragging = 0;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Left/Right arrows nudge the left bar; Up/Down nudge the right bar.
        // Each press moves one 5% step.
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT) {
            int delta = keyCode == GLFW.GLFW_KEY_LEFT ? -GarmentLength.STEP : GarmentLength.STEP;
            this.lastSentLeft = -1;
            this.saraycore$sendLeft(GarmentLength.snap(this.menu.leftLength() + delta));
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_UP) {
            int delta = keyCode == GLFW.GLFW_KEY_DOWN ? -GarmentLength.STEP : GarmentLength.STEP;
            this.lastSentRight = -1;
            this.saraycore$sendRight(GarmentLength.snap(this.menu.rightLength() + delta));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Tooltip text for an empty input well, or null when not hovering one. */
    @Nullable
    private Component saraycore$emptySlotHint(int mouseX, int mouseY) {
        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot slot = this.menu.slots.get(i);
            if (i > DyeingLoomBlockEntity.MATERIAL_SLOT || slot.hasItem()) {
                continue;
            }
            int x = this.leftPos + slot.x - 1;
            int y = this.topPos + slot.y - 1;
            if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) {
                return switch (i) {
                    case DyeingLoomBlockEntity.GARMENT_SLOT ->
                            Component.translatable("gui.saraycore.dyeing_loom.garment_hint");
                    case DyeingLoomBlockEntity.PRIMARY_DYE_SLOT ->
                            Component.translatable("gui.saraycore.dyeing_loom.primary_dye_hint");
                    case DyeingLoomBlockEntity.SECONDARY_DYE_SLOT ->
                            Component.translatable("gui.saraycore.dyeing_loom.secondary_dye_hint");
                    default -> Component.translatable("gui.saraycore.dyeing_loom.material_hint");
                };
            }
        }
        return null;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // Only the container title and the player-inventory title; the length
        // readout is conveyed by the two bars themselves (and would not fit
        // across the 176-wide panel in cyrillic).
        super.renderLabels(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        Component empty = this.saraycore$emptySlotHint(mouseX, mouseY);
        if (empty != null) {
            graphics.renderTooltip(this.font, empty, mouseX, mouseY);
            return;
        }
        if (this.saraycore$isOverBar(mouseX, mouseY, LEFT_BAR_Y)
                || this.saraycore$isOverBar(mouseX, mouseY, RIGHT_BAR_Y)) {
            graphics.renderTooltip(this.font,
                    Component.translatable("gui.saraycore.dyeing_loom.length_hint"),
                    mouseX, mouseY);
            return;
        }
        super.renderTooltip(graphics, mouseX, mouseY);
    }

    // --- 3D armor-stand preview --------------------------------------------

    private void saraycore$drawPreview(GuiGraphics graphics) {
        ItemStack result = this.menu.getSlot(DyeingLoomMenu.RESULT_SLOT).getItem();
        if (this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        if (this.previewStand == null) {
            this.previewStand = EntityType.ARMOR_STAND.create(this.minecraft.level);
            if (this.previewStand != null) {
                // Visible stand (so the mannequin reads as a body, not just
                // floating armour), arms shown for the mittens, no stone base
                // plate to keep the silhouette clean.
                this.previewStand.setInvisible(false);
                this.previewStand.setNoBasePlate(true);
                this.previewStand.setShowArms(true);
                this.previewStand.setPos(0, 0, 0);
            }
        }
        if (this.previewStand != null) {
            if (result.isEmpty()) {
                // No garment: clear everything the stand was wearing so a
                // previously previewed piece does not linger.
                if (!this.previewStack.isEmpty()) {
                    this.previewStack = ItemStack.EMPTY;
                    this.previewStand.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
                    this.previewStand.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                }
            } else {
                // The result may be a Curios-only garment that an armor stand
                // cannot equip into a Curios slot, so the preview wears a
                // hidden vanilla-armor copy (debug_socks / debug_mittens)
                // carrying the result's colours and lengths. Clear both
                // armour slots first so switching from socks to mittens (or
                // vice versa) does not leave the old piece on the stand.
                ItemStack debugStack = saraycore$debugCopyOf(result);
                if (!ItemStack.isSameItemSameComponents(debugStack, this.previewStack)) {
                    this.previewStack = debugStack;
                    this.previewStand.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
                    this.previewStand.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                    this.previewStand.setItemSlot(equipmentSlotFor(result), debugStack);
                }
            }
            if (!result.isEmpty()) {
                int x1 = this.leftPos + PREVIEW_X;
                int y1 = this.topPos + PREVIEW_Y;
                InventoryScreen.renderEntityInInventoryFollowsAngle(
                        graphics,
                        x1, y1, x1 + PREVIEW_W, y1 + PREVIEW_H,
                        PREVIEW_SCALE, 0.0F,
                        -0.4F, 0.0F,
                        this.previewStand);
            }
        }
    }

    /**
     * A one-stack debug-item copy of the result, carrying the result's
     * {@link GarmentColors} and {@link GarmentLength} so the armor-stand
     * model and tints match the previewed garment.
     */
    private static ItemStack saraycore$debugCopyOf(ItemStack result) {
        ItemStack debug = new ItemStack(saraycore$debugItemFor(result));
        GarmentColors.set(debug, GarmentColors.of(result));
        GarmentLength.Lengths lengths = GarmentLength.of(result);
        GarmentLength.set(debug, lengths.left(), lengths.right());
        return debug;
    }

    private static net.minecraft.world.item.Item saraycore$debugItemFor(ItemStack result) {
        if (result.is(FemboycraftItems.MITTENS.get())) {
            return FemboycraftItems.DEBUG_MITTENS.get();
        }
        return FemboycraftItems.DEBUG_SOCKS.get();
    }

    private static EquipmentSlot equipmentSlotFor(ItemStack stack) {
        if (stack.is(FemboycraftItems.MITTENS.get())) {
            return EquipmentSlot.CHEST;
        }
        return EquipmentSlot.LEGS;
    }
}
