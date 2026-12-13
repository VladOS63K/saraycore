package org.raspizdai.saraycore.oc.mixin;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.raspizdai.saraycore.oc.audio.SarayCoreColored;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Makes the audio-cable block entity dye-paintable.
 *
 * <p>{@code AudioCable} extends vanilla {@code BlockEntity} without
 * overriding any persistence/sync method, so the old {@code @Inject}s into
 * {@code saveAdditional} / {@code loadAdditional} / {@code getUpdateTag}
 * silently did nothing (mixins can only inject into methods the target class
 * itself declares). Here the overrides are <em>added</em> by the mixin; at
 * runtime the merged class declares them and vanilla calls them virtually.</p>
 *
 * <p>Vanilla's default {@code getUpdateTag} returns an empty tag and
 * {@code getUpdatePacket} returns {@code null}, so both must be overridden for
 * the color to reach clients at all.</p>
 */
@Mixin(targets = "li.cil.oc.common.blockentity.AudioCable", remap = false)
public abstract class MixinColoredAudioCable implements SarayCoreColored {

    @Unique
    private static final String SARAYCORE$COLOR_KEY = "saraycore_color";

    @Unique
    private int saraycore$color = SarayCoreColored.DEFAULT_COLOR;

    @Override
    public int getColor() {
        return saraycore$color;
    }

    @Override
    public void setColor(int color) {
        if (color != saraycore$color) {
            saraycore$color = color;
            BlockEntity self = (BlockEntity) (Object) this;
            self.setChanged();
            Level level = self.getLevel();
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendBlockUpdated(self.getBlockPos(),
                        self.getBlockState(), self.getBlockState(), 3);
                org.raspizdai.saraycore.net.SarayCorePackets.sendBlockColor(level, self.getBlockPos(), color);
            }
        }
    }

    // --- Added vanilla overrides (see class javadoc) ---

    public void saveAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        nbt.putInt(SARAYCORE$COLOR_KEY, saraycore$color);
    }

    public void loadAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
        if (nbt.contains(SARAYCORE$COLOR_KEY)) {
            saraycore$color = nbt.getInt(SARAYCORE$COLOR_KEY);
        }
    }

    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return ((BlockEntity) (Object) this).saveWithoutMetadata(registries);
    }

    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create((BlockEntity) (Object) this);
    }
}
