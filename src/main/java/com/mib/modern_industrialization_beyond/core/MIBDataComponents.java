package com.mib.modern_industrialization_beyond.core;

import com.mib.modern_industrialization_beyond.engineering.BlueprintData;
import com.mib.modern_industrialization_beyond.engineering.TerminalConfigData;
import com.mib.modern_industrialization_beyond.memory.MemorySnapshotData;
import com.mib.modern_industrialization_beyond.prospecting.GeologicalSurveyData;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Custom NeoForge DataComponentTypes for Modern Industrialization: Beyond.
 */
public final class MIBDataComponents {
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MemorySnapshotData>> MEMORY_SNAPSHOT =
            MIBRegistries.DATA_COMPONENTS.register(
                    "memory_snapshot",
                    () -> DataComponentType.<MemorySnapshotData>builder()
                            .persistent(MemorySnapshotData.CODEC)
                            .networkSynchronized(MemorySnapshotData.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TerminalConfigData>> TERMINAL_CONFIG =
            MIBRegistries.DATA_COMPONENTS.register(
                    "terminal_config",
                    () -> DataComponentType.<TerminalConfigData>builder()
                            .persistent(TerminalConfigData.CODEC)
                            .networkSynchronized(TerminalConfigData.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlueprintData>> BLUEPRINT_DATA =
            MIBRegistries.DATA_COMPONENTS.register(
                    "blueprint_data",
                    () -> DataComponentType.<BlueprintData>builder()
                            .persistent(BlueprintData.CODEC)
                            .networkSynchronized(BlueprintData.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> LINKED_AE2_POS =
            MIBRegistries.DATA_COMPONENTS.register(
                    "linked_ae2_pos",
                    () -> DataComponentType.<GlobalPos>builder()
                            .persistent(GlobalPos.CODEC)
                            .networkSynchronized(GlobalPos.STREAM_CODEC)
                            .build());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GeologicalSurveyData>> GEOLOGICAL_SURVEY_DATA =
            MIBRegistries.DATA_COMPONENTS.register(
                    "geological_survey_data",
                    () -> DataComponentType.<GeologicalSurveyData>builder()
                            .persistent(GeologicalSurveyData.CODEC)
                            .networkSynchronized(GeologicalSurveyData.STREAM_CODEC)
                            .build());

    private MIBDataComponents() {}

    public static void init() {
        // Trigger static registration
    }
}
