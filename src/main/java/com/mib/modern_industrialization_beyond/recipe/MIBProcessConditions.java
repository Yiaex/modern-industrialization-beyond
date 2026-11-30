package com.mib.modern_industrialization_beyond.recipe;

import aztech.modern_industrialization.machines.recipe.condition.MachineProcessConditions;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.recipe.condition.CleanroomLevelProcessCondition;
import com.mib.modern_industrialization_beyond.recipe.condition.CoilTemperatureProcessCondition;
import com.mib.modern_industrialization_beyond.recipe.condition.CoolingLevelProcessCondition;
import com.mib.modern_industrialization_beyond.recipe.condition.DimensionalAnchorProcessCondition;
import com.mib.modern_industrialization_beyond.recipe.condition.MachinePropertyProcessCondition;
import com.mib.modern_industrialization_beyond.recipe.condition.MinTierProcessCondition;

public final class MIBProcessConditions {
    private static boolean initialized = false;

    private MIBProcessConditions() {}

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        MachineProcessConditions.register(
                MIB.id("min_tier"),
                MinTierProcessCondition.CODEC,
                MinTierProcessCondition.STREAM_CODEC);
        MachineProcessConditions.register(
                MIB.id("coil_temperature"),
                CoilTemperatureProcessCondition.CODEC,
                CoilTemperatureProcessCondition.STREAM_CODEC);
        MachineProcessConditions.register(
                MIB.id("cooling_level"),
                CoolingLevelProcessCondition.CODEC,
                CoolingLevelProcessCondition.STREAM_CODEC);
        MachineProcessConditions.register(
                MIB.id("cleanroom_level"),
                CleanroomLevelProcessCondition.CODEC,
                CleanroomLevelProcessCondition.STREAM_CODEC);
        MachineProcessConditions.register(
                MIB.id("dimensional_anchor"),
                DimensionalAnchorProcessCondition.CODEC,
                DimensionalAnchorProcessCondition.STREAM_CODEC);
        MachineProcessConditions.register(
                MIB.id("machine_property"),
                MachinePropertyProcessCondition.CODEC,
                MachinePropertyProcessCondition.STREAM_CODEC);
    }
}
