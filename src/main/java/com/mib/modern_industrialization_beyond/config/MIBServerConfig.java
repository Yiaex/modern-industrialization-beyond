package com.mib.modern_industrialization_beyond.config;

import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

public final class MIBServerConfig {
    public static final MIBServerConfig INSTANCE;
    public static final ModConfigSpec SPEC;

    private final Map<TechTier, ModConfigSpec.IntValue> maxParallelByTier = new EnumMap<>(TechTier.class);
    private final Map<TechTier, ModConfigSpec.IntValue> maxThreadsByTier = new EnumMap<>(TechTier.class);

    public final ModConfigSpec.BooleanValue enableAutoLubricant;
    public final ModConfigSpec.IntValue lubricantTickInterval;
    public final ModConfigSpec.IntValue lubricantMbPerEfficiencyTick;
    public final ModConfigSpec.IntValue guiSyncIntervalTicks;
    public final ModConfigSpec.IntValue terminalMaxBlocksPerTick;
    public final ModConfigSpec.IntValue terminalMaxRange;

    static {
        Pair<MIBServerConfig, ModConfigSpec> pair = new ModConfigSpec.Builder().configure(MIBServerConfig::new);
        INSTANCE = pair.getLeft();
        SPEC = pair.getRight();
    }

    private MIBServerConfig(ModConfigSpec.Builder builder) {
        builder.push("tier_parallel_limits");
        for (TechTier tier : TechTier.values()) {
            maxParallelByTier.put(tier, builder
                    .comment("Maximum single-thread parallel count for tier " + tier.code() + " (default " + tier.defaultMaxParallel() + ").")
                    .defineInRange(tier.idName() + "_max_parallel", tier.defaultMaxParallel(), 1, 4096));
        }
        builder.pop();

        builder.push("tier_thread_limits");
        for (TechTier tier : TechTier.values()) {
            if (tier.isMultithreadingAllowed()) {
                maxThreadsByTier.put(tier, builder
                        .comment("Maximum independent logical threads for tier " + tier.code() + " (default " + tier.defaultMaxThreads() + ").")
                        .defineInRange(tier.idName() + "_max_threads", tier.defaultMaxThreads(), 1, 64));
            }
        }
        builder.pop();

        builder.push("lubricant");
        enableAutoLubricant = builder
                .comment("Allow MIB large machines to automatically consume MI lubricant from fluid inputs while actively crafting.")
                .define("enableAutoLubricant", true);
        lubricantTickInterval = builder
                .comment("Minimum ticks between automatic lubricant efficiency boosts per active thread.")
                .defineInRange("lubricantTickInterval", 20, 1, 200);
        lubricantMbPerEfficiencyTick = builder
                .comment("mB of lubricant consumed per +1 efficiency tick (matches vanilla MI LubricantHelper default of 25 mB).")
                .defineInRange("lubricantMbPerEfficiencyTick", 25, 1, 1000);
        builder.pop();

        builder.push("performance");
        guiSyncIntervalTicks = builder
                .comment("Server-to-client incremental GUI sync interval in ticks.")
                .defineInRange("guiSyncIntervalTicks", 4, 1, 40);
        builder.pop();

        builder.push("engineering_terminal");
        terminalMaxBlocksPerTick = builder
                .comment("Hard server-side cap on blocks placed/dismantled per tick per Industrial Engineering Terminal task.")
                .defineInRange("terminalMaxBlocksPerTick", 8, 1, 32);
        terminalMaxRange = builder
                .comment("Maximum distance (blocks) between player and multiblock controller for remote terminal operations.")
                .defineInRange("terminalMaxRange", 32, 8, 96);
        builder.pop();
    }

    public int getMaxParallel(TechTier tier) {
        if (!SPEC.isLoaded()) {
            return tier.defaultMaxParallel();
        }
        ModConfigSpec.IntValue value = maxParallelByTier.get(tier);
        return value != null ? value.getAsInt() : tier.defaultMaxParallel();
    }

    public int getMaxThreads(TechTier tier) {
        // Hard design invariant: LV through EV strictly allow only 1 thread.
        if (!tier.isMultithreadingAllowed()) {
            return 1;
        }
        if (!SPEC.isLoaded()) {
            return tier.defaultMaxThreads();
        }
        ModConfigSpec.IntValue value = maxThreadsByTier.get(tier);
        return value != null ? value.getAsInt() : tier.defaultMaxThreads();
    }
}
