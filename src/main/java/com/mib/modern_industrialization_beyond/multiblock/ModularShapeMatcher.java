package com.mib.modern_industrialization_beyond.multiblock;

import aztech.modern_industrialization.machines.components.ShapeValidComponent;
import aztech.modern_industrialization.machines.models.MachineCasing;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.ShapeMatcher;
import aztech.modern_industrialization.machines.multiblocks.ShapeTemplate;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.visual.IndustrialCasingBlock;
import com.mib.modern_industrialization_beyond.visual.MIBIndustrialCasings;
import com.mib.modern_industrialization_beyond.visual.MIBVisualFrames;
import com.mib.modern_industrialization_beyond.visual.VisualFrameBlock;
import com.mib.modern_industrialization_beyond.visual.VisualFrameProfile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Extended MI ShapeMatcher supporting multi-variant v2 architectural multiblocks + legacy v1 compatibility:
 * - Guards against unloaded cross-chunk positions (never falsely breaks or crashes).
 * - Tries all v2 variants descending by sizeTier (auto-detecting variable-height towers & variable-length lines),
 *   then falls back seamlessly to legacy v1 for lossless 0.1.x save migration.
 * - Enforces uniform industrial casing tier across all CASING slots (>= minMachineTier), while allowing
 *   v2 GLASS, FRAME, MECHANICAL, and REQUIRED_AIR architectural slots.
 * - Extracts installed Parallel Core, optional Multicore Processor, optional Special Functional Modules,
 *   and v2 machine-specific structural properties.
 * - Re-links hatches to the detected casing tier visually while preserving 100% process memory.
 */
public class ModularShapeMatcher extends ShapeMatcher {
    private final TechTier minMachineTier;
    private final List<StructureVariant> candidateVariants;
    @Nullable
    private final StructureVariant defaultVariant;
    private final Set<BlockPos> allWatchedWorldPositions;

    // Active variant state (swapped cleanly per candidate during rematch)
    @Nullable
    private StructureVariant activeCandidate;
    @Nullable
    private StructureVariant matchedVariant;
    @Nullable
    private BlockPos parallelCoreWorldPos;
    @Nullable
    private BlockPos processorWorldPos;
    @Nullable
    private SpecialModuleType specialModuleType;
    private Set<BlockPos> specialModuleWorldPositions = Set.of();
    private int minSpecialModuleLevel;
    private Map<BlockPos, StructureCell> activeCellByWorldPos = Map.of();
    private Set<BlockPos> activeRequiredAirWorldPositions = Set.of();

    private boolean extraDirty = true;
    private boolean unloadedChunkDetected = false;
    private StructureCapabilities capabilities = StructureCapabilities.INVALID;
    @Nullable
    private VisualFrameProfile majorityVisualFrameBlock = null;
    private boolean majorityLegacyHull = false;
    @Nullable
    private BlockPos structureMinPos = null;
    @Nullable
    private BlockPos structureMaxPos = null;

    /**
     * Multi-variant v2 + legacy v1 constructor backed by {@link UnifiedMultiblockDefinition}.
     */
    public ModularShapeMatcher(
            Level world,
            BlockPos controllerPos,
            Direction controllerDirection,
            UnifiedMultiblockDefinition definition,
            ShapeValidComponent shapeValid) {
        super(world, controllerPos, controllerDirection, definition.defaultVariant().toMIShapeTemplate(), shapeValid);
        this.minMachineTier = definition.minTier();
        this.defaultVariant = definition.defaultVariant();

        // Sort candidates: v2 variants descending by sizeTier (largest first), then legacy v1
        List<StructureVariant> ordered = new ArrayList<>();
        List<StructureVariant> modern = new ArrayList<>(definition.modernVariants());
        modern.sort(Comparator.comparingInt(StructureVariant::sizeTier).reversed());
        ordered.addAll(modern);
        StructureVariant legacy = definition.legacyV1Variant();
        if (legacy != null) {
            ordered.add(legacy);
        }
        if (ordered.isEmpty()) {
            ordered.add(definition.defaultVariant());
        }
        this.candidateVariants = List.copyOf(ordered);

        Set<BlockPos> watched = new HashSet<>();
        for (StructureVariant variant : this.candidateVariants) {
            for (BlockPos rel : variant.cells().keySet()) {
                if (!rel.equals(BlockPos.ZERO)) {
                    watched.add(toWorldPos(controllerPos, controllerDirection, rel));
                }
            }
        }
        this.allWatchedWorldPositions = Set.copyOf(watched);
        loadCandidateMaps(this.defaultVariant);
    }

