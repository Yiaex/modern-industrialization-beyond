package com.mib.modern_industrialization_beyond.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.mib.modern_industrialization_beyond.core.BinomialSampler;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class BinomialSamplerTest {
    @Test
    void edgeProbabilitiesAreExact() {
        var rng = new SplittableRandom(12345L);
        assertEquals(0, BinomialSampler.sample(512, 0.0f, rng));
        assertEquals(512, BinomialSampler.sample(512, 1.0f, rng));
        assertEquals(0, BinomialSampler.sample(0, 0.5f, rng));
    }

    @Test
    void batch512SamplingIsDiscreteAndUnbiased() {
        var rng = new SplittableRandom(42L);
        long total = 0L;
        int runs = 1000;
        boolean observedVariance = false;
        int first = BinomialSampler.sample(512, 0.25f, rng);
        total += first;
        for (int i = 1; i < runs; i++) {
            int s = BinomialSampler.sample(512, 0.25f, rng);
            assertTrue(s >= 0 && s <= 512);
            if (s != first) {
                observedVariance = true;
            }
            total += s;
        }
        double mean = (double) total / runs;
        // Expected mean is 128.0; allow generous statistical tolerance
        assertTrue(observedVariance, "Discrete sampling must not return a constant faked expected value");
        assertTrue(mean > 120.0 && mean < 136.0, "Sampled mean out of expected range: " + mean);
    }
}
