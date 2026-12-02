package com.mib.modern_industrialization_beyond.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.mib.modern_industrialization_beyond.memory.EfficiencyCalculator;
import org.junit.jupiter.api.Test;

class EfficiencyCalculatorTest {
    @Test
    void overclockUsesOneLaneBudgetBeforeTheOneTickClamp() {
        assertEquals(199, EfficiencyCalculator.computeLaneRate(2, 200, 8, 8192, 0, 191));
        assertEquals(200, EfficiencyCalculator.computeLaneRate(2, 200, 8, 8192, 0, 192));
        assertEquals(544, EfficiencyCalculator.computeLaneRate(2, 200, 8, 8192, 0, 536));
        assertEquals(128, EfficiencyCalculator.computeLaneRate(2, 200, 8, 128, 600, Long.MAX_VALUE));
        assertEquals(Long.MAX_VALUE, EfficiencyCalculator.computeLaneRate(1, Long.MAX_VALUE,
                8, Long.MAX_VALUE, Integer.MAX_VALUE, Long.MAX_VALUE));
    }

    private static int vanillaReferenceMaxTicks(long recipeEu, long totalEu, long baseMachineEu, long maxMachineEu) {
        long baseEu = Math.max(baseMachineEu, recipeEu);
        long target = Math.min(Math.max(baseEu, maxMachineEu), totalEu);
        for (int ticks = 0; ; ++ticks) {
            long overclocked = baseEu + ticks * totalEu / (20 * 30);
            long capped = Math.min(totalEu, Math.min(overclocked, Math.max(baseEu, maxMachineEu)));
            if (capped == target) {
                return ticks;
            }
        }
    }

    @Test
    void casingBoundaryAdmitsExcessUpgradePowerOnlyForOneTickRecipes() {
        long cap = 1_024_000_000L;
        long stack = 64 * 2_048_000_000L;
        assertEquals(stack + 8, EfficiencyCalculator.computeLaneRate(8, cap - 1, 8, cap, 0, stack));
        assertEquals(stack + 8, EfficiencyCalculator.computeLaneRate(8, cap, 8, cap, 0, stack));
        assertEquals(cap, EfficiencyCalculator.computeLaneRate(8, cap + 1, 8, cap, 0, stack));
        assertEquals(cap, EfficiencyCalculator.computeLaneRate(8, cap, 8, cap, 600, 0));
        assertEquals(cap + stack, EfficiencyCalculator.computeLaneRate(8, cap, 8, cap, 600, stack));
        assertEquals(Long.MAX_VALUE, EfficiencyCalculator.computeLaneRate(8, cap, 8, cap, 0, Long.MAX_VALUE));
    }

    @Test
    void matchesVanillaMiFormulaExactlyAcrossRepresentativeRecipes() {
        long[][] cases = {
                // recipeEu, duration, baseMachineEu, maxMachineEu
                {2, 200, 8, 32},
                {8, 100, 8, 128},
                {32, 400, 8, 1_024},
                {128, 600, 8, 8_192},
                {2, 20, 8, 128},       // totalEu < 600 edge case
                {16, 15, 8, 64},       // totalEu = 240 < 600 edge case
                {512, 1000, 8, 65_536},
                {64, 50, 8, 64},       // already at max EU -> 0 efficiency ticks
        };

        for (long[] c : cases) {
            long recipeEu = c[0];
            long totalEu = c[0] * c[1];
            long baseMachineEu = c[2];
            long maxMachineEu = c[3];

            int expectedMax = vanillaReferenceMaxTicks(recipeEu, totalEu, baseMachineEu, maxMachineEu);
            int actualMax = EfficiencyCalculator.computeMaxEfficiencyTicks(recipeEu, totalEu, baseMachineEu, maxMachineEu);
            assertEquals(expectedMax, actualMax, "Mismatch for recipeEu=" + recipeEu + ", dur=" + c[1]);

            for (int t = 0; t <= actualMax + 5; t++) {
                long baseEu = Math.max(baseMachineEu, recipeEu);
                long expectedEu = Math.min(totalEu, Math.min(baseEu + t * totalEu / 600L, Math.max(baseEu, maxMachineEu)));
                long actualEu = EfficiencyCalculator.computeSingleRecipeEuPerTick(recipeEu, totalEu, baseMachineEu, maxMachineEu, t);
                assertEquals(expectedEu, actualEu);
            }
        }
    }

    @Test
    void highTierLargeRecipesDoNotOverflowLong() {
        long recipeEu = 1_000_000_000L;
        long totalEu = recipeEu * 20_000L; // 2e13 EU
        long maxMachineEu = 1_024_000_000_000L;

        int maxTicks = EfficiencyCalculator.computeMaxEfficiencyTicks(recipeEu, totalEu, 8L, maxMachineEu);
        assertTrue(maxTicks > 0 && maxTicks <= 600);
        long atMax = EfficiencyCalculator.computeSingleRecipeEuPerTick(recipeEu, totalEu, 8L, maxMachineEu, maxTicks);
        assertEquals(Math.min(totalEu, maxMachineEu), atMax);
    }
}
