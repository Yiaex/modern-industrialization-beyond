package com.mib.modern_industrialization_beyond.energy;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mib.modern_industrialization_beyond.progression.TechTier;
import org.junit.jupiter.api.Test;

class CableVoltageOrderTest {
    @Test
    void acceptsDefaultAndStrictlyIncreasingCustomVoltages() {
        assertDoesNotThrow(() -> CableVoltageOrder.validate(
                TechTier.EV.defaultEuPerTick(), TechTier.IV.defaultEuPerTick(), TechTier.LUV.defaultEuPerTick(),
                TechTier.ZPM.defaultEuPerTick(), TechTier.QT.defaultEuPerTick(), TechTier.ST.defaultEuPerTick()));
        assertDoesNotThrow(() -> CableVoltageOrder.validate(8_192, 17_000, 34_000, 69_000, 128_000_000, 200_000_000));
    }

    @Test
    void rejectsDuplicatesWithEffectiveValuesAndConfigHint() {
        var ex = assertThrows(IllegalArgumentException.class,
                () -> CableVoltageOrder.validate(8_192, 65_536, 65_536, 8_388_608, 128_000_000, 1_024_000_000));
        assertTrue(ex.getMessage().contains("IV=65536, LuV=65536"));
        assertTrue(ex.getMessage().contains("[cable_tiers]"));
    }

    @Test
    void rejectsInvertedOrderAtEachBoundary() {
        assertThrows(IllegalArgumentException.class, () -> CableVoltageOrder.validate(21, 20, 30, 40, 50, 60));
        assertThrows(IllegalArgumentException.class, () -> CableVoltageOrder.validate(10, 31, 30, 40, 50, 60));
        assertThrows(IllegalArgumentException.class, () -> CableVoltageOrder.validate(10, 20, 41, 40, 50, 60));
        assertThrows(IllegalArgumentException.class, () -> CableVoltageOrder.validate(10, 20, 30, 51, 50, 60));
        assertThrows(IllegalArgumentException.class, () -> CableVoltageOrder.validate(10, 20, 30, 40, 61, 60));
    }
}
