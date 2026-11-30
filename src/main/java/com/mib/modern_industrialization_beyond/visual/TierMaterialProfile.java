package com.mib.modern_industrialization_beyond.visual;

import aztech.modern_industrialization.MI;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Authoritative 1-to-1 Tier Material Profile table for ALL 9 actual tech tiers in MIB
 * (LV, MV, HV, EV, IV, LuV, ZPM, QT, ST).
 *
 * Anti-Convergence Guarantee:
 * Every single tech tier has its OWN unique {@code materialId}, its OWN base hull block, and
 * NEVER merges with another tier's texture even when connected!
 * - Vanilla MI tiers (LV, MV, HV, EV, QT) preserve 100% of MI's authentic hull textures via
 *   {@link SurfaceMaterialProfile.RenderStrategy#NATIVE_SPRITE_CTM}.
 * - MIB custom tiers (IV, LuV, ZPM, ST) each have their own distinct 5-tile CTM texture set
 *   ({@code tier_iv}, {@code tier_luv}, {@code tier_zpm}, {@code tier_st}).
 */
public enum TierMaterialProfile {
    LV(TechTier.LV, "tier_lv", MI.id("basic_machine_hull"), MI.id("lv"),
            SurfaceMaterialProfile.RenderStrategy.NATIVE_SPRITE_CTM, null,
            ConnectionGroup.STANDARD_INDUSTRIAL, VisualFrameProfile.STANDARD_INDUSTRIAL),
    MV(TechTier.MV, "tier_mv", MI.id("advanced_machine_hull"), MI.id("mv"),
            SurfaceMaterialProfile.RenderStrategy.NATIVE_SPRITE_CTM, null,
            ConnectionGroup.STANDARD_INDUSTRIAL, VisualFrameProfile.STANDARD_INDUSTRIAL),
    HV(TechTier.HV, "tier_hv", MI.id("turbo_machine_hull"), MI.id("hv"),
            SurfaceMaterialProfile.RenderStrategy.NATIVE_SPRITE_CTM, null,
            ConnectionGroup.REINFORCED_INDUSTRIAL, VisualFrameProfile.REINFORCED_INDUSTRIAL),
    EV(TechTier.EV, "tier_ev", MI.id("highly_advanced_machine_hull"), MI.id("ev"),
            SurfaceMaterialProfile.RenderStrategy.NATIVE_SPRITE_CTM, null,
            ConnectionGroup.HITECH_INDUSTRIAL, VisualFrameProfile.HITECH_INDUSTRIAL),
    IV(TechTier.IV, "tier_iv", MIB.id("iv_machine_hull"), MI.id("iv"),
            SurfaceMaterialProfile.RenderStrategy.DEDICATED_5TILE_CTM, "tier_iv",
            ConnectionGroup.HITECH_INDUSTRIAL, VisualFrameProfile.HITECH_INDUSTRIAL),
    LUV(TechTier.LUV, "tier_luv", MIB.id("luv_machine_hull"), MI.id("luv"),
            SurfaceMaterialProfile.RenderStrategy.DEDICATED_5TILE_CTM, "tier_luv",
            ConnectionGroup.PRECISION_INDUSTRIAL, VisualFrameProfile.PRECISION_INDUSTRIAL),
    ZPM(TechTier.ZPM, "tier_zpm", MIB.id("zpm_machine_hull"), MI.id("zpm"),
            SurfaceMaterialProfile.RenderStrategy.DEDICATED_5TILE_CTM, "tier_zpm",
            ConnectionGroup.PRECISION_INDUSTRIAL, VisualFrameProfile.PRECISION_INDUSTRIAL),
    QT(TechTier.QT, "tier_qt", MI.id("quantum_machine_hull"), MI.id("superconductor"),
            SurfaceMaterialProfile.RenderStrategy.NATIVE_SPRITE_CTM, null,
            ConnectionGroup.QUANTUM_INDUSTRIAL, VisualFrameProfile.QUANTUM_INDUSTRIAL),
    ST(TechTier.ST, "tier_st", MIB.id("st_machine_hull"), MI.id("st"),
            SurfaceMaterialProfile.RenderStrategy.DEDICATED_5TILE_CTM, "tier_st",
            ConnectionGroup.SPACETIME_INDUSTRIAL, VisualFrameProfile.SPACETIME_INDUSTRIAL);

    private final TechTier tier;
    private final String materialId;
    private final ResourceLocation hullBlockId;
    private final ResourceLocation casingKey;
    private final SurfaceMaterialProfile surfaceProfile;
    private final String industrialCasingMaterialId;
    private final ResourceLocation industrialCasingBlockId;
    private final ResourceLocation industrialCasingKey;
    private final SurfaceMaterialProfile industrialCasingProfile;
    private final VisualFrameProfile defaultFrameProfile;

    TierMaterialProfile(
            TechTier tier,
            String materialId,
            ResourceLocation hullBlockId,
            ResourceLocation casingKey,
            SurfaceMaterialProfile.RenderStrategy strategy,
            @Nullable String ctmFolder,
            ConnectionGroup connectionGroup,
            VisualFrameProfile defaultFrameProfile) {
        this.tier = tier;
        this.materialId = materialId;
        this.hullBlockId = hullBlockId;
        this.casingKey = casingKey;
        this.defaultFrameProfile = defaultFrameProfile;
        this.surfaceProfile = new SurfaceMaterialProfile(
                materialId,
                strategy,
                ctmFolder,
                connectionGroup,
                TransitionGroup.CASING_METAL,
                10 + tier.ordinal(),
                false);
        this.industrialCasingMaterialId = "casing_" + tier.idName();
        this.industrialCasingBlockId = MIB.id(tier.idName() + "_industrial_casing");
        this.industrialCasingKey = MIB.id("casing_" + tier.idName());
        this.industrialCasingProfile = new SurfaceMaterialProfile(
                this.industrialCasingMaterialId,
                SurfaceMaterialProfile.RenderStrategy.DEDICATED_5TILE_CTM,
                "casing_" + tier.idName(),
                connectionGroup,
                TransitionGroup.CASING_METAL,
                10 + tier.ordinal(),
                false);
    }

    public TechTier tier() {
        return tier;
    }

    public String materialId() {
        return materialId;
    }

    public ResourceLocation hullBlockId() {
        return hullBlockId;
    }

    public ResourceLocation casingKey() {
        return casingKey;
    }

    public SurfaceMaterialProfile surfaceProfile() {
        return surfaceProfile;
    }

    public String industrialCasingMaterialId() {
        return industrialCasingMaterialId;
    }

    public ResourceLocation industrialCasingBlockId() {
        return industrialCasingBlockId;
    }

    public ResourceLocation industrialCasingKey() {
        return industrialCasingKey;
    }

    public SurfaceMaterialProfile industrialCasingProfile() {
        return industrialCasingProfile;
    }

    public VisualFrameProfile defaultFrameProfile() {
        return defaultFrameProfile;
    }

    public static TierMaterialProfile of(TechTier tier) {
        for (TierMaterialProfile p : values()) {
            if (p.tier == tier) {
                return p;
            }
        }
        return LV;
    }
}
