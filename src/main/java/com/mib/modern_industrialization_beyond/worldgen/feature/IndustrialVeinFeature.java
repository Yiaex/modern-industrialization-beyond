package com.mib.modern_industrialization_beyond.worldgen.feature;

import com.mib.modern_industrialization_beyond.config.MIBWorldgenConfig;
import com.mib.modern_industrialization_beyond.worldgen.vein.GeneratedVeinInstance;
import com.mib.modern_industrialization_beyond.worldgen.vein.HostRockType;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegionCoord;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Chunk-local, zero-neighbor-loading worldgen feature for MIB's 3x3-chunk (48x48) industrial veins.
 *
 * Each chunk resolves the shared {@link GeneratedVeinInstance} for its enclosing 3x3 region using
 * noise biome sampling at the region center (never touching neighboring chunks) and places ONLY
 * the ore blocks falling inside its own 16x16 horizontal chunk bounds.
 */
public final class IndustrialVeinFeature extends Feature<NoneFeatureConfiguration> {
    public IndustrialVeinFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        if (!MIBWorldgenConfig.INSTANCE.isVeinSystemEnabled()) {
            return false;
        }
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        int chunkX = origin.getX() >> 4;
        int chunkZ = origin.getZ() >> 4;
        return placeInChunk(level, chunkX, chunkZ) > 0;
    }

    /**
     * Places the deterministic slice of the 3x3-chunk vein falling strictly inside {@code (chunkX, chunkZ)}.
     * Also reused safely by opt-in retrogen (replacing ONLY natural host rock blocks).
     *
     * @return number of ore blocks placed in this chunk
     */
    public static int placeInChunk(WorldGenLevel level, int chunkX, int chunkZ) {
        ResourceLocation dimId = level.getLevel().dimension().location();
        VeinRegionCoord region = VeinRegionCoord.fromChunk(chunkX, chunkZ);

        // Pure noise-biome query at region center: zero neighbor chunk loading & 100% chunk-order invariant!
        Holder<Biome> centerBiome = level.getUncachedNoiseBiome(
                region.centerBlockX() >> 2, 16, region.centerBlockZ() >> 2);

        GeneratedVeinInstance vein = VeinRegistry.resolveRegion(level.getSeed(), dimId, region, centerBiome);
        if (vein.isEmpty() || vein.definition() == null || !vein.intersectsChunk(chunkX, chunkZ)) {
            return 0;
        }

        int chunkMinX = chunkX << 4;
        int chunkMaxX = chunkMinX + 15;
        int chunkMinZ = chunkZ << 4;
        int chunkMaxZ = chunkMinZ + 15;

        int minX = Math.max(chunkMinX, vein.minX());
        int maxX = Math.min(chunkMaxX, vein.maxX());
        int minZ = Math.max(chunkMinZ, vein.minZ());
        int maxZ = Math.min(chunkMaxZ, vein.maxZ());
        int minY = Math.max(level.getMinBuildHeight() + 1, vein.minY());
        int maxY = Math.min(level.getMaxBuildHeight() - 2, vein.maxY());
        if (minX > maxX || minZ > maxZ || minY > maxY) {
            return 0;
        }

        HostRockType hostRock = vein.definition().hostRockType();
        ChunkAccess chunk = level.getChunk(chunkX, chunkZ);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int placed = 0;

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    GeneratedVeinInstance.OreSample sample = vein.sampleBlock(x, y, z);
                    if (sample == null) {
                        continue;
                    }
                    cursor.set(x, y, z);
                    BlockState existing = chunk.getBlockState(cursor);
                    if (!hostRock.matches(existing)) {
                        continue;
                    }
                    BlockState oreState = sample.entry().resolveState(hostRock, existing);
                    if (oreState == null) {
                        continue;
                    }
                    chunk.setBlockState(cursor, oreState, false);
                    placed++;
                }
            }
        }
        return placed;
    }
}
