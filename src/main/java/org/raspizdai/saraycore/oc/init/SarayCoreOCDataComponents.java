package org.raspizdai.saraycore.oc.init;

import com.mojang.serialization.Codec;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.raspizdai.saraycore.SarayCore;

/**
 * Data components added by SarayCore's OpenComputers integration.
 *
 * <p>OpenComputers keeps a tape's label in {@code oc:tapeLabel} inside
 * {@code minecraft:custom_data}. That component is registered persistent-only
 * (see {@code DataComponents.CUSTOM_DATA} in vanilla), so it never reaches the
 * client: every item stack that arrives through a container sync carries the
 * tape without its label. OC's tape drive GUI reads the label straight off that
 * client-side stack, which is why a labelled tape shows "Unnamed Tape" as soon
 * as the drive's slots are synced and only recovers on a chunk reload (the
 * block entity NBT is written with the persistent codec, so it does carry the
 * label).
 *
 * <p>Mirroring the label into a component of our own that is
 * {@code networkSynchronized} keeps it visible client-side.
 * {@code MixinTapeData}/{@code MixinTapeDrive} fill it in on the server and
 * {@code MixinTapeDriveGui} feeds it back into the stack OC's GUI reads, so
 * OC's rendering logic stays untouched.</p>
 */
public final class SarayCoreOCDataComponents {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SarayCore.MODID);

    /** Client-visible copy of the tape label stored in OC's custom data. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> TAPE_LABEL =
            COMPONENTS.registerComponentType("tape_label", builder -> builder
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8));

    private SarayCoreOCDataComponents() {
    }

    public static void register(IEventBus modBus) {
        if (!ModList.get().isLoaded("opencomputers")) {
            return;
        }
        COMPONENTS.register(modBus);
    }

    /** The mirrored label, or an empty string when the tape carries none. */
    public static String tapeLabel(ItemStack stack) {
        String label = stack.get(TAPE_LABEL.get());
        return label == null ? "" : label;
    }

    /** Mirrors a tape label; an empty label removes the component again. */
    public static void setTapeLabel(ItemStack stack, String label) {
        if (label == null || label.isEmpty()) {
            stack.remove(TAPE_LABEL.get());
        } else {
            stack.set(TAPE_LABEL.get(), label);
        }
    }
}
