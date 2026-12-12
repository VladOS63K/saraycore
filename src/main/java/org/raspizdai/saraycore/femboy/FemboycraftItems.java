package org.raspizdai.saraycore.femboy;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.raspizdai.saraycore.SarayCore;

/**
 * Femboycraft armor pieces.
 *
 * <p>Programming socks are ordinary leggings-slot armor; mittens are ordinary
 * chestplate-slot armor. Both use iron-tier materials (see
 * {@link FemboycraftMaterials}) and are plain {@link ArmorItem}s, so every
 * vanilla armor behaviour — right-click equip, dispensers, enchantability,
 * armor stands, trims on the socks — works unchanged.</p>
 */
public final class FemboycraftItems {

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SarayCore.MODID);

    public static final DeferredItem<ArmorItem> PROGRAMMING_SOCKS = ITEMS.register("programming_socks",
            () -> new ArmorItem(FemboycraftMaterials.PROGRAMMING_SOCKS, ArmorItem.Type.LEGGINGS,
                    new Item.Properties()
                            .durability(ArmorItem.Type.LEGGINGS
                                    .getDurability(FemboycraftMaterials.DURABILITY_FACTOR))
                            .rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<ArmorItem> MITTENS = ITEMS.register("mittens",
            () -> new ArmorItem(FemboycraftMaterials.MITTENS, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties()
                            .durability(ArmorItem.Type.CHESTPLATE
                                    .getDurability(FemboycraftMaterials.DURABILITY_FACTOR))
                            .rarity(Rarity.UNCOMMON)));

    private FemboycraftItems() {
    }

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
