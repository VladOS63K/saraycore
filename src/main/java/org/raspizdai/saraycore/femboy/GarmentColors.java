package org.raspizdai.saraycore.femboy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.raspizdai.saraycore.SarayCore;

/**
 * Custom stripe colours for a garment, stored on the stack.
 *
 * <p>Two opaque ARGB colours: {@code primary} paints the odd stripes and the
 * cuff, {@code secondary} the even ones. Absent means
 * {@link #DEFAULT} (black/white), which is exactly what the untinted textures
 * have always looked like, so plain-crafted garments keep the classic look.</p>
 */
public record GarmentColors(int primary, int secondary) {
    /** Black cuff stripes, white body stripes — the classic programming socks. */
    public static final GarmentColors DEFAULT = new GarmentColors(
            opaque(DyeColor.BLACK), opaque(DyeColor.WHITE));

    public static final Codec<GarmentColors> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("primary").forGetter(GarmentColors::primary),
            Codec.INT.fieldOf("secondary").forGetter(GarmentColors::secondary)
    ).apply(instance, GarmentColors::new));

    public static final StreamCodec<ByteBuf, GarmentColors> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, GarmentColors::primary,
            ByteBufCodecs.INT, GarmentColors::secondary,
            GarmentColors::new);

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SarayCore.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GarmentColors>> TYPE =
            COMPONENTS.registerComponentType("garment_colors", builder -> builder
                    .persistent(CODEC)
                    .networkSynchronized(STREAM_CODEC));

    static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }

    /** Opaque ARGB for a vanilla dye colour. */
    public static int opaque(DyeColor color) {
        return FastColor.ARGB32.opaque(color.getTextColor());
    }

    /** The colours on this stack, or {@link #DEFAULT} when unset. */
    public static GarmentColors of(ItemStack stack) {
        GarmentColors stored = stack.get(TYPE.get());
        return stored == null ? DEFAULT : stored;
    }

    /** Stores the colours, or removes the component when they are the default. */
    public static void set(ItemStack stack, GarmentColors colors) {
        if (colors.equals(DEFAULT)) {
            stack.remove(TYPE.get());
        } else {
            stack.set(TYPE.get(), colors);
        }
    }

    public boolean isDefault() {
        return this.equals(DEFAULT);
    }

    /**
     * The colour, brightened until it is readable as text on the dark tooltip
     * background. Purely a display concern; rendering keeps the raw colour.
     */
    public static int readable(int argb) {
        int red = (argb >> 16) & 0xFF;
        int green = (argb >> 8) & 0xFF;
        int blue = argb & 0xFF;
        int luminance = (red * 299 + green * 587 + blue * 114) / 1000;
        if (luminance >= 120) {
            return argb;
        }
        float mix = (120 - luminance) / 120.0F;
        red = Math.round(red + (255 - red) * mix);
        green = Math.round(green + (255 - green) * mix);
        blue = Math.round(blue + (255 - blue) * mix);
        return FastColor.ARGB32.color(255, red, green, blue);
    }
}