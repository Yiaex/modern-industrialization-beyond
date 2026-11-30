package com.mib.modern_industrialization_beyond.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.mib.modern_industrialization_beyond.progression.TechTier;
import org.junit.jupiter.api.Test;

class TechTierTest {
    @Test
    void nineTiersAreStrictlyOrderedInVoltageAndCapacity() {
        TechTier[] tiers = TechTier.values();
        assertEquals(9, tiers.length);
        for (int i = 1; i < tiers.length; i++) {
            assertTrue(tiers[i].tierNumber() > tiers[i - 1].tierNumber());
            assertTrue(tiers[i].defaultEuPerTick() > tiers[i - 1].defaultEuPerTick());
            assertTrue(tiers[i].defaultMaxParallel() > tiers[i - 1].defaultMaxParallel());
            assertTrue(tiers[i].defaultMaxThreads() >= tiers[i - 1].defaultMaxThreads());
        }
    }

    @Test
    void lvThroughEvStrictlySingleThreadedAndIvUnlocksMultithreading() {
        assertFalse(TechTier.LV.isMultithreadingAllowed());
        assertFalse(TechTier.MV.isMultithreadingAllowed());
        assertFalse(TechTier.HV.isMultithreadingAllowed());
        assertFalse(TechTier.EV.isMultithreadingAllowed());
        assertEquals(1, TechTier.LV.defaultMaxThreads());
        assertEquals(1, TechTier.EV.defaultMaxThreads());

        assertTrue(TechTier.IV.isMultithreadingAllowed());
        assertEquals(2, TechTier.IV.defaultMaxThreads());
        assertEquals(4, TechTier.LUV.defaultMaxThreads());
        assertEquals(8, TechTier.ZPM.defaultMaxThreads());
        assertEquals(16, TechTier.QT.defaultMaxThreads());
        assertEquals(32, TechTier.ST.defaultMaxThreads());
    }

    @Test
    void theoreticalCombinedCeilingsMatchSpecification() {
        assertEquals(2L, TechTier.LV.defaultTheoreticalCombinedParallel());
        assertEquals(4L, TechTier.MV.defaultTheoreticalCombinedParallel());
        assertEquals(8L, TechTier.HV.defaultTheoreticalCombinedParallel());
        assertEquals(16L, TechTier.EV.defaultTheoreticalCombinedParallel());
        assertEquals(64L, TechTier.IV.defaultTheoreticalCombinedParallel());
        assertEquals(256L, TechTier.LUV.defaultTheoreticalCombinedParallel());
        assertEquals(1_024L, TechTier.ZPM.defaultTheoreticalCombinedParallel());
        assertEquals(4_096L, TechTier.QT.defaultTheoreticalCombinedParallel());
        assertEquals(16_384L, TechTier.ST.defaultTheoreticalCombinedParallel());
    }

    @Test
    void stVoltageRemainsSafeAgainstMiNetworkAndStorageMultipliers() {
        long stEu = TechTier.ST.defaultEuPerTick();
        // Fits in int for MI MachineRecipe.eu compatibility
        assertTrue(stEu <= Integer.MAX_VALUE);
        // MI ElectricityNetwork: loadedNodeCount * (eu * 8) even for 100,000 cable blocks
        long maxTransfer = Math.multiplyExact(stEu, 8L);
        assertDoesNotThrow(() -> Math.multiplyExact(100_000L, maxTransfer));
        // MI StorageMachineBlockEntity: 100_000 * eu
        long storageCap = Math.multiplyExact(100_000L, stEu);
        // MI EnergyApi FE ratio (e.g. 4 FE/EU)
        assertDoesNotThrow(() -> Math.multiplyExact(storageCap, 4L));
        // MI EnergyHatch: 30 * 20 * eu
        assertDoesNotThrow(() -> Math.multiplyExact(600L, stEu));
    }
}
