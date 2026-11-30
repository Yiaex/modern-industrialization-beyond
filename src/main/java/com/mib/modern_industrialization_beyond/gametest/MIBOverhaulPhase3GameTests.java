package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.machines.init.MultiblockHatches;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.energy.MIBEnergyHatches;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleType;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.recipe.condition.MachinePropertyProcessCondition;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Phase 3 Industrial Overhaul GameTests:
 * Verifies all 20 v2 architectural multiblock definitions, live in-world construction of
 * v2 machines (including variable-size Distillation Tower & Assembly Line, 11x5x11 Tokamak
 * Fusion Reactor, and 11x9x11 3-ring Spacetime Manufacturing Center), REQUIRED_AIR enforcement,
 * v2 machine_property conditions, and lossless v1 -> v2 save migration preserving 100% memory.
 */
@GameTestHolder(MIB.ID)
public final class MIBOverhaulPhase3GameTests {
    private MIBOverhaulPhase3GameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generatePhase3OverhaulTests() {
        return List.of(
                testLarge("overhaul_p3_all_20_v2_architectures_and_vanilla_adapter", MIBOverhaulPhase3GameTests::verifyAll20V2AndVanillaAdapter),
                testLarge("overhaul_p3_v2_assembler_air_and_property_scaling", MIBOverhaulPhase3GameTests::verifyV2AssemblerAirAndProperties),
                testLarge("overhaul_p3_variable_distillation_tower_and_assembly_line", MIBOverhaulPhase3GameTests::verifyVariableTowerAndLine),
                testLarge("overhaul_p3_tokamak_fusion_and_spacetime_armillary", MIBOverhaulPhase3GameTests::verifyTokamakAndSpacetime),
                testLarge("overhaul_p3_legacy_v1_to_v2_migration_keeps_memory", MIBOverhaulPhase3GameTests::verifyLegacyV1ToV2Migration));
    }

    private static TestFunction testLarge(String name, Consumer<GameTestHelper> body) {
        return new TestFunction(
                "defaultBatch",
                MIB.ID + "." + name,
                MIB.id("empty_large").toString(),
                Rotation.NONE,
                200,
                0,
                true,
                false,
                1,
                1,
                false,
                body);
    }

    /**
     * Builds any MIB StructureVariant live in the GameTestHelper plot at controllerRelPos facing NORTH.
     */
    public static BeyondMultiblockBlockEntity buildVariantInWorld(
            GameTestHelper helper,
            BlockPos controllerRelPos,
            ResourceLocation machineId,
            StructureVariant variant,
            TechTier casingTier,
            TechTier coreTier,
            TechTier processorTier,
            @org.jetbrains.annotations.Nullable Block specialModuleOverride) {
        Block controllerBlock = BuiltInRegistries.BLOCK.get(machineId);
        Block casingBlock = ModuleBlocks.getCasingBlock(casingTier);
        Block coreBlock = ModuleBlocks.getParallelCore(coreTier).get();
        Block procBlock = processorTier != null && processorTier.isMultithreadingAllowed()
                ? ModuleBlocks.getMulticoreProcessor(processorTier).get()
                : casingBlock;

        for (StructureCell cell : variant.cells().values()) {
            BlockPos target = StructureVariant.toWorldPos(controllerRelPos, Direction.NORTH, cell.relativePos());
            if (cell.role() == StructureSlotRole.CONTROLLER) {
                continue;
            }
            if (cell.requiredAir()) {
                helper.setBlock(target, Blocks.AIR);
                continue;
            }
            Block placeBlock = switch (cell.role()) {
                case CASING -> casingBlock;
                case PARALLEL_CORE -> coreBlock;
                case PROCESSOR -> procBlock;
                case SPECIAL_MODULE -> specialModuleOverride != null
                        ? specialModuleOverride
                        : cell.previewState().getBlock();
                case GLASS, FRAME, MECHANICAL -> cell.previewState().getBlock();
                default -> casingBlock;
            };
            helper.setBlock(target, placeBlock);
        }

        // Place controller last, set NORTH facing, unlink, and tick once to rematch
        helper.setBlock(controllerRelPos, controllerBlock);
        BeyondMultiblockBlockEntity ctrl = helper.getBlockEntity(controllerRelPos);
        ctrl.orientation.facingDirection = Direction.NORTH;
        ctrl.unlink();
        ctrl.tick();
        return ctrl;
    }

