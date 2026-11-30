package com.mib.modern_industrialization_beyond.worldgen;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.worldgen.feature.IndustrialVeinFeature;
import com.mib.modern_industrialization_beyond.worldgen.modifier.MIBVeinBiomeModifier;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers MIB's 3x3-chunk industrial ore vein worldgen feature and config-gated BiomeModifier.
 */
public final class MIBWorldgen {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, MIB.ID);

    public static final DeferredRegister<MapCodec<? extends BiomeModifier>> BIOME_MODIFIER_SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, MIB.ID);

    public static final DeferredHolder<Feature<?>, IndustrialVeinFeature> INDUSTRIAL_ORE_VEIN_FEATURE =
            FEATURES.register("industrial_ore_vein", () -> new IndustrialVeinFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<MapCodec<? extends BiomeModifier>, MapCodec<MIBVeinBiomeModifier>> VEIN_BIOME_MODIFIER_CODEC =
            BIOME_MODIFIER_SERIALIZERS.register("industrial_veins", () -> MIBVeinBiomeModifier.CODEC);

    private MIBWorldgen() {}

    public static void init(IEventBus modBus) {
        FEATURES.register(modBus);
        BIOME_MODIFIER_SERIALIZERS.register(modBus);
        VeinRegistry.initDefaults();
    }
}
