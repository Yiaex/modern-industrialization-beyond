package com.mib.modern_industrialization_beyond.worldgen.modifier;

import com.mib.modern_industrialization_beyond.config.MIBWorldgenConfig;
import com.mib.modern_industrialization_beyond.worldgen.MIBWorldgen;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;

/**
 * Config-driven NeoForge {@link BiomeModifier} that:
 * 1. During {@link Phase#REMOVE}: conditionally removes MI's 20 scattered Overworld ore features
 *    and vanilla Minecraft's taken-over industrial ore features (strictly preserving Emerald,
 *    Ancient Debris, stone/clay/gravel/amethyst, and ALL 3rd-party mod features).
 * 2. During {@link Phase#ADD}: injects MIB's 3x3-chunk {@code industrial_ore_vein} feature.
 */
public record MIBVeinBiomeModifier(Holder<PlacedFeature> veinFeature) implements BiomeModifier {
    public static final MapCodec<MIBVeinBiomeModifier> CODEC = RecordCodecBuilder.mapCodec(
            inst -> inst.group(
                    PlacedFeature.CODEC.fieldOf("vein_feature").forGetter(MIBVeinBiomeModifier::veinFeature))
                    .apply(inst, MIBVeinBiomeModifier::new));

    public static final Set<ResourceLocation> MI_SCATTERED_ORE_FEATURES = Set.of(
            ResourceLocation.parse("modern_industrialization:ore_generator_antimony"),
            ResourceLocation.parse("modern_industrialization:ore_generator_bauxite"),
            ResourceLocation.parse("modern_industrialization:ore_generator_lead"),
            ResourceLocation.parse("modern_industrialization:ore_generator_lignite_coal"),
            ResourceLocation.parse("modern_industrialization:ore_generator_monazite"),
            ResourceLocation.parse("modern_industrialization:ore_generator_nickel"),
            ResourceLocation.parse("modern_industrialization:ore_generator_salt"),
            ResourceLocation.parse("modern_industrialization:ore_generator_tin"),
            ResourceLocation.parse("modern_industrialization:ore_generator_tungsten"),
            ResourceLocation.parse("modern_industrialization:ore_generator_uranium"),
            ResourceLocation.parse("modern_industrialization:deepslate_ore_generator_antimony"),
            ResourceLocation.parse("modern_industrialization:deepslate_ore_generator_bauxite"),
            ResourceLocation.parse("modern_industrialization:deepslate_ore_generator_lead"),
            ResourceLocation.parse("modern_industrialization:deepslate_ore_generator_lignite_coal"),
            ResourceLocation.parse("modern_industrialization:deepslate_ore_generator_monazite"),
            ResourceLocation.parse("modern_industrialization:deepslate_ore_generator_nickel"),
            ResourceLocation.parse("modern_industrialization:deepslate_ore_generator_salt"),
            ResourceLocation.parse("modern_industrialization:deepslate_ore_generator_tin"),
            ResourceLocation.parse("modern_industrialization:deepslate_ore_generator_tungsten"),
            ResourceLocation.parse("modern_industrialization:deepslate_ore_generator_uranium"));

    public static final Set<ResourceLocation> VANILLA_TAKEN_OVER_ORE_FEATURES = Set.of(
            ResourceLocation.parse("minecraft:ore_coal_lower"),
            ResourceLocation.parse("minecraft:ore_coal_upper"),
            ResourceLocation.parse("minecraft:ore_copper"),
            ResourceLocation.parse("minecraft:ore_copper_large"),
            ResourceLocation.parse("minecraft:ore_iron_middle"),
            ResourceLocation.parse("minecraft:ore_iron_small"),
            ResourceLocation.parse("minecraft:ore_iron_upper"),
            ResourceLocation.parse("minecraft:ore_gold"),
            ResourceLocation.parse("minecraft:ore_gold_extra"),
            ResourceLocation.parse("minecraft:ore_gold_lower"),
            ResourceLocation.parse("minecraft:ore_gold_nether"),
            ResourceLocation.parse("minecraft:ore_gold_deltas"),
            ResourceLocation.parse("minecraft:ore_redstone"),
            ResourceLocation.parse("minecraft:ore_redstone_lower"),
            ResourceLocation.parse("minecraft:ore_lapis"),
            ResourceLocation.parse("minecraft:ore_lapis_buried"),
            ResourceLocation.parse("minecraft:ore_diamond"),
            ResourceLocation.parse("minecraft:ore_diamond_buried"),
            ResourceLocation.parse("minecraft:ore_diamond_large"),
            ResourceLocation.parse("minecraft:ore_diamond_medium"),
            ResourceLocation.parse("minecraft:ore_quartz_nether"),
            ResourceLocation.parse("minecraft:ore_quartz_deltas"));

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (!MIBWorldgenConfig.INSTANCE.isVeinSystemEnabled()) {
            return;
        }
        List<Holder<PlacedFeature>> undergroundOres =
                builder.getGenerationSettings().getFeatures(GenerationStep.Decoration.UNDERGROUND_ORES);

        if (phase == Phase.REMOVE) {
            boolean removeMi = MIBWorldgenConfig.INSTANCE.isDisableMiScatteredOres();
            boolean removeVanilla = MIBWorldgenConfig.INSTANCE.isReplaceVanillaIndustrialOres();
            if (!removeMi && !removeVanilla) {
                return;
            }
            undergroundOres.removeIf(holder -> {
                ResourceLocation key = holder.unwrapKey().map(ResourceKey::location).orElse(null);
                if (key == null) return false;
                if (removeMi && MI_SCATTERED_ORE_FEATURES.contains(key)) return true;
                return removeVanilla && VANILLA_TAKEN_OVER_ORE_FEATURES.contains(key);
            });
        } else if (phase == Phase.ADD) {
            if (!undergroundOres.contains(veinFeature)) {
                undergroundOres.add(veinFeature);
            }
        }
    }

    @Override
    public MapCodec<? extends BiomeModifier> codec() {
        return MIBWorldgen.VEIN_BIOME_MODIFIER_CODEC.get();
    }
}
