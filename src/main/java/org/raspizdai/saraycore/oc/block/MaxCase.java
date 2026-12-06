package org.raspizdai.saraycore.oc.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import li.cil.oc.common.block.Case;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * "Case (Max)" — a creative-tier computer case (max slots, max component
 * tiers) that, unlike OpenComputers' {@code Case (Creative)}, does NOT
 * generate power on its own. It behaves as a normal case that has to be
 * supplied with energy through the component network.
 *
 * <p>This is achieved by subclassing OC's {@link Case} with {@code tier = 5}
 * (Tier.Six, one above the creative Tier.Five). This tier is beyond OC's
 * built-in range, so {@link MixinInventorySlots} extends
 * {@code InventorySlots.computer} with a custom max-slot layout at index 5
 * where every slot accepts components up to tier 1000. Since
 * {@code tier != Tier.Five (4)}, {@code isCreative} is naturally {@code false}
 * — no free power generation, the case must be supplied with energy.</p>
 *
 * <p>The block entity remains OC's own {@code blockentity.Case} (type
 * {@code BlockEntityTypes.CASE}); {@code MixinBlockEntityType} lets that type
 * validate our block so the block entity actually attaches when placed.</p>
 */
public class MaxCase extends Case {
    public MaxCase(BlockBehaviour.Properties props, int tier) {
        super(props, tier);
    }

    // OC's SimpleBlock captures super.getDescriptionId() at construction time
    // (before the block is registered), which resolves to "block.minecraft.air"
    // because BuiltInRegistries.BLOCK.getKey(this) returns the default air key
    // for unregistered blocks. OC fixes this for its own blocks via
    // setUnlocalizedName(), but that's package-private. We override the getter
    // to return our proper translation key instead.
    @Override
    public String getDescriptionId() {
        return "block.saraycore.case_max";
    }

    // Block registry codec: must construct MaxCase (the inherited Case.CODEC
    // would decode into a plain Case). We mirror Case.CODEC but build MaxCase.
    public static final MapCodec<Case> CODEC = RecordCodecBuilder.mapCodec(b -> b.group(
            BlockBehaviour.propertiesCodec(),
            Codec.INT.fieldOf("tier").forGetter(c -> c.tier())
    ).apply(b, (props, tier) -> (Case) new MaxCase(props, tier)));

    @Override
    public MapCodec<Case> codec() {
        return CODEC;
    }
}
