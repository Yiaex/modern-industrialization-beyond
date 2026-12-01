package com.mib.modern_industrialization_beyond.energy;

import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import java.math.BigInteger;

/**
 * Fair, deterministic, overflow-safe EU/t allocator across independent logical threads.
 * Guarantees:
 * - 0 <= allocation[i] <= demands[i]
 * - sum(allocation) <= budget
 * - Never fabricates energy or overflows long even at ST scale.
 */
public final class PowerDistributor {
    private PowerDistributor() {}

    public record AllocationResult(long[] allocations, long totalAllocated, int nextRoundRobinIndex) {}

    public static AllocationResult allocate(long[] demands, long budget, int roundRobinStart) {
        int n = demands.length;
        long[] allocations = new long[n];
        if (n == 0 || budget <= 0L) {
            return new AllocationResult(allocations, 0L, 0);
        }

        long totalDemand = 0L;
        boolean totalDemandOverflowed = false;
        BigInteger totalDemandBig = BigInteger.ZERO;
        for (int i = 0; i < n; i++) {
            long d = demands[i];
            if (d < 0L) {
                throw new IllegalArgumentException("Negative power demand at thread " + i + ": " + d);
            }
            if (!totalDemandOverflowed) {
                if (d > Long.MAX_VALUE - totalDemand) {
                    totalDemandOverflowed = true;
                    totalDemandBig = BigInteger.valueOf(totalDemand).add(BigInteger.valueOf(d));
                } else {
                    totalDemand += d;
                }
            } else {
                totalDemandBig = totalDemandBig.add(BigInteger.valueOf(d));
            }
        }

        if (!totalDemandOverflowed && totalDemand == 0L) {
            return new AllocationResult(allocations, 0L, Math.floorMod(roundRobinStart, n));
        }

        if (!totalDemandOverflowed && totalDemand <= budget) {
            System.arraycopy(demands, 0, allocations, 0, n);
            return new AllocationResult(allocations, totalDemand, Math.floorMod(roundRobinStart, n));
        }

        // Proportional base share: floor(budget * demand_i / totalDemand)
        long allocatedSum = 0L;
        BigInteger budgetBig = totalDemandOverflowed ? BigInteger.valueOf(budget) : null;
        for (int i = 0; i < n; i++) {
            long demand = demands[i];
            if (demand == 0L) {
                continue;
            }
            long rawShare = totalDemandOverflowed
                    ? budgetBig.multiply(BigInteger.valueOf(demand)).divide(totalDemandBig).longValue()
                    : SafeLongMath.mulDivFloor(budget, demand, totalDemand);
            long remainingBudget = budget - allocatedSum;
            long share = Math.min(remainingBudget, Math.min(demand, rawShare));
            allocations[i] = share;
            allocatedSum += share;
        }

        // Distribute rounding remainder fairly using round-robin cursor
        long remainder = budget - allocatedSum;
        int cursor = Math.floorMod(roundRobinStart, n);
        int activeRemaining = 0;
        for (int i = 0; i < n; i++) {
            if (allocations[i] < demands[i]) {
                activeRemaining++;
            }
        }

        while (remainder > 0L && activeRemaining > 0) {
            long evenSlice = Math.max(1L, remainder / activeRemaining);
            int passStart = cursor;
            boolean progressed = false;
            for (int step = 0; step < n && remainder > 0L; step++) {
                int idx = (passStart + step) % n;
                long headroom = demands[idx] - allocations[idx];
                if (headroom <= 0L) {
                    continue;
                }
                long give = Math.min(headroom, Math.min(evenSlice, remainder));
                allocations[idx] += give;
                allocatedSum += give;
                remainder -= give;
                progressed = true;
                if (allocations[idx] == demands[idx]) {
                    activeRemaining--;
                }
                cursor = (idx + 1) % n;
                if (remainder == 0L) {
                    break;
                }
            }
            if (!progressed) {
                break;
            }
        }

        return new AllocationResult(allocations, allocatedSum, cursor);
    }
}
