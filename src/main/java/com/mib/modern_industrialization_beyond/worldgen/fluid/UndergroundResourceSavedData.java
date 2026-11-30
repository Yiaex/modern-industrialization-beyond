package com.mib.modern_industrialization_beyond.worldgen.fluid;

import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegionCoord;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Persistent server-side depletion tracker for 3x3-chunk underground fluid reservoirs
 * and deep industrial vein extraction reserves so automated mining/drilling cannot bypass
 * regional resource limits.
 */
public final class UndergroundResourceSavedData extends SavedData {
    private static final String DATA_NAME = "mib_underground_resources";

    private final Map<String, Long> fluidExtractedMb = new HashMap<>();
    private final Map<String, Long> veinExtractedOps = new HashMap<>();

    public static UndergroundResourceSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(UndergroundResourceSavedData::new, UndergroundResourceSavedData::load),
                DATA_NAME);
    }

    private static String key(VeinRegionCoord region) {
        return region.regionX() + "," + region.regionZ();
    }

    public long getFluidExtractedMb(VeinRegionCoord region) {
        return fluidExtractedMb.getOrDefault(key(region), 0L);
    }

    public void addFluidExtractedMb(VeinRegionCoord region, long amountMb) {
        if (amountMb <= 0L) return;
        String k = key(region);
        fluidExtractedMb.put(k, fluidExtractedMb.getOrDefault(k, 0L) + amountMb);
        setDirty();
    }

    public long getVeinExtractedOps(VeinRegionCoord region) {
        return veinExtractedOps.getOrDefault(key(region), 0L);
    }

    public void addVeinExtractedOps(VeinRegionCoord region, long ops) {
        if (ops <= 0L) return;
        String k = key(region);
        veinExtractedOps.put(k, veinExtractedOps.getOrDefault(k, 0L) + ops);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag fTag = new CompoundTag();
        fluidExtractedMb.forEach(fTag::putLong);
        tag.put("fluid_extracted", fTag);

        CompoundTag vTag = new CompoundTag();
        veinExtractedOps.forEach(vTag::putLong);
        tag.put("vein_extracted", vTag);
        return tag;
    }

    private static UndergroundResourceSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        UndergroundResourceSavedData data = new UndergroundResourceSavedData();
        CompoundTag fTag = tag.getCompound("fluid_extracted");
        for (String k : fTag.getAllKeys()) {
            data.fluidExtractedMb.put(k, fTag.getLong(k));
        }
        CompoundTag vTag = tag.getCompound("vein_extracted");
        for (String k : vTag.getAllKeys()) {
            data.veinExtractedOps.put(k, vTag.getLong(k));
        }
        return data;
    }
}
