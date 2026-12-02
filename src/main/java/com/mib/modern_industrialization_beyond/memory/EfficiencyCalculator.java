package com.mib.modern_industrialization_beyond.memory;

import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import java.math.BigInteger;

/**
 * Overflow-safe implementation of Modern Industrialization's exact efficiency and overclocking math.
 * Matches CrafterComponent.getRecipeMaxEu / getRecipeMaxEfficiencyTicks bit-for-bit across valid ranges
 * while protecting against 64-bit overflow at ZPM / QT / ST scales.
 */
public final class EfficiencyCalculator {
    public static final long EFFICIENCY_DENOMINATOR = 20L * 30L; // 600 ticks, matching MI CrafterComponent

    private EfficiencyCalculator() {}

    /**
     * Single-recipe effective EU/t at a given efficiencyTicks count.
     */
    public static long computeSingleRecipeEuPerTick(
            long recipeEu,
            long totalEu,
            long machineBaseEu,
            long machineMaxSingleRecipeEu,
            int efficiencyTicks) {
        if (recipeEu <= 0L || totalEu <= 0L) {
            return 0L;
        }
        return Math.min(totalEu, computeLaneRate(recipeEu, totalEu, machineBaseEu, machineMaxSingleRecipeEu, efficiencyTicks, 0));
    }

    /** Per-lane EU/t for the current recipe, including paid same-tick copies once one fits under the casing cap. */
    public static long computeLaneRate(long recipeEu, long totalEu, long machineBaseEu,
            long machineMaxSingleRecipeEu, int efficiencyTicks, long upgradeEu) {
        int clampedTicks = Math.max(0, efficiencyTicks);
        long baseEu = Math.max(machineBaseEu, recipeEu);
        long bonusEu = SafeLongMath.mulDivFloor(clampedTicks, totalEu, EFFICIENCY_DENOMINATOR);
        long casingCap = Math.max(baseEu, machineMaxSingleRecipeEu);
        long warmedEu = Math.min(casingCap, SafeLongMath.addClamped(baseEu, bonusEu));
        long upgradedEu = SafeLongMath.addClamped(warmedEu, upgradeEu);
        return totalEu <= casingCap ? upgradedEu : Math.min(casingCap, upgradedEu);
    }

    /**
     * Exact O(1) computation of maxEfficiencyTicks identical to MI's CrafterComponent loop.
     */
    public static int computeMaxEfficiencyTicks(
            long recipeEu,
            long totalEu,
            long machineBaseEu,
            long machineMaxSingleRecipeEu) {
        if (recipeEu <= 0L || totalEu <= 0L) {
            return 0;
        }
        long baseEu = Math.max(machineBaseEu, recipeEu);
        long targetEu = Math.min(totalEu, Math.max(baseEu, machineMaxSingleRecipeEu));
        if (baseEu >= targetEu) {
            return 0;
        }
        long delta = targetEu - baseEu;
        // Smallest ticks >= 0 such that floor(ticks * totalEu / 600) >= delta
        // <=> ticks * totalEu >= delta * 600 <=> ticks = ceil((delta * 600) / totalEu)
        BigInteger numerator = BigInteger.valueOf(delta).multiply(BigInteger.valueOf(EFFICIENCY_DENOMINATOR));
        BigInteger denom = BigInteger.valueOf(totalEu);
        BigInteger[] divRem = numerator.divideAndRemainder(denom);
        BigInteger ceil = divRem[1].signum() == 0 ? divRem[0] : divRem[0].add(BigInteger.ONE);
        return ceil.intValueExact();
    }

    /**
     * Computes effective overclock multiplier (overclockedEu / baseEu) for GUI display.
     */
    public static double computeOverclockMultiplier(
            long recipeEu,
            long totalEu,
            long machineBaseEu,
            long machineMaxSingleRecipeEu,
            int efficiencyTicks) {
        long baseEu = Math.max(machineBaseEu, recipeEu);
        if (baseEu <= 0L) {
            return 1.0;
        }
        long currentEu = computeSingleRecipeEuPerTick(recipeEu, totalEu, machineBaseEu, machineMaxSingleRecipeEu, efficiencyTicks);
        return (double) currentEu / (double) baseEu;
    }

    /**
     * Computes total batch EU/t for a single logical thread running batchParallel identical copies.
     * Note: Parallelism scales energy consumption and throughput, NOT efficiency accumulation speed.
     */
    public static long computeBatchEuPerTick(long singleRecipeEuPerTick, int batchParallel) {
        if (singleRecipeEuPerTick <= 0L || batchParallel <= 0) {
            return 0L;
        }
        return SafeLongMath.mulClamped(singleRecipeEuPerTick, batchParallel);
    }

    public static long computeBatchTotalEu(long singleRecipeTotalEu, int batchParallel) {
        if (singleRecipeTotalEu <= 0L || batchParallel <= 0) {
            return 0L;
        }
        return SafeLongMath.mulClamped(singleRecipeTotalEu, batchParallel);
    }
}
