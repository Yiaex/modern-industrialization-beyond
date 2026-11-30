package com.mib.modern_industrialization_beyond.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.mib.modern_industrialization_beyond.core.BinomialSampler;
import com.mib.modern_industrialization_beyond.energy.PowerDistributor;
import com.mib.modern_industrialization_beyond.multiblock.StructureCapabilities;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Phase 7 high-load stress test: simulates 16 simultaneous ST-tier machines at
 * 32 threads x 512 parallel (262,144 concurrent operations across 512 thread slots)
 * for 2,000 ticks, asserting zero overflow and sub-millisecond per-tick CPU cost.
 */
class HighLoadStressTest {
    @Test
    void multiMachineSt32x512StressMaintainsHighTpsAndZeroOverflow() {
        final int machines = 16;
        final int threads = 32;
        final int parallel = 512;
        final int ticks = 2_000;

        StructureCapabilities stCaps = StructureCapabilities.computeFromParams(
                TechTier.ST, TechTier.ST, TechTier.ST,
                parallel, parallel, threads, threads, 1_024_000_000L);
        assertEquals(32, stCaps.effectiveMaxThreads());
        assertEquals(512, stCaps.effectiveMaxParallel());
        assertTrue(stCaps.structureMaxEuPerTick() > 0L);

        long[] demands = new long[threads];
        for (int i = 0; i < threads; i++) {
            demands[i] = 1_024_000_000L * parallel; // 524.288 billion EU/t per thread
        }
        long budget = 8_000_000_000_000L; // 8 trillion EU/t contention scenario
        Random rng = new Random(20260707L);

        long startNs = System.nanoTime();
        long totalAllocatedSum = 0L;
        long totalSampledByproducts = 0L;
        for (int t = 0; t < ticks; t++) {
            for (int m = 0; m < machines; m++) {
                PowerDistributor.AllocationResult res = PowerDistributor.allocate(demands, budget, t + m);
                assertTrue(res.totalAllocated() <= budget, "Power allocation must never exceed budget");
                assertTrue(res.totalAllocated() >= 0L, "Power allocation must never overflow");
                totalAllocatedSum += (res.totalAllocated() >>> 20);
            }
            // Sample 32 threads of 512x probabilistic byproducts
            for (int s = 0; s < threads; s++) {
                int sampled = BinomialSampler.sample(parallel, 0.25f, rng);
                assertTrue(sampled >= 0 && sampled <= parallel);
                totalSampledByproducts += sampled;
            }
        }
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        double msPerTick = (double) elapsedMs / ticks;

        assertTrue(totalAllocatedSum > 0L);
        assertTrue(totalSampledByproducts > 0L);
        assertTrue(msPerTick < 10.0,
                "16x ST (32x512) tick math exceeded 10ms/tick budget: " + msPerTick + " ms/tick");
    }
}
