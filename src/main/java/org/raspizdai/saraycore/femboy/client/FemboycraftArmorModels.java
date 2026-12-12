package org.raspizdai.saraycore.femboy.client;

import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.femboy.FemboycraftItems;
import org.raspizdai.saraycore.femboy.GarmentColors;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Slim armor geometry for the Femboycraft garments.
 *
 * <p>Vanilla armor is deliberately chunky: the outer (chest) model inflates
 * every box by a full 1.0 model pixel, so a chestplate's 4px arm renders 6px
 * wide. On arm- and leg-sized garments that reads as "thicker than the limb"
 * rather than as clothing, so both pieces render through this slim model
 * instead, which visually hugs the body while still clearing the skin.</p>
 *
 * <p>The 0.35px offset is not arbitrary: {@code PlayerModel} draws every skin
 * overlay part (jacket, sleeves, pant legs) inflated by 0.25px. Anything at or
 * below that sits <em>inside</em> the overlay, and any skin whose overlay has
 * opaque pixels — i.e. most skins — pokes straight through the garment,
 * producing torn-looking artifacts. Default Steve happens to have an empty
 * overlay, which is why it looked fine there. 0.35 clears the overlay by
 * 0.1px and is still far slimmer than vanilla armor (0.5 legs / 1.0 chest).</p>
 */
// All three events below are mod-bus events (see the class docs on
// EntityRenderersEvent / RegisterClientExtensionsEvent), hence bus = MOD.
@EventBusSubscriber(modid = SarayCore.MODID, value = Dist.CLIENT,
        bus = EventBusSubscriber.Bus.MOD)
public final class FemboycraftArmorModels {

    /**
     * Must stay above the 0.25px skin-overlay inflation (see the class docs);
     * 0.35 leaves a 0.1px margin without looking like plate armor.
     */
    private static final CubeDeformation DEFORMATION = new CubeDeformation(0.35F);

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(SarayCore.MODID, "femboy_armor"), "main");

    private static HumanoidModel<?> socksModel;
    private static HumanoidModel<?> mittensModel;

    private FemboycraftArmorModels() {
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        // 64x32 is the texture layout the vanilla armor layers use.
        event.registerLayerDefinition(LAYER, () -> LayerDefinition.create(
                HumanoidModel.createMesh(DEFORMATION, 0.0F), 64, 32));
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        socksModel = new HumanoidModel<>(event.getEntityModels().bakeLayer(LAYER));
        mittensModel = new HumanoidModel<>(event.getEntityModels().bakeLayer(LAYER));
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new SlimArmorModel(() -> socksModel), FemboycraftItems.PROGRAMMING_SOCKS.get());
        event.registerItem(new SlimArmorModel(() -> mittensModel), FemboycraftItems.MITTENS.get());
    }

    /** Swaps in the slim model; the layer copies pose and visibility over. */
    private static final class SlimArmorModel implements IClientItemExtensions {
        private final java.util.function.Supplier<HumanoidModel<?>> model;

        private SlimArmorModel(java.util.function.Supplier<HumanoidModel<?>> model) {
            this.model = model;
        }

        @Override
        public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack,
                EquipmentSlot slot, HumanoidModel<?> original) {
            HumanoidModel<?> slim = this.model.get();
            return slim != null ? slim : original;
        }

        /**
         * Layer 0 is the primary mask, layer 1 the secondary mask (see
         * {@link org.raspizdai.saraycore.femboy.FemboycraftMaterials#layers}).
         * Returning 0 would skip the layer, so the default palette is applied
         * here rather than being left to the material.
         */
        @Override
        public int getArmorLayerTintColor(ItemStack stack, LivingEntity entity,
                net.minecraft.world.item.ArmorMaterial.Layer layer, int layerIdx, int fallbackColor) {
            GarmentColors colors = GarmentColors.of(stack);
            return layerIdx == 0 ? colors.primary() : colors.secondary();
        }
    }
}