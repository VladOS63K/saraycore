package org.raspizdai.saraycore.femboy;

import java.util.EnumMap;
import java.util.List;

import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.raspizdai.saraycore.SarayCore;

/**
 * Armor materials for the Femboycraft garments.
 *
 * <p>Both materials are iron-tier (the same defense numbers, durability
 * multiplier, enchantability and toughness vanilla's {@code iron} material
 * uses), so the garments behave exactly like ordinary armor of the slot they
 * cover. They are repaired with wool instead of iron, which matches how they
 * are crafted.</p>
 *
 * <p>Each material carries <em>two</em> layers — a primary mask and a secondary
 * mask — which the client tints with the stack's own colours (see
 * {@code FemboycraftArmorModels}). Splitting the stripes over two layers is
 * what allows one texture to show two independently chosen colours.</p>
 */
public final class FemboycraftMaterials {
    /** Durability multiplier; vanilla uses 15 for iron. */
    public static final int DURABILITY_FACTOR = 15;

    private static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(net.minecraft.core.registries.Registries.ARMOR_MATERIAL, SarayCore.MODID);

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> PROGRAMMING_SOCKS =
            ARMOR_MATERIALS.register("programming_socks", () -> new ArmorMaterial(
                    defense(ArmorItem.Type.LEGGINGS, 5),
                    // Enchantability 9 == iron.
                    9,
                    SoundEvents.ARMOR_EQUIP_LEATHER,
                    () -> Ingredient.of(Items.WHITE_WOOL),
                    layers("programming_socks"),
                    0.0F,
                    0.0F));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> MITTENS =
            ARMOR_MATERIALS.register("mittens", () -> new ArmorMaterial(
                    defense(ArmorItem.Type.CHESTPLATE, 6),
                    9,
                    SoundEvents.ARMOR_EQUIP_LEATHER,
                    () -> Ingredient.of(Items.WHITE_WOOL),
                    layers("mittens"),
                    0.0F,
                    0.0F));

    private FemboycraftMaterials() {
    }

    /**
     * Two tintable layers. {@code ArmorMaterial.Layer} resolves each to
     * {@code saraycore:textures/models/armor/<name>_primary_layer_1.png} for
     * the outer model and {@code ..._layer_2.png} for the inner one, so the
     * same material covers both slots' texture lookups.
     */
    private static List<ArmorMaterial.Layer> layers(String base) {
        return List.of(
                new ArmorMaterial.Layer(texture(base + "_primary")),
                new ArmorMaterial.Layer(texture(base + "_secondary")));
    }

    /**
     * A defense map with only the covered slot filled in. Armor only ever asks
     * its own {@link ArmorItem.Type}, so the other slots stay at zero.
     */
    private static EnumMap<ArmorItem.Type, Integer> defense(ArmorItem.Type type, int points) {
        return Util.make(new EnumMap<>(ArmorItem.Type.class), map -> map.put(type, points));
    }

    private static ResourceLocation texture(String path) {
        return ResourceLocation.fromNamespaceAndPath(SarayCore.MODID, path);
    }

    static void register(IEventBus modBus) {
        ARMOR_MATERIALS.register(modBus);
    }
}