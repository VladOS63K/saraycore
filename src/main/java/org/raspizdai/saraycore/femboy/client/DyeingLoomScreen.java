package org.raspizdai.saraycore.femboy.client;

import java.util.Optional;

import org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import org.raspizdai.saraycore.SarayCore;

/**
 * Screen for the Dyeing Loom.
 *
 * <p>The window background is composited from vanilla's own
 * {@code generic_54} sprites (see {@code gen_loom_gui.py}): the border and the
 * slot wells are Mojang's pixels, so the window matches a vanilla container
 * exactly. Every coordinate here mirrors the constants in that generator.</p>
 *
 * <p>Swatches are drawn by this screen (they are a 16-colour palette, not
 * slots) and are sized to fit the panel: 9x9 at a 10px pitch, starting 8px
 * from the left edge.</p>
 */
public class DyeingLoomScreen extends AbstractContainerScreen<DyeingLoomMenu> {

    private static final ResourceLocation BG = ResourceLocation.fromNamespaceAndPath(
            SarayCore.MODID, "textures/gui/dyeing_loom.png");

    // --- layout: must match gen_loom_gui.py ---------------------------------
    private static final int WIDTH = 176;
    private static final int HEIGHT = 198;

    private static final int SWATCH_SIZE = 9;
    private static final int SWATCH_PITCH = 10;
    private static final int SWATCHES = 16;
    private static final int SWATCH_X = 8;

    private static final int LABEL_PRIMARY_Y = 40;
    private static final int ROW_PRIMARY_Y = 50;
    private static final int LABEL_SECONDARY_Y = 62;
    private static final int ROW_SECONDARY_Y = 72;
    private static final int BUTTONS_Y = 84;

    private static final int LABEL_COLOR = 0x404040;

    public DyeingLoomScreen(DyeingLoomMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = WIDTH;
        this.imageHeight = HEIGHT;
        // The player-inventory label is omitted (see renderLabels) so it cannot
        // collide with the buttons; keep the field parked off-window.
        this.inventoryLabelY = HEIGHT + 8;
    }

    @Override
    protected void init() {
        super.init();

        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.saraycore.dyeing_loom.apply"),
                button -> this.saraycore$sendButton(DyeingLoomMenu.BUTTON_APPLY))
                .bounds(this.leftPos + 24, this.topPos + BUTTONS_Y, 80, 20)
                .build());
        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.saraycore.dyeing_loom.reset"),
                button -> this.saraycore$sendButton(DyeingLoomMenu.BUTTON_RESET))
                .bounds(this.leftPos + 108, this.topPos + BUTTONS_Y, 44, 20)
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
        graphics.blit(BG, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        this.saraycore$drawSwatches(graphics, mouseX, mouseY);
    }

    private void saraycore$drawSwatches(GuiGraphics graphics, int mouseX, int mouseY) {
        for (int i = 0; i < SWATCHES; i++) {
            int argb = DyeColor.byId(i).getTextColor() | 0xFF000000;
            this.saraycore$drawSwatch(graphics, i, argb,
                    this.leftPos + SWATCH_X + i * SWATCH_PITCH, this.topPos + ROW_PRIMARY_Y,
                    argb == this.menu.primaryColor(), mouseX, mouseY);
        }
        for (int i = 0; i < SWATCHES; i++) {
            int argb = DyeColor.byId(i).getTextColor() | 0xFF000000;
            this.saraycore$drawSwatch(graphics, i, argb,
                    this.leftPos + SWATCH_X + i * SWATCH_PITCH, this.topPos + ROW_SECONDARY_Y,
                    argb == this.menu.secondaryColor(), mouseX, mouseY);
        }
    }

    private void saraycore$drawSwatch(GuiGraphics graphics, int index, int argb,
            int x, int y, boolean selected, int mouseX, int mouseY) {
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

    /** Returns a menu button id (0..31) for the swatch under the cursor, or -1. */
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