package com.mib.modern_industrialization_beyond;

import static org.junit.jupiter.api.Assertions.*;

import com.mib.modern_industrialization_beyond.worldgen.vein.GeneratedVeinInstance;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegionCoord;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegistry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class VeinWorldgenMathTest {
    @Test
    void negativeCoordinatesMapCleanlyTo3x3ChunkRegions() {
        assertEquals(new VeinRegionCoord(0, 0), VeinRegionCoord.fromChunk(0, 0));
        assertEquals(new VeinRegionCoord(0, 0), VeinRegionCoord.fromChunk(2, 2));
        assertEquals(new VeinRegionCoord(1, 0), VeinRegionCoord.fromChunk(3, 0));
        assertEquals(new VeinRegionCoord(-1, -1), VeinRegionCoord.fromChunk(-1, -1));
        assertEquals(new VeinRegionCoord(-1, -1), VeinRegionCoord.fromChunk(-3, -3));
        assertEquals(new VeinRegionCoord(-2, -1), VeinRegionCoord.fromChunk(-4, -2));

        VeinRegionCoord neg = new VeinRegionCoord(-1, -1);
        assertEquals(-48, neg.minBlockX());
        assertEquals(-1, neg.maxBlockX());
        assertEquals(-48, neg.minBlockZ());
        assertEquals(-1, neg.maxBlockZ());
        assertEquals(48, neg.maxBlockX() - neg.minBlockX() + 1);
        assertEquals(48, neg.maxBlockZ() - neg.minBlockZ() + 1);

        // Verify all 9 chunks inside region (-1, -1) map right back to (-1, -1)
        int count = 0;
        for (int cx = neg.minChunkX(); cx <= neg.maxChunkX(); cx++) {
            for (int cz = neg.minChunkZ(); cz <= neg.maxChunkZ(); cz++) {
                assertEquals(neg, VeinRegionCoord.fromChunk(cx, cz));
                assertTrue(neg.containsChunk(cx, cz));
                count++;
            }
        }
        assertEquals(9, count);
    }

    @Test
    void chunkLoadOrderInvarianceAndOrganicMultiLobeMorphology() {
        long seed = 20261129L;
        VeinRegionCoord region = null;
        GeneratedVeinInstance vein = null;
        // Find a populated negative-coordinate Overworld region
        for (int rx = -1; rx >= -10; rx--) {
            VeinRegionCoord candidate = new VeinRegionCoord(rx, -3);
            GeneratedVeinInstance inst = VeinRegistry.computeRegion(
                    seed, VeinRegistry.OVERWORLD, candidate, null, 0.15, 1.0, 1.0, Map.of());
            if (!inst.isEmpty()) {
                region = candidate;
                vein = inst;
                break;
            }
        }
        assertNotNull(vein, "Expected a non-empty negative-coordinate vein region");
        assertNotNull(region);

        // Build chunk coordinate list for the 3x3 region
        List<int[]> chunks = new ArrayList<>();
        for (int cx = region.minChunkX(); cx <= region.maxChunkX(); cx++) {
            for (int cz = region.minChunkZ(); cz <= region.maxChunkZ(); cz++) {
                chunks.add(new int[]{cx, cz});
            }
        }

        // Sample in forward chunk order
        Map<Long, String> forwardMap = sampleAllChunks(vein, chunks);
        assertTrue(forwardMap.size() >= 150, "Expected substantial industrial vein (>150 ores), got " + forwardMap.size());

        // Verify NOT a solid 48x48 cube (must be irregular with air/rock gaps)
        long bbVolume = (long) (vein.maxX() - vein.minX() + 1)
                * (vein.maxY() - vein.minY() + 1)
                * (vein.maxZ() - vein.minZ() + 1);
        double fillRatio = (double) forwardMap.size() / Math.max(1L, bbVolume);
        assertTrue(fillRatio > 0.01 && fillRatio < 0.70,
                "Vein should be an irregular multi-lobe body, not a solid cube (fillRatio=" + fillRatio + ")");

        // Verify vein spans multiple chunks across internal 3x3 boundaries
        int populatedChunks = 0;
        for (int[] c : chunks) {
            if (!sampleChunk(vein, c[0], c[1]).isEmpty()) populatedChunks++;
        }
        assertTrue(populatedChunks >= 2, "Expected 3x3 vein to span across chunk borders, populatedChunks=" + populatedChunks);

        // Sample in reversed and shuffled chunk orders -> MUST be 100% bit-identical!
        List<int[]> reversed = new ArrayList<>(chunks);
        Collections.reverse(reversed);
        assertEquals(forwardMap, sampleAllChunks(vein, reversed), "Reversed chunk order must yield identical blocks");

        List<int[]> shuffled = new ArrayList<>(chunks);
        Collections.shuffle(shuffled, new Random(42L));
        assertEquals(forwardMap, sampleAllChunks(vein, shuffled), "Shuffled chunk order must yield identical blocks");

        // Verify multi-mineral stratification (Primary + Secondary + Byproduct all present)
        Map<GeneratedVeinInstance.OreTier, Integer> tierCounts = new EnumMap<>(GeneratedVeinInstance.OreTier.class);
        for (int x = vein.minX(); x <= vein.maxX(); x++) {
            for (int z = vein.minZ(); z <= vein.maxZ(); z++) {
                for (int y = vein.minY(); y <= vein.maxY(); y++) {
                    var s = vein.sampleBlock(x, y, z);
                    if (s != null) {
                        assertTrue(region.containsBlock(x, z), "Vein must never leak outside its 48x48 region");
                        tierCounts.merge(s.tier(), 1, Integer::sum);
                    }
                }
            }
        }
        assertTrue(tierCounts.getOrDefault(GeneratedVeinInstance.OreTier.PRIMARY, 0) > 0, "Primary ore missing");
        assertTrue(tierCounts.getOrDefault(GeneratedVeinInstance.OreTier.SECONDARY, 0) > 0, "Secondary ore missing");
        assertTrue(tierCounts.getOrDefault(GeneratedVeinInstance.OreTier.BYPRODUCT, 0) > 0, "Byproduct ore missing");
    }

    @Test
    void dimensionsProduceDistinctVeinsAndFastRegionPerformance() {
        long seed = 987654321L;
        Set<ResourceLocation> owVeins = new HashSet<>();
        Set<ResourceLocation> netherVeins = new HashSet<>();
        Set<ResourceLocation> endVeins = new HashSet<>();

        long startNs = System.nanoTime();
        for (int rx = -5; rx < 5; rx++) {
            for (int rz = -5; rz < 5; rz++) {
                VeinRegionCoord rc = new VeinRegionCoord(rx, rz);
                var ow = VeinRegistry.computeRegion(seed, VeinRegistry.OVERWORLD, rc, null, 0.15, 1.0, 1.0, Map.of());
                if (!ow.isEmpty() && ow.definition() != null) owVeins.add(ow.definition().veinId());

                var ne = VeinRegistry.computeRegion(seed, VeinRegistry.NETHER, rc, null, 0.15, 1.0, 1.0, Map.of());
                if (!ne.isEmpty() && ne.definition() != null) netherVeins.add(ne.definition().veinId());

                var en = VeinRegistry.computeRegion(seed, VeinRegistry.END, rc, null, 0.15, 1.0, 1.0, Map.of());
                if (!en.isEmpty() && en.definition() != null) endVeins.add(en.definition().veinId());
            }
        }
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;

        assertTrue(owVeins.size() >= 6, "Expected diverse Overworld veins across 100 regions, got " + owVeins.size());
        assertTrue(netherVeins.size() >= 2, "Expected diverse Nether veins, got " + netherVeins.size());
        assertTrue(endVeins.size() >= 1, "Expected End veins, got " + endVeins.size());

        // Ensure Overworld, Nether, and End vein sets are disjoint
        for (ResourceLocation id : netherVeins) {
            assertFalse(owVeins.contains(id), "Nether vein leaked into Overworld: " + id);
        }
        for (ResourceLocation id : endVeins) {
            assertFalse(owVeins.contains(id), "End vein leaked into Overworld: " + id);
        }
        assertTrue(elapsedMs < 2000, "300 region computations should complete quickly, took " + elapsedMs + "ms");
    }

    private static Map<Long, String> sampleAllChunks(GeneratedVeinInstance vein, List<int[]> chunks) {
        Map<Long, String> out = new HashMap<>();
        for (int[] c : chunks) {
            out.putAll(sampleChunk(vein, c[0], c[1]));
        }
        return out;
    }

    private static Map<Long, String> sampleChunk(GeneratedVeinInstance vein, int chunkX, int chunkZ) {
        Map<Long, String> out = new HashMap<>();
        int minX = Math.max(chunkX << 4, vein.minX());
        int maxX = Math.min((chunkX << 4) + 15, vein.maxX());
        int minZ = Math.max(chunkZ << 4, vein.minZ());
        int maxZ = Math.min((chunkZ << 4) + 15, vein.maxZ());
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = vein.minY(); y <= vein.maxY(); y++) {
                    var s = vein.sampleBlock(x, y, z);
                    if (s != null) {
                        long posKey = (((long) (x & 0x3FFFFFF)) << 38) | (((long) (z & 0x3FFFFFF)) << 12) | (y & 0xFFFL);
                        out.put(posKey, s.entry().primaryDisplayId().toString() + "#" + s.tier().name());
                    }
                }
            }
        }
        return out;
    }
}
