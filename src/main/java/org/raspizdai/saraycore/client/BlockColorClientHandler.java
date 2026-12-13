package org.raspizdai.saraycore.client;

import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.net.SarayCorePackets;
import org.raspizdai.saraycore.oc.audio.SarayCoreColored;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Applies live dye-color updates to the client's audio block entities.
 *
 * <p>Chunk meshes bake block colors, so merely updating the block entity data
 * leaves the old tint on screen until the section is re-rendered (which only
 * happened on rejoin). After storing the color this handler marks the
 * containing section dirty so the dye shows up immediately.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BlockColorClientHandler {

    private BlockColorClientHandler() {
    }

    @SubscribeEvent
    public static void onRegisterPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                SarayCorePackets.BlockColor.TYPE,
                SarayCorePackets.BlockColor.STREAM_CODEC,
                BlockColorClientHandler::handle);
    }

    private static void handle(SarayCorePackets.BlockColor payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            Level level = minecraft.level;
            if (level == null || minecraft.levelRenderer == null) {
                return;
            }
            if (level.getBlockEntity(payload.pos()) instanceof SarayCoreColored colored) {
                colored.setColor(payload.color());
                net.minecraft.core.SectionPos section = net.minecraft.core.SectionPos.of(payload.pos());
                minecraft.levelRenderer.setSectionDirtyWithNeighbors(
                        section.x(), section.y(), section.z());
            }
        });
    }
}
