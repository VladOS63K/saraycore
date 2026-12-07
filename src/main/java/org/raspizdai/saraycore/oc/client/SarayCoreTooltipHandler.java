package org.raspizdai.saraycore.oc.client;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.oc.init.SarayCoreOCBlocks;
import org.raspizdai.saraycore.oc.init.SarayCoreOCDataComponents;
import org.raspizdai.saraycore.oc.init.SarayCoreOCItems;

/**
 * Adds always-visible description lines to SarayCore's OC items.
 *
 * <p>OC's {@code SimpleBlock.appendHoverText} routes through
 * {@code Tooltip.add}, which replaces any body text longer than 20 chars with
 * a "hold SHIFT" hint, and silently drops lines whose lang key is missing.
 * We override {@code tooltipBody} on the block to bypass that, but to be
 * robust against any exception in the OC append-hover chain (and to cover
 * items whose block class we don't own, like the internet card), also append
 * the description here. {@code ItemTooltipEvent} fires after the vanilla/OC
 * tooltip list is built and lets us edit it directly.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, value = Dist.CLIENT)
public final class SarayCoreTooltipHandler {

    private SarayCoreTooltipHandler() {
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        var item = stack.getItem();

        if (item == SarayCoreOCItems.INTERNET_CARD_T4.get()) {
            add(event, "tooltip.saraycore.internet_card_t4.0");
            add(event, "tooltip.saraycore.internet_card_t4.1");
        } else if (item == SarayCoreOCBlocks.RAID_T2_ITEM.get()) {
            add(event, "tooltip.saraycore.raid_t2.0");
            add(event, "tooltip.saraycore.raid_t2.1");
        } else if (item == SarayCoreOCBlocks.MAX_CASE_ITEM.get()) {
            add(event, "tooltip.saraycore.case_max.0");
            add(event, "tooltip.saraycore.case_max.1");
        } else {
            addTapeLabel(event, stack);
        }
    }

    /**
     * Shows a tape's label on the client. OC renders that line from
     * {@code minecraft:custom_data}, which vanilla never syncs, so on the client
     * the label only exists in our mirrored component (see
     * {@link SarayCoreOCDataComponents}). OC's own line is kept when it is
     * there, e.g. right after a chunk load.
     */
    private static void addTapeLabel(ItemTooltipEvent event, ItemStack stack) {
        if (!ModList.get().isLoaded("opencomputers")
                || !(stack.getItem() instanceof li.cil.oc.common.item.Tape)) {
            return;
        }
        String label = SarayCoreOCDataComponents.tapeLabel(stack);
        if (label.isEmpty()) {
            return;
        }
        String key = li.cil.oc.common.blockentity.TapeData$.MODULE$.Label();
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!label.equals(tag.getString(key))) {
            event.getToolTip().add(Component.literal(label)
                    .withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC));
        }
    }

    private static void add(ItemTooltipEvent event, String key) {
        event.getToolTip().add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }
}
