package com.mib.modern_industrialization_beyond.memory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Immutable snapshot of one permanently remembered MI recipe in a Beyond multiblock controller.
 * Stores raw accumulated efficiency ticks without decaying or truncating across structure downgrades.
 */
public record RecipeMemoryEntry(
        ResourceLocation recipeId,
        long fingerprint,
        int accumulatedEfficiencyTicks,
        long totalBatchesCompleted,
        long totalOperationsCompleted,
        long lastCraftedGameTime) {

    public static final Codec<RecipeMemoryEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    ResourceLocation.CODEC.fieldOf("recipe_id").forGetter(RecipeMemoryEntry::recipeId),
                    Codec.LONG.fieldOf("fingerprint").forGetter(RecipeMemoryEntry::fingerprint),
                    Codec.INT.fieldOf("efficiency_ticks").forGetter(RecipeMemoryEntry::accumulatedEfficiencyTicks),
                    Codec.LONG.fieldOf("batches").forGetter(RecipeMemoryEntry::totalBatchesCompleted),
                    Codec.LONG.fieldOf("operations").forGetter(RecipeMemoryEntry::totalOperationsCompleted),
                    Codec.LONG.fieldOf("last_crafted_time").forGetter(RecipeMemoryEntry::lastCraftedGameTime))
            .apply(instance, RecipeMemoryEntry::new));

    public static final StreamCodec<ByteBuf, RecipeMemoryEntry> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC,
            RecipeMemoryEntry::recipeId,
            ByteBufCodecs.VAR_LONG,
            RecipeMemoryEntry::fingerprint,
            ByteBufCodecs.VAR_INT,
            RecipeMemoryEntry::accumulatedEfficiencyTicks,
            ByteBufCodecs.VAR_LONG,
            RecipeMemoryEntry::totalBatchesCompleted,
            ByteBufCodecs.VAR_LONG,
            RecipeMemoryEntry::totalOperationsCompleted,
            ByteBufCodecs.VAR_LONG,
            RecipeMemoryEntry::lastCraftedGameTime,
            RecipeMemoryEntry::new);

    public RecipeMemoryEntry {
        if (accumulatedEfficiencyTicks < 0) {
            accumulatedEfficiencyTicks = 0;
        }
        if (totalBatchesCompleted < 0L) {
            totalBatchesCompleted = 0L;
        }
        if (totalOperationsCompleted < 0L) {
            totalOperationsCompleted = 0L;
        }
    }

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putString("recipeId", recipeId.toString());
        tag.putLong("fingerprint", fingerprint);
        tag.putInt("efficiencyTicks", accumulatedEfficiencyTicks);
        tag.putLong("batches", totalBatchesCompleted);
        tag.putLong("operations", totalOperationsCompleted);
        tag.putLong("lastCraftedTime", lastCraftedGameTime);
        return tag;
    }

    public static RecipeMemoryEntry fromNbt(CompoundTag tag) {
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("recipeId"));
        if (id == null) {
            return null;
        }
        return new RecipeMemoryEntry(
                id,
                tag.getLong("fingerprint"),
                Math.max(0, tag.getInt("efficiencyTicks")),
                Math.max(0L, tag.getLong("batches")),
                Math.max(0L, tag.getLong("operations")),
                tag.getLong("lastCraftedTime"));
    }
}
