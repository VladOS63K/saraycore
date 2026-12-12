package org.raspizdai.saraycore.femboy.init;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.femboy.block.DyeingLoom;
import org.raspizdai.saraycore.femboy.block.DyeingLoomBlockEntity;

/**
 * Femboycraft blocks and their block entity types.
 */
public final class FemboycraftBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SarayCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SarayCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SarayCore.MODID);

    public static final DeferredBlock<DyeingLoom> DYEING_LOOM =
            BLOCKS.register("dyeing_loom", () -> new DyeingLoom(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.WOOD)
                            .strength(2.5F)
                            .noOcclusion()));

    public static final DeferredItem<BlockItem> DYEING_LOOM_ITEM =
            ITEMS.register("dyeing_loom", () -> new BlockItem(DYEING_LOOM.get(), new Item.Properties()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DyeingLoomBlockEntity>> DYEING_LOOM_BE =
            BLOCK_ENTITIES.register("dyeing_loom", () -> BlockEntityType.Builder
                    .of(DyeingLoomBlockEntity::new, DYEING_LOOM.get())
                    .build(null));

    private FemboycraftBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}