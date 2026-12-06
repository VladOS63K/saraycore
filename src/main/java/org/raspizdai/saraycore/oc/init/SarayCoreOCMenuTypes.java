package org.raspizdai.saraycore.oc.init;

import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.oc.menu.RaidTier2Menu;

import net.minecraft.world.SimpleContainer;

/**
 * Menu types registered by SarayCore's OpenComputers integration.
 */
public final class SarayCoreOCMenuTypes {
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(net.minecraft.core.registries.Registries.MENU, SarayCore.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<RaidTier2Menu>> RAID_T2 =
            MENUS.register("raid_t2", () -> IMenuTypeExtension.create(
                    (id, inv, buf) -> new RaidTier2Menu(id, inv, new SimpleContainer(6))));

    private SarayCoreOCMenuTypes() {
    }

    public static void register(IEventBus modBus) {
        if (!ModList.get().isLoaded("opencomputers")) {
            return;
        }
        MENUS.register(modBus);
    }
}
