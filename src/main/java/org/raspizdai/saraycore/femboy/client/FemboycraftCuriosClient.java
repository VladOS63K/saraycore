package org.raspizdai.saraycore.femboy.client;

import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;

import org.raspizdai.saraycore.femboy.FemboycraftItems;
import org.raspizdai.saraycore.femboy.GarmentColors;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Curios renderer for the Femboycraft garments.
 *
 * <p>Curios does not render {@link net.minecraft.world.item.ArmorItem}s in
 * curio slots on its own — the vanilla {@code HumanoidArmorLayer} only draws
 * the four equipment slots. So this class re-renders the garment's slim model
 * (the same baked geometry the worn armor uses, see
 * {@link FemboycraftArmorModels}) onto the player when it is equipped in a
 * Curios slot, replicating one {@code HumanoidArmorLayer.renderArmorPiece}
 * pass per tint layer.</p>
 *
 * <p>Like {@link org.raspizdai.saraycore.femboy.FemboycraftCurios}, this class
 * is loaded only when Curios is present —
 * {@link FemboycraftClient#onClientSetup} guards the {@link #register} call
 * with {@code ModList.isLoaded("curios")}.</p>
 */
final class FemboycraftCuriosClient {

    private FemboycraftCuriosClient() {
    }

    static void register() {
        CuriosRendererRegistry.register(FemboycraftItems.PROGRAMMING_SOCKS.get(), GarmentCurioRenderer::new);
        CuriosRendererRegistry.register(FemboycraftItems.MITTENS.get(), GarmentCurioRenderer::new);
    }

    /**
     * Renders the garment's slim model on the wearer, one pass per tint layer
     * (primary then secondary), exactly as {@code HumanoidArmorLayer} would
     * for an equipment-slot armor piece.
     */
    @SuppressWarnings("unchecked")
    private static final class GarmentCurioRenderer implements ICurioRenderer {

        @Override
        public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack,
                SlotContext slotContext, PoseStack poseStack,
                RenderLayerParent<T, M> renderLayerParent, MultiBufferSource bufferSource,
                int light, float limbSwing, float limbSwingAmount, float partialTicks,
                float ageInTicks, float netHeadYaw, float headPitch) {

            HumanoidModel<?> model = FemboycraftArmorModels.slimModelFor(stack);
            if (model == null) {
                return;
            }
            EquipmentSlot slot = FemboycraftArmorModels.armorSlotFor(stack);
            FemboycraftArmorModels.setPartVisibility(model, slot);

            // Align the slim model's pose with the player model the way
            // HumanoidArmorLayer copies the parent model's properties.
            EntityModel<T> parent = renderLayerParent.getModel();
            if (parent instanceof HumanoidModel<?> humanoidParent) {
                @SuppressWarnings({"unchecked", "rawtypes"})
                HumanoidModel rawParent = (HumanoidModel) humanoidParent;
                @SuppressWarnings("rawtypes")
                HumanoidModel rawModel = (HumanoidModel) model;
                rawParent.copyPropertiesTo(rawModel);
            }

            // Let other mods' armor-model hooks (e.g. the slim model swap)
            // participate, mirroring HumanoidArmorLayer.getArmorModelHook.
            Model renderModel = net.neoforged.neoforge.client.ClientHooks.getArmorModel(
                    slotContext.entity(), stack, slot, model);

            GarmentColors colors = GarmentColors.of(stack);
            int[] tints = {colors.primary(), colors.secondary()};
            for (int layerIdx = 0; layerIdx < tints.length; layerIdx++) {
                int color = tints[layerIdx];
                if (color == 0) {
                    continue;
                }
                ResourceLocation texture = FemboycraftArmorModels.armorTexture(stack, layerIdx);
                VertexConsumer consumer = bufferSource.getBuffer(RenderType.armorCutoutNoCull(texture));
                renderModel.renderToBuffer(poseStack, consumer, light, OverlayTexture.NO_OVERLAY, color);
            }
        }
    }
}