    /**
     * Legacy single-template constructors kept for full backward compatibility.
     */
    public ModularShapeMatcher(
            Level world,
            BlockPos controllerPos,
            Direction controllerDirection,
            ShapeTemplate template,
            ShapeValidComponent shapeValid,
            TechTier minMachineTier,
            @Nullable BlockPos parallelCoreTemplatePos,
            @Nullable BlockPos processorTemplatePos) {
        this(world, controllerPos, controllerDirection, template, shapeValid, minMachineTier,
                parallelCoreTemplatePos, processorTemplatePos, null);
    }

    public ModularShapeMatcher(
            Level world,
            BlockPos controllerPos,
            Direction controllerDirection,
            ShapeTemplate template,
            ShapeValidComponent shapeValid,
            TechTier minMachineTier,
            @Nullable BlockPos parallelCoreTemplatePos,
            @Nullable BlockPos processorTemplatePos,
            @Nullable SpecialModuleSpec specialModuleSpec) {
        super(world, controllerPos, controllerDirection, template, shapeValid);
        this.minMachineTier = minMachineTier;
        this.defaultVariant = null;
        this.candidateVariants = List.of();
        this.allWatchedWorldPositions = Set.copyOf(simpleMembers.keySet());
        this.parallelCoreWorldPos = parallelCoreTemplatePos != null
                ? toWorldPos(controllerPos, controllerDirection, parallelCoreTemplatePos)
                : null;
        this.processorWorldPos = processorTemplatePos != null
                ? toWorldPos(controllerPos, controllerDirection, processorTemplatePos)
                : null;
        if (specialModuleSpec != null && !specialModuleSpec.templatePositions().isEmpty()) {
            this.specialModuleType = specialModuleSpec.type();
            this.minSpecialModuleLevel = specialModuleSpec.minLevel();
            Set<BlockPos> worldSet = new HashSet<>();
            for (BlockPos rel : specialModuleSpec.templatePositions()) {
                worldSet.add(toWorldPos(controllerPos, controllerDirection, rel));
            }
            this.specialModuleWorldPositions = worldSet;
        }
    }

    public StructureCapabilities getCapabilities() {
        return capabilities;
    }

    @Nullable
    public StructureVariant getMatchedVariant() {
        return matchedVariant;
    }

    @Nullable
    public VisualFrameProfile getMajorityVisualFrameBlock() {
        return majorityVisualFrameBlock;
    }

    @Nullable
    public BlockPos getStructureMinPos() {
        return structureMinPos;
    }

    @Nullable
    public BlockPos getStructureMaxPos() {
        return structureMaxPos;
    }

    /**
     * Deterministically resolves the visual MachineCasing for this multiblock & all matched hatches:
     * Priority 1: Explicit controller {@link VisualFrameProfile} override.
     * Priority 2: Majority physical {@link VisualFrameBlock} in matched CASING positions (tie-broken by ordinal).
     * Priority 3: Dedicated {@link MIBIndustrialCasings} tier casing (default for all new multiblocks).
     * Priority 4: Legacy MI/MIB hull casing when built predominantly with legacy machine hulls (save compat).
     */
    public MachineCasing resolveStructureCasing(@Nullable VisualFrameProfile controllerOverride) {
        if (controllerOverride != null) {
            return MIBVisualFrames.casingOf(controllerOverride);
        }
        if (majorityVisualFrameBlock != null) {
            return MIBVisualFrames.casingOf(majorityVisualFrameBlock);
        }
        TechTier tier = capabilities.valid() ? capabilities.machineTier() : minMachineTier;
        if (majorityLegacyHull) {
            return MIBCableTiers.of(tier).casing;
        }
        return MIBIndustrialCasings.casingOf(tier);
    }

