package com.mib.modern_industrialization_beyond.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import org.junit.jupiter.api.Test;

class SafeLongMathTest {
    @Test
    void addClampedPreventsOverflow() {
        assertEquals(15L, SafeLongMath.addClamped(7L, 8L));
        assertEquals(Long.MAX_VALUE, SafeLongMath.addClamped(Long.MAX_VALUE, 1L));
        assertEquals(Long.MAX_VALUE, SafeLongMath.addClamped(Long.MAX_VALUE - 10L, 100L));
    }

    @Test
    void mulClampedPreventsOverflow() {
        assertEquals(0L, SafeLongMath.mulClamped(Long.MAX_VALUE, 0L));
        assertEquals(16_384L, SafeLongMath.mulClamped(512L, 32L));
        assertEquals(Long.MAX_VALUE, SafeLongMath.mulClamped(Long.MAX_VALUE / 2L, 3L));
        assertEquals(Long.MAX_VALUE, SafeLongMath.mulClamped(1_000_000_000_000L, 1_000_000_000L));
    }

    @Test
    void mulDivFloorHandlesIntermediateOverflowAccurately() {
        // 600 * (Long.MAX_VALUE / 2) would overflow native long, but dividing by 600 recovers Long.MAX_VALUE / 2 exactly
        long huge = Long.MAX_VALUE / 2L;
        assertEquals(huge, SafeLongMath.mulDivFloor(600L, huge, 600L));
        assertEquals(huge / 2L, SafeLongMath.mulDivFloor(300L, huge, 600L));
        assertEquals(Long.MAX_VALUE, SafeLongMath.mulDivFloor(Long.MAX_VALUE, Long.MAX_VALUE, 2L));
    }

    @Test
    void toIntClampedNeverWrapsNegative() {
        assertEquals(0, SafeLongMath.toIntClamped(-5L));
        assertEquals(42, SafeLongMath.toIntClamped(42L));
        assertEquals(Integer.MAX_VALUE, SafeLongMath.toIntClamped((long) Integer.MAX_VALUE + 999_999L));
        assertEquals(Integer.MAX_VALUE, SafeLongMath.toIntClamped(Long.MAX_VALUE));
    }
}