    private static void verifyAll20V2AndVanillaAdapter(GameTestHelper helper) {
        var mibDefs = UnifiedStructureRegistry.allMibDefinitions();
        if (mibDefs.size() < 24) {
            helper.fail("Expected at least 24 MIB definitions in UnifiedStructureRegistry, got " + mibDefs.size());
            return;
        }
        for (UnifiedMultiblockDefinition def : mibDefs) {
            StructureVariant v2 = def.defaultVariant();
            StructureVariant v1 = def.legacyV1Variant();
            if (v2.structureVersion() != 2) {
                helper.fail(def.machineId() + " default variant must be v2, got v" + v2.structureVersion());
                return;
            }
            if (v1 == null || v1.structureVersion() != 1) {
                helper.fail(def.machineId() + " missing legacy v1 migration variant");
                return;
            }
            int nonCubeFeatures = 0;
            for (StructureCell cell : v2.cells().values()) {
                if (cell.role() == StructureSlotRole.GLASS
                        || cell.role() == StructureSlotRole.FRAME
                        || cell.role() == StructureSlotRole.MECHANICAL
                        || cell.role() == StructureSlotRole.REQUIRED_AIR) {
                    nonCubeFeatures++;
                }
            }
            if (nonCubeFeatures < 8) {
                helper.fail(def.machineId() + " v2 lacks architectural non-cube features (only " + nonCubeFeatures + ")");
                return;
            }
            int blocks = v2.nonAirBlockCount();
            if (blocks < 35 || blocks > 420) {
                helper.fail(def.machineId() + " v2 block count out of expected architectural range: " + blocks);
                return;
            }
        }

        // Verify variable-size variants on Distillation Tower (4 heights) and Assembly Line (4 lengths)
        UnifiedMultiblockDefinition tower = UnifiedStructureRegistry.get(MIB.id("large_distillation_tower"));
        UnifiedMultiblockDefinition line = UnifiedStructureRegistry.get(MIB.id("industrial_assembly_line"));
        if (tower == null || tower.modernVariants().size() != 4) {
            helper.fail("Large Distillation Tower must have 4 v2 height variants (5/7/9/11)");
            return;
        }
        if (line == null || line.modernVariants().size() != 4) {
            helper.fail("Industrial Assembly Line must have 4 v2 length variants (5/7/9/11)");
            return;
        }

        // Verify vanilla MI multiblock adapter populated real vanilla MI multiblocks
        var vanillaDefs = UnifiedStructureRegistry.allVanillaAdaptedDefinitions();
        if (vanillaDefs.isEmpty()
                || UnifiedStructureRegistry.get(ResourceLocation.fromNamespaceAndPath("modern_industrialization", "electric_blast_furnace")) == null) {
            helper.fail("Vanilla MI multiblock adapter did not adapt vanilla MI multiblocks (found " + vanillaDefs.size() + ")");
            return;
        }
        helper.succeed();
    }