    public void applyCasingToMatchedHatches(MachineCasing casing) {
        if (!super.isMatchSuccessful() || !capabilities.valid()) {
            return;
        }
        for (HatchBlockEntity hatch : getMatchedHatches()) {
            hatch.link(casing);
            hatch.sync(true);
        }
    }

    @Override
    public Set<ChunkPos> getSpannedChunks() {
        Set<ChunkPos> spanned = new HashSet<>();
        for (BlockPos pos : allWatchedWorldPositions) {
            spanned.add(new ChunkPos(pos));
        }
        spanned.add(new ChunkPos(controllerPos));
        return spanned;
    }

    @Override
    public void onBlockUpdate(BlockPos pos) {
        super.onBlockUpdate(pos);
        if (allWatchedWorldPositions.contains(pos)) {
            extraDirty = true;
        }
    }

    @Override
    public void onUnload() {
        super.onUnload();
        extraDirty = true;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        extraDirty = true;
    }

    @Override
    public boolean needsRematch() {
        return extraDirty || super.needsRematch();
    }

    @Override
    public boolean matches(BlockPos pos, Level world) {
        if (!world.isLoaded(pos)) {
            unloadedChunkDetected = true;
            return false;
        }
        return super.matches(pos, world);
    }

    private void loadCandidateMaps(StructureVariant variant) {
        this.activeCandidate = variant;
        ShapeTemplate tmpl = variant.toMIShapeTemplate();
        this.simpleMembers.clear();
        this.simpleMembers.putAll(toWorldPos(controllerPos, controllerDirection, tmpl.simpleMembers));
        this.hatchFlags.clear();
        this.hatchFlags.putAll(toWorldPos(controllerPos, controllerDirection, tmpl.hatchFlags));

        this.parallelCoreWorldPos = variant.parallelCorePos() != null
                ? toWorldPos(controllerPos, controllerDirection, variant.parallelCorePos())
                : null;
        this.processorWorldPos = variant.processorPos() != null
                ? toWorldPos(controllerPos, controllerDirection, variant.processorPos())
                : null;

        SpecialModuleSpec smSpec = variant.specialModuleSpec();
        if (smSpec != null && !smSpec.templatePositions().isEmpty()) {
            this.specialModuleType = smSpec.type();
            this.minSpecialModuleLevel = smSpec.minLevel();
            Set<BlockPos> worldSet = new HashSet<>();
            for (BlockPos rel : smSpec.templatePositions()) {
                worldSet.add(toWorldPos(controllerPos, controllerDirection, rel));
            }
            this.specialModuleWorldPositions = worldSet;
        } else {
            this.specialModuleType = null;
            this.minSpecialModuleLevel = 0;
            this.specialModuleWorldPositions = Set.of();
        }

        Map<BlockPos, StructureCell> byWorld = new HashMap<>();
        Set<BlockPos> reqAir = new HashSet<>();
        for (StructureCell cell : variant.cells().values()) {
            BlockPos wp = toWorldPos(controllerPos, controllerDirection, cell.relativePos());
            byWorld.put(wp, cell);
            if (cell.requiredAir()) {
                reqAir.add(wp);
            }
        }
        this.activeCellByWorldPos = byWorld;
        this.activeRequiredAirWorldPositions = reqAir;
    }

    @Override
    public void rematch(Level world) {
        extraDirty = false;
        matchedVariant = null;

        if (candidateVariants.isEmpty()) {
            // Single-template legacy path
            unloadedChunkDetected = false;
            capabilities = StructureCapabilities.INVALID;
            super.rematch(world);
            finalizeMatchLink();
            return;
        }

        StructureCapabilities defaultFailureCaps = StructureCapabilities.INVALID;
        for (StructureVariant candidate : candidateVariants) {
            loadCandidateMaps(candidate);
            unloadedChunkDetected = false;
            capabilities = StructureCapabilities.INVALID;
            super.rematch(world);
            if (super.isMatchSuccessful() && capabilities.valid()) {
                matchedVariant = candidate;
                finalizeMatchLink();
                return;
            }
            if (candidate == defaultVariant) {
                defaultFailureCaps = capabilities;
            }
        }

        // No candidate matched: restore default v2 blueprint for MI wrench overlay & diagnostics
        if (defaultVariant != null && activeCandidate != defaultVariant) {
            loadCandidateMaps(defaultVariant);
            unloadedChunkDetected = false;
            capabilities = StructureCapabilities.INVALID;
            super.rematch(world);
        }
        if (defaultFailureCaps != null && !defaultFailureCaps.valid()) {
            capabilities = defaultFailureCaps;
        }
        finalizeMatchLink();
    }

