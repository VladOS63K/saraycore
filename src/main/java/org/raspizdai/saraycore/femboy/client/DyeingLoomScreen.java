package org.raspizdai.saraycore.femboy.client;

import java.util.List;

import org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.femboy.GarmentColors;

/**
 * Screen for the Dyeing Loom.
 *
 * <p>Layout: garment slot top-centre, two rows of 16 dye swatches below it
 * (top row = primary colour, bottom row = secondary), then Apply / Reset
 * buttons. Swatch clicks go through the vanilla menu-button channel, so the
 * server applies and re-syncs the selection like any other container GUI.</p>
 */
public class DyeingLoomScreen extends AbstractContainerScreen<DyeingLoomMenu> {

    private static final ResourceLocation BG = ResourceLocation.fromNamespaceAndPath(
            SarayCore.MODID, "textures/gui/dyeing_loom.png");

    private static final int SWATCH = 9;
    private static final int SWATCH_GAP = 2;
    private static final int SWATCHES = 16;
    private static final int ROW_PRIMARY_Y = 48;
    private static final int ROW_SECONDARY_Y = 64;

    private static final int LABEL_COLOR = 0x404040;

    private Button applyButton;
    private Button resetButton;

    public DyeingLoomScreen(DyeingLoomMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 184;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        // Player inventory moved down to y=100; keep the label with it.
        this.inventoryLabelY = 92;

        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.saraycore.dyeing_loom.apply"),
                button -> this.saraycore$click(DyeingLoomMenu.BUTTON_APPLY))
                .bounds(this.leftPos + 52, this.topPos + 86, 72, 16)
                .build());
        this.resetButton = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.saraycore.dyeing_loom.reset"),
                button -> this.saraycore$click(DyeingLoomMenu.BUTTON_RESET))
                .bounds(this.leftPos + 128, this.topPos + 86, 44, 16)
                .build());
    }

    private void saraycore$click(int id) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BG, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        saraycore$drawSwatches(graphics);
    }

    private void saraycore$drawSwatches(GuiGraphics graphics) {
        int x = this.leftPos + 8;
        for (int i = 0; i < SWATCHES; i++) {
            int argb = DyeColor.byId(i).getTextColor() | 0xFF000000;
            saraycore$drawSwatch(graphics, x + i * (SWATCH + SWATCH_GAP), this.topPos + ROW_PRIMARY_Y,
                    argb, argb == this.menu.primaryColor());
        }
        for (int i = 0; i < SWATCHES; i++) {
            int argb = DyeColor.byId(i).getTextColor() | 0xFF000000;
            saraycore$drawSwatch(graphics, x + i * (SWATCH + SWATCH_GAP), this.topPos + ROW_SECONDARY_Y,
                    argb, argb == this.menu.secondaryColor());
        }
    }

    private void saraycore$drawSwatch(GuiGraphics graphics, int x, int y, int argb, boolean selected) {
        graphics.fill(x, y, x + SWATCH, y + SWATCH, 0xFF000000);
        graphics.fill(x + 1, y + 1, x + SWATCH - 1, y + SWATCH - 1, argb);
        if (selected) {
            // White outline + a dark inner ring so the choice is visible on any colour.
            graphics.renderOutline(x - 1, y - 1, SWATCH + 2, SWATCH + 2, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.saraycore$handleSwatchClick(mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean saraycore$handleSwatchClick(double mouseX, double mouseY) {
        int startX = this.leftPos + 8;
        for (int row = 0; row < 2; row++) {
            int rowY = this.topPos + (row == 0 ? ROW_PRIMARY_Y : ROW_SECONDARY_Y);
            if (mouseY < rowY || mouseY >= rowY + SWATCH) {
                continue;
            }
            for (int i = 0; i < SWATCHES; i++) {
                int swatchX = startX + i * (SWATCH + SWATCH_GAP);
                if (mouseX >= swatchX && mouseX < swatchX + SWATCH) {
                    // Primary row uses dye ids 0..15, secondary row 16..31.
                    this.saraycore$click(i + row * 16);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, LABEL_COLOR, false);
        graphics.drawString(this.font,
                Component.translatable("gui.saraycore.dyeing_loom.primary"),
                this.titleLabelX, ROW_PRIMARY_Y - 10, LABEL_COLOR, false);
        graphics.drawString(this.font,
                Component.translatable("gui.saraycore.dyeing_loom.secondary"),
                this.titleLabelX, ROW_SECONDARY_Y - 10, LABEL_COLOR, false);
    }

    /** Hovering a swatch shows its dye name, so the grid is self-describing. */
    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        int index = this.saraycore$swatchAt(mouseX, mouseY);
        if (index >= 0) {
            graphics.renderTooltip(this.font,
                    List.of(Component.translatable("color.minecraft." + DyeColor.byId(index).getName())),
                    java.util.Optional.empty(), mouseX, mouseY);
            return;
        }
        super.renderTooltip(graphics, mouseX, mouseY);
    }

    private int saraycore$swatchAt(int mouseX, int mouseY) {
        int startX = this.leftPos + 8;
        for (int row = 0; row < 2; row++) {
            int rowY = this.topPos + (row == 0 ? ROW_PRIMARY_Y : ROW_SECONDARY_Y);
            if (mouseY < rowY || mouseY >= rowY + SWATCH) {
                continue;
            }
            for (int i = 0; i < SWATCHES; i++) {
                int swatchX = startX + i * (SWATCH + SWATCH_GAP);
                if (mouseX >= swatchX && mouseX < swatchX + SWATCH) {
                    return i;
                }
            }
        }
        return -1;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }
}