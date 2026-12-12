package org.raspizdai.saraycore.femboy.client;

import javax.annotation.Nullable;

import org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity;
import org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import org.raspizdai.saraycore.SarayCore;

/**
 * Screen for the Dyeing Loom.
 *
 * <p>The window background is a plain panel composited from vanilla's own
 * {@code generic_54} sprites (see {@code gen_loom_gui.py}), so the border and
 * colours are Mojang's pixels.</p>
 *
 * <p>Slot wells are <em>not</em> baked into that texture: each well is blitted
 * at runtime from the vanilla slot sprite at the exact position of the
 * matching {@link Slot} (slot coordinates minus one, which is how vanilla
 * container textures are laid out). That makes a well drifting away from its
 * slot impossible, no matter how the window is resized or re-laid-out.</p>
 */
public class DyeingLoomScreen extends AbstractContainerScreen<DyeingLoomMenu> {

    /** Plain panel, no slot wells baked in. */
    private static final ResourceLocation PANEL = ResourceLocation.fromNamespaceAndPath(
            SarayCore.MODID, "textures/gui/dyeing_loom.png");

    /** Vanilla container sheet — source of the 18x18 slot well sprite. */
    private static final ResourceLocation VANILLA_CONTAINER =
            ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");

    // Sprite offsets of the vanilla slot well inside generic_54.png.
    private static final int WELL_U = 7;
    private static final int WELL_V = 17;
    private static final int WELL_SIZE = 18;

    // --- layout (kept in sync with gen_loom_gui.py / preview_loom_gui.py) ---
    private static final int WIDTH = 194;
    private static final int HEIGHT = 198;

    private static final int SWATCH_SIZE = 9;
    private static final int SWATCH_PITCH = 10;
    private static final int SWATCHES = 16;
    private static final int SWATCH_X = 8;

    private static final int LABEL_PRIMARY_Y = 44;
    private static final int ROW_PRIMARY_Y = 54;
    private static final int LABEL_SECONDARY_Y = 66;
    private static final int ROW_SECONDARY_Y = 76;
    private static final int BUTTONS_Y = 92;

    private static final int LABEL_COLOR = 0x404040;

    public DyeingLoomScreen(DyeingLoomMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = WIDTH;
        this.imageHeight = HEIGHT;
        // "Inventory" label omitted so it cannot collide with the buttons.
        this.inventoryLabelY = HEIGHT + 8;
    }

