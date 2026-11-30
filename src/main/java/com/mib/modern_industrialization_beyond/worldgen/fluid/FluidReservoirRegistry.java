package com.mib.modern_industrialization_beyond.worldgen.fluid;

import com.mib.modern_industrialization_beyond.config.MIBWorldgenConfig;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinHashMath;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegionCoord;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Deterministic 3x3-chunk underground fluid reservoir resolver and bounded concurrent cache.
 */
public final class FluidReservoirRegistry {
    private static final long FLUID_SALT = 0x5be0cd19137e2179L;
    private static final double EMPTY_RESERVOIR_CHANCE = 0.25;
    private static final int MAX_CACHE = 4096;

    public record ReservoirInstance(
            VeinRegionCoord region,
            @Nullable FluidReservoirType type,
            long initialCapacityMb,
            int baseYieldMb,
            int floorYieldMb) {

        public boolean isEmpty() {
            return type == null || initialCapacityMb <= 0L;
        }

        /** Computes real extraction yield given cumulative already-extracted millibuckets. */
        public int effectiveYieldMb(long extractedMb) {
            if (isEmpty()) return 0;
            if (extractedMb >= initialCapacityMb) return floorYieldMb;
            double remainingFrac = (double) (initialCapacityMb - extractedMb) / (double) initialCapacityMb;
            return Math.max(floorYieldMb, (int) Math.round(floorYieldMb + (baseYieldMb - floorYieldMb) * remainingFrac));
        }

        public int remainingPercent(long extractedMb) {
            if (isEmpty() || initialCapacityMb <= 0L) return 0;
            long rem = Math.max(0L, initialCapacityMb - extractedMb);
            return (int) Math.round((rem * 100.0) / initialCapacityMb);
        }
    }

    private record CacheKey(long worldSeed, ResourceLocation dimId, int rx, int rz) {}

    private static final ConcurrentHashMap<CacheKey, ReservoirInstance> CACHE = new ConcurrentHashMap<>();

    private FluidReservoirRegistry() {}

    public static ReservoirInstance resolve(long worldSeed, ResourceLocation dimId, VeinRegionCoord region) {
        if (!MIBWorldgenConfig.INSTANCE.isFluidReservoirsEnabled()) {
            return new ReservoirInstance(region, null, 0L, 0, 0);
        }
        CacheKey key = new CacheKey(worldSeed, dimId, region.regionX(), region.regionZ());
        ReservoirInstance cached = CACHE.get(key);
        if (cached != null) return cached;

        ReservoirInstance computed = compute(worldSeed, dimId, region);
        if (CACHE.size() >= MAX_CACHE) CACHE.clear();
        CACHE.putIfAbsent(key, computed);
        return computed;
    }

    public static ReservoirInstance compute(long worldSeed, ResourceLocation dimId, VeinRegionCoord region) {
        long rSeed = VeinHashMath.regionSeed(worldSeed, dimId.toString(), region.regionX(), region.regionZ(), FLUID_SALT);
        if (VeinHashMath.toUnitDouble(VeinHashMath.mix64(rSeed ^ 0x1f83d9abfb41bd6bL)) < EMPTY_RESERVOIR_CHANCE) {
            return new ReservoirInstance(region, null, 0L, 0, 0);
        }

        List<FluidReservoirType> candidates = new ArrayList<>();
        int totalWeight = 0;
        for (FluidReservoirType t : FluidReservoirType.values()) {
            if (t.dimensions.contains(dimId)) {
                candidates.add(t);
                totalWeight += t.weight;
            }
        }
        if (candidates.isEmpty() || totalWeight <= 0) {
            return new ReservoirInstance(region, null, 0L, 0, 0);
        }

        int roll = VeinHashMath.toRangeInt(VeinHashMath.mix64(rSeed ^ 0x510e527fade682d1L), 0, totalWeight - 1);
        FluidReservoirType chosen = candidates.getLast();
        for (FluidReservoirType t : candidates) {
            roll -= t.weight;
            if (roll < 0) {
                chosen = t;
                break;
            }
        }

        double richness = VeinHashMath.toUnitDouble(VeinHashMath.mix64(rSeed ^ 0x9b05688c2b3e6c1fL));
        long cap = chosen.minCapacityMb + Math.round((chosen.maxCapacityMb - chosen.minCapacityMb) * richness);
        int yield = (int) Math.round(chosen.peakYieldMb * (0.80 + 0.40 * richness));
        return new ReservoirInstance(region, chosen, cap, yield, chosen.floorYieldMb);
    }
}
