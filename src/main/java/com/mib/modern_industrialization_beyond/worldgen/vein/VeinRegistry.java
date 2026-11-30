package com.mib.modern_industrialization_beyond.worldgen.vein;

import com.mib.modern_industrialization_beyond.config.MIBWorldgenConfig;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;

/**
 * Extensible registry and bounded concurrent cache for all MIB 3x3-chunk industrial veins.
 * Future ores or addon veins register cleanly via {@link #register(VeinDefinition)} without
 * modifying any worldgen feature code.
 */
public final class VeinRegistry {
    public static final ResourceLocation OVERWORLD = Level.OVERWORLD.location();
    public static final ResourceLocation NETHER = Level.NETHER.location();
    public static final ResourceLocation END = Level.END.location();

    private static final long VEIN_SALT = 0x6a09e667f3bcc909L;
    private static final int MAX_CACHE_ENTRIES = 8192;

    private record CacheKey(long worldSeed, ResourceLocation dimId, int regionX, int regionZ) {}

    private static final Map<ResourceLocation, VeinDefinition> VEINS = new LinkedHashMap<>();
    private static final ConcurrentHashMap<CacheKey, GeneratedVeinInstance> REGION_CACHE = new ConcurrentHashMap<>();
    private static boolean defaultsRegistered = false;

    private VeinRegistry() {}

    public static synchronized void register(VeinDefinition def) {
        VEINS.put(def.veinId(), def);
        REGION_CACHE.clear();
    }

