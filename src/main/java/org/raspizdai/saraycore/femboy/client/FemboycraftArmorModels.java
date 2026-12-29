package org.raspizdai.saraycore.femboy.client;

import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.femboy.FemboycraftItems;
import org.raspizdai.saraycore.femboy.GarmentColors;
import org.raspizdai.saraycore.femboy.GarmentLength;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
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
 *
 * <p><b>Length variants.</b> The dyeing loom stores a {@link GarmentLength} on
 * the stack and the item icon picks one of five texture variants from it. The
 * worn model does the same with <em>geometry</em>: five baked
 * {@link HumanoidModel}s per garment, whose leg (socks) or arm (mittens) cubes
 * are anchored at the foot/hand and grow upward, so a short length is an
 * ankle sock / wrist mitten and a long one covers the whole limb. The cubes
 * reuse the vanilla armor texture layout, so the stripe texture simply
 * stretches with the coverage.</p>
 */
// All events below are mod-bus events (see the class docs on
// EntityRenderersEvent / RegisterClientExtensionsEvent), hence bus = MOD.
@EventBusSubscriber(modid = SarayCore.MODID, value = Dist.CLIENT,
        bus = EventBusSubscriber.Bus.MOD)
public final class FemboycraftArmorModels {

    /**
     * Must stay above the 0.25px skin-overlay inflation (see the class docs);
     * 0.35 leaves a 0.1px margin without looking like plate armor.
     */
    private static final CubeDeformation DEFORMATION = new CubeDeformation(0.35F);

    /** Limb-cube height (model px) for each of the five length variants. */
    private static final int[] LIMB_HEIGHTS = {4, 6, 8, 10, 12};

    private static HumanoidModel<?>[] socksModels;
    private static HumanoidModel<?>[] mittensModels;

    private FemboycraftArmorModels() {
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        socksModels = bakeVariants(true);
        mittensModels = bakeVariants(false);
    }

    /**
     * Bakes one {@link HumanoidModel} per left/right length combination
     * (5×5 = 25 variants). For socks (legs) the leg cubes vary independently;
     * for mittens (arms) the arm cubes do. The non-varying limbs keep the
     * default 12px height — they are hidden by
     * {@code HumanoidArmorLayer.setPartVisibility} for the relevant slot
     * anyway.
     */
    private static HumanoidModel<?>[] bakeVariants(boolean socks) {
        int side = GarmentLength.VARIANTS;
        HumanoidModel<?>[] models = new HumanoidModel<?>[side * side];
        for (int lv = 0; lv < side; lv++) {
            for (int rv = 0; rv < side; rv++) {
                int leftHeight = LIMB_HEIGHTS[Math.min(lv, LIMB_HEIGHTS.length - 1)];
                int rightHeight = LIMB_HEIGHTS[Math.min(rv, LIMB_HEIGHTS.length - 1)];
                int legLeft = socks ? leftHeight : 12;
                int legRight = socks ? rightHeight : 12;
                int armLeft = socks ? 12 : leftHeight;
                int armRight = socks ? 12 : rightHeight;
                MeshDefinition mesh = createMesh(DEFORMATION, 0.0F, legLeft, legRight, armLeft, armRight);
                ModelPart root = LayerDefinition.create(mesh, 64, 32).bakeRoot();
                models[lv * side + rv] = new HumanoidModel<>(root);
            }
        }
        return models;
    }

