package org.raspizdai.saraycore.femboy;

import net.minecraft.core.Holder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.raspizdai.saraycore.SarayCore;

/**
 * Femboycraft armor pieces.
 *
 * <p>{@link #PROGRAMMING_SOCKS} and {@link #MITTENS} are the player-facing
 * garments. They are {@link GarmentArmorItem}s — ordinary {@link ArmorItem}s
 * when Curios is absent (right-click equips them into the leggings / chestplate
 * slot), but when Curios is loaded their {@code use()} refuses the vanilla
 * equip so they only go into Curios slots (feet / hands, see the
 * {@code curios:item/feet} and {@code curios:item/hands} tags). The Curios
 * capability itself is attached in {@link FemboycraftCurios}.</p>
 *
 * <p>{@link #DEBUG_SOCKS} and {@link #DEBUG_MITTENS} are hidden vanilla-armor
 * copies used only by the Dyeing Loom's armor-stand preview. Curios slots do
 * not exist on armor stands, so the preview equips the debug item (a plain
 * ArmorItem) carrying the result's colours and lengths instead. They are
 * deliberately left out of the creative tab and of {@link DyeingLoomBlockEntity#isGarment}
 * so players never handle them.</p>
 */
public final class FemboycraftItems {

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SarayCore.MODID);

    public static final DeferredItem<ArmorItem> PROGRAMMING_SOCKS = ITEMS.register("programming_socks",
            () -> new GarmentArmorItem(FemboycraftMaterials.PROGRAMMING_SOCKS, ArmorItem.Type.LEGGINGS,
                    new Item.Properties()
                            .durability(ArmorItem.Type.LEGGINGS
                                    .getDurability(FemboycraftMaterials.DURABILITY_FACTOR))
                            .rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<ArmorItem> MITTENS = ITEMS.register("mittens",
            () -> new GarmentArmorItem(FemboycraftMaterials.MITTENS, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties()
                            .durability(ArmorItem.Type.CHESTPLATE
                                    .getDurability(FemboycraftMaterials.DURABILITY_FACTOR))
                            .rarity(Rarity.UNCOMMON)));

    /**
     * Hidden leggings-armor copy of the programming socks, for the armor-stand
     * preview only. Same material so it renders with the same textures and
     * slim model.
     */
    public static final DeferredItem<ArmorItem> DEBUG_SOCKS = ITEMS.register("debug_socks",
            () -> new ArmorItem(FemboycraftMaterials.PROGRAMMING_SOCKS, ArmorItem.Type.LEGGINGS,
                    new Item.Properties()
                            .durability(ArmorItem.Type.LEGGINGS
                                    .getDurability(FemboycraftMaterials.DURABILITY_FACTOR))
                            .rarity(Rarity.UNCOMMON)));

    /**
     * Hidden chestplate-armor copy of the mittens, for the armor-stand preview
     * only.
     */
    public static final DeferredItem<ArmorItem> DEBUG_MITTENS = ITEMS.register("debug_mittens",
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

    /**
     * ArmorItem whose vanilla equip is suppressed when Curios is loaded, so the
     * garment only enters a Curios slot. Without Curios it behaves as ordinary
     * armor (calls super).
     *
     * <p>Two equip entry points are guarded:</p>
     * <ul>
     *   <li>{@code use()} — right-click in hand. Returns {@code pass} so
     *       {@link ArmorItem}'s {@code swapWithEquipmentSlot} never runs; Curios
     *       picks the click up and equips into its slot.</li>
     *   <li>{@code canEquip(ItemStack, EquipmentSlot, LivingEntity)} — the
     *       NeoForge {@code IItemExtension} hook that {@code ArmorSlot.mayPlace}
     *       and the dispenser armor behaviour consult. Returning {@code false}
     *       blocks shift-click / drag-into-slot / dispenser equip, the paths
     *       {@code use()} does not cover.</li>
     * </ul>
     */
    static final class GarmentArmorItem extends ArmorItem {
        GarmentArmorItem(Holder<ArmorMaterial> material, ArmorItem.Type type, Item.Properties properties) {
            super(material, type, properties);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (ModList.get().isLoaded("curios")) {
                return InteractionResultHolder.pass(player.getItemInHand(hand));
            }
            return super.use(level, player, hand);
        }

        @Override
        public boolean canEquip(ItemStack stack, EquipmentSlot slot, LivingEntity entity) {
            if (ModList.get().isLoaded("curios")) {
                return false;
            }
            return super.canEquip(stack, slot, entity);
        }
    }
}
