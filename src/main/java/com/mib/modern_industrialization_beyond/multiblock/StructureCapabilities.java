package com.mib.modern_industrialization_beyond.multiblock;

import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.Collections;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * Immutable snapshot of the effective hardware capabilities computed from a valid
 * modular multiblock structure (uniform casing tier + parallel core + optional multicore processor
 * + optional specialized functional module + v2 architectural properties & version/size).
 */
public record StructureCapabilities(
        boolean valid,
        TechTier machineTier,
        TechTier parallelCoreTier,
        @Nullable TechTier processorTier,
        int effectiveMaxParallel,
        int effectiveMaxThreads,
        long baseRecipeEu,
        long singleRecipeMaxEu,
        long structureMaxEuPerTick,
        int coilTemperatureK,
        int coolingLevel,
        int cleanroomLevel,
        int dimensionalAnchorLevel,
        int structureVersion,
        int sizeTier,
        Map<String, Integer> machineProperties,
        String mismatchReason) {

    public static final long DEFAULT_BASE_RECIPE_EU = 8L;
    public static final long MIN_MULTIBLOCK_SINGLE_RECIPE_EU = 128L;
    public static final StructureCapabilities INVALID = invalid("structure_incomplete");

    public boolean isLegacyV1() {
        return valid && structureVersion == 1;
    }

    public int getPropertyLevel(String key) {
        if ("coil_temperature".equals(key)) return coilTemperatureK;
        if ("cooling_level".equals(key)) return coolingLevel;
        if ("cleanroom_level".equals(key)) return cleanroomLevel;
        if ("dimensional_anchor".equals(key)) return dimensionalAnchorLevel;
        return machineProperties.getOrDefault(key, 0);
    }

    public static StructureCapabilities invalid(String reason) {
        return new StructureCapabilities(
                false,
                TechTier.LV,
                TechTier.LV,
                null,
                1,
                1,
                DEFAULT_BASE_RECIPE_EU,
                MIN_MULTIBLOCK_SINGLE_RECIPE_EU,
                MIN_MULTIBLOCK_SINGLE_RECIPE_EU,
                0,
                0,
                0,
                0,
                2,
                1,
                Map.of(),
                reason == null ? "structure_incomplete" : reason);
    }

    public static StructureCapabilities compute(
            TechTier machineTier,
            TechTier parallelCoreTier,
            @Nullable TechTier processorTier) {
        return compute(machineTier, parallelCoreTier, processorTier, 0, 0, 0, 0, 2, 1, Map.of());
    }

    public static StructureCapabilities compute(
            TechTier machineTier,
            TechTier parallelCoreTier,
            @Nullable TechTier processorTier,
            int coilTemperatureK,
            int coolingLevel,
            int cleanroomLevel,
            int dimensionalAnchorLevel) {
        return compute(machineTier, parallelCoreTier, processorTier,
                coilTemperatureK, coolingLevel, cleanroomLevel, dimensionalAnchorLevel, 2, 1, Map.of());
    }

    public static StructureCapabilities compute(
            TechTier machineTier,
            TechTier parallelCoreTier,
            @Nullable TechTier processorTier,
            int coilTemperatureK,
            int coolingLevel,
            int cleanroomLevel,
            int dimensionalAnchorLevel,
            int structureVersion,
            int sizeTier,
            Map<String, Integer> machineProperties) {
        int tierMaxParallel = machineTier.configuredMaxParallel();
        int coreMaxParallel = parallelCoreTier.configuredMaxParallel();
        int tierMaxThreads = machineTier.configuredMaxThreads();
        int procMaxThreads = processorTier != null ? processorTier.configuredMaxThreads() : 1;
        long tierEu = MIBCableTiers.getEffectiveEu(machineTier);
        return computeFromParams(
                machineTier,
                parallelCoreTier,
                processorTier,
                tierMaxParallel,
                coreMaxParallel,
                tierMaxThreads,
                procMaxThreads,
                tierEu,
                coilTemperatureK,
                coolingLevel,
                cleanroomLevel,
                dimensionalAnchorLevel,
                structureVersion,
                sizeTier,
                machineProperties);
    }

    public static StructureCapabilities computeFromParams(
            TechTier machineTier,
            TechTier parallelCoreTier,
            @Nullable TechTier processorTier,
            int tierMaxParallel,
            int coreMaxParallel,
            int tierMaxThreads,
            int processorMaxThreads,
            long tierEffectiveEu) {
        return computeFromParams(
                machineTier, parallelCoreTier, processorTier,
                tierMaxParallel, coreMaxParallel, tierMaxThreads, processorMaxThreads, tierEffectiveEu,
                0, 0, 0, 0, 2, 1, Map.of());
    }

    public static StructureCapabilities computeFromParams(
            TechTier machineTier,
            TechTier parallelCoreTier,
            @Nullable TechTier processorTier,
            int tierMaxParallel,
            int coreMaxParallel,
            int tierMaxThreads,
            int processorMaxThreads,
            long tierEffectiveEu,
            int coilTemperatureK,
            int coolingLevel,
            int cleanroomLevel,
            int dimensionalAnchorLevel,
            int structureVersion,
            int sizeTier,
            Map<String, Integer> machineProperties) {
        int effectiveParallel = Math.max(1, Math.min(tierMaxParallel, coreMaxParallel));
        int effectiveThreads = machineTier.isMultithreadingAllowed()
                ? Math.max(1, Math.min(tierMaxThreads, Math.max(1, processorMaxThreads)))
                : 1;

        long singleMaxEu = Math.max(MIN_MULTIBLOCK_SINGLE_RECIPE_EU, Math.max(1L, tierEffectiveEu));
        long maxParallelPower = SafeLongMath.mulClamped(singleMaxEu, effectiveParallel);
        long totalStructureCap = SafeLongMath.mulClamped(maxParallelPower, effectiveThreads);

        return new StructureCapabilities(
                true,
                machineTier,
                parallelCoreTier,
                processorTier,
                effectiveParallel,
                effectiveThreads,
                DEFAULT_BASE_RECIPE_EU,
                singleMaxEu,
                totalStructureCap,
                Math.max(0, coilTemperatureK),
                Math.max(0, coolingLevel),
                Math.max(0, cleanroomLevel),
                Math.max(0, dimensionalAnchorLevel),
                structureVersion,
                Math.max(1, sizeTier),
                machineProperties == null ? Map.of() : Collections.unmodifiableMap(Map.copyOf(machineProperties)),
                "");
    }
}
