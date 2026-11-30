package com.mib.modern_industrialization_beyond.multiblock.machines;

import static aztech.modern_industrialization.machines.multiblocks.HatchTypes.*;

import aztech.modern_industrialization.machines.multiblocks.HatchFlags;
import aztech.modern_industrialization.machines.multiblocks.ShapeTemplate;
import aztech.modern_industrialization.machines.multiblocks.SimpleMember;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.multiblock.IndustrialArchBlocks;
import com.mib.modern_industrialization_beyond.multiblock.MIBHatchTypes;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleSpec;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleType;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import com.mib.modern_industrialization_beyond.visual.MIBIndustrialCasings;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Single source of truth for all 20 MIB redesigned v2 architectural multiblock structures
 * (plus legacy v1 compatibility variants so 0.1.x saves migrate with zero memory/data loss).
 *
 * Every v2 structure departs completely from plain solid/hollow cubes, featuring distinct
 * industrial silhouettes, glass viewports, open load frames, exposed mechanical blocks,
 * hollow working chambers (REQUIRED_AIR), variable size variants (Distillation Tower height
 * 5/7/9/11 & Assembly Line length 5/7/9/11), 11x5x11 Tokamak Fusion Reactor, and 11x9x11
 * 3-ring Spacetime Manufacturing Center.
 */
public final class ArchitecturalShapeFactory {
    private ArchitecturalShapeFactory() {}

    private static HatchFlags allHatches() {
        MIBHatchTypes.init();
        return new HatchFlags.Builder()
                .with(ITEM_INPUT, ITEM_OUTPUT, FLUID_INPUT, FLUID_OUTPUT, ENERGY_INPUT, ENERGY_OUTPUT)
                .with(MIBHatchTypes.ME_PATTERN_HATCH, MIBHatchTypes.LUBRICANT_HATCH)
                .build();
    }

    private static SimpleMember blockMember(Supplier<? extends Block> blockSupplier) {
        return new SimpleMember() {
            @Override
            public boolean matchesState(BlockState state, @Nullable BlockEntity be) {
                return state.is(blockSupplier.get());
            }

            @Override
            public BlockState getPreviewState() {
                return blockSupplier.get().defaultBlockState();
            }
        };
    }

    private static int scaledLevel(TechTier actual, TechTier minTier, int maxLevel) {
        int delta = actual.tierNumber() - minTier.tierNumber();
        int level = 1 + Math.max(0, delta / 2);
        return Math.min(maxLevel, Math.max(1, level));
    }

    /**
     * Mutable fluent grid builder for constructing clean, non-overlapping architectural variants.
     */
    private static final class GridBuilder {
        private final ResourceLocation machineId;
        private final TechTier minTier;
        private final HatchFlags hatches = allHatches();
        private final SimpleMember casingMember;
        private final SimpleMember coreMember;
        private final SimpleMember procMember;
        private final Map<BlockPos, StructureCell> cells = new LinkedHashMap<>();
        private final List<BlockPos> specialPositions = new ArrayList<>();
        @Nullable
        private BlockPos corePos;
        @Nullable
        private BlockPos procPos;
        @Nullable
        private SpecialModuleType specialType;
        private int minSpecialLevel = 0;

        GridBuilder(ResourceLocation machineId, TechTier minTier) {
            this.machineId = machineId;
            this.minTier = minTier;
            this.casingMember = ModuleBlocks.tieredCasingMember(minTier);
            this.coreMember = ModuleBlocks.parallelCoreMember(minTier);
            this.procMember = ModuleBlocks.processorOrCasingMember(minTier);
            cells.put(BlockPos.ZERO, new StructureCell(
                    BlockPos.ZERO, StructureSlotRole.CONTROLLER, null, null,
                    () -> {
                        Block b = BuiltInRegistries.BLOCK.get(machineId);
                        return b != null ? List.of(b) : List.of();
                    }, false, "role." + MIB.ID + ".controller"));
        }

        private List<Block> tieredCasings() {
            List<Block> list = new ArrayList<>();
            for (TechTier t : TechTier.values()) {
                if (t.isAtLeast(minTier)) {
                    list.add(ModuleBlocks.getCasingBlock(t));
                }
            }
            return list;
        }

        private List<Block> parallelCores() {
            List<Block> list = new ArrayList<>();
            list.add(ModuleBlocks.getParallelCore(minTier).get());
            for (TechTier t : TechTier.values()) {
                if (t != minTier) {
                    list.add(ModuleBlocks.getParallelCore(t).get());
                }
            }
            return list;
        }

        private List<Block> processorsOrCasings() {
            List<Block> list = new ArrayList<>(tieredCasings());
            for (TechTier t : TechTier.values()) {
                var p = ModuleBlocks.getMulticoreProcessor(t);
                if (p != null) {
                    list.add(p.get());
                }
            }
            return list;
        }

        void casing(int x, int y, int z, boolean allowHatch) {
            BlockPos pos = new BlockPos(x, y, z);
            if (pos.equals(BlockPos.ZERO)) return;
            cells.put(pos, new StructureCell(
                    pos, StructureSlotRole.CASING, casingMember,
                    allowHatch ? hatches : null,
                    this::tieredCasings, false,
                    allowHatch ? "role." + MIB.ID + ".casing_or_hatch" : "role." + MIB.ID + ".casing"));
        }

        void glass(int x, int y, int z, Supplier<? extends Block> glassBlock) {
            BlockPos pos = new BlockPos(x, y, z);
            if (pos.equals(BlockPos.ZERO)) return;
            cells.put(pos, new StructureCell(
                    pos, StructureSlotRole.GLASS, blockMember(glassBlock), null,
                    () -> List.of(glassBlock.get()), false, "role." + MIB.ID + ".glass"));
        }

        void frame(int x, int y, int z, Supplier<? extends Block> frameBlock) {
            BlockPos pos = new BlockPos(x, y, z);
            if (pos.equals(BlockPos.ZERO)) return;
            cells.put(pos, new StructureCell(
                    pos, StructureSlotRole.FRAME, blockMember(frameBlock), null,
                    () -> List.of(frameBlock.get()), false, "role." + MIB.ID + ".frame"));
        }

        void mech(int x, int y, int z, Supplier<? extends Block> mechBlock) {
            BlockPos pos = new BlockPos(x, y, z);
            if (pos.equals(BlockPos.ZERO)) return;
            cells.put(pos, new StructureCell(
                    pos, StructureSlotRole.MECHANICAL, blockMember(mechBlock), null,
                    () -> List.of(mechBlock.get()), false, "role." + MIB.ID + ".mechanical"));
        }

        void core(int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            this.corePos = pos;
            cells.put(pos, new StructureCell(
                    pos, StructureSlotRole.PARALLEL_CORE, coreMember, null,
                    this::parallelCores, false, "role." + MIB.ID + ".parallel_core"));
        }

        void processor(int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            this.procPos = pos;
            cells.put(pos, new StructureCell(
                    pos, StructureSlotRole.PROCESSOR, procMember, null,
                    this::processorsOrCasings, false, "role." + MIB.ID + ".processor"));
        }

        void special(int x, int y, int z, SpecialModuleType type, int minLevel) {
            BlockPos pos = new BlockPos(x, y, z);
            if (pos.equals(BlockPos.ZERO)) return;
            this.specialType = type;
            this.minSpecialLevel = minLevel;
            if (!specialPositions.contains(pos)) {
                specialPositions.add(pos);
            }
            SimpleMember member = ModuleBlocks.specialModuleMember(type, minLevel);
            cells.put(pos, new StructureCell(
                    pos, StructureSlotRole.SPECIAL_MODULE, member, null,
                    () -> List.of(ModuleBlocks.getDefaultSpecialModulePreviewBlock(type)),
                    false, "role." + MIB.ID + ".special_module"));
        }

        void air(int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            if (pos.equals(BlockPos.ZERO)) return;
            cells.put(pos, new StructureCell(
                    pos, StructureSlotRole.REQUIRED_AIR, null, null,
                    List::of, true, "role." + MIB.ID + ".required_air"));
        }