    private void finalizeMatchLink() {
        if (super.isMatchSuccessful() && capabilities.valid()) {
            MachineCasing detectedCasing = resolveStructureCasing(null);
            for (HatchBlockEntity hatch : getMatchedHatches()) {
                hatch.link(detectedCasing);
            }
        } else {
            majorityVisualFrameBlock = null;
            majorityLegacyHull = false;
            if (capabilities.valid()) {
                capabilities = StructureCapabilities.INVALID;
            }
        }
    }

    @Override
    protected boolean checkRematch(Level world) {
        if (unloadedChunkDetected) {
            capabilities = StructureCapabilities.invalid("chunk_unloaded");
            return false;
        }

        // Verify required hollow interior chambers (v2 architectural cavities)
        for (BlockPos airPos : activeRequiredAirWorldPositions) {
            if (!world.isLoaded(airPos)) {
                capabilities = StructureCapabilities.invalid("chunk_unloaded");
                return false;
            }
            if (!world.getBlockState(airPos).isAir()) {
                capabilities = StructureCapabilities.invalid("air_required");
                return false;
            }
        }

        Set<BlockPos> matchedHatchPositions = new HashSet<>();
        for (HatchBlockEntity hatch : getMatchedHatches()) {
            matchedHatchPositions.add(hatch.getBlockPos());
        }

        TechTier detectedCasingTier = null;
        TechTier detectedCoreTier = null;
        TechTier detectedProcessorTier = null;
        Block detectedSpecialBlock = null;
        int detectedSpecialLevel = 0;

        EnumMap<VisualFrameProfile, Integer> frameCounts = new EnumMap<>(VisualFrameProfile.class);
        int industrialCasingCount = 0;
        int legacyHullCount = 0;
        int minX = controllerPos.getX(), minY = controllerPos.getY(), minZ = controllerPos.getZ();
        int maxX = minX, maxY = minY, maxZ = minZ;

        for (BlockPos pos : simpleMembers.keySet()) {
            if (pos.getX() < minX) minX = pos.getX();
            if (pos.getY() < minY) minY = pos.getY();
            if (pos.getZ() < minZ) minZ = pos.getZ();
            if (pos.getX() > maxX) maxX = pos.getX();
            if (pos.getY() > maxY) maxY = pos.getY();
            if (pos.getZ() > maxZ) maxZ = pos.getZ();
            if (!world.isLoaded(pos)) {
                capabilities = StructureCapabilities.invalid("chunk_unloaded");
                return false;
            }
            if (matchedHatchPositions.contains(pos)) {
                continue;
            }

            BlockState state = world.getBlockState(pos);
            Block block = state.getBlock();

            if (pos.equals(parallelCoreWorldPos)) {
                if (block instanceof ParallelCoreBlock coreBlock) {
                    detectedCoreTier = coreBlock.getTier();
                    continue;
                }
                capabilities = StructureCapabilities.invalid("missing_parallel_core");
                return false;
            }

            if (pos.equals(processorWorldPos)) {
                if (block instanceof MulticoreProcessorBlock procBlock) {
                    detectedProcessorTier = procBlock.getTier();
                    continue;
                }
                // Fall through: processor slot may hold a matching tier casing for single-threaded operation
            }

            if (specialModuleType != null && specialModuleWorldPositions.contains(pos)) {
                int level = ModuleBlocks.specialModuleLevelOf(specialModuleType, block);
                if (level < minSpecialModuleLevel) {
                    capabilities = StructureCapabilities.invalid("invalid_special_module");
                    return false;
                }
                if (detectedSpecialBlock == null) {
                    detectedSpecialBlock = block;
                    detectedSpecialLevel = level;
                } else if (detectedSpecialBlock != block) {
                    capabilities = StructureCapabilities.invalid("mixed_special_modules");
                    return false;
                }
                continue;
            }

            // v2 architectural slots (GLASS / FRAME / MECHANICAL) already passed SimpleMember matching
            StructureCell cell = activeCellByWorldPos.get(pos);
            if (cell != null && (cell.role() == StructureSlotRole.GLASS
                    || cell.role() == StructureSlotRole.FRAME
                    || cell.role() == StructureSlotRole.MECHANICAL)) {
                continue;
            }

            TechTier casingTier = ModuleBlocks.tierOfCasing(block);
            if (casingTier == null) {
                capabilities = StructureCapabilities.invalid("invalid_casing_block");
                return false;
            }
            if (!casingTier.isAtLeast(minMachineTier)) {
                capabilities = StructureCapabilities.invalid("casing_tier_below_minimum");
                return false;
            }
            if (detectedCasingTier == null) {
                detectedCasingTier = casingTier;
            } else if (detectedCasingTier != casingTier) {
                capabilities = StructureCapabilities.invalid("mixed_casing_tiers");
                return false;
            }

            if (block instanceof VisualFrameBlock vfb) {
                frameCounts.merge(vfb.getProfile(), 1, Integer::sum);
            } else if (block instanceof IndustrialCasingBlock) {
                industrialCasingCount++;
            } else {
                legacyHullCount++;
            }
        }

        if (detectedCasingTier == null) {
            capabilities = StructureCapabilities.invalid("no_casing_blocks");
            return false;
        }
        if (parallelCoreWorldPos != null && detectedCoreTier == null) {
            capabilities = StructureCapabilities.invalid("missing_parallel_core");
            return false;
        }
        if (specialModuleType != null && detectedSpecialLevel < minSpecialModuleLevel) {
            capabilities = StructureCapabilities.invalid("missing_special_module");
            return false;
        }

        // Deterministic majority resolution (ties broken strictly by VisualFrameProfile enum ordinal)
        VisualFrameProfile bestFrame = null;
        int bestFrameCount = 0;
        for (VisualFrameProfile p : VisualFrameProfile.values()) {
            int count = frameCounts.getOrDefault(p, 0);
            if (count > bestFrameCount) {
                bestFrameCount = count;
                bestFrame = p;
            }
        }
        int nonFrameCasingCount = industrialCasingCount + legacyHullCount;
        this.majorityVisualFrameBlock = (bestFrame != null && bestFrameCount >= nonFrameCasingCount) ? bestFrame : null;
        this.majorityLegacyHull = (this.majorityVisualFrameBlock == null && legacyHullCount > industrialCasingCount);
        this.structureMinPos = new BlockPos(minX, minY, minZ);
        this.structureMaxPos = new BlockPos(maxX, maxY, maxZ);

        int coilK = specialModuleType == SpecialModuleType.HEATING_COIL ? detectedSpecialLevel : 0;
        int cooling = specialModuleType == SpecialModuleType.COOLING_MODULE ? detectedSpecialLevel : 0;
        int cleanroom = specialModuleType == SpecialModuleType.CLEANROOM_FILTER ? detectedSpecialLevel : 0;
        int anchor = specialModuleType == SpecialModuleType.DIMENSIONAL_ANCHOR ? detectedSpecialLevel : 0;

        int structVersion = activeCandidate != null ? activeCandidate.structureVersion() : 1;
        int sizeTier = activeCandidate != null ? activeCandidate.sizeTier() : 1;
        Map<String, Integer> machineProps = activeCandidate != null
                ? activeCandidate.resolveMachineProperties(detectedCasingTier)
                : Map.of();

        // Allow Fluid Solidifier / similar v2 machines to provide cooling_level via machine properties when no separate COOLING_MODULE ring is used
        if (cooling == 0 && machineProps.containsKey("cooling_level")) {
            cooling = machineProps.get("cooling_level");
        }

        TechTier effectiveCoreTier = detectedCoreTier != null ? detectedCoreTier : detectedCasingTier;
        capabilities = StructureCapabilities.compute(
                detectedCasingTier,
                effectiveCoreTier,
                detectedProcessorTier,
                coilK,
                cooling,
                cleanroom,
                anchor,
                structVersion,
                sizeTier,
                machineProps);
        return true;
    }
}
