package org.raspizdai.saraycore.femboy.init;

import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.femboy.menu.DyeingLoomMenu;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Femboycraft menu types.
 */
public final class FemboycraftMenus {
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, SarayCore.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<DyeingLoomMenu>> DYEING_LOOM =
            MENUS.register("dyeing_loom", () -> IMenuTypeExtension.create(
                    (id, inventory, buffer) -> new DyeingLoomMenu(id, inventory)));

    private FemboycraftMenus() {
    }

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
    }
}