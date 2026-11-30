package com.mib.modern_industrialization_beyond.worldgen.vein;

/**
 * Exact 3x3-chunk (48x48 block) industrial vein region coordinate using mathematical
 * floor division so negative chunk/block coordinates map cleanly without origin mirroring.
 */
public record VeinRegionCoord(int regionX, int regionZ) {
    public static final int REGION_CHUNKS = 3;
    public static final int REGION_BLOCKS = REGION_CHUNKS * 16; // 48 blocks

    public static VeinRegionCoord fromChunk(int chunkX, int chunkZ) {
        return new VeinRegionCoord(
                Math.floorDiv(chunkX, REGION_CHUNKS),
                Math.floorDiv(chunkZ, REGION_CHUNKS));
    }

    public static VeinRegionCoord fromBlock(int blockX, int blockZ) {
        return new VeinRegionCoord(
                Math.floorDiv(blockX, REGION_BLOCKS),
                Math.floorDiv(blockZ, REGION_BLOCKS));
    }

    public int minChunkX() {
        return regionX * REGION_CHUNKS;
    }

    public int maxChunkX() {
        return minChunkX() + REGION_CHUNKS - 1;
    }

    public int minChunkZ() {
        return regionZ * REGION_CHUNKS;
    }

    public int maxChunkZ() {
        return minChunkZ() + REGION_CHUNKS - 1;
    }

    public int minBlockX() {
        return regionX * REGION_BLOCKS;
    }

    public int maxBlockX() {
        return minBlockX() + REGION_BLOCKS - 1;
    }

    public int minBlockZ() {
        return regionZ * REGION_BLOCKS;
    }

    public int maxBlockZ() {
        return minBlockZ() + REGION_BLOCKS - 1;
    }

    public int centerBlockX() {
        return minBlockX() + (REGION_BLOCKS / 2);
    }

    public int centerBlockZ() {
        return minBlockZ() + (REGION_BLOCKS / 2);
    }

    public boolean containsChunk(int chunkX, int chunkZ) {
        return Math.floorDiv(chunkX, REGION_CHUNKS) == regionX
                && Math.floorDiv(chunkZ, REGION_CHUNKS) == regionZ;
    }

    public boolean containsBlock(int blockX, int blockZ) {
        return blockX >= minBlockX() && blockX <= maxBlockX()
                && blockZ >= minBlockZ() && blockZ <= maxBlockZ();
    }
}
