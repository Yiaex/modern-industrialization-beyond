package com.mib.modern_industrialization_beyond.structure;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

/**
 * Single-source-of-truth Chamber Recognition & Highlight Analyzer derived directly from active
 * {@link UnifiedMultiblockDefinition} and {@link StructureVariant} cell definitions (ZERO separate
 * hardcoded coordinate tables!).
 *
 * Shared across full-screen 3D Preview, JEI Structure Preview, and World Hologram systems:
 * - {@link ChamberKind#CORE} (Purple {@code 0xA855F7}): Controller, Parallel Core, Multicore Processor,
 *   and enclosed internal working cavities ({@code REQUIRED_AIR}).
 * - {@link ChamberKind#SPECIAL} (Gold {@code 0xFACC15}): Special Functional Module rings (Coils,
 *   Cryo Coolers, Cleanroom Filters, Dimensional Anchors) and Mechanical Function Bays.
 * - {@link ChamberKind#STANDARD} (Cyan {@code 0x22D3EE}): Viewport Observation Chambers (Structural Glass)
 *   and dedicated Hatch-Eligible I/O Chambers.
 */
public final class StructureChamberAnalyzer {
    public enum ChamberKind {
        STANDARD("standard", 0xFF22D3EE, 0.13f, 0.83f, 0.93f),
        CORE("core", 0xFFA855F7, 0.66f, 0.33f, 0.97f),
        SPECIAL("special", 0xFFFACC15, 0.98f, 0.80f, 0.08f);

        private final String id;
        private final int argbColor;
        private final float r;
        private final float g;
        private final float b;

        ChamberKind(String id, int argbColor, float r, float g, float b) {
            this.id = id;
            this.argbColor = argbColor;
            this.r = r;
            this.g = g;
            this.b = b;
        }

        public String id() { return id; }
        public int argbColor() { return argbColor; }
        public float red() { return r; }
        public float green() { return g; }
        public float blue() { return b; }

        public String titleKey() {
            return "gui." + MIB.ID + ".chamber.kind." + id;
        }
    }

    public record ChamberRegion(
            String id,
            ChamberKind kind,
            String nameKey,
            String descriptionKey,
            Set<BlockPos> positions,
            Set<BlockPos> airCavityPositions,
            Map<Block, Integer> requiredBlocks,
            int minY,
            int maxY,
            BlockPos representativePos) {

        public int totalCellCount() {
            return positions.size() + airCavityPositions.size();
        }
    }

    public record ChamberAnalysis(
            List<ChamberRegion> regions,
            Map<BlockPos, ChamberRegion> positionToRegion) {

        public static final ChamberAnalysis EMPTY = new ChamberAnalysis(List.of(), Map.of());

        public boolean hasChambers() {
            return !regions.isEmpty();
        }

        @Nullable
        public ChamberRegion regionAt(BlockPos relPos) {
            return positionToRegion.get(relPos);
        }

        @Nullable
        public ChamberRegion findById(@Nullable String id) {
            if (id == null) return null;
            for (ChamberRegion r : regions) {
                if (r.id().equals(id)) {
                    return r;
                }
            }
            return null;
        }
    }

    /**
     * Immutable interactive Chamber Highlight visual state passed into 3D Preview & JEI rendering.
     */
    public record HighlightState(
            boolean enabled,
            @Nullable String selectedChamberId,
            boolean hideNonChamberBlocks) {

        public static final HighlightState OFF = new HighlightState(false, null, false);

        public boolean isAllChambers() {
            return enabled && selectedChamberId == null;
        }

        public boolean matchesRegion(@Nullable ChamberRegion region) {
            if (!enabled || region == null) {
                return false;
            }
            return selectedChamberId == null || selectedChamberId.equals(region.id());
        }
    }

    private StructureChamberAnalyzer() {}

