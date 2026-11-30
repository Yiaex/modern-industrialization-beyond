package com.mib.modern_industrialization_beyond.worldgen.vein;

import com.mib.modern_industrialization_beyond.MIB;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;

/**
 * Complete data-driven industrial vein specification covering dimension, optional biome
 * tag constraint, vertical depth range, morphology, multi-tier mineral assemblage
 * (primary, secondary, byproduct, rare, ultra-rare), host rock, and prospecting metadata.
 */
public record VeinDefinition(
        ResourceLocation veinId,
        String displayNameKey,
        ResourceLocation dimensionId,
        @Nullable TagKey<Biome> requiredBiomeTag,
        int minY,
        int maxY,
        int generationWeight,
        int regionSizeChunks,
        VeinShapeType shapeType,
        List<VeinOreEntry> primaryOres,
        List<VeinOreEntry> secondaryOres,
        List<VeinOreEntry> byproductOres,
        List<VeinOreEntry> rareOres,
        List<VeinOreEntry> ultraRareOres,
        HostRockType hostRockType,
        double baseDensity,
        String stageCode,
        String prospectingHintKey) {

    public boolean matchesBiome(@Nullable Holder<Biome> biome) {
        if (requiredBiomeTag == null) {
            return true;
        }
        return biome != null && biome.is(requiredBiomeTag);
    }

    public static Builder builder(String idPath, ResourceLocation dimensionId, HostRockType hostRockType) {
        return new Builder(MIB.id(idPath), dimensionId, hostRockType);
    }

    public static final class Builder {
        private final ResourceLocation veinId;
        private final ResourceLocation dimensionId;
        private final HostRockType hostRockType;
        @Nullable
        private TagKey<Biome> requiredBiomeTag;
        private int minY = -48;
        private int maxY = 48;
        private int weight = 20;
        private VeinShapeType shapeType = VeinShapeType.MULTI_LOBE_CLUSTER;
        private List<VeinOreEntry> primaryOres = List.of();
        private List<VeinOreEntry> secondaryOres = List.of();
        private List<VeinOreEntry> byproductOres = List.of();
        private List<VeinOreEntry> rareOres = List.of();
        private List<VeinOreEntry> ultraRareOres = List.of();
        private double baseDensity = 0.42;
        private String stageCode = "LV";

        private Builder(ResourceLocation veinId, ResourceLocation dimensionId, HostRockType hostRockType) {
            this.veinId = veinId;
            this.dimensionId = dimensionId;
            this.hostRockType = hostRockType;
        }

        public Builder biomeTag(@Nullable TagKey<Biome> tag) {
            this.requiredBiomeTag = tag;
            return this;
        }

        public Builder height(int minY, int maxY) {
            this.minY = minY;
            this.maxY = maxY;
            return this;
        }

        public Builder weight(int weight) {
            this.weight = weight;
            return this;
        }

        public Builder shape(VeinShapeType shapeType) {
            this.shapeType = shapeType;
            return this;
        }

        public Builder primary(VeinOreEntry... ores) {
            this.primaryOres = List.of(ores);
            return this;
        }

        public Builder secondary(VeinOreEntry... ores) {
            this.secondaryOres = List.of(ores);
            return this;
        }

        public Builder byproduct(VeinOreEntry... ores) {
            this.byproductOres = List.of(ores);
            return this;
        }

        public Builder rare(VeinOreEntry... ores) {
            this.rareOres = List.of(ores);
            return this;
        }

        public Builder ultraRare(VeinOreEntry... ores) {
            this.ultraRareOres = List.of(ores);
            return this;
        }

        public Builder density(double density) {
            this.baseDensity = density;
            return this;
        }

        public Builder stage(String stageCode) {
            this.stageCode = stageCode;
            return this;
        }

        public VeinDefinition build() {
            String path = veinId.getPath();
            return new VeinDefinition(
                    veinId,
                    "vein." + MIB.ID + "." + path,
                    dimensionId,
                    requiredBiomeTag,
                    minY,
                    maxY,
                    Math.max(1, weight),
                    VeinRegionCoord.REGION_CHUNKS,
                    shapeType,
                    primaryOres,
                    secondaryOres,
                    byproductOres,
                    rareOres,
                    ultraRareOres,
                    hostRockType,
                    baseDensity,
                    stageCode,
                    "vein." + MIB.ID + "." + path + ".hint");
        }
    }
}
