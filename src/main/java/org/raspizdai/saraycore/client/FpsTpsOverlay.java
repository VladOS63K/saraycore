package org.raspizdai.saraycore.client;

import java.util.Locale;

import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.net.TpsSample;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * FPS/TPS counter in the top-right corner of the HUD.
 *
 * <p>Frames per second comes straight from the client's frame limiter
 * ({@link Minecraft#getFps()}). Ticks per second can only be measured on the
 * server, so it is broadcast once per second by
 * {@link org.raspizdai.saraycore.server.ServerTpsMeter} and shown from
 * {@link TpsSample}; until a sample arrives (e.g. a server without SarayCore)
 * the line reads {@code TPS: --}.</p>
 *
 * <p>The overlay is registered above every vanilla layer so it sits in the
 * empty top-right corner of the HUD. It is hidden while the F3 debug screen is
 * open, which already prints the frame rate.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FpsTpsOverlay {
    private static final ResourceLocation LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(SarayCore.MODID, "fps_tps");

    private static final int MARGIN = 4;
    private static final int LINE_HEIGHT = 10;
    private static final int FPS_COLOR = 0xFFFFFF;
    private static final int TPS_GOOD_COLOR = 0x55FF55;
    private static final int TPS_LOW_COLOR = 0xFFFF55;
    private static final int TPS_BAD_COLOR = 0xFF5555;

    private FpsTpsOverlay() {
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(LAYER_ID, FpsTpsOverlay::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        if (minecraft.getDebugOverlay().showDebugScreen()) {
            return;
        }

        Font font = minecraft.font;
        int right = graphics.guiWidth() - MARGIN;

        String fpsText = "FPS: " + minecraft.getFps();
        graphics.drawString(font, fpsText, right - font.width(fpsText), MARGIN, FPS_COLOR, true);

        float tps = TpsSample.get();
        boolean known = !Float.isNaN(tps);
        String tpsText = known ? "TPS: " + String.format(Locale.ROOT, "%.1f", tps) : "TPS: --";
        graphics.drawString(font, tpsText, right - font.width(tpsText), MARGIN + LINE_HEIGHT,
                known ? tpsColor(tps) : FPS_COLOR, true);
    }

    private static int tpsColor(float tps) {
        if (tps >= 19.9f) {
            return TPS_GOOD_COLOR;
        }
        if (tps >= 15.0f) {
            return TPS_LOW_COLOR;
        }
        return TPS_BAD_COLOR;
    }
}