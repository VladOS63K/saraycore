package org.raspizdai.saraycore.oc;

import org.raspizdai.saraycore.SarayCore;
import org.raspizdai.saraycore.oc.init.SarayCoreOCBlocks;

import li.cil.oc.common.capabilities.CapabilitySidedComponent;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.IBlockCapabilityProvider;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;

/**
 * NeoForge capability registration for SarayCore blocks that reuse
 * OpenComputers block entity types.
 *
 * <p>OpenComputers registers its network capabilities via
 * {@code RegisterCapabilitiesEvent.registerBlockEntity}, which NeoForge
 * resolves through the block entity type's {@code getValidBlocks()} — a set
 * fixed at type construction time. Since {@code raid_t2}/{@code max_case}
 * are validated onto OC's {@code RAID}/{@code CASE} types by mixin (the types
 * themselves keep only the OC blocks in {@code validBlocks}), they inherit
 * none of the capability registrations. Without the environment capability,
 * {@code Network.getNetworkNode} sees no node on the block, so the RAID T2
 * silently never joins any computer network — its filesystem exists (the
 * analyzer shows a node with an empty energy buffer) but no OS ever detects
 * it.</p>
 *
 * <p>This mirrors OC's own per-type provider logic for our blocks,
 * registering by {@link Block} directly so the {@code validBlocks} snapshot
 * is bypassed.</p>
 */
@EventBusSubscriber(modid = SarayCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class SarayCoreOCCapabilities {
    private SarayCoreOCCapabilities() {
    }

    @SubscribeEvent
    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        if (!ModList.get().isLoaded("opencomputers")) {
            return;
        }
        // DeferredBlock lookup is safe here: this mod-bus event fires after
        // block registration completed.
        registerForBlocks(event,
                SarayCoreOCBlocks.RAID_T2.get(),
                SarayCoreOCBlocks.MAX_CASE.get());
    }

    /** Mirrors {@code EventHandlerHelper.registerOpenComputersCapabilities}. */
    private static void registerForBlocks(RegisterCapabilitiesEvent event, Block... blocks) {
        event.registerBlock(
                li.cil.oc.common.Capabilities.EnvironmentCapability(),
                (level, pos, state, blockEntity, side) ->
                        blockEntity instanceof li.cil.oc.api.network.Environment environment
                                ? environment : null,
                blocks);

        event.registerBlock(
                li.cil.oc.common.Capabilities.SidedEnvironmentCapability(),
                (level, pos, state, blockEntity, side) -> {
                    if (blockEntity instanceof li.cil.oc.api.network.SidedEnvironment environment) {
                        return environment;
                    }
                    if (blockEntity instanceof li.cil.oc.api.network.Environment environment
                            && blockEntity instanceof li.cil.oc.api.network.SidedComponent) {
                        return new CapabilitySidedComponent.SidedEnvironmentAdapter(environment);
                    }
                    return null;
                },
                blocks);

        event.registerBlock(
                li.cil.oc.common.Capabilities.ColoredCapability(),
                (level, pos, state, blockEntity, side) ->
                        blockEntity instanceof li.cil.oc.api.internal.Colored colored ? colored : null,
                blocks);

        event.registerBlock(
                net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                (IBlockCapabilityProvider<IItemHandler, net.minecraft.core.Direction>)
                        (level, pos, state, blockEntity, side) -> itemHandler(blockEntity, side),
                blocks);
    }

    private static IItemHandler itemHandler(BlockEntity blockEntity, net.minecraft.core.Direction side) {
        if (!(blockEntity instanceof Container inventory)) {
            return null;
        }
        if (inventory instanceof WorldlyContainer sidedInventory && side != null) {
            return new SidedInvWrapper(sidedInventory, side);
        }
        return new InvWrapper(inventory);
    }
}
