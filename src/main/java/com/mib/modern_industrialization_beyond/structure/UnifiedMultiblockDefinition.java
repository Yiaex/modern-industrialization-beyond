package com.mib.modern_industrialization_beyond.structure;

import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.Collections;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Unified multiblock blueprint definition supporting multiple size variants, v1/v2 versions,
 * explicit origin classification (MIB / MI Native / MI Addon), and honest auto-build capability metadata.
 */
public final class UnifiedMultiblockDefinition {
    public enum StructureOrigin {
        MIB,
        MI_NATIVE,
        ADDON
    }

    public enum BuildCapability {
        FULL_BUILD_AND_DISMANTLE,
        PREVIEW_ONLY
    }

    private final ResourceLocation machineId;
    private final TechTier minTier;
    private final boolean vanillaAdapted;
    private final StructureOrigin origin;
    private final BuildCapability buildCapability;
    private final String capabilityReason;
    private final List<StructureVariant> variants;

    public UnifiedMultiblockDefinition(
            ResourceLocation machineId,
            TechTier minTier,
            boolean vanillaAdapted,
            List<StructureVariant> variants) {
        this(
                machineId,
                minTier,
                vanillaAdapted,
                vanillaAdapted
                        ? ("modern_industrialization".equals(machineId.getNamespace())
                                ? StructureOrigin.MI_NATIVE
                                : StructureOrigin.ADDON)
                        : StructureOrigin.MIB,
                BuildCapability.FULL_BUILD_AND_DISMANTLE,
                "",
                variants);
    }

    public UnifiedMultiblockDefinition(
            ResourceLocation machineId,
            TechTier minTier,
            boolean vanillaAdapted,
            StructureOrigin origin,
            BuildCapability buildCapability,
            String capabilityReason,
            List<StructureVariant> variants) {
        if (variants.isEmpty()) {
            throw new IllegalArgumentException("UnifiedMultiblockDefinition requires at least 1 variant for " + machineId);
        }
        this.machineId = machineId;
        this.minTier = minTier;
        this.vanillaAdapted = vanillaAdapted;
        this.origin = origin;
        this.buildCapability = buildCapability;
        this.capabilityReason = capabilityReason != null ? capabilityReason : "";
        this.variants = Collections.unmodifiableList(List.copyOf(variants));
    }

    public ResourceLocation machineId() {
        return machineId;
    }

    public TechTier minTier() {
        return minTier;
    }

    public boolean isVanillaAdapted() {
        return vanillaAdapted;
    }

    public StructureOrigin origin() {
        return origin;
    }

    public BuildCapability buildCapability() {
        return buildCapability;
    }

    public String capabilityReason() {
        return capabilityReason;
    }

    public boolean supportsAutoBuild() {
        return buildCapability == BuildCapability.FULL_BUILD_AND_DISMANTLE;
    }

    public boolean supportsAutoDismantle() {
        return buildCapability == BuildCapability.FULL_BUILD_AND_DISMANTLE;
    }

    /**
     * All registered variants including internal save-migration variants (used strictly by
     * {@link com.mib.modern_industrialization_beyond.multiblock.ModularShapeMatcher} and migration code).
     */
    public List<StructureVariant> variants() {
        return variants;
    }

    /**
     * Active player-facing variants for JEI, 3D Preview, GuideME, and Engineering Terminal selectors.
     * Excludes deprecated {@code legacy_v1} structures completely while preserving all MI native variants!
     */
    public List<StructureVariant> publicVariants() {
        if (vanillaAdapted) {
            return variants;
        }
        List<StructureVariant> active = variants.stream()
                .filter(v -> !v.isLegacyV1())
                .toList();
        return active.isEmpty() ? variants : active;
    }

    public List<StructureVariant> modernVariants() {
        if (vanillaAdapted) {
            return variants;
        }
        int maxVer = variants.stream().mapToInt(StructureVariant::structureVersion).max().orElse(1);
        return variants.stream().filter(v -> v.structureVersion() == maxVer && !v.isLegacyV1()).toList();
    }

    public StructureVariant defaultVariant() {
        List<StructureVariant> pub = publicVariants();
        return pub.isEmpty() ? variants.getFirst() : pub.getFirst();
    }

    @Nullable
    public StructureVariant legacyV1Variant() {
        if (vanillaAdapted) {
            return null;
        }
        for (StructureVariant v : variants) {
            if (v.isLegacyV1()) {
                return v;
            }
        }
        return null;
    }

    @Nullable
    public StructureVariant getPublicVariant(String variantId) {
        for (StructureVariant v : publicVariants()) {
            if (v.variantId().equals(variantId)) {
                return v;
            }
        }
        return null;
    }

    @Nullable
    public StructureVariant getVariant(String variantId) {
        for (StructureVariant v : variants) {
            if (v.variantId().equals(variantId)) {
                return v;
            }
        }
        return null;
    }
}
