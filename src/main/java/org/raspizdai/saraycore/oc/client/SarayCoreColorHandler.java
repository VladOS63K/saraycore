package org.raspizdai.saraycore.oc.client;

import li.cil.oc.common.init.OCBlocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.oc.audio.SarayCoreColored;

/**
 * Registers a {@code BlockColor} for the audio blocks SarayCore makes
 * dye-paintable (tape drive, audio cable, speaker). The block models ship
 * with {@code tintindex: 0} on every face (override models in SarayCore's
 * assets), so this provider tints each face with the stored color.
 *
 * <p>Unpainted blocks ({@link SarayCoreColored#DEFAULT_COLOR}) render
 * untinted ({@code 0xFFFFFFFF}) so existing textures look unchanged.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SarayCoreColorHandler {

    private SarayCoreColorHandler() {
    }

    @SubscribeEvent
    public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> {
            if (level == null || pos == null) {
                return 0xFFFFFFFF;
            }
            if (level.getBlockEntity(pos) instanceof SarayCoreColored colored) {
                int color = colored.getColor();
                if (color == SarayCoreColored.DEFAULT_COLOR) {
                    return 0xFFFFFFFF;
                }
                return color | 0xFF000000;
            }
            return 0xFFFFFFFF;
        },
                OCBlocks.TapeDrive().get(),
                OCBlocks.AudioCable().get(),
                OCBlocks.Speaker().get());
    }
}
