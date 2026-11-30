package com.mib.modern_industrialization_beyond.structure;

import aztech.modern_industrialization.machines.models.MachineCasing;
import aztech.modern_industrialization.machines.multiblocks.ShapeMatcher;
import aztech.modern_industrialization.machines.multiblocks.ShapeTemplate;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleSpec;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/**
 * One concrete size/version variant of a multiblock structure.
 * Compiles directly to MI's {@link ShapeTemplate} so verification, REI, GuideME,
 * 3D Preview, World Hologram, and Engineering Terminal share one source of truth.
 */
public final class StructureVariant {
    private final String variantId;
    private final int structureVersion;
    private final String displayNameKey;
    private final int sizeTier;
    private final Map<BlockPos, StructureCell> cells;
    @Nullable
    private final BlockPos parallelCorePos;
    @Nullable
    private final BlockPos processorPos;
    @Nullable
    private final SpecialModuleSpec specialModuleSpec;
    private final Function<TechTier, Map<String, Integer>> propertyResolver;

    private final int minX, maxX, minY, maxY, minZ, maxZ;
    private final StructureAnchorProfile anchorProfile;
    private volatile ShapeTemplate cachedTemplate;
    private final MachineCasing defaultHatchCasing;

    public StructureVariant(
            String variantId,
            int structureVersion,
            String displayNameKey,
            int sizeTier,
            Map<BlockPos, StructureCell> cells,
            @Nullable BlockPos parallelCorePos,
            @Nullable BlockPos processorPos,
            @Nullable SpecialModuleSpec specialModuleSpec,
            MachineCasing defaultHatchCasing) {
        this(variantId, structureVersion, displayNameKey, sizeTier, cells,
                parallelCorePos, processorPos, specialModuleSpec, defaultHatchCasing, tier -> Map.of());
    }

    public StructureVariant(
            String variantId,
            int structureVersion,
            String displayNameKey,
            int sizeTier,
            Map<BlockPos, StructureCell> cells,
            @Nullable BlockPos parallelCorePos,
            @Nullable BlockPos processorPos,
            @Nullable SpecialModuleSpec specialModuleSpec,
            MachineCasing defaultHatchCasing,
            Function<TechTier, Map<String, Integer>> propertyResolver) {
        this.variantId = variantId;
        this.structureVersion = structureVersion;
        this.displayNameKey = displayNameKey;
        this.sizeTier = Math.max(1, sizeTier);
        this.cells = Collections.unmodifiableMap(new LinkedHashMap<>(cells));
        this.parallelCorePos = parallelCorePos;
        this.processorPos = processorPos;
        this.specialModuleSpec = specialModuleSpec;
        this.defaultHatchCasing = defaultHatchCasing;
        this.propertyResolver = propertyResolver != null ? propertyResolver : tier -> Map.of();

        int loX = 0, hiX = 0, loY = 0, hiY = 0, loZ = 0, hiZ = 0;
        for (BlockPos p : this.cells.keySet()) {
            loX = Math.min(loX, p.getX());
            hiX = Math.max(hiX, p.getX());
            loY = Math.min(loY, p.getY());
            hiY = Math.max(hiY, p.getY());
            loZ = Math.min(loZ, p.getZ());
            hiZ = Math.max(hiZ, p.getZ());
        }
        this.minX = loX;
        this.maxX = hiX;
        this.minY = loY;
        this.maxY = hiY;
        this.minZ = loZ;
        this.maxZ = hiZ;
        this.anchorProfile = new StructureAnchorProfile(
                this.variantId, this.sizeTier, loX, hiX, loY, hiY, loZ, hiZ);
    }

    public String variantId() {
        return variantId;
    }

    public int structureVersion() {
        return structureVersion;
    }

    public String displayNameKey() {
        return displayNameKey;
    }

    public int sizeTier() {
        return sizeTier;
    }

    public Map<BlockPos, StructureCell> cells() {
        return cells;
    }

    @Nullable
    public BlockPos parallelCorePos() {
        return parallelCorePos;
    }

    @Nullable
    public BlockPos processorPos() {
        return processorPos;
    }

    @Nullable
    public SpecialModuleSpec specialModuleSpec() {
        return specialModuleSpec;
    }

    public MachineCasing defaultHatchCasing() {
        return defaultHatchCasing;
    }

    public Map<String, Integer> resolveMachineProperties(TechTier detectedTier) {
        Map<String, Integer> resolved = propertyResolver.apply(detectedTier);
        return resolved == null ? Map.of() : resolved;
    }

    public int minX() { return minX; }
    public int maxX() { return maxX; }
    public int minY() { return minY; }
    public int maxY() { return maxY; }
    public int minZ() { return minZ; }
    public int maxZ() { return maxZ; }

    public int width() { return maxX - minX + 1; }
    public int height() { return maxY - minY + 1; }
    public int depth() { return maxZ - minZ + 1; }

    public StructureAnchorProfile anchorProfile() {
        return anchorProfile;
    }

    public boolean isLegacyV1() {
        return structureVersion == 1 && "legacy_v1".equals(variantId);
    }

    public int nonAirBlockCount() {
        int count = 0;
        for (StructureCell cell : cells.values()) {
            if (!cell.requiredAir() && cell.role() != StructureSlotRole.CONTROLLER) {
                count++;
            }
        }
        return count;
    }

    public ShapeTemplate toMIShapeTemplate() {
        ShapeTemplate tmpl = cachedTemplate;
        if (tmpl == null) {
            synchronized (this) {
                tmpl = cachedTemplate;
                if (tmpl == null) {
                    ShapeTemplate.Builder builder = new ShapeTemplate.Builder(defaultHatchCasing);
                    for (StructureCell cell : cells.values()) {
                        if (cell.role() == StructureSlotRole.CONTROLLER || cell.requiredAir() || cell.member() == null) {
                            continue;
                        }
                        BlockPos p = cell.relativePos();
                        builder.add(p.getX(), p.getY(), p.getZ(), cell.member(), cell.hatchFlags());
                    }
                    tmpl = builder.build();
                    cachedTemplate = tmpl;
                }
            }
        }
        return tmpl;
    }

    public static BlockPos toWorldPos(BlockPos controllerPos, Direction facing, BlockPos relativePos) {
        return ShapeMatcher.toWorldPos(controllerPos, facing, relativePos);
    }
}
