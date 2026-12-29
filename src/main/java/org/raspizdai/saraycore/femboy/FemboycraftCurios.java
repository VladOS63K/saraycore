package org.raspizdai.saraycore.femboy;

import top.theillusivec4.curios.api.CuriosCapability;
import top.theillusivec4.curios.api.type.capability.ICurio;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Curios integration for the Femboycraft garments.
 *
 * <p>This class is loaded <em>only</em> when Curios is present —
 * {@link Femboycraft#onRegisterCapabilities} guards the call with
 * {@code ModList.isLoaded("curios")} so the Curios API references below never
 * resolve on an install without Curios. Attaching {@link CuriosCapability#ITEM}
 * is what lets the garments enter Curios slots; which slot they accept is
 * decided by the {@code curios:item/feet} and {@code curios:item/hands} tags
 * (see {@code data/curios/tags/item/feet.json} / {@code hands.json}).</p>
 *
 * <p>The {@link ICurio} implementation is minimal — Curios supplies sensible
 * defaults for every behaviour except {@link ICurio#getStack()}, which must
 * return the stack the capability was queried for.</p>
 */
final class FemboycraftCurios {

    private FemboycraftCurios() {
    }

    static void register(RegisterCapabilitiesEvent event) {
        event.registerItem(CuriosCapability.ITEM,
                (stack, context) -> new GarmentCurio(stack),
                FemboycraftItems.PROGRAMMING_SOCKS.get(),
                FemboycraftItems.MITTENS.get());
    }

    /** Minimal {@link ICurio} that just echoes back its owning stack. */
    private static final class GarmentCurio implements ICurio {
        private final ItemStack stack;

        GarmentCurio(ItemStack stack) {
            this.stack = stack;
        }

        @Override
        public ItemStack getStack() {
            return this.stack;
        }
    }
}
