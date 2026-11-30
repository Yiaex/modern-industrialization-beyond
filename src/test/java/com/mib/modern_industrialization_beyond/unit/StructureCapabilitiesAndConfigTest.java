package com.mib.modern_industrialization_beyond.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.mib.modern_industrialization_beyond.machine.MachineUserConfig;
import com.mib.modern_industrialization_beyond.multiblock.StructureCapabilities;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.scheduler.SchedulingPolicy;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class StructureCapabilitiesAndConfigTest {
    @Test
    void enforcesSingleThreadHardLockForLvThroughEvRegardlessOfProcessor() {
        for (TechTier tier : new TechTier[]{TechTier.LV, TechTier.MV, TechTier.HV, TechTier.EV}) {
            StructureCapabilities caps = StructureCapabilities.computeFromParams(
                    tier,
                    TechTier.ST, // high parallel core must be clamped to casing tier
                    TechTier.ST, // high processor must be hard-locked to 1 thread on LV..EV
                    tier.defaultMaxParallel(),
                    TechTier.ST.defaultMaxParallel(),
                    tier.defaultMaxThreads(),
                    TechTier.ST.defaultMaxThreads(),
                    tier.defaultEuPerTick());
            assertTrue(caps.valid());
            assertEquals(1, caps.effectiveMaxThreads(), "LV..EV must never exceed 1 thread: " + tier);
            assertEquals(tier.defaultMaxParallel(), caps.effectiveMaxParallel());
        }
    }

    @Test
    void mvSingleRecipeCapsMatchVanillaMiMultiblock() {
        StructureCapabilities mv = StructureCapabilities.computeFromParams(
                TechTier.MV,
                TechTier.MV,
                null,
                4,
                4,
                1,
                1,
                128L);
        assertEquals(8L, mv.baseRecipeEu());
        assertEquals(128L, mv.singleRecipeMaxEu());
        assertEquals(512L, mv.structureMaxEuPerTick());
    }

    @Test
    void stScaleCapabilitiesDoNotOverflowLong() {
        StructureCapabilities st = StructureCapabilities.computeFromParams(
                TechTier.ST,
                TechTier.ST,
                TechTier.ST,
                512,
                512,
                32,
                32,
                1_024_000_000L);
        assertEquals(512, st.effectiveMaxParallel());
        assertEquals(32, st.effectiveMaxThreads());
        assertEquals(1_024_000_000L, st.singleRecipeMaxEu());
        assertEquals(1_024_000_000L * 512L * 32L, st.structureMaxEuPerTick());
        assertTrue(st.structureMaxEuPerTick() > 0L);
    }

    @Test
    void userConfigClampsAllLimitsToStructureCapsAndPersistsNbt() {
        StructureCapabilities mv = StructureCapabilities.computeFromParams(
                TechTier.MV, TechTier.MV, null, 4, 4, 1, 1, 128L);

        MachineUserConfig cfg = new MachineUserConfig();
        cfg.setEnabled(false);
        cfg.setMaxParallelLimit(999);
        cfg.setMaxThreadsLimit(32);
        cfg.setPowerCapEuPerTick(999_999_999L);
        cfg.setAutoLubricant(false);
        cfg.setSchedulingPolicy(SchedulingPolicy.SHORTEST_JOB_FIRST);
        cfg.setLockedRecipeId(ResourceLocation.fromNamespaceAndPath("modern_industrialization", "assembler/test"));

        assertEquals(4, cfg.effectiveParallelLimit(mv));
        assertEquals(1, cfg.effectiveThreadLimit(mv));
        assertEquals(512L, cfg.effectivePowerCap(mv));

        cfg.setMaxParallelLimit(2);
        cfg.setPowerCapEuPerTick(200L);
        assertEquals(2, cfg.effectiveParallelLimit(mv));
        assertEquals(200L, cfg.effectivePowerCap(mv));

        CompoundTag tag = cfg.toNbt();
        MachineUserConfig restored = new MachineUserConfig();
        restored.loadNbt(tag);
        assertFalse(restored.isEnabled());
        assertEquals(2, restored.getMaxParallelLimit());
        assertEquals(32, restored.getMaxThreadsLimit());
        assertEquals(200L, restored.getPowerCapEuPerTick());
        assertFalse(restored.isAutoLubricant());
        assertEquals(SchedulingPolicy.SHORTEST_JOB_FIRST, restored.getSchedulingPolicy());
        assertEquals(
                ResourceLocation.fromNamespaceAndPath("modern_industrialization", "assembler/test"),
                restored.getLockedRecipeId());
    }
}
