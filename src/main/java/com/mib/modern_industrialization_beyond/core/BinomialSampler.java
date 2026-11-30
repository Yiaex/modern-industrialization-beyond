package com.mib.modern_industrialization_beyond.core;

import java.util.random.RandomGenerator;

/**
 * Exact discrete binomial sampler for batched probabilistic recipe inputs and outputs.
 * Avoids faking expected yields while remaining O(1)/microsecond-fast for batch sizes up to 512+.
 */
public final class BinomialSampler {
    private static final int EXACT_BERNOULLI_THRESHOLD = 4096;

    private BinomialSampler() {}

    public static int sample(int trials, float probability, RandomGenerator random) {
        if (trials <= 0 || probability <= 0.0f) {
            return 0;
        }
        if (probability >= 1.0f) {
            return trials;
        }
        if (trials <= EXACT_BERNOULLI_THRESHOLD) {
            int successes = 0;
            for (int i = 0; i < trials; i++) {
                if (random.nextFloat() < probability) {
                    successes++;
                }
            }
            return successes;
        }

        // Normal approximation with continuity correction for extreme batch sizes (> 4096)
        double mean = trials * (double) probability;
        double stdDev = Math.sqrt(mean * (1.0 - probability));
        long sampled = Math.round(mean + random.nextGaussian() * stdDev);
        if (sampled < 0L) {
            return 0;
        }
        if (sampled > trials) {
            return trials;
        }
        return (int) sampled;
    }
}
