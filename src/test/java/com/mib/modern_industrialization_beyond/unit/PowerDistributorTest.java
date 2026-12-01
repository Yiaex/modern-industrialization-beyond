package com.mib.modern_industrialization_beyond.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.mib.modern_industrialization_beyond.energy.PowerDistributor;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class PowerDistributorTest {
    @Test
    void fullSupplySatisfiesAllDemandsExactly() {
        long[] demands = {100L, 250L, 0L, 500L};
        var result = PowerDistributor.allocate(demands, 1_000L, 0);
        assertArrayEquals(demands, result.allocations());
        assertEquals(850L, result.totalAllocated());
    }

    @Test
    void constrainedBudgetNeverExceedsBudgetOrDemand() {
        long[] demands = {100L, 300L, 600L};
        var result = PowerDistributor.allocate(demands, 500L, 0);
        assertEquals(500L, result.totalAllocated());
        assertArrayEquals(new long[]{50L, 150L, 300L}, result.allocations());
    }

    @Test
    void remainderDistributedFairlyWithRoundRobin() {
        long[] demands = {10L, 10L, 10L};
        var r0 = PowerDistributor.allocate(demands, 10L, 0);
        assertEquals(10L, r0.totalAllocated());
        assertArrayEquals(new long[]{4L, 3L, 3L}, r0.allocations());

        var r1 = PowerDistributor.allocate(demands, 10L, r0.nextRoundRobinIndex());
        assertEquals(10L, r1.totalAllocated());
        assertArrayEquals(new long[]{3L, 4L, 3L}, r1.allocations());
    }

    @Test
    void multipleRemainderUnitsDoNotStarveTheMiddleThread() {
        long[] totals = new long[3];
        int cursor = 0;
        for (int tick = 0; tick < 60; tick++) {
            var result = PowerDistributor.allocate(new long[]{1, 1, 1}, 2, cursor);
            cursor = result.nextRoundRobinIndex();
            for (int i = 0; i < totals.length; i++) totals[i] += result.allocations()[i];
        }
        assertArrayEquals(new long[]{40, 40, 40}, totals);
    }

    @Test
    void stScale32ThreadsNeverOverflowOrExceedBudget() {
        long[] demands = new long[32];
        // 512 parallel * 500M EU/t per thread = 256B EU/t per thread, 8.192T total demand
        Arrays.fill(demands, 512L * 500_000_000L);
        long budget = 1_024_000_000_000L; // 1.024T EU/t

        var result = PowerDistributor.allocate(demands, budget, 7);
        assertEquals(budget, result.totalAllocated());
        long sum = 0L;
        for (int i = 0; i < 32; i++) {
            assertTrue(result.allocations()[i] > 0L);
            assertTrue(result.allocations()[i] <= demands[i]);
            sum += result.allocations()[i];
        }
        assertEquals(budget, sum);
    }

    @Test
    void extremeLongValuesStayOverflowSafe() {
        long[] demands = {Long.MAX_VALUE / 2L, Long.MAX_VALUE / 2L, Long.MAX_VALUE / 2L};
        long budget = Long.MAX_VALUE / 3L;
        var result = PowerDistributor.allocate(demands, budget, 0);
        assertTrue(result.totalAllocated() <= budget);
        assertTrue(result.totalAllocated() > 0L);
    }
}
