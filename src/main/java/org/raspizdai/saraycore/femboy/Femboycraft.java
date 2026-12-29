package org.raspizdai.saraycore.femboy;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.femboy.init.FemboycraftBlocks;
import org.raspizdai.saraycore.femboy.init.FemboycraftMenus;

/**
 * Femboycraft module entrypoint.
 *
 * <p>Registers the armor materials, the garment items and the dedicated
 * creative tab. Everything here is unconditional — unlike the OpenComputers
 * module it depends on nothing but vanilla — except the Curios capability,
 * which is attached only when Curios is loaded (see
 * {@link #onRegisterCapabilities}).</p>
 */
public final class Femboycraft {

    private Femboycraft() {
    }

    /**
     * Called from the core mod constructor so the entries land on the mod event
     * bus before {@code RegisterEvent} fires.
     */
    public static void register(IEventBus modBus) {
        GarmentColors.register(modBus);
        GarmentLength.register(modBus);
        FemboycraftMaterials.register(modBus);
        FemboycraftItems.register(modBus);
        FemboycraftBlocks.register(modBus);
        FemboycraftMenus.register(modBus);
        FemboycraftCreativeTab.register(modBus);
        modBus.addListener(Femboycraft::onRegisterCapabilities);
    }

    /**
     * Attaches the Curios item capability to the garments when Curios is
     * loaded. {@link FemboycraftCurios} references the Curios API directly, so
     * it must only be class-loaded when Curios is present — hence the
     * {@code isLoaded} guard rather than an unconditional {@code @SubscribeEvent}
     * on a class that imports Curios types.
     */
    private static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        if (ModList.get().isLoaded("curios")) {
            FemboycraftCurios.register(event);
        }
    }
}

