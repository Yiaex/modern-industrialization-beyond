package com.mib.modern_industrialization_beyond.memory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Single-use DataComponent payload carrying a machine's permanent process memory
 * when breaking/relocating a controller or transferring via a Process Memory Chip.
 */
public record MemorySnapshotData(List<RecipeMemoryEntry> entries) {
    public static final MemorySnapshotData EMPTY = new MemorySnapshotData(List.of());

    public static final Codec<MemorySnapshotData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    RecipeMemoryEntry.CODEC.listOf().fieldOf("entries").forGetter(MemorySnapshotData::entries))
            .apply(instance, MemorySnapshotData::new));

    public static final StreamCodec<ByteBuf, MemorySnapshotData> STREAM_CODEC = RecipeMemoryEntry.STREAM_CODEC
            .apply(ByteBufCodecs.list())
            .map(MemorySnapshotData::new, MemorySnapshotData::entries);

    public MemorySnapshotData {
        entries = List.copyOf(entries);
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public int size() {
        return entries.size();
    }
}
