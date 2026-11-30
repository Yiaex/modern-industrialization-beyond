package com.mib.modern_industrialization_beyond.worldgen.retrogen;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Tracks chunks that have already undergone opt-in retrogen so the command can never
 * double-generate ore veins in the same chunk.
 */
public final class VeinRetrogenSavedData extends SavedData {
    private static final String DATA_NAME = "mib_vein_retrogen";
    private final Set<Long> processedChunks = new HashSet<>();

    public static VeinRetrogenSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(VeinRetrogenSavedData::new, VeinRetrogenSavedData::load),
                DATA_NAME);
    }

    public boolean isProcessed(int chunkX, int chunkZ) {
        return processedChunks.contains(ChunkPos.asLong(chunkX, chunkZ));
    }

    public void markProcessed(int chunkX, int chunkZ) {
        if (processedChunks.add(ChunkPos.asLong(chunkX, chunkZ))) {
            setDirty();
        }
    }

    public int count() {
        return processedChunks.size();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        long[] arr = new long[processedChunks.size()];
        int idx = 0;
        for (long l : processedChunks) {
            arr[idx++] = l;
        }
        tag.putLongArray("chunks", arr);
        return tag;
    }

    private static VeinRetrogenSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        VeinRetrogenSavedData data = new VeinRetrogenSavedData();
        for (long l : tag.getLongArray("chunks")) {
            data.processedChunks.add(l);
        }
        return data;
    }
}