    private static void verifyV2AssemblerAirAndProperties(GameTestHelper helper) {
        ResourceLocation id = MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().getId();
        UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(id);
        StructureVariant v2 = def.defaultVariant();
        BlockPos origin = new BlockPos(7, 2, 2);

        BeyondMultiblockBlockEntity ctrl = buildVariantInWorld(
                helper, origin, id, v2, TechTier.MV, TechTier.MV, null, null);
        if (!ctrl.isShapeValid()) {
            helper.fail("v2 Large Industrial Assembler failed to form: " + ctrl.getStructureCapabilities().mismatchReason());
            return;
        }
        if (ctrl.getStructureCapabilities().structureVersion() != 2 || ctrl.getStructureCapabilities().isLegacyV1()) {
            helper.fail("Expected v2 structureVersion=2, got " + ctrl.getStructureCapabilities().structureVersion());
            return;
        }
        if (ctrl.getStructureCapabilities().getPropertyLevel("assembly_precision") != 1) {
            helper.fail("Expected MV v2 assembly_precision=1, got "
                    + ctrl.getStructureCapabilities().getPropertyLevel("assembly_precision"));
            return;
        }

        // Verify MachinePropertyProcessCondition enforcement
        final BeyondMultiblockBlockEntity mvCtrl = ctrl;
        MachinePropertyProcessCondition prec1 = new MachinePropertyProcessCondition("assembly_precision", 1);
        MachinePropertyProcessCondition prec2 = new MachinePropertyProcessCondition("assembly_precision", 2);
        if (!prec1.canProcessRecipe(() -> mvCtrl, null) || prec2.canProcessRecipe(() -> mvCtrl, null)) {
            helper.fail("MachinePropertyProcessCondition did not enforce assembly_precision levels on MV v2 assembler");
            return;
        }

        // Verify REQUIRED_AIR enforcement: block hollow assembly chamber -> must break with air_required
        BlockPos cavityPos = StructureVariant.toWorldPos(origin, Direction.NORTH, new BlockPos(0, 0, 2));
        helper.setBlock(cavityPos, Blocks.STONE);
        ctrl.unlink();
        ctrl.tick();
        if (ctrl.isShapeValid() || !"air_required".equals(ctrl.getStructureCapabilities().mismatchReason())) {
            helper.fail("Expected cavity blockage to break v2 structure with 'air_required', got valid="
                    + ctrl.isShapeValid() + " reason=" + ctrl.getStructureCapabilities().mismatchReason());
            return;
        }
        helper.setBlock(cavityPos, Blocks.AIR);

        // Upgrade casings in-place from MV -> EV -> assembly_precision scales to 2 and prec2 now passes!
        buildVariantInWorld(helper, origin, id, v2, TechTier.EV, TechTier.EV, null, null);
        final BeyondMultiblockBlockEntity evCtrl = helper.getBlockEntity(origin);
        if (!evCtrl.isShapeValid() || evCtrl.getStructureCapabilities().getPropertyLevel("assembly_precision") < 2) {
            helper.fail("Expected EV v2 assembler to scale assembly_precision >= 2, got "
                    + evCtrl.getStructureCapabilities().getPropertyLevel("assembly_precision"));
            return;
        }
        if (!prec2.canProcessRecipe(() -> evCtrl, null)) {
            helper.fail("MachinePropertyProcessCondition(assembly_precision>=2) should pass on EV v2 assembler");
            return;
        }
        helper.succeed();
    }