        StructureVariant build(
                String variantId,
                int version,
                int sizeTier,
                Function<TechTier, Map<String, Integer>> propertyResolver) {
            SpecialModuleSpec spec = (specialType != null && !specialPositions.isEmpty())
                    ? new SpecialModuleSpec(specialType, List.copyOf(specialPositions), minSpecialLevel)
                    : null;
            return new StructureVariant(
                    variantId,
                    version,
                    "variant." + MIB.ID + "." + variantId,
                    sizeTier,
                    cells,
                    corePos,
                    procPos,
                    spec,
                    MIBIndustrialCasings.casingOf(minTier),
                    propertyResolver);
        }
    }

    /**
     * Wraps a legacy v1 {@link BeyondShapeFactory.BuiltShape} into a version-1 {@link StructureVariant}
     * so old 0.1.x saves and v1 test structures continue forming cleanly in LEGACY_V1 state.
     */
    public static StructureVariant wrapLegacyV1(
            ResourceLocation machineId,
            TechTier minTier,
            BeyondShapeFactory.BuiltShape legacy) {
        Map<BlockPos, StructureCell> cells = new LinkedHashMap<>();
        cells.put(BlockPos.ZERO, new StructureCell(
                BlockPos.ZERO, StructureSlotRole.CONTROLLER, null, null,
                () -> {
                    Block b = BuiltInRegistries.BLOCK.get(machineId);
                    return b != null ? List.of(b) : List.of();
                }, false, "role." + MIB.ID + ".controller"));

        ShapeTemplate tmpl = legacy.template();
        SpecialModuleSpec smSpec = legacy.specialModuleSpec();
        for (Map.Entry<BlockPos, SimpleMember> entry : tmpl.simpleMembers.entrySet()) {
            BlockPos pos = entry.getKey();
            SimpleMember member = entry.getValue();
            HatchFlags flags = tmpl.hatchFlags.get(pos);
            StructureSlotRole role;
            if (pos.equals(legacy.parallelCorePos())) {
                role = StructureSlotRole.PARALLEL_CORE;
            } else if (pos.equals(legacy.processorPos())) {
                role = StructureSlotRole.PROCESSOR;
            } else if (smSpec != null && smSpec.templatePositions().contains(pos)) {
                role = StructureSlotRole.SPECIAL_MODULE;
            } else {
                role = StructureSlotRole.CASING;
            }
            cells.put(pos, new StructureCell(
                    pos, role, member, flags,
                    () -> List.of(member.getPreviewState().getBlock()),
                    false, "role." + MIB.ID + ".legacy_v1"));
        }

        return new StructureVariant(
                "legacy_v1",
                1,
                "variant." + MIB.ID + ".legacy_v1",
                1,
                cells,
                legacy.parallelCorePos(),
                legacy.processorPos(),
                smSpec,
                tmpl.hatchCasing,
                tier -> Map.of());
    }

    public static UnifiedMultiblockDefinition buildDefinition(
            ResourceLocation machineId,
            TechTier minTier,
            BeyondShapeFactory.Layout legacyLayout,
            @Nullable SpecialModuleType legacySpecialType,
            int legacySpecialLevel) {
        List<StructureVariant> variants = new ArrayList<>();
        String path = machineId.getPath();

        switch (path) {
            case "large_industrial_assembler" -> variants.add(buildLargeAssembler(machineId, minTier));
            case "large_industrial_macerator" -> variants.add(buildLargeMacerator(machineId, minTier));
            case "large_industrial_compressor" -> variants.add(buildLargeCompressor(machineId, minTier));
            case "large_industrial_cutting_machine" -> variants.add(buildLargeCuttingMachine(machineId, minTier));
            case "large_industrial_mixer" -> variants.add(buildLargeMixer(machineId, minTier));
            case "large_industrial_electrolyzer" -> variants.add(buildLargeElectrolyzer(machineId, minTier));
            case "large_industrial_centrifuge" -> variants.add(buildLargeCentrifuge(machineId, minTier));
            case "large_industrial_chemical_reactor" -> variants.add(buildLargeChemicalReactor(machineId, minTier));
            case "large_fluid_solidifier" -> variants.add(buildLargeFluidSolidifier(machineId, minTier));
            case "large_industrial_blast_furnace" -> variants.add(buildLargeBlastFurnace(machineId, minTier));
            case "large_vacuum_freezer" -> variants.add(buildLargeVacuumFreezer(machineId, minTier));
            case "large_distillation_tower" -> {
                // Default v2 variant first (size 1 = 5x5x5), plus taller variants (size 2..4 = 5x7/9/11x5)
                variants.add(buildLargeDistillationTower(machineId, minTier, 1));
                variants.add(buildLargeDistillationTower(machineId, minTier, 2));
                variants.add(buildLargeDistillationTower(machineId, minTier, 3));
                variants.add(buildLargeDistillationTower(machineId, minTier, 4));
            }
            case "industrial_assembly_line" -> {
                variants.add(buildIndustrialAssemblyLine(machineId, minTier, 1));
                variants.add(buildIndustrialAssemblyLine(machineId, minTier, 2));
                variants.add(buildIndustrialAssemblyLine(machineId, minTier, 3));
                variants.add(buildIndustrialAssemblyLine(machineId, minTier, 4));
            }
            case "precision_manufacturing_center" -> variants.add(buildPrecisionCenter(machineId, minTier));
            case "nano_manufacturing_center" -> variants.add(buildNanoCenter(machineId, minTier));
            case "plasma_processing_center" -> variants.add(buildPlasmaCenter(machineId, minTier));
            case "large_fusion_reactor" -> variants.add(buildLargeFusionReactor(machineId, minTier));
            case "quantum_manufacturing_center" -> variants.add(buildQuantumCenter(machineId, minTier));
            case "large_matter_replicator" -> variants.add(buildLargeMatterReplicator(machineId, minTier));
            case "spacetime_manufacturing_center" -> variants.add(buildSpacetimeCenter(machineId, minTier));
            case "large_industrial_sifter" -> variants.add(buildLargeSifter(machineId, minTier));
            case "large_industrial_ore_washer" -> variants.add(buildLargeOreWasher(machineId, minTier));
            case "large_industrial_flotation_cell" -> variants.add(buildLargeFlotationCell(machineId, minTier));
            case "large_industrial_filter_press" -> variants.add(buildLargeFilterPress(machineId, minTier));
            default -> throw new IllegalArgumentException("Unknown MIB machine id for v2 architecture: " + machineId);
        }

        // Always append legacy v1 variant for lossless 0.1.x world compatibility
        BeyondShapeFactory.BuiltShape legacy = BeyondShapeFactory.build(
                legacyLayout, minTier, legacySpecialType, legacySpecialLevel);
        variants.add(wrapLegacyV1(machineId, minTier, legacy));

        UnifiedMultiblockDefinition def = new UnifiedMultiblockDefinition(machineId, minTier, false, variants);
        UnifiedStructureRegistry.register(def);
        return def;
    }

