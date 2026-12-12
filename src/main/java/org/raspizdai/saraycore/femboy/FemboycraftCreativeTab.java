package org.raspizdai.saraycore.femboy;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.raspizdai.saraycore.SarayCore;

/**
 * Femboycraft: a self-contained creative tab holding the garment armor.
 *
 * <p>The tab is deliberately left unanchored (no {@code withTabsBefore} /
 * {@code withTabsAfter}) for the same reason the SarayCore tab is: anchoring
 * onto a vanilla bottom-row tab pushes SPAWN_EGGS out of the visible row.
 * Unanchored, every vanilla tab keeps its slot.</p>
 */
public final class FemboycraftCreativeTab {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SarayCore.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> FEMBOYCRAFT =
            TABS.register("femboycraft", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.saraycore.femboycraft"))
                    .icon(() -> new ItemStack(FemboycraftItems.PROGRAMMING_SOCKS.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(FemboycraftItems.PROGRAMMING_SOCKS.get());
                        output.accept(FemboycraftItems.MITTENS.get());
                        output.accept(org.raspizdai.saraycore.femboy.init.FemboycraftBlocks.DYEING_LOOM_ITEM.get());
                    })
                    .build());

    private FemboycraftCreativeTab() {
    }

    static void register(IEventBus modBus) {
        TABS.register(modBus);
    }
}