    public static ChamberAnalysis analyze(
            UnifiedMultiblockDefinition def,
            StructureVariant variant,
            TechTier previewTier) {
        if (def == null || variant == null || variant.cells().isEmpty()) {
            return ChamberAnalysis.EMPTY;
        }

        Set<BlockPos> coreBlocks = new LinkedHashSet<>();
        Set<BlockPos> coreCavities = new LinkedHashSet<>();
        Set<BlockPos> specialModuleBlocks = new LinkedHashSet<>();
        Set<BlockPos> mechanicalBayBlocks = new LinkedHashSet<>();
        Set<BlockPos> viewportBlocks = new LinkedHashSet<>();
        Set<BlockPos> hatchBayBlocks = new LinkedHashSet<>();

        for (StructureCell cell : variant.cells().values()) {
            BlockPos p = cell.relativePos().immutable();
            switch (cell.role()) {
                case CONTROLLER, PARALLEL_CORE, PROCESSOR -> coreBlocks.add(p);
                case REQUIRED_AIR -> coreCavities.add(p);
                case SPECIAL_MODULE -> specialModuleBlocks.add(p);
                case MECHANICAL -> mechanicalBayBlocks.add(p);
                case GLASS -> viewportBlocks.add(p);
                case CASING, HATCH -> {
                    if (cell.allowsHatch()) {
                        hatchBayBlocks.add(p);
                    }
                }
                default -> {}
            }
        }

        List<ChamberRegion> regions = new ArrayList<>();
        Map<BlockPos, ChamberRegion> posMap = new LinkedHashMap<>();

        // 1. Core Chamber (Purple): Controller + Parallel Core + Processor + Working Cavity
        if (coreBlocks.size() > 1 || !coreCavities.isEmpty()) {
            addRegion(regions, posMap, "core_chamber", ChamberKind.CORE,
                    "gui." + MIB.ID + ".chamber.name.core",
                    "gui." + MIB.ID + ".chamber.desc.core",
                    coreBlocks, coreCavities, def, variant, previewTier);
        }

        // 2. Special Module Chamber (Gold): Coils / Cryo Coolers / Cleanroom Filters / Dimensional Anchors
        if (!specialModuleBlocks.isEmpty()) {
            addRegion(regions, posMap, "special_module_chamber", ChamberKind.SPECIAL,
                    "gui." + MIB.ID + ".chamber.name.special_module",
                    "gui." + MIB.ID + ".chamber.desc.special_module",
                    specialModuleBlocks, Set.of(), def, variant, previewTier);
        }

        // 3. Mechanical Process Bay (Gold): Gearboxes / Hydraulic Cylinders / Rotors / Confinement Coils / Matrices
        if (!mechanicalBayBlocks.isEmpty()) {
            addRegion(regions, posMap, "mechanical_bay", ChamberKind.SPECIAL,
                    "gui." + MIB.ID + ".chamber.name.mechanical_bay",
                    "gui." + MIB.ID + ".chamber.desc.mechanical_bay",
                    mechanicalBayBlocks, Set.of(), def, variant, previewTier);
        }

        // 4. Viewport Observation Chamber (Cyan): Structural Glass Observation Windows
        if (!viewportBlocks.isEmpty()) {
            addRegion(regions, posMap, "viewport_chamber", ChamberKind.STANDARD,
                    "gui." + MIB.ID + ".chamber.name.viewport",
                    "gui." + MIB.ID + ".chamber.desc.viewport",
                    viewportBlocks, Set.of(), def, variant, previewTier);
        }

        // 5. I/O Hatch Service Chamber (Cyan): Hatch-Eligible Ports
        if (!hatchBayBlocks.isEmpty()) {
            addRegion(regions, posMap, "hatch_bay", ChamberKind.STANDARD,
                    "gui." + MIB.ID + ".chamber.name.hatch_bay",
                    "gui." + MIB.ID + ".chamber.desc.hatch_bay",
                    hatchBayBlocks, Set.of(), def, variant, previewTier);
        }

        // Fallback: if structure had ONLY controller + non-hatch blocks (no distinct chambers), return EMPTY
        if (regions.isEmpty()) {
            return ChamberAnalysis.EMPTY;
        }
        return new ChamberAnalysis(Collections.unmodifiableList(regions), Collections.unmodifiableMap(posMap));
    }

    private static void addRegion(
            List<ChamberRegion> out,
            Map<BlockPos, ChamberRegion> posMap,
            String id,
            ChamberKind kind,
            String nameKey,
            String descKey,
            Set<BlockPos> solidPositions,
            Set<BlockPos> airCavities,
            UnifiedMultiblockDefinition def,
            StructureVariant variant,
            TechTier previewTier) {
        if (solidPositions.isEmpty() && airCavities.isEmpty()) {
            return;
        }
        Map<Block, Integer> counts = new LinkedHashMap<>();
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        BlockPos rep = null;

        for (BlockPos p : solidPositions) {
            if (rep == null) rep = p;
            if (p.getY() < minY) minY = p.getY();
            if (p.getY() > maxY) maxY = p.getY();
            StructureCell cell = variant.cells().get(p);
            if (cell != null && !cell.requiredAir()) {
                Block b = StructureReplacementResolver.resolvePreviewState(def, previewTier, cell).getBlock();
                if (b != null && b != Blocks.AIR) {
                    counts.merge(b, 1, Integer::sum);
                }
            }
        }
        for (BlockPos p : airCavities) {
            if (rep == null) rep = p;
            if (p.getY() < minY) minY = p.getY();
            if (p.getY() > maxY) maxY = p.getY();
        }
        if (rep == null) {
            rep = BlockPos.ZERO;
            minY = 0;
            maxY = 0;
        }

        ChamberRegion region = new ChamberRegion(
                id,
                kind,
                nameKey,
                descKey,
                Collections.unmodifiableSet(new LinkedHashSet<>(solidPositions)),
                Collections.unmodifiableSet(new LinkedHashSet<>(airCavities)),
                Collections.unmodifiableMap(counts),
                minY,
                maxY,
                rep);
        out.add(region);
        for (BlockPos p : solidPositions) {
            posMap.putIfAbsent(p, region);
        }
        for (BlockPos p : airCavities) {
            posMap.putIfAbsent(p, region);
        }
    }
}