    // ==================== 1. Large Industrial Assembler (5x4x5 Open Gantry Bay) ====================
    private static StructureVariant buildLargeAssembler(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: 5x5 base (casing rim + 3x3 precision conveyor bed)
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) == 2 || z == 0 || z == 4) {
                    g.casing(x, -1, z, true);
                } else {
                    g.frame(x, -1, z, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
                }
            }
        }
        // y = 0: controller (0,0,0), processor (0,0,4), corner frames, glass sides, hollow bay
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == 2) {
                    g.glass(x, 0, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: open gantry frame + side viewing glass + front/back header beam
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 1, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == 2) {
                    g.glass(x, 1, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                } else if (z == 0 || z == 4) {
                    g.frame(x, 1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                }
            }
        }
        // y = 2: open overhead cross-gantry (side rails + center robotic cross-bridge)
        for (int z = 0; z <= 4; z++) {
            g.frame(-2, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(2, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
        }
        for (int x = -1; x <= 1; x++) {
            g.casing(x, 2, 0, false);
            g.casing(x, 2, 4, false);
        }
        g.frame(-1, 2, 2, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
        g.core(0, 2, 2);
        g.frame(1, 2, 2, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);

        return g.build("v2_standard", 2, 1,
                tier -> Map.of("assembly_precision", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 2. Large Industrial Macerator (5x4x5 Stepped Hopper + Dual Gearboxes) ====================
    private static StructureVariant buildLargeMacerator(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: heavy discharge base
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, -1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else {
                    g.casing(x, -1, z, true);
                }
            }
        }
        // y = 0: exposed dual grinding gearboxes on sides, casing front/back, hollow crusher bay
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == 2) {
                    g.mech(x, 0, z, IndustrialArchBlocks.GRINDING_GEARBOX);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: stepped narrower crushing throat + upper side gearboxes
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) {
                    g.air(x, 1, z);
                } else if (x == 0 && (z == 1 || z == 3)) {
                    g.glass(x, 1, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                } else {
                    g.casing(x, 1, z, true);
                }
            }
        }
        g.mech(-2, 1, 2, IndustrialArchBlocks.GRINDING_GEARBOX);
        g.mech(2, 1, 2, IndustrialArchBlocks.GRINDING_GEARBOX);
        // y = 2: open feed hopper rim + parallel core on front lip
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) {
                    g.air(x, 2, z);
                } else if (x == 0 && z == 1) {
                    g.core(x, 2, z);
                } else {
                    g.frame(x, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                }
            }
        }
        return g.build("v2_standard", 2, 1,
                tier -> Map.of("grinding_tier", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 3. Large Industrial Compressor (5x5x5 4-Column Hydraulic Press) ====================
    private static StructureVariant buildLargeCompressor(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: anvil base
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (x == 0 && z == 2) {
                    g.mech(x, -1, z, IndustrialArchBlocks.HYDRAULIC_PRESS_CYLINDER);
                } else if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.frame(x, -1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else {
                    g.casing(x, -1, z, true);
                }
            }
        }
        // y = 0: 4 corner load columns, glass pressure sides, hollow press bay
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == 2) {
                    g.glass(x, 0, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: 4 corner pillars + panoramic glass viewport band
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 1, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else {
                    g.glass(x, 1, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                }
            }
        }
        // y = 2: upper structural crown + descending hydraulic press ram at center
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (x == 0 && z == 2) {
                    g.mech(x, 2, z, IndustrialArchBlocks.HYDRAULIC_PRESS_CYLINDER);
                } else if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 2, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else {
                    g.casing(x, 2, z, false);
                }
            }
        }
        // y = 3: stepped hydraulic cylinder dome (3x3)
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) {
                    g.core(x, 3, z);
                } else if (x == 0 || z == 2) {
                    g.mech(x, 3, z, IndustrialArchBlocks.HYDRAULIC_PRESS_CYLINDER);
                } else {
                    g.casing(x, 3, z, false);
                }
            }
        }
        return g.build("v2_standard", 2, 1,
                tier -> Map.of("pressure_tier", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 4. Large Industrial Cutting Machine (5x4x5 Saw Rail Table + Bridge Gantry) ====================
    private static StructureVariant buildLargeCuttingMachine(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: solid rail table
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.frame(x, -1, z, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
                } else {
                    g.casing(x, -1, z, true);
                }
            }
        }
        // y = 0: controller, processor, side splash shields, hollow cutting bed
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == 2) {
                    g.glass(x, 0, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: open saw bay with side gantry legs & splash windows
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                g.air(x, 1, z);
            }
        }
        g.frame(-2, 1, 2, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(2, 1, 2, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.glass(-2, 1, 1, IndustrialArchBlocks.INDUSTRIAL_GLASS);
        g.glass(-2, 1, 3, IndustrialArchBlocks.INDUSTRIAL_GLASS);
        g.glass(2, 1, 1, IndustrialArchBlocks.INDUSTRIAL_GLASS);
        g.glass(2, 1, 3, IndustrialArchBlocks.INDUSTRIAL_GLASS);
        g.casing(-1, 1, 4, false);
        g.casing(0, 1, 4, false);
        g.casing(1, 1, 4, false);
        // y = 2: signature transverse bridge-saw gantry across z = 2
        g.frame(-2, 2, 2, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(-1, 2, 2, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
        g.core(0, 2, 2);
        g.frame(1, 2, 2, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
        g.frame(2, 2, 2, IndustrialArchBlocks.STRUCTURAL_FRAME);

        return g.build("v2_standard", 2, 1,
                tier -> Map.of("cutting_precision", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 5. Large Industrial Mixer (5x5x5 Octagonal Glass Vat + Central Impeller) ====================
    private static StructureVariant buildLargeMixer(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // Chamfered 5x5 octagon: exclude 4 corners (|x|==2 && (z==0||z==4))
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) == 2 && (z == 0 || z == 4)) continue;
                if (x == 0 && z == 2) {
                    g.frame(x, -1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else {
                    g.casing(x, -1, z, true);
                }
            }
        }
        // y = 0: octagon casing skirt + central shaft
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) == 2 && (z == 0 || z == 4)) continue;
                if (x == 0 && z == 2) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1, 2: panoramic octagonal glass mixing vessel + impeller gearbox in center
        for (int y = 1; y <= 2; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = 0; z <= 4; z++) {
                    if (Math.abs(x) == 2 && (z == 0 || z == 4)) continue;
                    if (x == 0 && z == 2) {
                        if (y == 1) g.mech(x, y, z, IndustrialArchBlocks.GRINDING_GEARBOX);
                        else g.frame(x, y, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                    } else if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                        g.air(x, y, z);
                    } else if (x == 0 || z == 2) {
                        g.glass(x, y, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                    } else {
                        g.frame(x, y, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                    }
                }
            }
        }
        // y = 3: motor dome (3x3)
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) g.core(x, 3, z);
                else g.casing(x, 3, z, false);
            }
        }
        return g.build("v2_standard", 2, 1,
                tier -> Map.of("pressure_tier", scaledLevel(tier, minTier, 2)));
    }

    // ==================== 6. Large Industrial Electrolyzer (5x4x5 Twin Electrode Array + Glass Vat) ====================
    private static StructureVariant buildLargeElectrolyzer(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: insulated vat base
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                g.casing(x, -1, z, true);
            }
        }
        // y = 0: glass sides, twin electrode plates inside, open center channel
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) == 1 && z == 2) {
                    g.mech(x, 0, z, IndustrialArchBlocks.ELECTRODE_ARRAY);
                } else if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == 2) {
                    g.glass(x, 0, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: twin submerged electrode banks visible through reaction glass
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) == 1 && z >= 1 && z <= 3) {
                    g.mech(x, 1, z, IndustrialArchBlocks.ELECTRODE_ARRAY);
                } else if (x == 0 && z >= 1 && z <= 3) {
                    g.air(x, 1, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else {
                    g.glass(x, 1, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                }
            }
        }
        // y = 2: open overhead busbar rails & central parallel core bridge
        for (int z = 0; z <= 4; z++) {
            g.frame(-1, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(1, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
        }
        g.casing(-2, 2, 2, false);
        g.core(0, 2, 2);
        g.casing(2, 2, 2, false);

        return g.build("v2_standard", 2, 1,
                tier -> Map.of("electrode_tier", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 7. Large Industrial Centrifuge (5x5x5 Octagonal Drum + Central Rotor) ====================
    private static StructureVariant buildLargeCentrifuge(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: chamfered octagon base + lower bearing
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) == 2 && (z == 0 || z == 4)) continue;
                if (x == 0 && z == 2) g.mech(x, -1, z, IndustrialArchBlocks.CENTRIFUGE_ROTOR_CASING);
                else g.casing(x, -1, z, true);
            }
        }
        // y = 0: octagon casing ring + central rotor shaft
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) == 2 && (z == 0 || z == 4)) continue;
                if (x == 0 && z == 2) {
                    g.mech(x, 0, z, IndustrialArchBlocks.CENTRIFUGE_ROTOR_CASING);
                } else if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1, 2: octagon rotor drum housing (rotor ribs + 4 glass sight ports + spinning central shaft)
        for (int y = 1; y <= 2; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = 0; z <= 4; z++) {
                    if (Math.abs(x) == 2 && (z == 0 || z == 4)) continue;
                    if (x == 0 && z == 2) {
                        g.mech(x, y, z, IndustrialArchBlocks.CENTRIFUGE_ROTOR_CASING);
                    } else if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                        g.air(x, y, z);
                    } else if (x == 0 || z == 2) {
                        g.glass(x, y, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                    } else if (y == 1 && Math.abs(x) == 2 && (z == 1 || z == 3)) {
                        g.frame(x, y, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                    } else {
                        g.mech(x, y, z, IndustrialArchBlocks.CENTRIFUGE_ROTOR_CASING);
                    }
                }
            }
        }
        // y = 3: top bearing cap
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) g.core(x, 3, z);
                else g.casing(x, 3, z, false);
            }
        }
        return g.build("v2_standard", 2, 1,
                tier -> Map.of("rotor_tier", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 8. Large Industrial Chemical Reactor (5x6x5 External Buttresses + Recessed Autoclave) ====================
    private static StructureVariant buildLargeChemicalReactor(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: 5x5 piping base
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                g.casing(x, -1, z, true);
            }
        }
        // y = 0: manifold skirt + 4 external buttress bases
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1, 2, 3: 4 freestanding corner buttress pillars + recessed 3x3 pressurized glass autoclave
        for (int y = 1; y <= 3; y++) {
            g.frame(-2, y, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(2, y, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(-2, y, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(2, y, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);

            for (int x = -1; x <= 1; x++) {
                for (int z = 1; z <= 3; z++) {
                    if (x == 0 && z == 2) {
                        g.air(x, y, z);
                    } else if (y == 2) {
                        if (x == 0 || z == 2) g.mech(x, y, z, IndustrialArchBlocks.HYDRAULIC_PRESS_CYLINDER);
                        else g.frame(x, y, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                    } else {
                        g.glass(x, y, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                    }
                }
            }
        }
        // y = 4: top condenser dome + diagonal ties to corner buttresses
        g.frame(-2, 4, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(2, 4, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(-2, 4, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(2, 4, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) g.core(x, 4, z);
                else g.casing(x, 4, z, false);
            }
        }
        return g.build("v2_standard", 2, 1,
                tier -> Map.of("pressure_tier", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 9. Large Fluid Solidifier (5x4x5 Stepped Casting Deck + Cooling Hood) ====================
    private static StructureVariant buildLargeFluidSolidifier(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: casting deck
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.frame(x, -1, z, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
                } else {
                    g.casing(x, -1, z, true);
                }
            }
        }
        // y = 0: open casting bay with side glass viewports
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == 2) {
                    g.glass(x, 0, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: stepped 3x3 cooling hood + corner frame struts
        g.frame(-2, 1, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(2, 1, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(-2, 1, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(2, 1, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) g.air(x, 1, z);
                else if (x == 0 || z == 2) g.glass(x, 1, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                else g.frame(x, 1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
            }
        }
        // y = 2: top chill manifold
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) g.core(x, 2, z);
                else g.casing(x, 2, z, false);
            }
        }
        return g.build("v2_standard", 2, 1,
                tier -> Map.of("cooling_level", scaledLevel(tier, minTier, 2)));
    }

    // ==================== 10. Large Industrial Blast Furnace (5x6x5 Hearth + Dual Coil Rings + Chimney) ====================
    private static StructureVariant buildLargeBlastFurnace(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: heavy refractory hearth
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                g.casing(x, -1, z, true);
            }
        }
        // y = 0: hearth wall + corner buttresses
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1, 2: dual heating coil rings (16 coils!) flanked by 4 freestanding corner frames
        for (int y = 1; y <= 2; y++) {
            g.frame(-2, y, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(2, y, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(-2, y, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(2, y, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
            for (int x = -1; x <= 1; x++) {
                for (int z = 1; z <= 3; z++) {
                    if (x == 0 && z == 2) g.air(x, y, z);
                    else g.special(x, y, z, SpecialModuleType.HEATING_COIL, 1800);
                }
            }
        }
        // y = 3: upper furnace collar + corner column caps
        g.frame(-2, 3, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(2, 3, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(-2, 3, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(2, 3, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) g.air(x, 3, z);
                else g.casing(x, 3, z, true);
            }
        }
        // y = 4: cross-shaped chimney exhaust crown + parallel core
        g.casing(0, 4, 1, false);
        g.casing(0, 4, 3, false);
        g.casing(-1, 4, 2, false);
        g.casing(1, 4, 2, false);
        g.core(0, 4, 2);

        return g.build("v2_standard", 2, 1, tier -> Map.of());
    }

    // ==================== 11. Large Vacuum Freezer (5x5x5 Cryo Deck + Cooling Ring + Glass Vacuum Chamber) ====================
    private static StructureVariant buildLargeVacuumFreezer(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: insulated base
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                g.casing(x, -1, z, true);
            }
        }
        // y = 0: lower manifold wall
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: cryogenic cooling module ring (8 blocks) + 4 outer frame columns
        g.frame(-2, 1, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(2, 1, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(-2, 1, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(2, 1, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) g.air(x, 1, z);
                else g.special(x, 1, z, SpecialModuleType.COOLING_MODULE, 1);
            }
        }
        // y = 2: transparent high-vacuum glass chamber + corner columns
        g.frame(-2, 2, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(2, 2, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(-2, 2, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(2, 2, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) g.air(x, 2, z);
                else if (x == 0 || z == 2) g.glass(x, 2, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                else g.frame(x, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
            }
        }
        // y = 3: top refrigerant header
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) g.core(x, 3, z);
                else g.casing(x, 3, z, false);
            }
        }
        return g.build("v2_standard", 2, 1,
                tier -> Map.of("vacuum_tier", scaledLevel(tier, minTier, 2)));
    }

    // ==================== 12. Large Distillation Tower (Variable Height 5x(5/7/9/11)x5) ====================
    private static StructureVariant buildLargeDistillationTower(ResourceLocation id, TechTier minTier, int sizeTier) {
        int totalHeight = 3 + sizeTier * 2; // 5, 7, 9, 11
        int topY = totalHeight - 2;         // 3, 5, 7, 9
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: chamfered 5x5 base
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) == 2 && (z == 0 || z == 4)) continue;
                g.casing(x, -1, z, true);
            }
        }
        // y = 0: chamfered 5x5 reboiler base
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) == 2 && (z == 0 || z == 4)) continue;
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) g.air(x, 0, z);
                else if (x == 0 && z == 4) g.processor(x, 0, z);
                else if (!(x == 0 && z == 0)) g.casing(x, 0, z, true);
            }
        }
        // y = 1 .. topY - 1: alternating glass liquid sight bands & hatchable tray flanges + external ribs
        for (int y = 1; y < topY; y++) {
            boolean sightBand = (y % 2 == 1);
            for (int x = -1; x <= 1; x++) {
                for (int z = 1; z <= 3; z++) {
                    if (x == 0 && z == 2) {
                        g.air(x, y, z);
                    } else if (sightBand) {
                        if (x == 0 || z == 2) g.glass(x, y, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                        else g.frame(x, y, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                    } else {
                        g.casing(x, y, z, true);
                    }
                }
            }
            if (!sightBand) {
                // External tray support ribs
                g.frame(0, y, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
                g.frame(0, y, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
                g.frame(-2, y, 2, IndustrialArchBlocks.STRUCTURAL_FRAME);
                g.frame(2, y, 2, IndustrialArchBlocks.STRUCTURAL_FRAME);
            }
        }
        // y = topY: condenser dome
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) {
                if (x == 0 && z == 2) g.core(x, topY, z);
                else g.casing(x, topY, z, true);
            }
        }
        return g.build("v2_h" + totalHeight, 2, sizeTier,
                tier -> Map.of("tower_height", sizeTier));
    }

    // ==================== 13. Industrial Assembly Line (Variable Length (5/7/9/11)x4x5) ====================
    private static StructureVariant buildIndustrialAssemblyLine(ResourceLocation id, TechTier minTier, int sizeTier) {
        int halfW = 1 + sizeTier; // 2, 3, 4, 5 -> widths 5, 7, 9, 11
        int width = halfW * 2 + 1;
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: continuous conveyor track + hatchable outer casing edges
        for (int x = -halfW; x <= halfW; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) < halfW && z >= 1 && z <= 3) {
                    g.frame(x, -1, z, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
                } else {
                    g.casing(x, -1, z, true);
                }
            }
        }
        // y = 0: controller (0,0,0), processor (0,0,4), alternating casings/glass along line, hollow tunnel
        for (int x = -halfW; x <= halfW; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) < halfW && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (x == 0 && z == 0) {
                    // controller
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (Math.abs(x) == halfW && (z == 1 || z == 3)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == halfW && z == 2) {
                    g.glass(x, 0, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                } else if ((z == 0 || z == 4) && Math.abs(x) < halfW && Math.abs(x) % 2 == 1) {
                    g.glass(x, 0, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                } else {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: panoramic glass assembly corridor + structural gantry ribs
        for (int x = -halfW; x <= halfW; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) < halfW && z >= 1 && z <= 3) {
                    g.air(x, 1, z);
                } else if (Math.abs(x) == halfW && z >= 1 && z <= 3) {
                    g.glass(x, 1, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                } else if ((z == 0 || z == 4) && (Math.abs(x) == halfW || Math.abs(x) % 2 == 0)) {
                    g.frame(x, 1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (z == 0 || z == 4) {
                    g.glass(x, 1, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                }
            }
        }
        // y = 2: open overhead robotic gantry rails + transverse bridge arches at even x
        for (int x = -halfW; x <= halfW; x++) {
            g.frame(x, 2, 1, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(x, 2, 3, IndustrialArchBlocks.STRUCTURAL_FRAME);
            if (Math.abs(x) == halfW || Math.abs(x) % 2 == 0) {
                g.casing(x, 2, 0, false);
                g.casing(x, 2, 4, false);
                if (x == 0) g.core(0, 2, 2);
                else g.frame(x, 2, 2, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
            }
        }
        return g.build("v2_len" + width, 2, sizeTier,
                tier -> Map.of(
                        "assembly_stations", sizeTier,
                        "assembly_precision", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 14. Precision Manufacturing Center (7x5x7 Cleanroom Hall + Lithography Dome) ====================
    private static StructureVariant buildPrecisionCenter(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: chamfered 7x7 base
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                if (Math.abs(x) == 3 && (z == 0 || z == 6)) continue;
                if (Math.abs(x) <= 2 && z >= 1 && z <= 5) {
                    g.frame(x, -1, z, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
                } else {
                    g.casing(x, -1, z, true);
                }
            }
        }
        // y = 0: cleanroom lower walls + central wafer lithography stage
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                if (Math.abs(x) == 3 && (z == 0 || z == 6)) continue;
                if (x == 0 && z == 3) {
                    g.frame(x, 0, z, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
                } else if (Math.abs(x) <= 2 && z >= 1 && z <= 5) {
                    g.air(x, 0, z);
                } else if (x == 0 && z == 6) {
                    g.processor(x, 0, z);
                } else if (x == 0 && z == 0) {
                    // controller
                } else if ((Math.abs(x) == 3 && (z == 1 || z == 5)) || (Math.abs(x) == 2 && (z == 0 || z == 6))) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: full panoramic cleanroom viewing gallery
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                if (Math.abs(x) == 3 && (z == 0 || z == 6)) continue;
                if (Math.abs(x) <= 2 && z >= 1 && z <= 5) {
                    g.air(x, 1, z);
                } else if ((Math.abs(x) == 3 && (z == 1 || z == 5)) || (Math.abs(x) == 2 && (z == 0 || z == 6))) {
                    g.frame(x, 1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else {
                    g.glass(x, 1, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                }
            }
        }
        // y = 2: Cleanroom HEPA filter ring (inner 5x5 perimeter = 16 filter blocks!) + outer frame cornice
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                if (Math.abs(x) == 3 && (z == 0 || z == 6)) continue;
                if (Math.abs(x) <= 1 && z >= 2 && z <= 4) {
                    g.air(x, 2, z);
                } else if (Math.abs(x) <= 2 && z >= 1 && z <= 5) {
                    g.special(x, 2, z, SpecialModuleType.CLEANROOM_FILTER, 1);
                } else {
                    g.frame(x, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                }
            }
        }
        // y = 3: stepped lithography optic dome (3x3)
        for (int x = -1; x <= 1; x++) {
            for (int z = 2; z <= 4; z++) {
                if (x == 0 && z == 3) g.core(x, 3, z);
                else g.casing(x, 3, z, false);
            }
        }
        return g.build("v2_standard", 2, 1,
                tier -> Map.of("assembly_precision", Math.max(2, scaledLevel(tier, minTier, 3))));
    }

    // ==================== 15. Nano Manufacturing Center (7x6x7 Octagonal Vacuum Molecular Chamber) ====================
    private static StructureVariant buildNanoCenter(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // Chamfered 7x7 octagon: |x| + |z - 3| <= 5
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                if (Math.abs(x) + Math.abs(z - 3) > 5) continue;
                g.casing(x, -1, z, true);
            }
        }
        // y = 0: octagon manifold wall + central molecular injector column
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                int dist = Math.abs(x) + Math.abs(z - 3);
                if (dist > 5) continue;
                boolean border = (Math.abs(x) == 3 || z == 0 || z == 6 || dist == 5);
                if (x == 0 && z == 3) {
                    g.mech(x, 0, z, IndustrialArchBlocks.VACUUM_CHAMBER_MODULE);
                } else if (!border) {
                    g.air(x, 0, z);
                } else if (x == 0 && z == 6) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1, 2, 3: dual vacuum chamber rings (y=1,3) sandwiching panoramic reaction glass band (y=2)
        for (int y = 1; y <= 3; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = 0; z <= 6; z++) {
                    int dist = Math.abs(x) + Math.abs(z - 3);
                    if (dist > 5) continue;
                    boolean border = (Math.abs(x) == 3 || z == 0 || z == 6 || dist == 5);
                    if (x == 0 && z == 3) {
                        g.mech(x, y, z, IndustrialArchBlocks.VACUUM_CHAMBER_MODULE);
                    } else if (!border) {
                        g.air(x, y, z);
                    } else if (dist == 5) {
                        g.frame(x, y, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                    } else if (y == 2) {
                        g.glass(x, y, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                    } else {
                        g.mech(x, y, z, IndustrialArchBlocks.VACUUM_CHAMBER_MODULE);
                    }
                }
            }
        }
        // y = 4: stepped vacuum dome (3x3)
        for (int x = -1; x <= 1; x++) {
            for (int z = 2; z <= 4; z++) {
                if (x == 0 && z == 3) g.core(x, 4, z);
                else g.casing(x, 4, z, false);
            }
        }
        return g.build("v2_standard", 2, 1,
                tier -> Map.of("vacuum_tier", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 16. Plasma Processing Center (7x6x7 Dual 5400K Coils + Magnetic Arc Pillars) ====================
    private static StructureVariant buildPlasmaCenter(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: chamfered octagon base
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                if (Math.abs(x) + Math.abs(z - 3) > 5) continue;
                g.casing(x, -1, z, true);
            }
        }
        // y = 0: octagon lower ring
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                int dist = Math.abs(x) + Math.abs(z - 3);
                if (dist > 5) continue;
                boolean border = (Math.abs(x) == 3 || z == 0 || z == 6 || dist == 5);
                if (!border) {
                    g.air(x, 0, z);
                } else if (x == 0 && z == 6) {
                    g.processor(x, 0, z);
                } else if (x == 0 && z == 0) {
                    // controller
                } else if (dist == 5) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1, 2, 3: 4 external cardinal magnetic confinement pillars + inner dual 5400K coils + mid glass ring
        for (int y = 1; y <= 3; y++) {
            g.mech(0, y, 0, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);
            g.mech(0, y, 6, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);
            g.mech(-3, y, 3, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);
            g.mech(3, y, 3, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);

            for (int x = -1; x <= 1; x++) {
                for (int z = 2; z <= 4; z++) {
                    if (x == 0 && z == 3) {
                        g.air(x, y, z);
                    } else if (y == 2) {
                        g.glass(x, y, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                    } else {
                        g.special(x, y, z, SpecialModuleType.HEATING_COIL, 5400);
                    }
                }
            }
        }
        // y = 4: plasma crown
        for (int x = -1; x <= 1; x++) {
            for (int z = 2; z <= 4; z++) {
                if (x == 0 && z == 3) g.core(x, 4, z);
                else if (x == 0 || z == 3) g.mech(x, 4, z, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);
                else g.casing(x, 4, z, false);
            }
        }
        return g.build("v2_standard", 2, 1,
                tier -> Map.of("magnetic_confinement", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 17. Large Fusion Reactor (11x5x11 Hollow Tokamak Torus!) ====================
    private static StructureVariant buildLargeFusionReactor(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // Torus centered at (0, 1, 5), x in [-5,5], z in [0,10], y in [-1,3]
        for (int x = -5; x <= 5; x++) {
            for (int z = 0; z <= 10; z++) {
                int dx = x;
                int dz = z - 5;
                double r = Math.hypot(dx, dz);

                // y = -1: lower torus base ring (3.1 <= r <= 5.05) with 4 diagonal structural load cradles
                if (r >= 3.1 && r <= 5.05) {
                    if (Math.abs(dx) == 3 && Math.abs(dz) == 3) {
                        g.frame(x, -1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                    } else {
                        g.casing(x, -1, z, true);
                    }
                }

                // y = 0: outer torus wall + inner cryogenic cooling ring + hollow plasma channel
                if (x == 0 && z == 0) {
                    // controller at front outer torus rim
                } else if (x == 0 && z == 10) {
                    g.processor(x, 0, z);
                } else if (r >= 4.25 && r <= 5.25) {
                    g.casing(x, 0, z, true);
                } else if (r >= 2.45 && r <= 3.25) {
                    g.special(x, 0, z, SpecialModuleType.COOLING_MODULE, 2);
                } else if (r > 3.25 && r < 4.25) {
                    g.air(x, 0, z);
                }

                // y = 1: mid-plane Tokamak viewport glass + toroidal magnetic confinement coils + hollow plasma ring
                if (r >= 4.25 && r <= 5.25) {
                    boolean coilRib = (dx == 0 || dz == 0 || Math.abs(Math.abs(dx) - Math.abs(dz)) <= 1);
                    if (coilRib) g.mech(x, 1, z, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);
                    else g.glass(x, 1, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                } else if (r >= 2.45 && r <= 3.25) {
                    g.mech(x, 1, z, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);
                } else if (r > 3.25 && r < 4.25) {
                    g.air(x, 1, z);
                }

                // y = 2: upper torus crown ring (3.1 <= r <= 5.05)
                if (x == 0 && z == 1) {
                    g.core(x, 2, z);
                } else if (r >= 3.1 && r <= 5.05) {
                    boolean cardinalFin = (dx == 0 || dz == 0);
                    if (cardinalFin && r >= 4.0) g.mech(x, 2, z, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);
                    else g.casing(x, 2, z, true);
                }
            }
        }
        // y = 3: 4 iconic cardinal toroidal stabilizer fins on top of the torus
        g.mech(0, 3, 1, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);
        g.mech(0, 3, 9, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);
        g.mech(-4, 3, 5, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);
        g.mech(4, 3, 5, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);

        return g.build("v2_tokamak", 2, 1,
                tier -> Map.of("magnetic_confinement", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 18. Quantum Manufacturing Center (7x7x7 Stepped Matrix + Floating Core + 4 Pylons) ====================
    private static StructureVariant buildQuantumCenter(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: chamfered base + inner 3x3 quantum matrix pad
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                if (Math.abs(x) + Math.abs(z - 3) > 5) continue;
                if (Math.abs(x) <= 1 && z >= 2 && z <= 4) {
                    g.mech(x, -1, z, IndustrialArchBlocks.QUANTUM_COMPUTE_MATRIX);
                } else {
                    g.casing(x, -1, z, true);
                }
            }
        }
        // y = 0: base perimeter + 4 towering corner energy pylons
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                int dist = Math.abs(x) + Math.abs(z - 3);
                if (dist > 5) continue;
                boolean border = (Math.abs(x) == 3 || z == 0 || z == 6 || dist == 5);
                if (!border) g.air(x, 0, z);
                else if (x == 0 && z == 6) g.processor(x, 0, z);
                else if (x == 0 && z == 0) { /* controller */ }
                else if (dist == 5) g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                else g.casing(x, 0, z, true);
            }
        }
        // 4 outer corner energy pylons (y = 1..4) at (+/-3, y, 1) and (+/-3, y, 5) — wait use symmetric (0,y,0),(0,y,6),(+/-3,y,3)
        for (int y = 1; y <= 4; y++) {
            if (y == 4) {
                g.mech(0, y, 0, IndustrialArchBlocks.QUANTUM_COMPUTE_MATRIX);
                g.mech(0, y, 6, IndustrialArchBlocks.QUANTUM_COMPUTE_MATRIX);
                g.mech(-3, y, 3, IndustrialArchBlocks.QUANTUM_COMPUTE_MATRIX);
                g.mech(3, y, 3, IndustrialArchBlocks.QUANTUM_COMPUTE_MATRIX);
            } else {
                g.frame(0, y, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
                g.frame(0, y, 6, IndustrialArchBlocks.STRUCTURAL_FRAME);
                g.frame(-3, y, 3, IndustrialArchBlocks.STRUCTURAL_FRAME);
                g.frame(3, y, 3, IndustrialArchBlocks.STRUCTURAL_FRAME);
            }
        }
        // Central suspended glass & quantum compute core (y = 1..3, x in [-1,1], z in [2,4])
        for (int y = 1; y <= 3; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = 2; z <= 4; z++) {
                    if (x == 0 && z == 3) g.air(x, y, z);
                    else if (y == 2) g.glass(x, y, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                    else g.mech(x, y, z, IndustrialArchBlocks.QUANTUM_COMPUTE_MATRIX);
                }
            }
        }
        // y = 4: 4 energy bridge conduits linking pylons to apex
        g.frame(0, 4, 1, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(0, 4, 5, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(-2, 4, 3, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(2, 4, 3, IndustrialArchBlocks.STRUCTURAL_FRAME);
        // y = 5: apex quantum crown
        g.casing(0, 5, 2, false);
        g.casing(0, 5, 4, false);
        g.casing(-1, 5, 3, false);
        g.casing(1, 5, 3, false);
        g.core(0, 5, 3);

        return g.build("v2_standard", 2, 1,
                tier -> Map.of("quantum_compute_tier", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 19. Large Matter Replicator (7x6x7 Dual UU Rings + Glass Reconstruction Chamber) ====================
    private static StructureVariant buildLargeMatterReplicator(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: chamfered octagon base + central UU emitter pad
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                if (Math.abs(x) + Math.abs(z - 3) > 5) continue;
                if (x == 0 && z == 3) g.mech(x, -1, z, IndustrialArchBlocks.QUANTUM_COMPUTE_MATRIX);
                else g.casing(x, -1, z, true);
            }
        }
        // y = 0: octagon manifold ring
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 6; z++) {
                int dist = Math.abs(x) + Math.abs(z - 3);
                if (dist > 5) continue;
                boolean border = (Math.abs(x) == 3 || z == 0 || z == 6 || dist == 5);
                if (!border) g.air(x, 0, z);
                else if (x == 0 && z == 6) g.processor(x, 0, z);
                else if (x == 0 && z == 0) { /* controller */ }
                else if (dist == 5) g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                else g.casing(x, 0, z, true);
            }
        }
        // y = 1, 3: dual 5x5 chamfered UU confinement rings + 4 outer stabilizer towers
        for (int y : new int[]{1, 3}) {
            g.frame(0, y, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(0, y, 6, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(-3, y, 3, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(3, y, 3, IndustrialArchBlocks.STRUCTURAL_FRAME);
            for (int x = -2; x <= 2; x++) {
                for (int z = 1; z <= 5; z++) {
                    if (Math.abs(x) == 2 && (z == 1 || z == 5)) continue;
                    boolean ring = (Math.abs(x) == 2 || z == 1 || z == 5);
                    if (ring) {
                        if (x == 0 || z == 3) g.mech(x, y, z, IndustrialArchBlocks.QUANTUM_COMPUTE_MATRIX);
                        else g.frame(x, y, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                    } else {
                        g.air(x, y, z);
                    }
                }
            }
        }
        // y = 2: transparent central matter reconstruction chamber + 4 outer stabilizer towers
        g.frame(0, 2, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(0, 2, 6, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(-3, 2, 3, IndustrialArchBlocks.STRUCTURAL_FRAME);
        g.frame(3, 2, 3, IndustrialArchBlocks.STRUCTURAL_FRAME);
        for (int x = -1; x <= 1; x++) {
            for (int z = 2; z <= 4; z++) {
                if (x == 0 && z == 3) g.air(x, 2, z);
                else g.glass(x, 2, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
            }
        }
        // y = 4: apex emitter cap
        for (int x = -1; x <= 1; x++) {
            for (int z = 2; z <= 4; z++) {
                if (x == 0 && z == 3) g.core(x, 4, z);
                else g.casing(x, 4, z, false);
            }
        }
        return g.build("v2_standard", 2, 1,
                tier -> Map.of("quantum_compute_tier", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 20. Spacetime Manufacturing Center (11x9x11 3-Ring Armillary + Suspended Anchor Core!) ====================
    private static StructureVariant buildSpacetimeCenter(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // Center of 3 orthogonal rings: (0, 3, 5), x in [-5,5], y in [-1,7], z in [0,10]
        // y = -1: star-pedestal foundation (7x7 chamfered core + 4 cardinal docking bridges)
        for (int x = -3; x <= 3; x++) {
            for (int z = 2; z <= 8; z++) {
                if (Math.abs(x) + Math.abs(z - 5) <= 4) {
                    g.casing(x, -1, z, true);
                }
            }
        }
        for (int d = -1; d <= 1; d++) {
            g.casing(d, -1, 0, true);
            g.casing(d, -1, 1, true);
            g.casing(d, -1, 9, true);
            g.casing(d, -1, 10, true);
            g.casing(-5, -1, 5 + d, true);
            g.casing(-4, -1, 5 + d, true);
            g.casing(4, -1, 5 + d, true);
            g.casing(5, -1, 5 + d, true);
        }
        // y = 0: controller (0,0,0), processor (0,0,10), 4 cardinal hatch bays
        g.casing(-1, 0, 0, true);
        g.casing(1, 0, 0, true);
        g.casing(-1, 0, 10, true);
        g.processor(0, 0, 10);
        g.casing(1, 0, 10, true);
        for (int d = -1; d <= 1; d++) {
            g.casing(-5, 0, 5 + d, true);
            g.casing(5, 0, 5 + d, true);
        }

        // Ring 1: Horizontal Equatorial Ring (y = 3, radius ~4.5 in XZ)
        for (int x = -5; x <= 5; x++) {
            for (int z = 0; z <= 10; z++) {
                double r = Math.hypot(x, z - 5);
                if (r >= 4.2 && r <= 5.15) {
                    if ((x + z) % 2 == 0) g.mech(x, 3, z, IndustrialArchBlocks.MAGNETIC_CONFINEMENT_COIL);
                    else g.frame(x, 3, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                }
            }
        }
        // Ring 2: Vertical X-Y Meridian Ring (z = 5, radius ~4.2 in XY, y in [0..7])
        for (int x = -5; x <= 5; x++) {
            for (int y = 0; y <= 7; y++) {
                double r = Math.hypot(x, y - 3);
                if (r >= 3.85 && r <= 4.75) {
                    if (x == 0 && y == 7) continue; // zenith reserved for parallel core
                    if ((x + y) % 2 == 0) g.mech(x, y, 5, IndustrialArchBlocks.QUANTUM_COMPUTE_MATRIX);
                    else g.frame(x, y, 5, IndustrialArchBlocks.STRUCTURAL_FRAME);
                }
            }
        }
        // Ring 3: Vertical Z-Y Meridian Ring (x = 0, radius ~4.2 in ZY, y in [0..7])
        for (int z = 0; z <= 10; z++) {
            for (int y = 0; y <= 7; y++) {
                double r = Math.hypot(z - 5, y - 3);
                if (r >= 3.85 && r <= 4.75) {
                    if (z == 0 && y == 0) continue;  // controller
                    if (z == 10 && y == 0) continue; // processor
                    if (z == 5 && y == 7) continue;  // zenith core
                    if ((z + y) % 2 == 0) g.mech(0, y, z, IndustrialArchBlocks.QUANTUM_COMPUTE_MATRIX);
                    else g.frame(0, y, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                }
            }
        }
        // Zenith Parallel Core crowning the intersection of both vertical rings!
        g.core(0, 7, 5);

        // Suspended Dimensional Anchor Core (3x3x3 centered at (0, 3, 5))
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int manhattan = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                    int x = dx, y = 3 + dy, z = 5 + dz;
                    if (manhattan == 0) {
                        g.air(x, y, z); // singularity cavity
                    } else if (manhattan == 1) {
                        // 6 face centers = Dimensional Anchor Modules!
                        g.special(x, y, z, SpecialModuleType.DIMENSIONAL_ANCHOR, 1);
                    } else if (manhattan == 3) {
                        // 8 corners = Reaction Vessel Glass containment shell
                        g.glass(x, y, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                    }
                }
            }
        }

        return g.build("v2_armillary", 2, 1,
                tier -> Map.of(
                        "quantum_compute_tier", 3,
                        "magnetic_confinement", 3));
    }

    // ==================== 21. Large Industrial Sifter (5x4x5 Open Vibrating Screen Deck) ====================
    private static StructureVariant buildLargeSifter(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: 5x5 collection hopper base (casing rim + conveyor discharge bed)
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) == 2 || z == 0 || z == 4) {
                    g.casing(x, -1, z, true);
                } else {
                    g.frame(x, -1, z, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
                }
            }
        }
        // y = 0: controller (0,0,0), processor (0,0,4), vibrator gearboxes on sides, hollow lower screen
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 2 && z == 2) {
                    g.mech(x, 0, z, IndustrialArchBlocks.GRINDING_GEARBOX);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: inclined glass inspection walls + corner frames + open vibrating deck center
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 1, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == 2 || z == 0 || z == 4) {
                    g.glass(x, 1, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                }
            }
        }
        // y = 2: open top feed hopper frame + central parallel core bridge
        for (int x = -2; x <= 2; x++) {
            g.frame(x, 2, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(x, 2, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        }
        for (int z = 1; z <= 3; z++) {
            g.frame(-2, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(2, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
        }
        g.mech(-1, 2, 2, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
        g.core(0, 2, 2);
        g.mech(1, 2, 2, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);

        return g.build("v2_sifter_deck", 2, 1,
                tier -> Map.of("sifter_mesh_tier", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 22. Large Industrial Ore Washer (5x4x5 Stepped Hydro-Washing Trough) ====================
    private static StructureVariant buildLargeOreWasher(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: 5x5 waterproofed wash basin floor
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (x == 0 && z == 2) {
                    g.mech(x, -1, z, IndustrialArchBlocks.CENTRIFUGE_ROTOR_CASING);
                } else {
                    g.casing(x, -1, z, true);
                }
            }
        }
        // y = 0: controller (0,0,0), processor (0,0,4), glass splash trough walls, hollow wash chamber
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == 2) {
                    g.glass(x, 0, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: glass basin rim + side hydro-rotor agitators + open water spray zone
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 1 && z >= 1 && z <= 3) {
                    g.air(x, 1, z);
                } else if (Math.abs(x) == 2 && z == 2) {
                    g.mech(x, 1, z, IndustrialArchBlocks.CENTRIFUGE_ROTOR_CASING);
                } else if (Math.abs(x) == 2 && (z == 0 || z == 4)) {
                    g.frame(x, 1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == 2 || z == 0 || z == 4) {
                    g.glass(x, 1, z, IndustrialArchBlocks.INDUSTRIAL_GLASS);
                }
            }
        }
        // y = 2: overhead spray header manifold & parallel core
        for (int z = 0; z <= 4; z++) {
            g.frame(-2, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(2, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
        }
        g.casing(-1, 2, 2, false);
        g.core(0, 2, 2);
        g.casing(1, 2, 2, false);
        g.casing(0, 2, 0, false);
        g.casing(0, 2, 4, false);

        return g.build("v2_hydro_trough", 2, 1,
                tier -> Map.of("washing_tier", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 23. Large Industrial Flotation & Magnetic Cell (7x5x5 Dual-Tank Plant) ====================
    private static StructureVariant buildLargeFlotationCell(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: 7x5 heavy flotation foundation with dual aeration impeller centers at x = -2 and x = +2
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 4; z++) {
                if ((x == -2 || x == 2) && z == 2) {
                    g.mech(x, -1, z, IndustrialArchBlocks.CENTRIFUGE_ROTOR_CASING);
                } else if (Math.abs(x) == 3 || z == 0 || z == 4 || x == 0) {
                    g.casing(x, -1, z, true);
                } else {
                    g.frame(x, -1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                }
            }
        }
        // y = 0: controller (0,0,0), processor (0,0,4), twin hollow flotation tanks, glass sight walls
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 4; z++) {
                boolean inLeftTank = (x == -2 || x == -1) && z >= 1 && z <= 3;
                boolean inRightTank = (x == 1 || x == 2) && z >= 1 && z <= 3;
                if (inLeftTank || inRightTank) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 3 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == 3) {
                    g.glass(x, 0, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (x == 0 && z >= 1 && z <= 3) {
                    g.mech(x, 0, z, IndustrialArchBlocks.ELECTRODE_ARRAY);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: reaction vessel glass aeration windows + central magnetic divider wall
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 4; z++) {
                boolean inLeftTank = (x == -2 || x == -1) && z >= 1 && z <= 3;
                boolean inRightTank = (x == 1 || x == 2) && z >= 1 && z <= 3;
                if (inLeftTank || inRightTank) {
                    g.air(x, 1, z);
                } else if (Math.abs(x) == 3 && (z == 0 || z == 4)) {
                    g.frame(x, 1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (x == 0 && z == 2) {
                    g.mech(x, 1, z, IndustrialArchBlocks.ELECTRODE_ARRAY);
                } else if (Math.abs(x) == 3 || z == 0 || z == 4) {
                    g.glass(x, 1, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                }
            }
        }
        // y = 2: froth launder catwalk rim & dual overhead skimmer drive frames
        for (int x = -3; x <= 3; x++) {
            g.frame(x, 2, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(x, 2, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        }
        for (int z = 1; z <= 3; z++) {
            g.frame(-3, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(3, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
        }
        g.mech(-2, 2, 2, IndustrialArchBlocks.CENTRIFUGE_ROTOR_CASING);
        g.mech(2, 2, 2, IndustrialArchBlocks.CENTRIFUGE_ROTOR_CASING);
        // y = 3: elevated magnetic overhead bridge crowning the plant with Parallel Core
        for (int x = -2; x <= 2; x++) {
            if (x == 0) {
                g.core(0, 3, 2);
            } else {
                g.mech(x, 3, 2, IndustrialArchBlocks.ELECTRODE_ARRAY);
            }
        }

        return g.build("v2_flotation_plant", 2, 1,
                tier -> Map.of("flotation_tier", scaledLevel(tier, minTier, 3)));
    }

    // ==================== 24. Large Industrial Filter Press & Autoclave (7x5x5 Hydraulic Plate Rack) ====================
    private static StructureVariant buildLargeFilterPress(ResourceLocation id, TechTier minTier) {
        GridBuilder g = new GridBuilder(id, minTier);
        // y = -1: 7x5 heavy dewatering sump + central conveyor cake discharge chute
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 2 && z >= 1 && z <= 3) {
                    g.frame(x, -1, z, IndustrialArchBlocks.PRECISION_CONVEYOR_FRAME);
                } else {
                    g.casing(x, -1, z, true);
                }
            }
        }
        // y = 0: controller (0,0,0), processor (0,0,4), twin hydraulic press rams at x = +-3, z = 2
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 2 && z >= 1 && z <= 3) {
                    g.air(x, 0, z);
                } else if (Math.abs(x) == 3 && z == 2) {
                    g.mech(x, 0, z, IndustrialArchBlocks.HYDRAULIC_PRESS_CYLINDER);
                } else if (Math.abs(x) == 3 && (z == 0 || z == 4)) {
                    g.frame(x, 0, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (x == 0 && z == 4) {
                    g.processor(x, 0, z);
                } else if (!(x == 0 && z == 0)) {
                    g.casing(x, 0, z, true);
                }
            }
        }
        // y = 1: pressurized filter-plate rack visible through reaction vessel glass
        for (int x = -3; x <= 3; x++) {
            for (int z = 0; z <= 4; z++) {
                if (Math.abs(x) <= 2 && z >= 1 && z <= 3) {
                    if (z == 2 && (x == -1 || x == 1)) {
                        g.mech(x, 1, z, IndustrialArchBlocks.HYDRAULIC_PRESS_CYLINDER);
                    } else {
                        g.air(x, 1, z);
                    }
                } else if (Math.abs(x) == 3 && (z == 0 || z == 4)) {
                    g.frame(x, 1, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
                } else if (Math.abs(x) == 3 && z == 2) {
                    g.mech(x, 1, z, IndustrialArchBlocks.HYDRAULIC_PRESS_CYLINDER);
                } else if (Math.abs(x) == 3 || z == 0 || z == 4) {
                    g.glass(x, 1, z, IndustrialArchBlocks.REACTION_VESSEL_GLASS);
                }
            }
        }
        // y = 2: upper structural tie-beam rails
        for (int x = -3; x <= 3; x++) {
            g.frame(x, 2, 0, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(x, 2, 4, IndustrialArchBlocks.STRUCTURAL_FRAME);
        }
        for (int z = 1; z <= 3; z++) {
            g.frame(-3, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
            g.frame(3, 2, z, IndustrialArchBlocks.STRUCTURAL_FRAME);
        }
        // y = 3: overhead hydraulic compression manifold crowning the press + Parallel Core
        for (int x = -2; x <= 2; x++) {
            if (x == 0) {
                g.core(0, 3, 2);
            } else if (Math.abs(x) == 1) {
                g.mech(x, 3, 2, IndustrialArchBlocks.HYDRAULIC_PRESS_CYLINDER);
            } else {
                g.casing(x, 3, 2, false);
            }
        }

        return g.build("v2_filter_press", 2, 1,
                tier -> Map.of("filtration_pressure", scaledLevel(tier, minTier, 3)));
    }
}