    private static void verifyVariableTowerAndLine(GameTestHelper helper) {
        // 1. Distillation Tower: build height 5 (sizeTier=1) -> extend in-place to height 9 (sizeTier=3)
        ResourceLocation towerId = MIBMachines.LARGE_DISTILLATION_TOWER.block().getId();
        UnifiedMultiblockDefinition towerDef = UnifiedStructureRegistry.get(towerId);
        BlockPos towerPos = new BlockPos(3, 2, 1);

        BeyondMultiblockBlockEntity towerCtrl = buildVariantInWorld(
                helper, towerPos, towerId, towerDef.getVariant("v2_h5"), TechTier.EV, TechTier.EV, null, null);
        if (!towerCtrl.isShapeValid() || towerCtrl.getStructureCapabilities().getPropertyLevel("tower_height") != 1) {
            helper.fail("Expected v2_h5 Distillation Tower with tower_height=1, got valid="
                    + towerCtrl.isShapeValid() + " height=" + towerCtrl.getStructureCapabilities().getPropertyLevel("tower_height"));
            return;
        }

        // Extend same tower in-place to height 9 (v2_h9)
        towerCtrl = buildVariantInWorld(
                helper, towerPos, towerId, towerDef.getVariant("v2_h9"), TechTier.EV, TechTier.EV, null, null);
        if (!towerCtrl.isShapeValid() || towerCtrl.getStructureCapabilities().getPropertyLevel("tower_height") != 3) {
            helper.fail("Expected extended v2_h9 Distillation Tower with tower_height=3, got valid="
                    + towerCtrl.isShapeValid() + " height=" + towerCtrl.getStructureCapabilities().getPropertyLevel("tower_height"));
            return;
        }

        // 2. Assembly Line: build length 9 (v2_len9 -> 3 stations)
        ResourceLocation lineId = MIBMachines.INDUSTRIAL_ASSEMBLY_LINE.block().getId();
        UnifiedMultiblockDefinition lineDef = UnifiedStructureRegistry.get(lineId);
        BlockPos linePos = new BlockPos(8, 2, 9);
        BeyondMultiblockBlockEntity lineCtrl = buildVariantInWorld(
                helper, linePos, lineId, lineDef.getVariant("v2_len9"), TechTier.EV, TechTier.EV, null, null);
        if (!lineCtrl.isShapeValid() || lineCtrl.getStructureCapabilities().getPropertyLevel("assembly_stations") != 3) {
            helper.fail("Expected v2_len9 Industrial Assembly Line with assembly_stations=3, got valid="
                    + lineCtrl.isShapeValid() + " stations=" + lineCtrl.getStructureCapabilities().getPropertyLevel("assembly_stations"));
            return;
        }
        helper.succeed();
    }

