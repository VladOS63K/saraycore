package org.raspizdai.saraycore.oc.init;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.raspizdai.saraycore.SarayCore;

/**
 * Items added by SarayCore's OpenComputers integration.
 *
 * <p>Registered with the mod event bus during mod construction, but only when
 * OpenComputers is present.</p>
 */
public final class SarayCoreOCItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SarayCore.MODID);

    public static final DeferredItem<Item> INTERNET_CARD_T4 =
            ITEMS.register("internet_card_t4", () -> new Item(
                    new Item.Properties().rarity(Rarity.RARE).stacksTo(16)));

    private SarayCoreOCItems() {
    }

    public static void register(IEventBus modBus) {
        if (!ModList.get().isLoaded("opencomputers")) {
            return;
        }
        ITEMS.register(modBus);
    }
}
