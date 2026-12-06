package org.raspizdai.saraycore;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sound events used by the OpenComputers tape-drive UX polish. */
public final class SarayCoreSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, SarayCore.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> TAPE_INSERT = register("tape_insert");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAPE_EJECT = register("tape_eject");
    public static final DeferredHolder<SoundEvent, SoundEvent> TAPE_REWIND = register("tape_rewind");

    private SarayCoreSounds() {
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(SarayCore.MODID, name)));
    }
}
