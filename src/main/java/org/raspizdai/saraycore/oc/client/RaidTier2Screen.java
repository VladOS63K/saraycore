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
 * half-scale dark-red wipe warning right under the disk wells;
 * {@code inventoryLabelY} is nudged from 72 to 77 to make room for it.
 * {@link AbstractContainerScreen#render} handles the rest (labels, slots,
 * tooltips).</p>
 */
public class RaidTier2Screen extends AbstractContainerScreen<RaidTier2Menu> {

    private static final ResourceLocation BG = ResourceLocation.fromNamespaceAndPath(
            SarayCore.MODID, "textures/gui/raid_t2.png");

    /** Dark red, same tone as OC's raid warning ("§4..."). */
    private static final int WARNING_COLOR = 0xAA0000;

    private static final Component WARNING_0 = Component.translatable("gui.saraycore.raid_t2.warning.0");
    private static final Component WARNING_1 = Component.translatable("gui.saraycore.raid_t2.warning.1");

    public RaidTier2Screen(RaidTier2Menu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        // The two half-scale warning lines sit in the gap between the HDD
        // wells (bottom edge y=67) and the player inventory (y=84). Pushing
        // the "Inventory" label off-screen avoids it overlapping the warning;
        // the slots themselves are positioned independently and stay put.
        this.inventoryLabelY = -100;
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