    /**
     * Replica of {@link HumanoidModel#createMesh} whose left/right leg and
     * arm cubes are anchored at the <em>foot/hand</em> (local y = 12 for legs,
     * 10 for arms) and grow upward by the given height, instead of the fixed
     * 12px hanging from the hip/shoulder. That is what makes a shorter length
     * render as an ankle sock rather than as a thigh band, per side.
     */
    private static MeshDefinition createMesh(CubeDeformation def, float yOff,
            int legLeftHeight, int legRightHeight, int armLeftHeight, int armRightHeight) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, def),
                PartPose.offset(0.0F, yOff, 0.0F));
        root.addOrReplaceChild("hat",
                CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, def.extend(0.5F)),
                PartPose.offset(0.0F, yOff, 0.0F));
        root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -2.0F, 8, 12, 4, def),
                PartPose.offset(0.0F, yOff, 0.0F));
        // Arms: vanilla cube spans local y = -2..10 (shoulder to hand). Anchor
        // at the hand (y = 10) and grow upward, per arm.
        root.addOrReplaceChild("right_arm",
                CubeListBuilder.create().texOffs(40, 16)
                        .addBox(-3.0F, 10.0F - armRightHeight, -2.0F, 4, armRightHeight, 4, def),
                PartPose.offset(-5.0F, 2.0F + yOff, 0.0F));
        root.addOrReplaceChild("left_arm",
                CubeListBuilder.create().texOffs(40, 16).mirror()
                        .addBox(-1.0F, 10.0F - armLeftHeight, -2.0F, 4, armLeftHeight, 4, def),
                PartPose.offset(5.0F, 2.0F + yOff, 0.0F));
        // Legs: vanilla cube spans local y = 0..12 (hip to foot). Anchor at the
        // foot (y = 12) and grow upward, per leg.
        root.addOrReplaceChild("right_leg",
                CubeListBuilder.create().texOffs(0, 16)
                        .addBox(-2.0F, 12.0F - legRightHeight, -2.0F, 4, legRightHeight, 4, def),
                PartPose.offset(-1.9F, 12.0F + yOff, 0.0F));
        root.addOrReplaceChild("left_leg",
                CubeListBuilder.create().texOffs(0, 16).mirror()
                        .addBox(-2.0F, 12.0F - legLeftHeight, -2.0F, 4, legLeftHeight, 4, def),
                PartPose.offset(1.9F, 12.0F + yOff, 0.0F));
        return mesh;
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new SlimArmorModel(() -> socksModels), FemboycraftItems.PROGRAMMING_SOCKS.get());
        event.registerItem(new SlimArmorModel(() -> mittensModels), FemboycraftItems.MITTENS.get());
        // Debug copies share the same slim model so the armor-stand preview
        // renders identically to the worn garment.
        event.registerItem(new SlimArmorModel(() -> socksModels), FemboycraftItems.DEBUG_SOCKS.get());
        event.registerItem(new SlimArmorModel(() -> mittensModels), FemboycraftItems.DEBUG_MITTENS.get());
    }

    /**
     * The baked slim model for a garment stack's current left/right length
     * variants, or {@code null} before {@link #onAddLayers} has run. Used by
     * the Curio renderer (and indirectly by the armor-stand preview) so the
     * worn geometry matches the dyeing loom's bars.
     */
    static HumanoidModel<?> slimModelFor(ItemStack stack) {
        HumanoidModel<?>[] variants = stack.is(FemboycraftItems.MITTENS.get())
                || stack.is(FemboycraftItems.DEBUG_MITTENS.get()) ? mittensModels : socksModels;
        if (variants == null) {
            return null;
        }
        int leftVariant = GarmentLength.variant(GarmentLength.left(stack));
        int rightVariant = GarmentLength.variant(GarmentLength.right(stack));
        int index = leftVariant * GarmentLength.VARIANTS + rightVariant;
        return variants[Math.min(index, variants.length - 1)];
    }

    /**
     * The armor texture for one of the garment material's tint layers. Legs
     * (socks) use the inner texture, chest (mittens) the outer, matching
     * {@link net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer}'s
     * {@code usesInnerModel} rule.
     */
    static ResourceLocation armorTexture(ItemStack stack, int layerIdx) {
        ArmorItem item = (ArmorItem) stack.getItem();
        boolean inner = item.getType() == ArmorItem.Type.LEGGINGS;
        return item.getMaterial().value().layers().get(layerIdx).texture(inner);
    }

    /** Replica of {@code HumanoidArmorLayer.setPartVisibility}. */
    static void setPartVisibility(HumanoidModel<?> model, EquipmentSlot slot) {
        model.setAllVisible(false);
        switch (slot) {
            case CHEST -> {
                model.body.visible = true;
                model.rightArm.visible = true;
                model.leftArm.visible = true;
            }
            case LEGS -> {
                model.body.visible = true;
                model.rightLeg.visible = true;
                model.leftLeg.visible = true;
            }
            case FEET -> {
                model.rightLeg.visible = true;
                model.leftLeg.visible = true;
            }
            default -> {
            }
        }
    }

    /** The vanilla armor slot a garment stack covers (legs for socks, chest for mittens). */
    static EquipmentSlot armorSlotFor(ItemStack stack) {
        return stack.is(FemboycraftItems.MITTENS.get())
                || stack.is(FemboycraftItems.DEBUG_MITTENS.get()) ? EquipmentSlot.CHEST : EquipmentSlot.LEGS;
    }

    /**
     * Swaps in the slim model for the stack's current left/right length
     * variants; the layer copies pose and visibility over from the original.
     */
    private static final class SlimArmorModel implements IClientItemExtensions {
        private final java.util.function.Supplier<HumanoidModel<?>[]> models;

        private SlimArmorModel(java.util.function.Supplier<HumanoidModel<?>[]> models) {
            this.models = models;
        }

        @Override
        public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack,
                EquipmentSlot slot, HumanoidModel<?> original) {
            HumanoidModel<?>[] variants = this.models.get();
            if (variants == null) {
                return original;
            }
            int leftVariant = GarmentLength.variant(GarmentLength.left(stack));
            int rightVariant = GarmentLength.variant(GarmentLength.right(stack));
            int index = leftVariant * GarmentLength.VARIANTS + rightVariant;
            HumanoidModel<?> slim = variants[Math.min(index, variants.length - 1)];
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
