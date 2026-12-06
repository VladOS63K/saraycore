package org.raspizdai.saraycore.oc.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import li.cil.oc.client.renderer.RenderTypes;
import li.cil.oc.common.blockentity.Raid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;
import org.raspizdai.saraycore.oc.block.RaidTier2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin for OC's {@code RaidRenderer} that renders the RAID T2's six indicator
 * lights (2 rows of 3) exactly like the normal RAID does — only spread over two
 * rows instead of one.
 *
 * <p>Light semantics are copied 1:1 from OpenComputers' own RAID renderer:</p>
 * <ul>
 *   <li><b>Red</b> ({@code raid_front_error}) — the slot is <em>empty</em>.</li>
 *   <li><b>Green</b> ({@code raid_front_activity}) — only while that specific
 *       disk is being accessed. This is the same 400&nbsp;ms
 *       {@code lastAccess} window (with the same 10% random skip) that OC uses,
 *       so an idle RAID shows no green lights at all.</li>
 * </ul>
 *
 * <p><b>Positions.</b> After OC's {@code mirrorScale(1,-1,1)}, pose y&nbsp;=&nbsp;0
 * is the TOP of the face. The top row of lights is at block px 4..5 and the
 * bottom row at px 7..8, leaving a 1&nbsp;px gap at px 6.</p>
 */
@Mixin(targets = "li.cil.oc.client.renderer.tileentity.RaidRenderer", remap = false)
public class MixinRaidRenderer {

    @Unique
    private static final float U1 = 2f / 16f;

    @Unique
    private static final float FS = 4f / 16f;

    @Unique
    private static TextureAtlasSprite saraycore$errorIcon;

    @Unique
    private static TextureAtlasSprite saraycore$activityIcon;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, remap = false)
    private void saraycore$render6(Raid raid, float dt, PoseStack stack,
                                    MultiBufferSource buffer, int light, int overlay,
                                    CallbackInfo ci) {
        if (!(raid.getBlockState().getBlock() instanceof RaidTier2)) {
            return;
        }

        saraycore$resolveIcons();

        RenderSystem.setShaderColor(1, 1, 1, 1);

        stack.pushPose();
        stack.translate(0.5, 0.5, 0.5);

        Direction yaw = raid.yaw();
        if (yaw == Direction.WEST) {
            stack.mulPose(Axis.YP.rotationDegrees(-90));
        } else if (yaw == Direction.NORTH) {
            stack.mulPose(Axis.YP.rotationDegrees(180));
        } else if (yaw == Direction.EAST) {
            stack.mulPose(Axis.YP.rotationDegrees(90));
        }

        stack.translate(-0.5, 0.5, 0.505);
        // mirrorScale(1, -1, 1): flip Y so pose y=0 is the TOP of the face.
        stack.scale(1, -1, 1);

        VertexConsumer r = buffer.getBuffer(RenderTypes.BLOCK_OVERLAY);

        boolean[] presence = raid.presence();
        int size = raid.getContainerSize(); // 6 for RaidTier2

        // Red for empty slots (exactly like OC's normal RAID).
        for (int slot = 0; slot < size; slot++) {
            boolean present = slot < presence.length && presence[slot];
            if (!present) {
                saraycore$drawLight(stack, r, slot, saraycore$errorIcon);
            }
        }

        // Green only for the one slot currently being accessed, using the
        // exact same 400 ms / 10% skip logic as OC's RAID renderer.
        long lastAccess = raid.lastAccess();
        if (System.currentTimeMillis() - lastAccess < 400
                && raid.getEnvironmentLevel().getRandom().nextDouble() > 0.1) {
            int slot = (int) (lastAccess % size);
            boolean present = slot < presence.length && presence[slot];
            if (present) {
                saraycore$drawLight(stack, r, slot, saraycore$activityIcon);
            }
        }

        stack.popPose();
        ci.cancel();
    }

    @Unique
    private static void saraycore$resolveIcons() {
        if (saraycore$errorIcon != null && saraycore$activityIcon != null) {
            return;
        }
        saraycore$errorIcon = Minecraft.getInstance().getModelManager()
                .getAtlas(InventoryMenu.BLOCK_ATLAS)
                .getSprite(ResourceLocation.fromNamespaceAndPath("opencomputers", "block/overlay/raid_front_error"));
        saraycore$activityIcon = Minecraft.getInstance().getModelManager()
                .getAtlas(InventoryMenu.BLOCK_ATLAS)
                .getSprite(ResourceLocation.fromNamespaceAndPath("opencomputers", "block/overlay/raid_front_activity"));
    }

    /**
     * Draws one 2&nbsp;px-tall indicator light for the given slot, mapping only
     * the light strip (texture y 4..5) of the overlay texture.
     *
     * @param slot 0..5 — column = slot%3, row = slot/3 (0 = top, 1 = bottom)
     */
    @Unique
    private static void saraycore$drawLight(PoseStack stack, VertexConsumer r, int slot,
                                             TextureAtlasSprite icon) {
        int col = slot % 3;
        int row = slot / 3;

        float l = U1 + col * FS;
        float h = U1 + (col + 1) * FS;

        // V range = the 2px light strip only (texture y 4..5).
        float v0 = icon.getV0();
        float v1 = icon.getV1();
        float vTop = v0 + (4f / 16f) * (v1 - v0);
        float vBot = v0 + (5f / 16f) * (v1 - v0);

        // pose y (0 = top of face after the Y flip). The baked lamp holes in
        // the front texture are at px 4..5 (top row) and px 11..12 (bottom
        // row), each 2x2 px like the normal RAID.
        float yTop = (row == 0) ? (4f / 16f) : (11f / 16f);
        float yBot = (row == 0) ? (6f / 16f) : (13f / 16f);

        Matrix4f matrix = stack.last().pose();
        r.addVertex(matrix, l, yBot, 0).setUv(icon.getU(l), vBot);
        r.addVertex(matrix, h, yBot, 0).setUv(icon.getU(h), vBot);
        r.addVertex(matrix, h, yTop, 0).setUv(icon.getU(h), vTop);
        r.addVertex(matrix, l, yTop, 0).setUv(icon.getU(l), vTop);
    }
}