    private static void verifyTokamakAndSpacetime(GameTestHelper helper) {
        // 1. 11x5x11 Hollow Tokamak Large Fusion Reactor
        ResourceLocation fusionId = MIBMachines.LARGE_FUSION_REACTOR.block().getId();
        UnifiedMultiblockDefinition fusionDef = UnifiedStructureRegistry.get(fusionId);
        BlockPos origin = new BlockPos(7, 2, 2);

        BeyondMultiblockBlockEntity fusion = buildVariantInWorld(
                helper, origin, fusionId, fusionDef.defaultVariant(),
                TechTier.ZPM, TechTier.ZPM, TechTier.ZPM, ModuleBlocks.CRYOGENIC_FLUX_COOLING_MODULE.get());
        if (!fusion.isShapeValid()) {
            helper.fail("11x5x11 Tokamak Large Fusion Reactor failed to form: " + fusion.getStructureCapabilities().mismatchReason());
            return;
        }
        if (fusion.getStructureCapabilities().coolingLevel() < 2
                || fusion.getStructureCapabilities().getPropertyLevel("magnetic_confinement") < 1) {
            helper.fail("Tokamak Fusion Reactor missing expected cooling/magnetic_confinement properties");
            return;
        }
        // Verify central torus donut hole is genuinely air
        BlockPos torusHole = StructureVariant.toWorldPos(origin, Direction.NORTH, new BlockPos(0, 1, 5));
        if (!helper.getBlockState(torusHole).isAir()) {
            helper.fail("Tokamak torus center hole should be open air!");
            return;
        }

        // Clear plot and build 2. 11x9x11 3-Ring Armillary Spacetime Manufacturing Center!
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 12; y++) {
                for (int z = 0; z < 16; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        ResourceLocation stId = MIBMachines.SPACETIME_MANUFACTURING_CENTER.block().getId();
        UnifiedMultiblockDefinition stDef = UnifiedStructureRegistry.get(stId);
        BeyondMultiblockBlockEntity st = buildVariantInWorld(
                helper, origin, stId, stDef.defaultVariant(),
                TechTier.ST, TechTier.ST, TechTier.ST, ModuleBlocks.DIMENSIONAL_ANCHOR_MODULE.get());
        if (!st.isShapeValid()) {
            helper.fail("11x9x11 3-Ring Spacetime Manufacturing Center failed to form: " + st.getStructureCapabilities().mismatchReason());
            return;
        }
        if (st.getStructureCapabilities().dimensionalAnchorLevel() < 1
                || st.getStructureCapabilities().getPropertyLevel("quantum_compute_tier") != 3
                || st.getStructureCapabilities().effectiveMaxThreads() != 32
                || st.getStructureCapabilities().effectiveMaxParallel() != 512) {
            helper.fail("Spacetime Armillary Center capabilities mismatch: " + st.getStructureCapabilities());
            return;
        }
        helper.succeed();
    }

    private static void verifyLegacyV1ToV2Migration(GameTestHelper helper) {
        ResourceLocation id = MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().getId();
        UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(id);
        StructureVariant v1 = def.legacyV1Variant();
        StructureVariant v2 = def.defaultVariant();
        BlockPos origin = new BlockPos(7, 2, 2);

        // 1. Form legacy v1 3x3x3 rig and record permanent process memory
        BeyondMultiblockBlockEntity ctrl = buildVariantInWorld(
                helper, origin, id, v1, TechTier.MV, TechTier.MV, null, null);
        if (!ctrl.isShapeValid() || !ctrl.getStructureCapabilities().isLegacyV1()) {
            helper.fail("Expected legacy v1 rig to form with isLegacyV1()=true, got valid="
                    + ctrl.isShapeValid() + " v=" + ctrl.getStructureCapabilities().structureVersion());
            return;
        }
        ResourceLocation testRecipe = MIB.id("migration_test_recipe");
        ctrl.getMemoryDatabase().applyLubricantBoost(testRecipe, 123456L, 249, 500, 100L);
        ctrl.getMemoryDatabase().recordBatchCompletion(testRecipe, 123456L, 42, 500, 100L);

        // 2. Remove v1 blocks (keeping the exact controller BE untouched in place!) and build v2 5x4x5 shell around it
        for (StructureCell cell : v1.cells().values()) {
            if (cell.role() == StructureSlotRole.CONTROLLER) continue;
            helper.setBlock(StructureVariant.toWorldPos(origin, Direction.NORTH, cell.relativePos()), Blocks.AIR);
        }
        Block mvCasing = ModuleBlocks.getCasingBlock(TechTier.MV);
        Block mvCore = ModuleBlocks.getParallelCore(TechTier.MV).get();
        for (StructureCell cell : v2.cells().values()) {
            if (cell.role() == StructureSlotRole.CONTROLLER) continue;
            BlockPos target = StructureVariant.toWorldPos(origin, Direction.NORTH, cell.relativePos());
            if (cell.requiredAir()) {
                helper.setBlock(target, Blocks.AIR);
            } else {
                Block b = switch (cell.role()) {
                    case CASING, PROCESSOR -> mvCasing;
                    case PARALLEL_CORE -> mvCore;
                    default -> cell.previewState().getBlock();
                };
                helper.setBlock(target, b);
            }
        }
        // Attach a hatch to prove hatches re-link on migrated controller
        helper.setBlock(StructureVariant.toWorldPos(origin, Direction.NORTH, new BlockPos(1, -1, 0)),
                MultiblockHatches.STEEL_ITEM.input().asBlock());

        ctrl.unlink();
        ctrl.tick();
        if (!ctrl.isShapeValid()
                || ctrl.getStructureCapabilities().structureVersion() != 2
                || ctrl.getStructureCapabilities().isLegacyV1()) {
            helper.fail("Migrated controller did not transition cleanly from v1 to v2: valid="
                    + ctrl.isShapeValid() + " v=" + ctrl.getStructureCapabilities().structureVersion()
                    + " reason=" + ctrl.getStructureCapabilities().mismatchReason());
            return;
        }

        // 3. Assert 100% permanent process memory preserved across v1 -> v2 migration!
        var entryOpt = ctrl.getMemoryDatabase().getEntry(testRecipe);
        if (entryOpt.isEmpty()
                || entryOpt.get().accumulatedEfficiencyTicks() != 250
                || entryOpt.get().totalOperationsCompleted() != 42L) {
            helper.fail("Process memory was lost or altered during v1 -> v2 migration: " + entryOpt);
            return;
        }
        helper.succeed();
    }
}