    public static synchronized void initDefaults() {
        if (defaultsRegistered) {
            return;
        }
        defaultsRegistered = true;

        // 18 Geologically Grounded 3x3-Chunk Industrial Veins (14 Overworld + 3 Nether + 1 End)
        // Reuses MI 2.5.13 & Vanilla ores without duplication and integrates all 11 audited MIB ore families.

        // --- Overworld Shallow / Bronze -> Steel -> LV ---
        register(VeinDefinition.builder("copper_tin_bronze_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(8, 108)
                .weight(32)
                .shape(VeinShapeType.MULTI_LOBE_CLUSTER)
                .density(0.46)
                .stage("Bronze")
                .primary(VeinOreEntry.overworld("minecraft:copper_ore", "minecraft:deepslate_copper_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization:tin_ore", "modern_industrialization:deepslate_tin_ore", 10))
                .byproduct(VeinOreEntry.overworld("minecraft:iron_ore", "minecraft:deepslate_iron_ore", 10))
                .rare(VeinOreEntry.overworld("minecraft:gold_ore", "minecraft:deepslate_gold_ore", 10))
                .build());

        register(VeinDefinition.builder("coal_lignite_fuel_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(16, 120)
                .weight(30)
                .shape(VeinShapeType.STRATIFIED_BED)
                .density(0.50)
                .stage("Bronze")
                .primary(VeinOreEntry.overworld("minecraft:coal_ore", "minecraft:deepslate_coal_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization:lignite_coal_ore", "modern_industrialization:deepslate_lignite_coal_ore", 10))
                .byproduct(VeinOreEntry.overworld("modern_industrialization_beyond:graphite_ore", "modern_industrialization_beyond:deepslate_graphite_ore", 10))
                .rare(VeinOreEntry.overworld("minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", 10))
                .build());

        register(VeinDefinition.builder("iron_bauxite_industrial_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(-16, 84)
                .weight(32)
                .shape(VeinShapeType.MULTI_LOBE_CLUSTER)
                .density(0.46)
                .stage("Steel")
                .primary(VeinOreEntry.overworld("minecraft:iron_ore", "minecraft:deepslate_iron_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization:bauxite_ore", "modern_industrialization:deepslate_bauxite_ore", 10))
                .byproduct(VeinOreEntry.overworld("minecraft:copper_ore", "minecraft:deepslate_copper_ore", 10))
                .rare(VeinOreEntry.overworld("modern_industrialization:nickel_ore", "modern_industrialization:deepslate_nickel_ore", 10))
                .build());

        register(VeinDefinition.builder("salt_apatite_chemical_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(-12, 72)
                .weight(24)
                .shape(VeinShapeType.STRATIFIED_BED)
                .density(0.45)
                .stage("LV")
                .primary(VeinOreEntry.overworld("modern_industrialization:salt_ore", "modern_industrialization:deepslate_salt_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization_beyond:apatite_ore", "modern_industrialization_beyond:deepslate_apatite_ore", 10))
                .byproduct(VeinOreEntry.overworld("minecraft:lapis_ore", "minecraft:deepslate_lapis_ore", 10))
                .rare(VeinOreEntry.overworld("modern_industrialization_beyond:fluorite_ore", "modern_industrialization_beyond:deepslate_fluorite_ore", 10))
                .build());

        register(VeinDefinition.builder("lead_antimony_battery_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(-32, 48)
                .weight(24)
                .shape(VeinShapeType.MULTI_LOBE_CLUSTER)
                .density(0.42)
                .stage("LV")
                .primary(VeinOreEntry.overworld("modern_industrialization:lead_ore", "modern_industrialization:deepslate_lead_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization:antimony_ore", "modern_industrialization:deepslate_antimony_ore", 10))
                .byproduct(VeinOreEntry.overworld("modern_industrialization:tin_ore", "modern_industrialization:deepslate_tin_ore", 10))
                .rare(VeinOreEntry.overworld("minecraft:gold_ore", "minecraft:deepslate_gold_ore", 10))
                .build());

        // --- Overworld Mid-Depth / LV -> MV -> HV ---
        register(VeinDefinition.builder("redstone_fluorite_circuit_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(-48, 28)
                .weight(24)
                .shape(VeinShapeType.MULTI_LOBE_CLUSTER)
                .density(0.43)
                .stage("MV")
                .primary(VeinOreEntry.overworld("minecraft:redstone_ore", "minecraft:deepslate_redstone_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization_beyond:fluorite_ore", "modern_industrialization_beyond:deepslate_fluorite_ore", 10))
                .byproduct(VeinOreEntry.overworld("minecraft:gold_ore", "minecraft:deepslate_gold_ore", 10))
                .rare(VeinOreEntry.overworld("modern_industrialization_beyond:apatite_ore", "modern_industrialization_beyond:deepslate_apatite_ore", 10))
                .build());

        register(VeinDefinition.builder("nickel_chromite_alloy_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(-50, 24)
                .weight(24)
                .shape(VeinShapeType.DEEP_PIPE)
                .density(0.42)
                .stage("MV")
                .primary(VeinOreEntry.overworld("modern_industrialization:nickel_ore", "modern_industrialization:deepslate_nickel_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization_beyond:chromite_ore", "modern_industrialization_beyond:deepslate_chromite_ore", 10))
                .byproduct(VeinOreEntry.overworld("minecraft:iron_ore", "minecraft:deepslate_iron_ore", 10))
                .rare(VeinOreEntry.overworld("modern_industrialization:platinum_ore", "modern_industrialization:platinum_ore", 10))
                .ultraRare(VeinOreEntry.overworld("modern_industrialization:iridium_ore", "modern_industrialization:iridium_ore", 10))
                .build());

        register(VeinDefinition.builder("graphite_diamond_carbon_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(-52, 20)
                .weight(22)
                .shape(VeinShapeType.METAMORPHIC_SEAM)
                .density(0.43)
                .stage("MV")
                .primary(VeinOreEntry.overworld("modern_industrialization_beyond:graphite_ore", "modern_industrialization_beyond:deepslate_graphite_ore", 10))
                .secondary(VeinOreEntry.overworld("minecraft:coal_ore", "minecraft:deepslate_coal_ore", 10))
                .byproduct(VeinOreEntry.overworld("modern_industrialization:lignite_coal_ore", "modern_industrialization:deepslate_lignite_coal_ore", 10))
                .rare(VeinOreEntry.overworld("minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", 10))
                .build());

        register(VeinDefinition.builder("bauxite_rutile_titanium_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(-54, 18)
                .weight(22)
                .shape(VeinShapeType.STRATIFIED_BED)
                .density(0.41)
                .stage("HV")
                .primary(VeinOreEntry.overworld("modern_industrialization:bauxite_ore", "modern_industrialization:deepslate_bauxite_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization:titanium_ore", "modern_industrialization:titanium_ore", 10))
                .byproduct(VeinOreEntry.overworld("modern_industrialization_beyond:zircon_ore", "modern_industrialization_beyond:deepslate_zircon_ore", 10))
                .rare(VeinOreEntry.overworld("modern_industrialization_beyond:chromite_ore", "modern_industrialization_beyond:deepslate_chromite_ore", 10))
                .build());

        // --- Overworld Deep Deepslate / HV -> EV -> IV -> LuV ---
        register(VeinDefinition.builder("spodumene_lithium_pegmatite_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(-58, 4)
                .weight(20)
                .shape(VeinShapeType.DEEP_PIPE)
                .density(0.40)
                .stage("EV")
                .primary(VeinOreEntry.overworld("modern_industrialization_beyond:spodumene_ore", "modern_industrialization_beyond:deepslate_spodumene_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization:quartz_ore", "modern_industrialization:quartz_ore", 10))
                .byproduct(VeinOreEntry.overworld("modern_industrialization:bauxite_ore", "modern_industrialization:deepslate_bauxite_ore", 10))
                .rare(VeinOreEntry.overworld("modern_industrialization:tin_ore", "modern_industrialization:deepslate_tin_ore", 10))
                .build());

        register(VeinDefinition.builder("monazite_bastnasite_rare_earth_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(-58, 0)
                .weight(20)
                .shape(VeinShapeType.METAMORPHIC_SEAM)
                .density(0.39)
                .stage("IV")
                .primary(VeinOreEntry.overworld("modern_industrialization:monazite_ore", "modern_industrialization:deepslate_monazite_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization_beyond:bastnasite_ore", "modern_industrialization_beyond:deepslate_bastnasite_ore", 10))
                .byproduct(VeinOreEntry.overworld("modern_industrialization_beyond:apatite_ore", "modern_industrialization_beyond:deepslate_apatite_ore", 10))
                .rare(VeinOreEntry.overworld("modern_industrialization_beyond:fluorite_ore", "modern_industrialization_beyond:deepslate_fluorite_ore", 10))
                .build());

        register(VeinDefinition.builder("coltan_zircon_refractory_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(-58, -4)
                .weight(18)
                .shape(VeinShapeType.DEEP_PIPE)
                .density(0.39)
                .stage("IV")
                .primary(VeinOreEntry.overworld("modern_industrialization_beyond:coltan_ore", "modern_industrialization_beyond:deepslate_coltan_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization_beyond:zircon_ore", "modern_industrialization_beyond:deepslate_zircon_ore", 10))
                .byproduct(VeinOreEntry.overworld("modern_industrialization:tin_ore", "modern_industrialization:deepslate_tin_ore", 10))
                .rare(VeinOreEntry.overworld("modern_industrialization:tungsten_ore", "modern_industrialization:deepslate_tungsten_ore", 10))
                .build());

        register(VeinDefinition.builder("tungsten_molybdenite_deep_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(-58, -6)
                .weight(18)
                .shape(VeinShapeType.DEEP_PIPE)
                .density(0.39)
                .stage("HV")
                .primary(VeinOreEntry.overworld("modern_industrialization:tungsten_ore", "modern_industrialization:deepslate_tungsten_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization_beyond:molybdenite_ore", "modern_industrialization_beyond:deepslate_molybdenite_ore", 10))
                .byproduct(VeinOreEntry.overworld("modern_industrialization_beyond:scheelite_ore", "modern_industrialization_beyond:deepslate_scheelite_ore", 10))
                .rare(VeinOreEntry.overworld("modern_industrialization:platinum_ore", "modern_industrialization:platinum_ore", 10))
                .build());

        register(VeinDefinition.builder("uranium_pitchblende_nuclear_vein", OVERWORLD, HostRockType.OVERWORLD_STONE_AND_DEEPSLATE)
                .height(-58, -4)
                .weight(16)
                .shape(VeinShapeType.DEEP_PIPE)
                .density(0.37)
                .stage("EV")
                .primary(VeinOreEntry.overworld("modern_industrialization:uranium_ore", "modern_industrialization:deepslate_uranium_ore", 10))
                .secondary(VeinOreEntry.overworld("modern_industrialization:lead_ore", "modern_industrialization:deepslate_lead_ore", 10))
                .byproduct(VeinOreEntry.overworld("modern_industrialization_beyond:zircon_ore", "modern_industrialization_beyond:deepslate_zircon_ore", 10))
                .rare(VeinOreEntry.overworld("modern_industrialization:iridium_ore", "modern_industrialization:iridium_ore", 10))
                .build());

        // --- Nether Veins (HV -> IV -> ZPM) ---
        register(VeinDefinition.builder("nether_scheelite_molybdenum_vein", NETHER, HostRockType.NETHER_ROCK)
                .height(14, 112)
                .weight(28)
                .shape(VeinShapeType.DEEP_PIPE)
                .density(0.44)
                .stage("HV")
                .primary(VeinOreEntry.nether("modern_industrialization_beyond:nether_scheelite_ore", 10))
                .secondary(VeinOreEntry.nether("modern_industrialization_beyond:nether_molybdenite_ore", 10))
                .byproduct(VeinOreEntry.nether("minecraft:nether_gold_ore", 10))
                .rare(VeinOreEntry.nether("modern_industrialization:tungsten_ore", 10))
                .build());

        register(VeinDefinition.builder("nether_quartz_fluorite_vein", NETHER, HostRockType.NETHER_ROCK)
                .height(16, 116)
                .weight(30)
                .shape(VeinShapeType.MULTI_LOBE_CLUSTER)
                .density(0.46)
                .stage("MV")
                .primary(VeinOreEntry.nether("minecraft:nether_quartz_ore", 10))
                .secondary(VeinOreEntry.nether("modern_industrialization_beyond:nether_fluorite_ore", 10))
                .byproduct(VeinOreEntry.nether("minecraft:nether_gold_ore", 10))
                .rare(VeinOreEntry.nether("modern_industrialization_beyond:bastnasite_ore", 10))
                .build());

        register(VeinDefinition.builder("nether_chromite_platinum_vein", NETHER, HostRockType.NETHER_ROCK)
                .height(12, 92)
                .weight(22)
                .shape(VeinShapeType.METAMORPHIC_SEAM)
                .density(0.41)
                .stage("HV")
                .primary(VeinOreEntry.nether("modern_industrialization_beyond:nether_chromite_ore", 10))
                .secondary(VeinOreEntry.nether("modern_industrialization:nickel_ore", 10))
                .byproduct(VeinOreEntry.nether("modern_industrialization:platinum_ore", 10))
                .rare(VeinOreEntry.nether("modern_industrialization:iridium_ore", 10))
                .build());

        // --- The End Veins (QT -> ST) ---
        register(VeinDefinition.builder("end_dimensional_exotic_vein", END, HostRockType.END_STONE)
                .height(10, 68)
                .weight(24)
                .shape(VeinShapeType.DIMENSIONAL_RIFT)
                .density(0.38)
                .stage("QT")
                .primary(VeinOreEntry.end("modern_industrialization_beyond:dimensional_crystal_ore", 10))
                .secondary(VeinOreEntry.end("modern_industrialization:platinum_ore", 10))
                .byproduct(VeinOreEntry.end("modern_industrialization_beyond:coltan_ore", 10))
                .rare(VeinOreEntry.end("modern_industrialization:iridium_ore", 10))
                .build());
    }

    public static Collection<VeinDefinition> all() {
        initDefaults();
        return Collections.unmodifiableCollection(VEINS.values());
    }

    @Nullable
    public static VeinDefinition get(ResourceLocation id) {
        initDefaults();
        return VEINS.get(id);
    }

    public static void clearCache() {
        REGION_CACHE.clear();
    }

    /**
     * Resolves (and caches) the deterministic 3x3-chunk vein instance for the given region.
     * Safe for concurrent chunk-generation threads and completely independent of chunk load order.
     */
    public static GeneratedVeinInstance resolveRegion(
            long worldSeed,
            ResourceLocation dimensionId,
            VeinRegionCoord region,
            @Nullable Holder<Biome> centerBiome) {
        initDefaults();
        if (!MIBWorldgenConfig.INSTANCE.isVeinSystemEnabled()
                || !MIBWorldgenConfig.INSTANCE.isDimensionEnabled(dimensionId.getPath())) {
            return GeneratedVeinInstance.empty(region, 0L);
        }

        CacheKey key = new CacheKey(worldSeed, dimensionId, region.regionX(), region.regionZ());
        GeneratedVeinInstance cached = REGION_CACHE.get(key);
        if (cached != null) {
            return cached;
        }

        GeneratedVeinInstance computed = computeRegion(
                worldSeed,
                dimensionId,
                region,
                centerBiome,
                MIBWorldgenConfig.INSTANCE.getEmptyRegionChance(),
                MIBWorldgenConfig.INSTANCE.getVeinScaleMultiplier(),
                MIBWorldgenConfig.INSTANCE.getVeinDensityMultiplier(),
                MIBWorldgenConfig.INSTANCE.getWeightOverrides());

        if (REGION_CACHE.size() >= MAX_CACHE_ENTRIES) {
            REGION_CACHE.clear();
        }
        REGION_CACHE.putIfAbsent(key, computed);
        return computed;
    }

    /**
     * Pure deterministic calculation with explicit parameters (usable in unit tests without NeoForge config).
     */
    public static GeneratedVeinInstance computeRegion(
            long worldSeed,
            ResourceLocation dimensionId,
            VeinRegionCoord region,
            @Nullable Holder<Biome> centerBiome,
            double emptyRegionChance,
            double scaleMultiplier,
            double densityMultiplier,
            Map<String, Integer> weightOverrides) {
        initDefaults();
        long rSeed = VeinHashMath.regionSeed(worldSeed, dimensionId.toString(), region.regionX(), region.regionZ(), VEIN_SALT);

        // 1. Check empty-region roll
        double presenceRoll = VeinHashMath.toUnitDouble(VeinHashMath.mix64(rSeed ^ 0xbb67ae8584caa73bL));
        if (presenceRoll < emptyRegionChance) {
            return GeneratedVeinInstance.empty(region, rSeed);
        }

        // 2. Collect eligible veins for this dimension & center biome
        List<VeinDefinition> candidates = new ArrayList<>();
        int totalWeight = 0;
        for (VeinDefinition def : VEINS.values()) {
            if (!def.dimensionId().equals(dimensionId)) {
                continue;
            }
            if (!def.matchesBiome(centerBiome)) {
                continue;
            }
            int w = weightOverrides.getOrDefault(def.veinId().getPath(),
                    weightOverrides.getOrDefault(def.veinId().toString(), def.generationWeight()));
            if (w > 0) {
                candidates.add(def);
                totalWeight += w;
            }
        }
        if (candidates.isEmpty() || totalWeight <= 0) {
            return GeneratedVeinInstance.empty(region, rSeed);
        }

        // 3. Deterministic weighted pick
        int roll = VeinHashMath.toRangeInt(VeinHashMath.mix64(rSeed ^ 0x3c6ef372fe94f82bL), 0, totalWeight - 1);
        VeinDefinition chosen = candidates.getLast();
        for (VeinDefinition def : candidates) {
            int w = weightOverrides.getOrDefault(def.veinId().getPath(),
                    weightOverrides.getOrDefault(def.veinId().toString(), def.generationWeight()));
            roll -= w;
            if (roll < 0) {
                chosen = def;
                break;
            }
        }

        return GeneratedVeinInstance.generate(region, rSeed, chosen, scaleMultiplier, densityMultiplier);
    }
}