    @Override
    protected void init() {
        super.init();

        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.saraycore.dyeing_loom.apply"),
                button -> this.saraycore$sendButton(DyeingLoomMenu.BUTTON_APPLY))
                .bounds(this.leftPos + 20, this.topPos + BUTTONS_Y, 84, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.saraycore.dyeing_loom.reset"),
                button -> this.saraycore$sendButton(DyeingLoomMenu.BUTTON_RESET))
                .bounds(this.leftPos + 110, this.topPos + BUTTONS_Y, 46, 20)
                .build());
    }

    /** Swatch clicks go through vanilla's container-button channel. */
    private void saraycore$sendButton(int id) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(PANEL, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        this.saraycore$drawSlotWells(graphics);
        this.saraycore$drawSwatches(graphics, mouseX, mouseY);
    }

    /**
     * One vanilla well per menu slot, positioned from the slot itself so the
     * well and the slot's hit-box always coincide.
     */
    private void saraycore$drawSlotWells(GuiGraphics graphics) {
        for (Slot slot : this.menu.slots) {
            graphics.blit(VANILLA_CONTAINER,
                    this.leftPos + slot.x - 1, this.topPos + slot.y - 1,
                    WELL_U, WELL_V, WELL_SIZE, WELL_SIZE);
        }
    }

    private void saraycore$drawSwatches(GuiGraphics graphics, int mouseX, int mouseY) {
        for (int row = 0; row < 2; row++) {
            int rowY = this.topPos + (row == 0 ? ROW_PRIMARY_Y : ROW_SECONDARY_Y);
            int selected = row == 0 ? this.menu.primaryColor() : this.menu.secondaryColor();
            for (int i = 0; i < SWATCHES; i++) {
                int argb = DyeColor.byId(i).getTextColor() | 0xFF000000;
                this.saraycore$drawSwatch(graphics,
                        this.leftPos + SWATCH_X + i * SWATCH_PITCH, rowY,
                        argb, argb == selected, mouseX, mouseY);
            }
        }
    }

    private void saraycore$drawSwatch(GuiGraphics graphics, int x, int y,
            int argb, boolean selected, int mouseX, int mouseY) {
        // Beveled like a vanilla slot: dark top/left, light bottom/right.
        graphics.fill(x, y, x + SWATCH_SIZE, y + SWATCH_SIZE, 0xFF373737);
        graphics.fill(x + SWATCH_SIZE - 1, y + 1, x + SWATCH_SIZE, y + SWATCH_SIZE - 1, 0xFFFFFFFF);
        graphics.fill(x + 1, y + SWATCH_SIZE - 1, x + SWATCH_SIZE, y + SWATCH_SIZE, 0xFFFFFFFF);
        graphics.fill(x + 1, y + 1, x + SWATCH_SIZE - 1, y + SWATCH_SIZE - 1, argb);

        boolean hovered = mouseX >= x && mouseX < x + SWATCH_SIZE
                && mouseY >= y && mouseY < y + SWATCH_SIZE;
        if (selected || hovered) {
            graphics.renderOutline(x - 1, y - 1, SWATCH_SIZE + 2, SWATCH_SIZE + 2,
                    selected ? 0xFFFFFFFF : 0xFFBFBFBF);
        }
    }

    /** Tooltip text for an empty input well, or null when not hovering one. */
    @Nullable
    private Component saraycore$emptySlotHint(int mouseX, int mouseY) {
        for (Slot slot : this.menu.slots) {
            if (slot.index > DyeingLoomBlockEntity.SECONDARY_DYE_SLOT || slot.hasItem()) {
                continue;
            }
            int x = this.leftPos + slot.x - 1;
            int y = this.topPos + slot.y - 1;
            if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18) {
                return switch (slot.index) {
                    case DyeingLoomBlockEntity.GARMENT_SLOT ->
                            Component.translatable("gui.saraycore.dyeing_loom.garment_hint");
                    case DyeingLoomBlockEntity.PRIMARY_DYE_SLOT ->
                            Component.translatable("gui.saraycore.dyeing_loom.primary_dye_hint");
                    default -> Component.translatable("gui.saraycore.dyeing_loom.secondary_dye_hint");
                };
            }
        }
        return null;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, LABEL_COLOR, false);
        graphics.drawString(this.font,
                Component.translatable("gui.saraycore.dyeing_loom.primary"),
                this.titleLabelX, LABEL_PRIMARY_Y, LABEL_COLOR, false);
        graphics.drawString(this.font,
                Component.translatable("gui.saraycore.dyeing_loom.secondary"),
                this.titleLabelX, LABEL_SECONDARY_Y, LABEL_COLOR, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int swatch = this.saraycore$swatchAt(mouseX, mouseY);
            if (swatch >= 0) {
                // Primary row = dye ids 0..15, secondary row = 16..31.
                this.saraycore$sendButton(swatch);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Menu button id (0..31) for the swatch under the cursor, or -1. */
    private int saraycore$swatchAt(double mouseX, double mouseY) {
        for (int row = 0; row < 2; row++) {
            int rowY = this.topPos + (row == 0 ? ROW_PRIMARY_Y : ROW_SECONDARY_Y);
            if (mouseY < rowY || mouseY >= rowY + SWATCH_SIZE) {
                continue;
            }
            for (int i = 0; i < SWATCHES; i++) {
                int x = this.leftPos + SWATCH_X + i * SWATCH_PITCH;
                if (mouseX >= x && mouseX < x + SWATCH_SIZE) {
                    return i + row * 16;
                }
            }
        }
        return -1;
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        // Empty input wells explain themselves (the text labels would collide
        // in Russian/Ukrainian, where the words are much wider).
        Component empty = this.saraycore$emptySlotHint(mouseX, mouseY);
        if (empty != null) {
            graphics.renderTooltip(this.font, empty, mouseX, mouseY);
            return;
        }
        int swatch = this.saraycore$swatchAt(mouseX, mouseY);
        if (swatch >= 0) {
            DyeColor color = DyeColor.byId(swatch % 16);
            graphics.renderTooltip(this.font,
                    Component.translatable("color.minecraft." + color.getName()),
                    mouseX, mouseY);
            return;
        }
        super.renderTooltip(graphics, mouseX, mouseY);
    }
}