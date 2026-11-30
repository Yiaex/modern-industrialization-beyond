package com.mib.modern_industrialization_beyond.core;

import java.math.BigInteger;

/**
 * Overflow-safe arithmetic helpers for high-tier energy, parallel batching,
 * efficiency overclocking, and external int-bounded API bridging.
 */
public final class SafeLongMath {
    private SafeLongMath() {}

    public static long addClamped(long a, long b) {
        if (a < 0 || b < 0) {
            throw new IllegalArgumentException("Negative operands not allowed: a=" + a + ", b=" + b);
        }
        long sum = a + b;
        return sum < 0 ? Long.MAX_VALUE : sum;
    }

    public static long mulClamped(long a, long b) {
        if (a < 0 || b < 0) {
            throw new IllegalArgumentException("Negative operands not allowed: a=" + a + ", b=" + b);
        }
        if (a == 0 || b == 0) {
            return 0L;
        }
        if (a > Long.MAX_VALUE / b) {
            return Long.MAX_VALUE;
        }
        return a * b;
    }

    /**
     * Computes floor((a * b) / divisor) without intermediate long overflow.
     * Fast-path uses native long when safe; falls back to BigInteger only if a * b would overflow long.
     */
    public static long mulDivFloor(long a, long b, long divisor) {
        if (a < 0 || b < 0) {
            throw new IllegalArgumentException("Negative numerator operands not allowed: a=" + a + ", b=" + b);
        }
        if (divisor <= 0) {
            throw new IllegalArgumentException("Divisor must be positive: " + divisor);
        }
        if (a == 0 || b == 0) {
            return 0L;
        }
        if (a <= Long.MAX_VALUE / b) {
            return (a * b) / divisor;
        }
        BigInteger quotient = BigInteger.valueOf(a)
                .multiply(BigInteger.valueOf(b))
                .divide(BigInteger.valueOf(divisor));
        if (quotient.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) >= 0) {
            return Long.MAX_VALUE;
        }
        return quotient.longValue();
    }

    public static int toIntClamped(long value) {
        if (value <= 0L) {
            return 0;
        }
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
    }

    public static long clamp(long value, long min, long max) {
        if (min > max) {
            throw new IllegalArgumentException("min > max: " + min + " > " + max);
        }
        return Math.max(min, Math.min(max, value));
    }
}
