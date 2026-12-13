package org.raspizdai.saraycore.femboy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.raspizdai.saraycore.SarayCore;

/**
 * Visual length of a garment's two halves, stored on the stack as a
 * percentage per side.
 *
 * <p>Each side drives one limb of the worn model independently — the left
 * bar grows the player's left leg (socks) or left arm (mittens), the right
 * bar the right one — so the two can differ. The inventory icon cannot show
 * two lengths, so its model override uses the {@linkplain #iconFraction
 * average} of the two to pick one of the five baked texture variants.</p>
 *
 * <p>Absent means {@link #DEFAULT} (50%) on both sides, the size a freshly
 * crafted garment has always rendered at. The dyeing loom lets the player pick
 * any value from {@link #MIN} to {@link #MAX} per side, snapped to 5%.</p>
 */
public final class GarmentLength {

    public static final int MIN = 0;
    public static final int MAX = 100;
    public static final int DEFAULT = 50;
    /** The bar snaps to multiples of this many percent. */
    public static final int STEP = 5;

    /** Values at which the five visual variants start. */
    public static final float[] VARIANT_THRESHOLDS = {0.2F, 0.4F, 0.6F, 0.8F};

    public static final int VARIANTS = VARIANT_THRESHOLDS.length + 1;

    /** A left/right length pair. */
    public record Lengths(int left, int right) {
        public static final Lengths DEFAULTS = new Lengths(DEFAULT, DEFAULT);

        public Lengths clamp() {
            return new Lengths(GarmentLength.clamp(left), GarmentLength.clamp(right));
        }

        public boolean isDefault() {
            return left == DEFAULT && right == DEFAULT;
        }
    }

    public static final Codec<Lengths> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(MIN, MAX).fieldOf("left").forGetter(Lengths::left),
            Codec.intRange(MIN, MAX).fieldOf("right").forGetter(Lengths::right))
            .apply(instance, Lengths::new));

    public static final StreamCodec<ByteBuf, Lengths> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Lengths::left,
            ByteBufCodecs.VAR_INT, Lengths::right,
            Lengths::new);

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SarayCore.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Lengths>> TYPE =
            COMPONENTS.registerComponentType("garment_length", builder -> builder
                    .persistent(CODEC)
                    .networkSynchronized(STREAM_CODEC));

    private GarmentLength() {
    }

    static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }

    public static int clamp(int value) {
        return Math.max(MIN, Math.min(MAX, value));
    }

    /** Snap a length to the nearest {@link #STEP} multiple. */
    public static int snap(int value) {
        return clamp(Math.round(value / (float) STEP) * STEP);
    }

    /** The two lengths on this stack, or the defaults when unset. */
    public static Lengths of(ItemStack stack) {
        Lengths stored = stack.get(TYPE.get());
        return stored == null ? Lengths.DEFAULTS : stored.clamp();
    }

    public static int left(ItemStack stack) {
        return of(stack).left();
    }

    public static int right(ItemStack stack) {
        return of(stack).right();
    }

    /** Stores the lengths, removing the component when both are the default. */
    public static void set(ItemStack stack, int left, int right) {
        Lengths lengths = new Lengths(clamp(left), clamp(right));
        if (lengths.isDefault()) {
            stack.remove(TYPE.get());
        } else {
            stack.set(TYPE.get(), lengths);
        }
    }

    /** Model variant index (0..4) for a single length value. */
    public static int variant(int length) {
        float fraction = clamp(length) / (float) MAX;
        int index = 0;
        for (float threshold : VARIANT_THRESHOLDS) {
            if (fraction >= threshold) {
                index++;
            }
        }
        return Math.min(VARIANTS - 1, index);
    }

    /** The single fraction the item-icon override predicate is fed. */
    public static float iconFraction(ItemStack stack) {
        Lengths lengths = of(stack);
        return (lengths.left() + lengths.right()) / 2.0F / (float) MAX;
    }
}
