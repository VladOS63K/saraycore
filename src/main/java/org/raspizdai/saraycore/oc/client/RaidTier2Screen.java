package org.raspizdai.saraycore.oc.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.oc.menu.RaidTier2Menu;

/**
 * Client screen for the 6-slot RAID Tier 2.
 *
 * <p>Uses the original OC RAID window size (176×166) — no enlargement. The
 * 6 HDD slot wells sit in two rows inside the original top section (row 1 at
 * texture y&nbsp;23..38, row 2 at 50..65), and the player inventory stays at
 * the original position (y&nbsp;=&nbsp;84). {@code renderBg} also draws a
 * half-scale dark-red wipe warning in the band between the disk wells and the
 * player inventory; that band is also where vanilla puts the "Inventory"
 * label, so {@link #renderLabels} draws the window title only.
 * {@link AbstractContainerScreen#render} handles the rest (slots, tooltips).</p>
 */
public class RaidTier2Screen extends AbstractContainerScreen<RaidTier2Menu> {

    private static final ResourceLocation BG = ResourceLocation.fromNamespaceAndPath(
            SarayCore.MODID, "textures/gui/raid_t2.png");

    /** Dark red, same tone as OC's raid warning ("§4..."). */
    private static final int WARNING_COLOR = 0xAA0000;

    /** Vanilla's label colour (0x404040), used for the window title. */
    private static final int LABEL_COLOR = 0x404040;

    private static final Component WARNING_0 = Component.translatable("gui.saraycore.raid_t2.warning.0");
    private static final Component WARNING_1 = Component.translatable("gui.saraycore.raid_t2.warning.1");

    public RaidTier2Screen(RaidTier2Menu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        // The player inventory stays at its original y=84; only the "Inventory"
        // label is dropped (see renderLabels) so it cannot collide with the
        // wipe warning drawn in the same band.
    }

    /**
     * Draws the window title only.
     *
     * <p>The player inventory label sits at y=72 by default, which is exactly
     * where the second warning line is drawn. A negative
     * {@code inventoryLabelY} does not hide it either: labels are not clipped
     * to the window, so it renders above the GUI over the game world.</p>
     */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, LABEL_COLOR, false);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BG, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        // The warning sentence doesn't fit 176 px at full scale, so draw it
        // at 0.75 scale, left-aligned at x=8, directly under the HDD wells.
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(leftPos, topPos, 0);
        pose.scale(0.75f, 0.75f, 1f);
        saraycore$drawWarningLine(graphics, WARNING_0, 64);
        saraycore$drawWarningLine(graphics, WARNING_1, 71);
        pose.popPose();
    }

    /**
     * Draws one left-aligned warning line. The pose is already scaled 0.75,
     * so the on-screen target position is divided by 0.75 (multiplied by
     * 4/3) to get the scaled-space coordinate; font metrics stay unscaled.
     */
    private void saraycore$drawWarningLine(GuiGraphics graphics, Component text, int screenY) {
        graphics.drawString(font, text, (int) (8 / 0.75f), (int) (screenY / 0.75f), WARNING_COLOR, false);
    }
}
