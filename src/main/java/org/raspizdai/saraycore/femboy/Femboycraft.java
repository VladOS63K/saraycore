package org.raspizdai.saraycore.femboy;

import net.neoforged.bus.api.IEventBus;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.femboy.init.FemboycraftBlocks;
import org.raspizdai.saraycore.femboy.init.FemboycraftMenus;

/**
 * Femboycraft module entrypoint.
 *
 * <p>Registers the armor materials, the garment items and the dedicated
 * creative tab. Everything here is unconditional — unlike the OpenComputers
 * module it depends on nothing but vanilla.</p>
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
    }
}
