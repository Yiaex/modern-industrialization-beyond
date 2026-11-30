package com.mib.modern_industrialization_beyond.config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

/**
 * Common worldgen configuration for MIB's 3x3-chunk (48x48 block) industrial ore vein
 * and underground fluid reservoir systems. Loaded before biome modification so feature
 * removal/injection and vein parameters are cleanly configurable.
 */
public final class MIBWorldgenConfig {
    public static final MIBWorldgenConfig INSTANCE;
    public static final ModConfigSpec SPEC;

    public final ModConfigSpec.BooleanValue enableVeinSystem;
    public final ModConfigSpec.BooleanValue disableMiScatteredOres;
    public final ModConfigSpec.BooleanValue replaceVanillaIndustrialOres;
    public final ModConfigSpec.DoubleValue emptyRegionChance;
    public final ModConfigSpec.DoubleValue veinDensityMultiplier;
    public final ModConfigSpec.DoubleValue veinScaleMultiplier;
    public final ModConfigSpec.BooleanValue enableOverworldVeins;
    public final ModConfigSpec.BooleanValue enableNetherVeins;
    public final ModConfigSpec.BooleanValue enableEndVeins;
    public final ModConfigSpec.BooleanValue enableProspectingTools;
    public final ModConfigSpec.BooleanValue enableUndergroundFluidReservoirs;
    public final ModConfigSpec.BooleanValue enableRetrogenCommand;
    public final ModConfigSpec.ConfigValue<List<? extends String>> veinWeightOverrides;

    static {
        Pair<MIBWorldgenConfig, ModConfigSpec> pair = new ModConfigSpec.Builder().configure(MIBWorldgenConfig::new);
        INSTANCE = pair.getLeft();
        SPEC = pair.getRight();
    }

    private MIBWorldgenConfig(ModConfigSpec.Builder builder) {
        builder.push("vein_worldgen");
        enableVeinSystem = builder
                .comment("Enable MIB's GregTech-inspired 3x3-chunk (48x48 block) deterministic industrial ore vein system.")
                .define("enableVeinSystem", true);
        disableMiScatteredOres = builder
                .comment("Remove Modern Industrialization's 20 scattered Overworld ore features when MIB veins are enabled (prevents duplicate ore spam).")
                .define("disableMiScatteredOres", true);
        replaceVanillaIndustrialOres = builder
                .comment("Replace vanilla scattered Coal/Copper/Iron/Gold/Redstone/Lapis/Diamond/Quartz features with MIB 3x3-chunk veins (preserves Emerald, Ancient Debris, stone variants, and 3rd-party mod ores).")
                .define("replaceVanillaIndustrialOres", true);
        emptyRegionChance = builder
                .comment("Probability (0.0 - 0.85) that a 3x3-chunk region contains no industrial vein. Default 0.15 (85% regions host a vein).")
                .defineInRange("emptyRegionChance", 0.15, 0.0, 0.85);
        veinDensityMultiplier = builder
                .comment("Global multiplier on ore density inside generated veins (0.2 - 3.0). Default 1.0.")
                .defineInRange("veinDensityMultiplier", 1.0, 0.2, 3.0);
        veinScaleMultiplier = builder
                .comment("Global multiplier on vein lobe horizontal/vertical radius (0.5 - 1.5). Default 1.0.")
                .defineInRange("veinScaleMultiplier", 1.0, 0.5, 1.5);
        veinWeightOverrides = builder
                .comment("Optional per-vein generation weight overrides in 'vein_id=weight' format (e.g. 'spodumene_lithium_pegmatite_vein=25'). Weight 0 disables a vein.")
                .defineListAllowEmpty("veinWeightOverrides", List.of(), () -> "", o -> o instanceof String s && s.contains("="));
        builder.pop();

        builder.push("dimensions");
        enableOverworldVeins = builder
                .comment("Enable 3x3-chunk industrial veins in the Overworld.")
                .define("enableOverworldVeins", true);
        enableNetherVeins = builder
                .comment("Enable 3x3-chunk industrial veins in The Nether.")
                .define("enableNetherVeins", true);
        enableEndVeins = builder
                .comment("Enable 3x3-chunk exotic industrial veins in The End.")
                .define("enableEndVeins", true);
        builder.pop();

        builder.push("prospecting_and_fluids");
        enableProspectingTools = builder
                .comment("Enable MIB prospecting tools and geological survey analyzers.")
                .define("enableProspectingTools", true);
        enableUndergroundFluidReservoirs = builder
                .comment("Enable deterministic 3x3-chunk underground fluid reservoirs (Crude Oil, Natural Gas, Mineral Brine, Geothermal Fluid, Rare Gas Mixture).")
                .define("enableUndergroundFluidReservoirs", true);
        builder.pop();

        builder.push("legacy_save_migration");
        enableRetrogenCommand = builder
                .comment("OFF BY DEFAULT. Allows OPs to run /mib_retrogen <regionRadius> to inject MIB veins into already-generated natural stone/deepslate chunks without overwriting buildings or existing ores.")
                .define("enableRetrogenCommand", false);
        builder.pop();
    }

    public boolean isVeinSystemEnabled() {
        return safeBool(enableVeinSystem, true);
    }

    public boolean isDisableMiScatteredOres() {
        return safeBool(disableMiScatteredOres, true);
    }

    public boolean isReplaceVanillaIndustrialOres() {
        return safeBool(replaceVanillaIndustrialOres, true);
    }

    public double getEmptyRegionChance() {
        return safeDouble(emptyRegionChance, 0.15);
    }

    public double getVeinDensityMultiplier() {
        return safeDouble(veinDensityMultiplier, 1.0);
    }

    public double getVeinScaleMultiplier() {
        return safeDouble(veinScaleMultiplier, 1.0);
    }

    public boolean isDimensionEnabled(String dimensionPath) {
        if ("overworld".equals(dimensionPath)) return safeBool(enableOverworldVeins, true);
        if ("the_nether".equals(dimensionPath)) return safeBool(enableNetherVeins, true);
        if ("the_end".equals(dimensionPath)) return safeBool(enableEndVeins, true);
        return true;
    }

    public boolean isProspectingEnabled() {
        return safeBool(enableProspectingTools, true);
    }

    public boolean isFluidReservoirsEnabled() {
        return safeBool(enableUndergroundFluidReservoirs, true);
    }

    public boolean isRetrogenEnabled() {
        return safeBool(enableRetrogenCommand, false);
    }

    public Map<String, Integer> getWeightOverrides() {
        Map<String, Integer> map = new HashMap<>();
        try {
            if (!SPEC.isLoaded()) return map;
            for (String entry : veinWeightOverrides.get()) {
                int eq = entry.indexOf('=');
                if (eq > 0 && eq < entry.length() - 1) {
                    String k = entry.substring(0, eq).trim();
                    int v = Integer.parseInt(entry.substring(eq + 1).trim());
                    if (v >= 0) map.put(k, v);
                }
            }
        } catch (Exception ignored) {
        }
        return map;
    }

    private static boolean safeBool(ModConfigSpec.BooleanValue val, boolean fallback) {
        try {
            return SPEC.isLoaded() ? val.getAsBoolean() : fallback;
        } catch (IllegalStateException e) {
            return fallback;
        }
    }

    private static double safeDouble(ModConfigSpec.DoubleValue val, double fallback) {
        try {
            return SPEC.isLoaded() ? val.getAsDouble() : fallback;
        } catch (IllegalStateException e) {
            return fallback;
        }
    }
}
