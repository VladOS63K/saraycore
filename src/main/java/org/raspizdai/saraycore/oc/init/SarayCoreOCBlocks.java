package org.raspizdai.saraycore.oc.init;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.oc.block.MaxCase;
import org.raspizdai.saraycore.oc.block.RaidTier2;

/**
 * Blocks/items added by SarayCore's OpenComputers integration.
 *
 * <p>Registered with the mod event bus during mod construction, but only when
 * OpenComputers is present, since the block types subclass OC classes.</p>
 */
public final class SarayCoreOCBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SarayCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SarayCore.MODID);

    // Tier 6 (Tier.Six == 5) — beyond OC's creative tier (Tier.Five == 4).
    // MixinInventorySlots extends InventorySlots.computer with a custom layout
    // at index 5 (10 slots, each accepting components up to tier 1000).
    // MixinCase.energyThroughput supplies a high power throughput since
    // Settings.caseRate only has 5 entries (indices 0-4).
    // isCreative is naturally false (5 != Tier.Five), so the case requires
    // external energy — no free power generation.
    public static final DeferredBlock<MaxCase> MAX_CASE =
            BLOCKS.register("case_max", () -> new MaxCase(
                    BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2, 5),
                    5));

    public static final DeferredItem<BlockItem> MAX_CASE_ITEM =
            ITEMS.register("case_max", () -> new li.cil.oc.common.block.Item(MAX_CASE.get(),
                    new Item.Properties().rarity(Rarity.EPIC)));

    // RAID Tier 2: 6 HDD slots (double the original 3), tier +1 (Tier.Eight = 7
    // instead of Tier.Seven = 6). MixinRaid changes getContainerSize to 6 and
    // redirects createMenu to RaidTier2Menu. MixinRaidRenderer renders 6
    // indicator lights (2 rows of 3) on the front face.
    public static final DeferredBlock<RaidTier2> RAID_T2 =
            BLOCKS.register("raid_t2", () -> new RaidTier2(
                    BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2, 5)));

    public static final DeferredItem<BlockItem> RAID_T2_ITEM =
            ITEMS.register("raid_t2", () -> new li.cil.oc.common.block.Item(RAID_T2.get(),
                    new Item.Properties().rarity(Rarity.UNCOMMON)));

    private SarayCoreOCBlocks() {
    }

    public static void register(IEventBus modBus) {
        if (!ModList.get().isLoaded("opencomputers")) {
            return;
        }
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }

    public static ResourceLocation maxCaseId() {
        return ResourceLocation.fromNamespaceAndPath(SarayCore.MODID, "case_max");
    }
}
