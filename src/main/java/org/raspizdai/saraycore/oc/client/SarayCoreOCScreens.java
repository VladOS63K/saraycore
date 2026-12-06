package org.raspizdai.saraycore.oc.client;

import net.minecraft.util.FastColor;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.oc.init.SarayCoreOCBlocks;
import org.raspizdai.saraycore.oc.init.SarayCoreOCMenuTypes;

/**
 * Client-side registrations that fire on the <em>mod</em> event bus:
 * menu screens and block/item color handlers.
 *
 * <p>These events implement {@code IModBusEvent}, so they must be on the mod
 * bus. This class is separate from {@link SarayCoreOCClient} (game-bus tooltip
 * listener) so each bus gets its own subscriber.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SarayCoreOCScreens {
    private SarayCoreOCScreens() {
    }

    /**
     * Gold tint for the Max Case — distinct from every OC tier color
     * (light gray, yellow, cyan, brown, magenta).
     */
    private static final int MAX_CASE_TINT = FastColor.ARGB32.opaque(0xFFD700);

    @SubscribeEvent
    public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        if (!ModList.get().isLoaded("opencomputers")) {
            return;
        }
        event.register(SarayCoreOCMenuTypes.RAID_T2.get(), RaidTier2Screen::new);
    }

    @SubscribeEvent
    public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        if (!ModList.get().isLoaded("opencomputers")) {
            return;
        }
        // OC's own ColorHandler only registers its case blocks; without this
        // the Max Case faces (which carry tintindex 0) render untinted.
        event.register((state, world, pos, tintIndex) -> MAX_CASE_TINT,
                SarayCoreOCBlocks.MAX_CASE.get());
    }

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        if (!ModList.get().isLoaded("opencomputers")) {
            return;
        }
        event.register((stack, tintIndex) -> MAX_CASE_TINT,
                SarayCoreOCBlocks.MAX_CASE_ITEM.get());
    }
}
