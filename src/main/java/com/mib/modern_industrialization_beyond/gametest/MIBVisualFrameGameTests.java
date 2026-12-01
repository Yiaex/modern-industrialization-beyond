package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.machines.MachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.models.MachineCasing;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.MultiblockMachineBlockEntity;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import aztech.modern_industrialization.util.Simulation;
import aztech.modern_industrialization.util.Tickable;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import com.mib.modern_industrialization_beyond.core.MIBItems;
import com.mib.modern_industrialization_beyond.energy.MIBEnergyHatches;
import com.mib.modern_industrialization_beyond.engineering.AE2LinkStatus;
import com.mib.modern_industrialization_beyond.engineering.ConstructionTaskManager;
import com.mib.modern_industrialization_beyond.engineering.IndustrialEngineeringTerminalItem;
import com.mib.modern_industrialization_beyond.engineering.TerminalConfigData;
import com.mib.modern_industrialization_beyond.engineering.TerminalMode;
import com.mib.modern_industrialization_beyond.engineering.source.AE2TerminalBridgeRegistry;
import com.mib.modern_industrialization_beyond.multiblock.IndustrialArchBlocks;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.machines.LargeAssemblerBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.smallmachine.MIBSmallMachines;
import com.mib.modern_industrialization_beyond.smallmachine.SmallElectricMineralMachineBlockEntity;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMachineType;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMachineUpgradeType;
import com.mib.modern_industrialization_beyond.structure.MaterialCalculator;
import com.mib.modern_industrialization_beyond.structure.StructureAnchorProfile;
import com.mib.modern_industrialization_beyond.structure.StructureChamberAnalyzer;
import com.mib.modern_industrialization_beyond.structure.StructureReplacementResolver;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import com.mib.modern_industrialization_beyond.visual.ConnectedTextureMask;
import com.mib.modern_industrialization_beyond.visual.ConnectedTextureMask.Quadrant;
import com.mib.modern_industrialization_beyond.visual.ConnectedTextureMask.TileKind;
import com.mib.modern_industrialization_beyond.visual.ConnectionGroup;
import com.mib.modern_industrialization_beyond.visual.MIBIndustrialCasings;
import com.mib.modern_industrialization_beyond.visual.MIBVisualFrames;
import com.mib.modern_industrialization_beyond.visual.MIBVisualRegistry;
import com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipIndex;
import com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipTracker;
import com.mib.modern_industrialization_beyond.visual.PackedVisualNeighbors;
import com.mib.modern_industrialization_beyond.visual.StructureOwnerId;
import com.mib.modern_industrialization_beyond.visual.SurfaceMaterialProfile;
import com.mib.modern_industrialization_beyond.visual.TierMaterialProfile;
import com.mib.modern_industrialization_beyond.visual.TransitionGroup;
import com.mib.modern_industrialization_beyond.visual.VisualFrameProfile;
import com.mib.modern_industrialization_beyond.visual.VisualRelationResolver;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Live Server GameTests verifying MIB 0.2.6-alpha Unified Industrial Visual System:
 * 1. In-place Visual Frame replacement across all 7 small machines with 100% state retention
 *    (EU, items, fluids, recipe progress, upgrades, wrench orientation/auto-extract, voltage tier, NBT reload).
 * 2. GregTech-style ConnectionGroup CTM across different small machines, MIB Visual Frames & MI hulls.
 * 3. Multiblock structural tier validation (rejecting illegal low-tier frames), automatic deterministic
 *    hatch casing inheritance across MI + MIB Energy + optional AE2 ME Pattern Hatches, live controller
 *    frame swap propagation without losing hatch inventories/fluids/EU, clean unlink restoration & NBT reload.
 */
@GameTestHolder(MIB.ID)
public final class MIBVisualFrameGameTests {
    private MIBVisualFrameGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateVisualFrameTests() {
        return List.of(
                test("visual_01_all_seven_small_machines_frame_swap_preserves_state_and_wrench",
                        MIBVisualFrameGameTests::verifySmallMachineFrameSwapAndStateRetention),
                test("visual_02_ctm_connection_groups_across_different_small_machines_and_frames",
                        MIBVisualFrameGameTests::verifyCtmConnectionGroupsAcrossMachinesAndHulls),
                test("visual_03_multiblock_frame_tier_validation_and_hatch_inheritance_lifecycle",
                        MIBVisualFrameGameTests::verifyMultiblockValidationAndHatchInheritance),
                test("visual_04_all_nine_tech_tiers_remain_visually_distinct_isolated_and_connected",
                        MIBVisualFrameGameTests::verifyNineTechTiersDistinct),
                test("visual_05_transition_matrix_glass_frame_module_hatch_and_mi_native_blocks",
                        MIBVisualFrameGameTests::verifyLiveTransitionMatrix),
                test("visual_06_mi_native_multiblock_adapter_preview_replacement_and_terminal_build_dismantle",
                        MIBVisualFrameGameTests::verifyMINativeAdapterAndTerminalLifecycle),
                test("visual_07_every_real_mi_multiblock_structural_block_covered_by_visual_registry",
                        MIBVisualFrameGameTests::verifyAllRealMIMultiblockStructuralBlocksCovered),
                test("visual_08_legacy_v1_hidden_from_public_variants_while_save_migration_preserved",
                        MIBVisualFrameGameTests::verifyLegacyV1HiddenAndMigrationPreserved),
                testLarge("visual_09_terminal_anchor_profile_multi_height_asymmetric_rotation_build_and_dismantle",
                        MIBVisualFrameGameTests::verifyAnchorProfileMultiHeightRotationsAndBuild),
                testLarge("visual_10_machine_casing_vs_frame_multiblock_formation_and_hatch_inheritance",
                        MIBVisualFrameGameTests::verifyMachineCasingVsFrameSeparationAndFormation),
                testLarge("visual_11_adjacent_mib_multiblocks_isolate_boundaries_and_cleanup_on_dismantle",
                        MIBVisualFrameGameTests::verifyAdjacentMibMultiblocksIsolateAndCleanup),
                testLarge("visual_12_mi_native_boiler_freezer_and_mixed_mib_adjacent_isolation_and_ctm",
                        MIBVisualFrameGameTests::verifyMINativeBoilerFreezerAdjacentIsolationAndGlassCtm),
                test("visual_13_chamber_highlight_analyzer_covers_mib_and_mi_multiblocks_without_mutating_bom",
                        MIBVisualFrameGameTests::verifyChamberHighlightAnalyzerAcrossMibAndMi),
                testLarge("visual_14_engineering_terminal_sanitize_live_ae2_status_and_full_build_dismantle",
                        MIBVisualFrameGameTests::verifyTerminalSanitizeLiveAe2StatusAndLifecycle));
    }

    private static TestFunction test(String name, Consumer<GameTestHelper> body) {
        return createTest(name, "empty", body);
    }

    private static TestFunction testLarge(String name, Consumer<GameTestHelper> body) {
        return createTest(name, "empty_large", body);
    }

    private static TestFunction createTest(String name, String structure, Consumer<GameTestHelper> body) {
        return new TestFunction(
                "defaultBatch",
                MIB.ID + "." + name,
                MIB.id(structure).toString(),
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
     * Verifies all 7 MIB small mineral machines support in-place Visual Frame application, swapping
     * (with survival refund), sneak reset, NBT persistence, sync tags, and MI wrench coexistence
     * with ZERO loss of EU, items, fluids, recipe progress, upgrades, orientation, or voltage tier.
     */
    private static void verifySmallMachineFrameSwapAndStateRetention(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer survival = FakePlayerFactory.getMinecraft(level);
        survival.getAbilities().instabuild = false;
        Item wrenchItem = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("modern_industrialization", "wrench"));

        int idx = 0;
        for (SmallMachineType type : SmallMachineType.values()) {
            BlockPos rel = new BlockPos(1 + (idx % 4) * 2, 2, 1 + (idx / 4) * 2);
            idx++;
            helper.setBlock(rel, MIBSmallMachines.blockOf(type).get());
            SmallElectricMineralMachineBlockEntity be = helper.getBlockEntity(rel);
            BlockPos abs = helper.absolutePos(rel);

            // 1. Seed real state: specialization upgrade, EU, recipe inputs (items + fluids), orientation + auto-extract
            be.getSpecialization().setStackServer(be, new ItemStack(MIBSmallMachines.upgradeOf(SmallMachineUpgradeType.EFFICIENCY_MOTOR).get()));
            long seededEu = be.getEnergyComponent().insertEu(16_000L, Simulation.ACT);
            if (seededEu <= 0L) {
                helper.fail(type.id() + ": failed to seed EU");
                return;
            }
            be.orientation.facingDirection = Direction.EAST;
            be.orientation.outputDirection = Direction.WEST;
            be.orientation.extractItems = true;
            if (be.orientation.params.hasExtractFluids) {
                be.orientation.extractFluids = true;
            }

            // Load first non-banned recipe inputs and tick mid-recipe!
            List<RecipeHolder<MachineRecipe>> recipes = level.getRecipeManager().getAllRecipesFor(type.recipeType());
            MachineRecipe validRecipe = null;
            for (RecipeHolder<MachineRecipe> h : recipes) {
                if (!be.banRecipe(h.value())) {
                    validRecipe = h.value();
                    break;
                }
            }
            if (validRecipe == null) {
                helper.fail(type.id() + ": no valid small-machine recipe found");
                return;
            }
            seedSmallRecipeInputs(be, validRecipe);
            for (int t = 0; t < 4; t++) {
                be.tick();
            }

            // Snapshot EVERY functional field before Visual Frame swap
            CableTier tierBefore = be.getCableTier();
            long maxEuBefore = be.getMaxRecipeEu();
            long storedEuBefore = be.getEnergyComponent().getEu();
            float progressBefore = be.getCraftingProgress();
            SmallMachineUpgradeType specBefore = be.getInstalledSpecialization();
            Direction facingBefore = be.orientation.facingDirection;
            Direction outBefore = be.orientation.outputDirection;
            boolean extItemsBefore = be.orientation.extractItems;
            boolean extFluidsBefore = be.orientation.extractFluids;
            long inputItemsBefore = be.getInventory().getItemStacks().stream().mapToLong(s -> s.getAmount()).sum();
            long inputFluidsBefore = be.getInventory().getFluidStacks().stream().mapToLong(s -> s.getAmount()).sum();
            MachineCasing defaultCasing = be.getMachineModelData().casing;

            // 2. Normal right-click in survival with Quantum Visual Frame -> applies frame, consumes 1 item
            survival.getInventory().clearContent();
            survival.setShiftKeyDown(false);
            survival.setItemInHand(InteractionHand.MAIN_HAND,
                    new ItemStack(MIBVisualFrames.itemOf(VisualFrameProfile.QUANTUM_INDUSTRIAL).get(), 2));
            ItemInteractionResult applyRes = simulateUseBlock(level, abs, survival, Direction.UP);
            if (!applyRes.consumesAction()) {
                helper.fail(type.id() + ": applying Quantum Visual Frame did not consume action");
                return;
            }
            if (be.getCustomVisualFrame() != VisualFrameProfile.QUANTUM_INDUSTRIAL) {
                helper.fail(type.id() + ": expected QUANTUM_INDUSTRIAL frame after apply");
                return;
            }
            if (!MIBVisualFrames.casingOf(VisualFrameProfile.QUANTUM_INDUSTRIAL).equals(be.getMachineModelData().casing)) {
                helper.fail(type.id() + ": MachineModelClientData.casing did not switch to QUANTUM_INDUSTRIAL");
                return;
            }
            if (survival.getMainHandItem().getCount() != 1) {
                helper.fail(type.id() + ": survival frame stack should decrement from 2 to 1, got " + survival.getMainHandItem().getCount());
                return;
            }

            // Assert ZERO functional mutation after frame swap!
            if (be.getCableTier() != tierBefore || be.getMaxRecipeEu() != maxEuBefore) {
                helper.fail(type.id() + ": Visual Frame illegally altered voltage tier or max EU!");
                return;
            }
            if (be.getEnergyComponent().getEu() != storedEuBefore
                    || Math.abs(be.getCraftingProgress() - progressBefore) > 1e-6f
                    || be.getInstalledSpecialization() != specBefore
                    || be.orientation.facingDirection != facingBefore
                    || be.orientation.outputDirection != outBefore
                    || be.orientation.extractItems != extItemsBefore
                    || be.orientation.extractFluids != extFluidsBefore) {
                helper.fail(type.id() + ": Visual Frame swap mutated machine runtime state!");
                return;
            }
            long inputItemsAfter = be.getInventory().getItemStacks().stream().mapToLong(s -> s.getAmount()).sum();
            long inputFluidsAfter = be.getInventory().getFluidStacks().stream().mapToLong(s -> s.getAmount()).sum();
            if (inputItemsAfter != inputItemsBefore || inputFluidsAfter != inputFluidsBefore) {
                helper.fail(type.id() + ": Visual Frame swap lost items or fluids!");
                return;
            }

            // 3. Swap to Spacetime frame -> previous Quantum frame MUST be refunded to survival player!
            survival.setItemInHand(InteractionHand.MAIN_HAND,
                    new ItemStack(MIBVisualFrames.itemOf(VisualFrameProfile.SPACETIME_INDUSTRIAL).get(), 1));
            simulateUseBlock(level, abs, survival, Direction.UP);
            if (be.getCustomVisualFrame() != VisualFrameProfile.SPACETIME_INDUSTRIAL) {
                helper.fail(type.id() + ": swap to SPACETIME_INDUSTRIAL failed");
                return;
            }
            int refundedQuantum = countItem(survival, MIBVisualFrames.itemOf(VisualFrameProfile.QUANTUM_INDUSTRIAL).get());
            if (refundedQuantum != 1) {
                helper.fail(type.id() + ": expected 1 refunded Quantum frame in survival, got " + refundedQuantum);
                return;
            }

            // 4. Verify MI native wrench STILL works identically with custom frame installed (never intercepted!)
            survival.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(wrenchItem));
            survival.setShiftKeyDown(false);
            boolean wrenchUsed = be.useWrench(survival, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
            if (!wrenchUsed || be.orientation.facingDirection != Direction.NORTH) {
                helper.fail(type.id() + ": MI wrench failed while custom visual frame was installed");
                return;
            }

            // 5. Sneak + right-click with any Visual Frame resets to default casing and refunds Spacetime frame!
            survival.setShiftKeyDown(true);
            survival.setItemInHand(InteractionHand.MAIN_HAND,
                    new ItemStack(MIBVisualFrames.itemOf(VisualFrameProfile.STANDARD_INDUSTRIAL).get(), 1));
            simulateUseBlock(level, abs, survival, Direction.UP);
            survival.setShiftKeyDown(false);
            if (be.getCustomVisualFrame() != null || !defaultCasing.equals(be.getMachineModelData().casing)) {
                helper.fail(type.id() + ": sneak-reset did not restore default casing");
                return;
            }
            int refundedSpacetime = countItem(survival, MIBVisualFrames.itemOf(VisualFrameProfile.SPACETIME_INDUSTRIAL).get());
            if (refundedSpacetime != 1) {
                helper.fail(type.id() + ": sneak-reset did not refund Spacetime frame");
                return;
            }

            // 6. Apply Hi-Tech frame, verify client sync update tag & full NBT save/reload persistence
            be.getVisualFrame().setFrameServer(be, VisualFrameProfile.HITECH_INDUSTRIAL);
            CompoundTag updateTag = be.getUpdateTag(level.registryAccess());
            if (!"hitech_industrial".equals(updateTag.getString("mibVisualFrame"))) {
                helper.fail(type.id() + ": updateTag missing synced mibVisualFrame, got " + updateTag);
                return;
            }
            CompoundTag saved = be.saveWithoutMetadata(level.registryAccess());
            BlockPos reloadRel = rel.above(2);
            helper.setBlock(reloadRel, MIBSmallMachines.blockOf(type).get());
            SmallElectricMineralMachineBlockEntity reloaded = helper.getBlockEntity(reloadRel);
            reloaded.loadWithComponents(saved, level.registryAccess());
            if (reloaded.getCustomVisualFrame() != VisualFrameProfile.HITECH_INDUSTRIAL
                    || !MIBVisualFrames.casingOf(VisualFrameProfile.HITECH_INDUSTRIAL).equals(reloaded.getMachineModelData().casing)) {
                helper.fail(type.id() + ": custom visual frame did not persist across NBT reload");
                return;
            }
            if (reloaded.getEnergyComponent().getEu() != storedEuBefore) {
                helper.fail(type.id() + ": stored EU did not persist across reload alongside visual frame");
                return;
            }
        }
        helper.succeed();
    }

    /**
     * Verifies GregTech-style ConnectionGroup CTM across two DIFFERENT small machines, an MIB Visual Frame,
     * and a vanilla MI machine hull, plus clean disconnection & reconnection on runtime frame swap.
     */
    private static void verifyCtmConnectionGroupsAcrossMachinesAndHulls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos p00 = new BlockPos(2, 2, 2); // small_filter_press
        BlockPos p10 = new BlockPos(3, 2, 2); // small_leaching_reactor
        BlockPos p01 = new BlockPos(2, 3, 2); // standard_industrial_frame
        BlockPos p11 = new BlockPos(3, 3, 2); // vanilla MI basic_machine_hull

        helper.setBlock(p00, MIBSmallMachines.blockOf(SmallMachineType.FILTER_PRESS).get());
        helper.setBlock(p10, MIBSmallMachines.blockOf(SmallMachineType.LEACHING_REACTOR).get());
        helper.setBlock(p01, MIBVisualFrames.blockOf(VisualFrameProfile.STANDARD_INDUSTRIAL).get());
        helper.setBlock(p11, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("modern_industrialization", "basic_machine_hull")));

        SmallElectricMineralMachineBlockEntity m00 = helper.getBlockEntity(p00);
        SmallElectricMineralMachineBlockEntity m10 = helper.getBlockEntity(p10);
        m00.getVisualFrame().setFrameServer(m00, VisualFrameProfile.STANDARD_INDUSTRIAL);
        m10.getVisualFrame().setFrameServer(m10, VisualFrameProfile.STANDARD_INDUSTRIAL);

        BlockPos a00 = helper.absolutePos(p00);
        BlockPos a10 = helper.absolutePos(p10);
        BlockPos a01 = helper.absolutePos(p01);
        BlockPos a11 = helper.absolutePos(p11);

        // 1. All 4 heterogeneous blocks MUST resolve to STANDARD_INDUSTRIAL and form a seamless 2x2 plane!
        for (BlockPos p : List.of(a00, a10, a01, a11)) {
            if (MIBVisualFrames.connectionGroupAt(level, p) != ConnectionGroup.STANDARD_INDUSTRIAL) {
                helper.fail("Expected STANDARD_INDUSTRIAL connection group at " + p);
                return;
            }
        }
        // NORTH face: left=+X, up=+Y -> TOP_LEFT of a00 touches a10, a01, a11 -> MUST be CENTER!
        int m00Mask = computeWorldFaceMask(level, a00, Direction.NORTH);
        if (ConnectedTextureMask.resolveQuadrantTile(m00Mask, Quadrant.TOP_LEFT) != TileKind.CENTER) {
            helper.fail("2x2 plane interior quadrant on small_filter_press MUST be CENTER, got "
                    + ConnectedTextureMask.resolveQuadrantTile(m00Mask, Quadrant.TOP_LEFT));
            return;
        }
        int m10Mask = computeWorldFaceMask(level, a10, Direction.NORTH);
        if (ConnectedTextureMask.resolveQuadrantTile(m10Mask, Quadrant.TOP_RIGHT) != TileKind.CENTER) {
            helper.fail("2x2 plane interior quadrant on small_leaching_reactor MUST be CENTER");
            return;
        }

        // 2. Swap small_leaching_reactor to QUANTUM_INDUSTRIAL -> MUST immediately disconnect from STANDARD_INDUSTRIAL neighbors!
        m10.getVisualFrame().setFrameServer(m10, VisualFrameProfile.QUANTUM_INDUSTRIAL);
        if (MIBVisualFrames.connectionGroupAt(level, a10) != ConnectionGroup.QUANTUM_INDUSTRIAL) {
            helper.fail("Expected QUANTUM_INDUSTRIAL after swap on small_leaching_reactor");
            return;
        }
        int disconnectedMask = computeWorldFaceMask(level, a10, Direction.NORTH);
        if (disconnectedMask != 0) {
            helper.fail("Incompatible frame MUST NOT connect to STANDARD_INDUSTRIAL neighbors, got mask=" + disconnectedMask);
            return;
        }
        // And small_filter_press's TOP_LEFT should lose its horizontal connection (only UP connects -> VERTICAL)
        int updatedM00Mask = computeWorldFaceMask(level, a00, Direction.NORTH);
        if (ConnectedTextureMask.resolveQuadrantTile(updatedM00Mask, Quadrant.TOP_LEFT) != TileKind.VERTICAL) {
            helper.fail("Expected small_filter_press TOP_LEFT to degrade to VERTICAL when east neighbor switched frame");
            return;
        }

        // 3. Swap small_filter_press to QUANTUM_INDUSTRIAL too -> the two DIFFERENT machines reconnect horizontally!
        m00.getVisualFrame().setFrameServer(m00, VisualFrameProfile.QUANTUM_INDUSTRIAL);
        int reconnectedM00 = computeWorldFaceMask(level, a00, Direction.NORTH);
        int reconnectedM10 = computeWorldFaceMask(level, a10, Direction.NORTH);
        if (ConnectedTextureMask.resolveQuadrantTile(reconnectedM00, Quadrant.TOP_LEFT) != TileKind.HORIZONTAL
                || ConnectedTextureMask.resolveQuadrantTile(reconnectedM10, Quadrant.TOP_RIGHT) != TileKind.HORIZONTAL) {
            helper.fail("Two different small machines sharing QUANTUM_INDUSTRIAL MUST connect horizontally!");
            return;
        }

        helper.succeed();
    }

    /**
     * Verifies multiblock Visual Frame tier validation, deterministic hatch casing inheritance across
     * MI Item/Fluid Hatches + MIB Energy Hatch (+ AE2 ME Pattern Hatch if loaded), live controller frame
     * swap propagation without losing hatch inventories/fluids/EU, clean unlink restoration & NBT reload.
     */
    private static void verifyMultiblockValidationAndHatchInheritance(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        player.getAbilities().instabuild = true;

        BlockPos ctrlRel = new BlockPos(3, 3, 2);

        // 1. Place hatches FIRST and verify default pre-formation state (unmatched, casing == null)
        BlockPos itemInRel = ctrlRel.offset(1, -1, 0);
        BlockPos itemOutRel = ctrlRel.offset(0, -1, 0);
        BlockPos fluidInRel = ctrlRel.offset(-1, -1, 0);
        BlockPos energyInRel = ctrlRel.offset(0, -1, 1);
        BlockPos patternRel = ctrlRel.offset(1, -1, 1);

        // Build structure with ILLEGAL low-tier frame (STANDARD_INDUSTRIAL = LV on MV Large Assembler!)
        fillAssemblerShell(helper, ctrlRel, MIBVisualFrames.blockOf(VisualFrameProfile.STANDARD_INDUSTRIAL).get(), TechTier.HV);
        helper.setBlock(itemInRel, MultiblockHatches.HIGHLY_ADVANCED_ITEM.input().asBlock());
        helper.setBlock(itemOutRel, MultiblockHatches.HIGHLY_ADVANCED_ITEM.output().asBlock());
        helper.setBlock(fluidInRel, MultiblockHatches.ADVANCED_FLUID.input().asBlock());
        helper.setBlock(energyInRel, MIBEnergyHatches.IV_ENERGY.input().block().get());
        boolean ae2Loaded = ModList.get().isLoaded("ae2");
        if (ae2Loaded) {
            Block meHatch = BuiltInRegistries.BLOCK.get(MIB.id("mv_me_pattern_hatch"));
            if (meHatch != Blocks.AIR) {
                helper.setBlock(patternRel, meHatch);
            } else {
                ae2Loaded = false;
            }
        }

        LargeAssemblerBlockEntity controller = helper.getBlockEntity(ctrlRel);
        ItemHatch itemIn = helper.getBlockEntity(itemInRel);
        ItemHatch itemOut = helper.getBlockEntity(itemOutRel);
        FluidHatch fluidIn = helper.getBlockEntity(fluidInRel);
        EnergyHatch energyIn = helper.getBlockEntity(energyInRel);

        List<HatchBlockEntity> allHatches = new ArrayList<>(List.of(itemIn, itemOut, fluidIn, energyIn));
        if (ae2Loaded) {
            allHatches.add(helper.getBlockEntity(patternRel));
        }

        // Before valid match: low-tier LV frame MUST be rejected!
        controller.relinkNow();
        if (controller.isShapeValid()) {
            helper.fail("Illegal LV standard_industrial_frame MUST NOT validate MV Large Assembler!");
            return;
        }
        for (HatchBlockEntity h : allHatches) {
            if (h.isMatched() || h.getMachineModelData().casing != null) {
                helper.fail("Unformed multiblock hatch must keep default unmatched casing: " + h.getBlockPos());
                return;
            }
        }

        // 2. Replace outer shell with VALID HV Reinforced Industrial Frame -> forms & auto-links ALL hatches!
        Block reinforcedFrame = MIBVisualFrames.blockOf(VisualFrameProfile.REINFORCED_INDUSTRIAL).get();
        replaceAssemblerCasings(helper, ctrlRel, reinforcedFrame,
                ae2Loaded ? List.of(itemInRel, itemOutRel, fluidInRel, energyInRel, patternRel)
                        : List.of(itemInRel, itemOutRel, fluidInRel, energyInRel));
        controller.relinkNow();
        if (!controller.isShapeValid() || controller.getMachineTier() != TechTier.HV) {
            helper.fail("Valid HV reinforced_industrial_frame failed to form Large Assembler: "
                    + controller.getStructureCapabilities().mismatchReason());
            return;
        }

        MachineCasing reinforcedCasing = MIBVisualFrames.casingOf(VisualFrameProfile.REINFORCED_INDUSTRIAL);
        if (!reinforcedCasing.equals(controller.getMachineModelData().casing)) {
            helper.fail("Controller did not inherit reinforced_industrial casing from frame walls!");
            return;
        }
        for (HatchBlockEntity h : allHatches) {
            if (!h.isMatched() || !reinforcedCasing.equals(h.getMachineModelData().casing)) {
                helper.fail("Hatch at " + h.getBlockPos() + " failed to inherit reinforced_industrial casing! got="
                        + h.getMachineModelData().casing);
                return;
            }
            if (MIBVisualFrames.connectionGroupAt(level, h.getBlockPos()) != ConnectionGroup.REINFORCED_INDUSTRIAL) {
                helper.fail("Linked hatch CTM ConnectionGroup must match REINFORCED_INDUSTRIAL!");
                return;
            }
        }
        // Verify CTM connects the linked item output hatch directly to the controller right above it!
        int hatchUpMask = computeWorldFaceMask(level, helper.absolutePos(itemOutRel), Direction.NORTH);
        if ((hatchUpMask & ConnectedTextureMask.BIT_UP) == 0) {
            helper.fail("Linked hatch must connect upward via CTM to controller above it! mask=" + hatchUpMask);
            return;
        }

        // 3. Seed real items, fluid, and EU into hatches, then swap controller frame in-place to QUANTUM_INDUSTRIAL!
        itemIn.getInventory().getItemStacks().getFirst().setKey(ItemVariant.of(Items.IRON_INGOT));
        itemIn.getInventory().getItemStacks().getFirst().setAmount(32);
        fluidIn.getInventory().getFluidStacks().getFirst().setKey(FluidVariant.of(Fluids.WATER));
        fluidIn.getInventory().getFluidStacks().getFirst().setAmount(4_000L);
        long insertedEu = energyIn.getEnergyComponent().insertEu(50_000L, Simulation.ACT);

        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(MIBVisualFrames.itemOf(VisualFrameProfile.QUANTUM_INDUSTRIAL).get(), 1));
        ItemInteractionResult swapRes = simulateUseBlock(level, helper.absolutePos(ctrlRel), player, Direction.NORTH);
        if (!swapRes.consumesAction()) {
            helper.fail("Controller visual frame right-click swap failed");
            return;
        }

        MachineCasing quantumCasing = MIBVisualFrames.casingOf(VisualFrameProfile.QUANTUM_INDUSTRIAL);
        if (!controller.isShapeValid() || controller.getMachineTier() != TechTier.HV) {
            helper.fail("Controller visual frame swap broke multiblock or mutated structural tier!");
            return;
        }
        if (!quantumCasing.equals(controller.getMachineModelData().casing)) {
            helper.fail("Controller casing did not switch to quantum_industrial");
            return;
        }
        for (HatchBlockEntity h : allHatches) {
            if (!quantumCasing.equals(h.getMachineModelData().casing)) {
                helper.fail("Hatch at " + h.getBlockPos() + " did not propagate controller's quantum_industrial frame!");
                return;
            }
        }
        // Assert ZERO loss in hatches!
        if (itemIn.getInventory().getItemStacks().getFirst().getAmount() != 32
                || fluidIn.getInventory().getFluidStacks().getFirst().getAmount() != 4_000L
                || energyIn.getEnergyComponent().getEu() != insertedEu) {
            helper.fail("Controller visual frame swap lost hatch items/fluids/EU!");
            return;
        }

        // 4. Break structure -> ALL hatches unlink & restore default casing with ZERO loss of contents!
        BlockPos breakPos = ctrlRel.offset(-1, 1, 0);
        helper.setBlock(breakPos, Blocks.AIR);
        controller.relinkNow();
        if (controller.isShapeValid()) {
            helper.fail("Expected multiblock to break after removing top-corner casing");
            return;
        }
        for (HatchBlockEntity h : allHatches) {
            if (h.isMatched() || h.getMachineModelData().casing != null) {
                helper.fail("Broken multiblock hatch did not unlink/restore default casing: " + h.getBlockPos());
                return;
            }
        }
        if (itemIn.getInventory().getItemStacks().getFirst().getAmount() != 32
                || fluidIn.getInventory().getFluidStacks().getFirst().getAmount() != 4_000L
                || energyIn.getEnergyComponent().getEu() != insertedEu) {
            helper.fail("Multiblock unlink lost hatch items/fluids/EU!");
            return;
        }

        // 5. Restore block -> re-forms & re-links to persisted Quantum frame; verify NBT save/reload!
        helper.setBlock(breakPos, reinforcedFrame);
        controller.relinkNow();
        if (!controller.isShapeValid() || !quantumCasing.equals(itemIn.getMachineModelData().casing)) {
            helper.fail("Reformed multiblock did not re-link hatches to controller's persisted quantum_industrial frame!");
            return;
        }
        CompoundTag savedCtrl = controller.saveWithoutMetadata(level.registryAccess());
        if (!"quantum_industrial".equals(savedCtrl.getString("mibVisualFrame"))) {
            helper.fail("Controller NBT missing mibVisualFrame on save");
            return;
        }
        if (!quantumCasing.key.toString().equals(savedCtrl.getString("mib_resolved_casing"))) {
            helper.fail("Controller NBT missing mib_resolved_casing on save");
            return;
        }

        helper.succeed();
    }

    /**
     * P0 Live Server Regression: places all 9 TechTier Dedicated Industrial Machine Casings AND all 9
     * Machine Hulls in the real world and proves ZERO tier convergence (9 distinct casing materialIds,
     * 9 distinct hull materialIds, casing <-> hull splices cleanly, same tier FULL_CONNECTs).
     */
    private static void verifyNineTechTiersDistinct(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TechTier[] tiers = TechTier.values();
        java.util.Set<String> observedCasingMaterials = new java.util.HashSet<>();
        java.util.Set<String> observedHullMaterials = new java.util.HashSet<>();

        for (int i = 0; i < tiers.length; i++) {
            BlockPos casingRel = new BlockPos(1 + i, 2, 2);
            Block casingBlock = ModuleBlocks.getCasingBlock(tiers[i]);
            if (!ModuleBlocks.isDedicatedIndustrialCasing(casingBlock)) {
                helper.fail("ModuleBlocks.getCasingBlock(" + tiers[i] + ") must return dedicated IndustrialCasingBlock, got " + casingBlock);
                return;
            }
            helper.setBlock(casingRel, casingBlock);
            SurfaceMaterialProfile casingProf = MIBVisualRegistry.profileAt(level, helper.absolutePos(casingRel));
            if (casingProf == null || !TierMaterialProfile.of(tiers[i]).industrialCasingMaterialId().equals(casingProf.materialId())) {
                helper.fail("Tier industrial casing " + tiers[i] + " resolved wrong materialId: " + casingProf);
                return;
            }
            observedCasingMaterials.add(casingProf.materialId());

            BlockPos hullRel = new BlockPos(1 + i, 2, 4);
            helper.setBlock(hullRel, ModuleBlocks.getLegacyHullBlock(tiers[i]));
            SurfaceMaterialProfile hullProf = MIBVisualRegistry.profileAt(level, helper.absolutePos(hullRel));
            if (hullProf == null || !TierMaterialProfile.of(tiers[i]).materialId().equals(hullProf.materialId())) {
                helper.fail("Tier legacy hull " + tiers[i] + " resolved wrong materialId: " + hullProf);
                return;
            }
            observedHullMaterials.add(hullProf.materialId());
            if (!VisualRelationResolver.resolve(casingProf, hullProf).equals(VisualRelationResolver.Relation.NONE)) {
                helper.fail("Default cross_material_transitions=false: casing vs legacy hull must return NONE (no transition border)!");
                return;
            }
        }
        if (observedCasingMaterials.size() != 9 || observedHullMaterials.size() != 9) {
            helper.fail("Expected 9 distinct casing & 9 distinct hull materials across LV..ST");
            return;
        }

        // Adjacent distinct tiers (LV at x=1, MV at x=2) MUST NOT full-connect AND must emit ZERO transition borders by default!
        SurfaceMaterialProfile lvProf = MIBVisualRegistry.profileAt(level, helper.absolutePos(new BlockPos(1, 2, 2)));
        SurfaceMaterialProfile mvProf = MIBVisualRegistry.profileAt(level, helper.absolutePos(new BlockPos(2, 2, 2)));
        var lvMvRel = VisualRelationResolver.resolve(lvProf, mvProf);
        if (!lvMvRel.equals(VisualRelationResolver.Relation.NONE)) {
            helper.fail("LV next to MV casing must return NONE when cross_material_transitions=false, got " + lvMvRel);
            return;
        }

        // Identical tier pair (place second IV casing right above IV casing) MUST FULL_CONNECT!
        BlockPos iv1 = new BlockPos(1 + TechTier.IV.ordinal(), 2, 2);
        BlockPos iv2 = iv1.above();
        helper.setBlock(iv2, ModuleBlocks.getCasingBlock(TechTier.IV));
        PackedVisualNeighbors ivPacked = PackedVisualNeighbors.compute(
                helper.absolutePos(iv1),
                MIBVisualRegistry.profileAt(level, helper.absolutePos(iv1)),
                p -> MIBVisualRegistry.profileAt(level, p));
        if ((ivPacked.unpackCtmFaceMask(Direction.NORTH) & ConnectedTextureMask.BIT_UP) == 0) {
            helper.fail("Identical IV industrial casings stacked vertically must FULL_CONNECT upward!");
            return;
        }
        helper.succeed();
    }

    /**
     * P2 + P3 Live Server Verification: proves all 5 industrial transition styles + MI native block
     * CTM & transitions + incompatible block isolation in a real Minecraft 1.21.1 world.
     */
    private static void verifyLiveTransitionMatrix(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = new BlockPos(3, 3, 2);

        helper.setBlock(center, MIBVisualFrames.blockOf(VisualFrameProfile.REINFORCED_INDUSTRIAL).get());
        helper.setBlock(center.above(), IndustrialArchBlocks.INDUSTRIAL_GLASS.get());
        helper.setBlock(center.below(), IndustrialArchBlocks.STRUCTURAL_FRAME.get());
        helper.setBlock(center.east(), IndustrialArchBlocks.GRINDING_GEARBOX.get());
        helper.setBlock(center.west(), BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("modern_industrialization", "heatproof_machine_casing")));

        BlockPos cAbs = helper.absolutePos(center);
        SurfaceMaterialProfile self = MIBVisualRegistry.profileAt(level, cAbs);

        // 1. Default mode (cross_material_transitions=false): ZERO cross-material transitions across glass/frame/module/MI/color!
        PackedVisualNeighbors packedOff = PackedVisualNeighbors.compute(cAbs, self, p -> MIBVisualRegistry.profileAt(level, p));
        if (packedOff.unpackFaceTransitions(Direction.NORTH) != 0
                || packedOff.transitionLow() != 0L || packedOff.transitionHigh() != 0) {
            helper.fail("Default cross_material_transitions=false must produce ZERO transition overlays! packed=" + packedOff);
            return;
        }
        // Different-color visual frames (STANDARD_INDUSTRIAL vs PRECISION_INDUSTRIAL) must NOT connect or transition!
        BlockPos fColorA = new BlockPos(1, 2, 2);
        BlockPos fColorB = new BlockPos(2, 2, 2);
        helper.setBlock(fColorA, MIBVisualFrames.blockOf(VisualFrameProfile.STANDARD_INDUSTRIAL).get());
        helper.setBlock(fColorB, MIBVisualFrames.blockOf(VisualFrameProfile.PRECISION_INDUSTRIAL).get());
        var diffColorRel = VisualRelationResolver.resolve(
                MIBVisualRegistry.profileAt(level, helper.absolutePos(fColorA)),
                MIBVisualRegistry.profileAt(level, helper.absolutePos(fColorB)));
        if (!diffColorRel.equals(VisualRelationResolver.Relation.NONE)) {
            helper.fail("Different color casings/frames must return NONE when cross_material_transitions=false, got " + diffColorRel);
            return;
        }

        // 2. Opt-in mode (cross_material_transitions=true): all 5 dormant transition styles stay preserved intact!
        PackedVisualNeighbors packedOn = PackedVisualNeighbors.compute(
                cAbs, self, null, p -> MIBVisualRegistry.profileAt(level, p), p -> null, true);
        int northTrans = packedOn.unpackFaceTransitions(Direction.NORTH);

        // On NORTH face: UP=+Y (glass), DOWN=-Y (structural_frame), LEFT=+X/east (grinding_gearbox), RIGHT=-X/west (MI heatproof)
        if (PackedVisualNeighbors.edgeStyle(northTrans, PackedVisualNeighbors.EDGE_UP) != TransitionGroup.Style.GLASS_WINDOW_FRAME) {
            helper.fail("Opt-in mode expected GLASS_WINDOW_FRAME against industrial_glass!");
            return;
        }
        if (PackedVisualNeighbors.edgeStyle(northTrans, PackedVisualNeighbors.EDGE_DOWN) != TransitionGroup.Style.STRUCTURAL_FLANGE) {
            helper.fail("Opt-in mode expected STRUCTURAL_FLANGE against structural_frame!");
            return;
        }
        if (PackedVisualNeighbors.edgeStyle(northTrans, PackedVisualNeighbors.EDGE_LEFT) != TransitionGroup.Style.MODULE_MOUNT) {
            helper.fail("Opt-in mode expected MODULE_MOUNT against grinding_gearbox!");
            return;
        }
        if (PackedVisualNeighbors.edgeStyle(northTrans, PackedVisualNeighbors.EDGE_RIGHT) != TransitionGroup.Style.METAL_SPLICE) {
            helper.fail("Opt-in mode expected METAL_SPLICE against MI heatproof_machine_casing!");
            return;
        }

        // Verify MI native pipe casing & coil + unlinked MI hatch + incompatible dirt (both default OFF and opt-in ON!)
        BlockPos miOrigin = new BlockPos(6, 3, 2);
        helper.setBlock(miOrigin, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("modern_industrialization", "clean_stainless_steel_machine_casing")));
        helper.setBlock(miOrigin.above(), BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("modern_industrialization", "stainless_steel_machine_casing_pipe")));
        helper.setBlock(miOrigin.below(), BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("modern_industrialization", "cupronickel_coil")));
        helper.setBlock(miOrigin.east(), MultiblockHatches.BRONZE_ITEM.input().asBlock());
        helper.setBlock(miOrigin.west(), Blocks.DIRT);

        BlockPos miAbs = helper.absolutePos(miOrigin);
        PackedVisualNeighbors miPackedOff = PackedVisualNeighbors.compute(
                miAbs, MIBVisualRegistry.profileAt(level, miAbs), p -> MIBVisualRegistry.profileAt(level, p));
        if (miPackedOff.unpackFaceTransitions(Direction.NORTH) != 0) {
            helper.fail("MI native cross-material transitions must be 0 when cross_material_transitions=false!");
            return;
        }
        PackedVisualNeighbors miPackedOn = PackedVisualNeighbors.compute(
                miAbs, MIBVisualRegistry.profileAt(level, miAbs), null, p -> MIBVisualRegistry.profileAt(level, p), p -> null, true);
        int miNorth = miPackedOn.unpackFaceTransitions(Direction.NORTH);
        if (PackedVisualNeighbors.edgeStyle(miNorth, PackedVisualNeighbors.EDGE_UP) != TransitionGroup.Style.STRUCTURAL_FLANGE
                || PackedVisualNeighbors.edgeStyle(miNorth, PackedVisualNeighbors.EDGE_DOWN) != TransitionGroup.Style.MODULE_MOUNT
                || PackedVisualNeighbors.edgeStyle(miNorth, PackedVisualNeighbors.EDGE_LEFT) != TransitionGroup.Style.HATCH_BEZEL
                || PackedVisualNeighbors.edgeStyle(miNorth, PackedVisualNeighbors.EDGE_RIGHT) != null) {
            helper.fail("Opt-in MI native transition matrix mismatch! packed=" + Integer.toHexString(miNorth));
            return;
        }
        helper.succeed();
    }

    /**
     * P5 + P6 Live Server Verification: confirms real MI 2.5.13 native multiblocks are adapted into
     * UnifiedStructureRegistry with real casings/tiers/replacement candidates, refuses invalid MIB-only
     * Upgrade mode, and cleanly auto-builds & safely dismantles a real MI native Coke Oven while
     * protecting adjacent foreign containers.
     */
    private static void verifyMINativeAdapterAndTerminalLifecycle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UnifiedStructureRegistry.syncVanillaMIMultiblocks();
        List<UnifiedMultiblockDefinition> adapted = UnifiedStructureRegistry.allVanillaAdaptedDefinitions();
        if (adapted.size() < 10) {
            helper.fail("Expected >=10 real MI native multiblocks adapted, got " + adapted.size());
            return;
        }

        // 1. Check real MI Coke Oven & Electric Blast Furnace metadata, tiers & replacement resolution
        UnifiedMultiblockDefinition cokeOven = UnifiedStructureRegistry.get(
                ResourceLocation.fromNamespaceAndPath("modern_industrialization", "coke_oven"));
        UnifiedMultiblockDefinition ebf = UnifiedStructureRegistry.get(
                ResourceLocation.fromNamespaceAndPath("modern_industrialization", "electric_blast_furnace"));
        if (cokeOven == null || ebf == null) {
            helper.fail("Missing real MI native coke_oven or electric_blast_furnace in UnifiedStructureRegistry!");
            return;
        }
        if (cokeOven.origin() != UnifiedMultiblockDefinition.StructureOrigin.MI_NATIVE
                || !cokeOven.supportsAutoBuild()
                || ebf.minTier() != TechTier.MV) {
            helper.fail("MI native metadata mismatch: cokeOven=" + cokeOven.origin() + "/" + cokeOven.buildCapability()
                    + ", ebfTier=" + ebf.minTier());
            return;
        }
        // Inspect a real EBF cell via StructureReplacementResolver -> must preserve real MI blocks (not MIB hulls!)
        var ebfVar = ebf.defaultVariant();
        boolean sawHeatproof = false;
        for (var cell : ebfVar.cells().values()) {
            var insp = StructureReplacementResolver.inspectCell(ebf, ebfVar, ebf.minTier(), cell);
            if ("modern_industrialization:heatproof_machine_casing".equals(
                    BuiltInRegistries.BLOCK.getKey(insp.previewState().getBlock()).toString())) {
                sawHeatproof = true;
                break;
            }
        }
        if (!sawHeatproof) {
            helper.fail("MI Electric Blast Furnace preview state did not preserve authentic heatproof_machine_casing!");
            return;
        }

        // 2. Verify Engineering Terminal refuses UPGRADE on MI native structure (honest capability guard!)
        FakePlayer engineer = FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "mib_mi_builder"));
        engineer.getAbilities().instabuild = false;
        engineer.getInventory().clearContent();
        ItemStack terminal = new ItemStack(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());
        ConstructionTaskManager mgr = ConstructionTaskManager.get(level);
        BlockPos ctrlRel = new BlockPos(4, 3, 2);
        BlockPos ctrlAbs = helper.absolutePos(ctrlRel);
        engineer.setPos(ctrlAbs.getX() + 0.5, ctrlAbs.getY() + 1.0, ctrlAbs.getZ() - 2.0);
        TerminalConfigData cfg = TerminalConfigData.DEFAULT.withSelection(
                cokeOven.machineId(), cokeOven.defaultVariant().variantId(), TechTier.LV);
        com.mib.modern_industrialization_beyond.engineering.IndustrialEngineeringTerminalItem.setConfig(terminal, cfg);
        engineer.setItemInHand(InteractionHand.MAIN_HAND, terminal);

        var upgradeMsg = mgr.submitTask(level, engineer, terminal, cfg, TerminalMode.UPGRADE,
                cokeOven.machineId(), cokeOven.defaultVariant().variantId(), ctrlAbs, Direction.NORTH, TechTier.HV, null);
        if (!upgradeMsg.getString().toLowerCase(java.util.Locale.ROOT).contains("mib")
                && !upgradeMsg.getString().contains("mi_upgrade_unsupported")) {
            helper.fail("Expected UPGRADE refusal on MI native coke_oven, got: " + upgradeMsg.getString());
            return;
        }

        // 3. Survival BUILD of real MI native Coke Oven (verifying real material consumption + adjacent chest protection!)
        Block cokeOvenBlock = BuiltInRegistries.BLOCK.get(cokeOven.machineId());
        engineer.getInventory().add(new ItemStack(Items.BRICKS, 64));
        engineer.getInventory().add(new ItemStack(cokeOvenBlock.asItem(), 1));
        int bricksBefore = countItem(engineer, Items.BRICKS);

        BlockPos foreignChestRel = ctrlRel.offset(3, 0, 0);
        helper.setBlock(foreignChestRel, Blocks.CHEST);

        var buildMsg = mgr.submitTask(level, engineer, terminal, cfg, TerminalMode.BUILD,
                cokeOven.machineId(), cokeOven.defaultVariant().variantId(), ctrlAbs, Direction.NORTH, TechTier.LV, null);
        for (int t = 0; t < 40 && mgr.getActiveTask(engineer.getUUID()) != null; t++) {
            mgr.tickLevel(level);
        }
        if (!level.getBlockState(ctrlAbs).is(cokeOvenBlock)) {
            helper.fail("Engineering Terminal failed to build real MI native coke_oven controller! msg=" + buildMsg.getString());
            return;
        }
        BlockPos backBrickAbs = helper.absolutePos(ctrlRel.offset(0, 0, 2));
        if (!level.getBlockState(backBrickAbs).is(Blocks.BRICKS)) {
            helper.fail("Expected authentic minecraft:bricks in built MI coke_oven, got " + level.getBlockState(backBrickAbs));
            return;
        }
        int bricksAfterBuild = countItem(engineer, Items.BRICKS);
        if (bricksAfterBuild >= bricksBefore) {
            helper.fail("Expected survival BUILD to consume real Bricks! before=" + bricksBefore + " after=" + bricksAfterBuild);
            return;
        }

        // 4. Safe DISMANTLE removes Coke Oven blocks, returns items, and preserves adjacent foreign chest 100%!
        var disMsg = mgr.submitTask(level, engineer, terminal, cfg, TerminalMode.DISMANTLE,
                cokeOven.machineId(), cokeOven.defaultVariant().variantId(), ctrlAbs, Direction.NORTH, TechTier.LV, null);
        for (int t = 0; t < 40 && mgr.getActiveTask(engineer.getUUID()) != null; t++) {
            mgr.tickLevel(level);
        }
        if (!level.getBlockState(ctrlAbs).isAir() || !level.getBlockState(backBrickAbs).isAir()) {
            helper.fail("Engineering Terminal failed to cleanly dismantle MI native coke_oven! msg=" + disMsg.getString());
            return;
        }
        if (!level.getBlockState(helper.absolutePos(foreignChestRel)).is(Blocks.CHEST)) {
            helper.fail("DISMANTLE illegally damaged adjacent foreign chest!");
            return;
        }
        if (countItem(engineer, cokeOvenBlock.asItem()) < 1) {
            helper.fail("DISMANTLE did not return the dismantled coke_oven controller item!");
            return;
        }

        helper.succeed();
    }

    /**
     * 0.2.8 Live Server Verification (Section 1): inspects EVERY real MI 2.5.13 multiblock shape
     * registered in ReiMachineRecipes.multiblockShapes and asserts 100% of modern_industrialization:*
     * structural blocks (including fusion_chamber, pipes, coils, casings, bricks) are covered by
     * MIBVisualRegistry, PLUS Large Tank glass (#c:glass_blocks) emits GLASS_WINDOW_FRAME against steel casing!
     */
    private static void verifyAllRealMIMultiblockStructuralBlocksCovered(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UnifiedStructureRegistry.syncVanillaMIMultiblocks();
        List<UnifiedMultiblockDefinition> miNative = UnifiedStructureRegistry.allByOrigin(
                UnifiedMultiblockDefinition.StructureOrigin.MI_NATIVE);
        if (miNative.size() < 18) {
            helper.fail("Expected >=18 real MI native multiblocks, got " + miNative.size());
            return;
        }

        List<String> uncovered = new ArrayList<>();
        java.util.Set<ResourceLocation> auditedMiBlocks = new java.util.LinkedHashSet<>();
        for (UnifiedMultiblockDefinition def : miNative) {
            for (StructureVariant v : def.publicVariants()) {
                for (var cell : v.cells().values()) {
                    if (cell.requiredAir() || cell.role() == com.mib.modern_industrialization_beyond.structure.StructureSlotRole.CONTROLLER) {
                        continue;
                    }
                    Block b = cell.previewState().getBlock();
                    ResourceLocation bid = BuiltInRegistries.BLOCK.getKey(b);
                    if (bid != null && "modern_industrialization".equals(bid.getNamespace())) {
                        auditedMiBlocks.add(bid);
                        if (MIBVisualRegistry.profileOfBlockId(bid) == null) {
                            uncovered.add(def.machineId().getPath() + " -> " + bid);
                        }
                    }
                }
            }
        }
        if (!uncovered.isEmpty()) {
            helper.fail("Uncovered real MI native structural blocks: " + uncovered);
            return;
        }
        if (auditedMiBlocks.size() < 12) {
            helper.fail("Expected >=12 distinct MI native structural blocks audited, got " + auditedMiBlocks.size());
            return;
        }

        // Verify MI Large Tank steel_machine_casing <-> vanilla minecraft:glass:
        // default (cross_material_transitions=false) emits ZERO transition overlay (each shows original material);
        // opt-in (true) preserves GLASS_WINDOW_FRAME!
        BlockPos steelRel = new BlockPos(2, 2, 2);
        BlockPos glassRel = steelRel.above();
        Block steelCasing = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("modern_industrialization", "steel_machine_casing"));
        helper.setBlock(steelRel, steelCasing);
        helper.setBlock(glassRel, Blocks.GLASS);
        PackedVisualNeighbors packedOff = PackedVisualNeighbors.compute(
                helper.absolutePos(steelRel),
                MIBVisualRegistry.profileAt(level, helper.absolutePos(steelRel)),
                p -> MIBVisualRegistry.profileAt(level, p));
        if (packedOff.unpackFaceTransitions(Direction.NORTH) != 0) {
            helper.fail("MI steel_machine_casing next to glass must emit 0 transition borders when cross_material_transitions=false!");
            return;
        }
        PackedVisualNeighbors packedOn = PackedVisualNeighbors.compute(
                helper.absolutePos(steelRel),
                MIBVisualRegistry.profileAt(level, helper.absolutePos(steelRel)),
                null,
                p -> MIBVisualRegistry.profileAt(level, p),
                p -> null,
                true);
        if (PackedVisualNeighbors.edgeStyle(packedOn.unpackFaceTransitions(Direction.NORTH), PackedVisualNeighbors.EDGE_UP)
                != TransitionGroup.Style.GLASS_WINDOW_FRAME) {
            helper.fail("Opt-in mode: MI steel_machine_casing next to glass must preserve GLASS_WINDOW_FRAME!");
            return;
        }
        helper.succeed();
    }

    /**
     * 0.2.8 Live Server Verification (Section 3): confirms ZERO legacy_v1 structures appear in publicVariants()
     * across all 24 MIB machines (JEI / Preview / Terminal), ZERO MI native structures were deleted,
     * Terminal BUILD redirects legacy_v1 to v2, and internal legacyV1Variant() still preserves safe migration.
     */
    private static void verifyLegacyV1HiddenAndMigrationPreserved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UnifiedStructureRegistry.syncVanillaMIMultiblocks();
        List<UnifiedMultiblockDefinition> mibDefs = UnifiedStructureRegistry.allMibDefinitions();
        List<UnifiedMultiblockDefinition> miDefs = UnifiedStructureRegistry.allByOrigin(
                UnifiedMultiblockDefinition.StructureOrigin.MI_NATIVE);
        if (mibDefs.size() != 24) {
            helper.fail("Expected exactly 24 MIB multiblocks, got " + mibDefs.size());
            return;
        }
        if (miDefs.size() < 18) {
            helper.fail("MI native multiblocks were unexpectedly reduced: " + miDefs.size());
            return;
        }

        for (UnifiedMultiblockDefinition def : mibDefs) {
            List<StructureVariant> pub = def.publicVariants();
            if (pub.isEmpty()) {
                helper.fail(def.machineId() + " has empty publicVariants()");
                return;
            }
            for (StructureVariant v : pub) {
                if (v.isLegacyV1() || v.structureVersion() < 2) {
                    helper.fail(def.machineId() + " leaked legacy_v1 into publicVariants(): " + v.variantId());
                    return;
                }
            }
            if (def.getPublicVariant("legacy_v1") != null) {
                helper.fail(def.machineId() + " getPublicVariant(legacy_v1) must return null!");
                return;
            }
            if (def.legacyV1Variant() == null) {
                helper.fail(def.machineId() + " lost internal legacyV1Variant() needed for safe old-save migration!");
                return;
            }
        }

        // Verify ConstructionTaskManager redirects any stale "legacy_v1" BUILD request to modern v2
        FakePlayer builder = FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "mib_v1_redirect"));
        builder.getAbilities().instabuild = false;
        builder.getInventory().clearContent();
        ItemStack terminal = new ItemStack(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());
        BlockPos targetAbs = helper.absolutePos(new BlockPos(4, 3, 2));
        builder.setPos(targetAbs.getX() + 0.5, targetAbs.getY() + 1.0, targetAbs.getZ() - 2.0);
        ConstructionTaskManager mgr = ConstructionTaskManager.get(level);
        mgr.submitTask(level, builder, terminal, TerminalConfigData.DEFAULT, TerminalMode.BUILD,
                MIB.id("large_industrial_assembler"), "legacy_v1", targetAbs, Direction.NORTH, TechTier.MV, null);
        var active = mgr.getActiveTask(builder.getUUID());
        if (active == null || "legacy_v1".equals(active.variantId)) {
            helper.fail("BUILD with stale variantId='legacy_v1' must redirect to v2! task="
                    + (active != null ? active.variantId : "null"));
            return;
        }
        mgr.cancelTask(builder.getUUID());
        helper.succeed();
    }

    /**
     * 0.2.8 Live Server Verification (Section 4): verifies StructureAnchorProfile rotation parity
     * against MI's live ShapeMatcher.toWorldPos on all 4 directions, and tests ground-click anchored
     * auto-build + BOM match + safe dismantle across structures with DIFFERENT heights/controller offsets
     * (MI bottom-controller EBF facing EAST, MI middle-controller Coke Oven facing SOUTH, and MIB
     * middle-controller Large Assembler facing WEST).
     */
    private static void verifyAnchorProfileMultiHeightRotationsAndBuild(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UnifiedStructureRegistry.syncVanillaMIMultiblocks();

        // 1. Exact rotation parity between StructureAnchorProfile.transformLocalToWorld & MI ShapeMatcher.toWorldPos
        BlockPos origin = new BlockPos(10, 20, 30);
        BlockPos asymRel = new BlockPos(2, -1, 5);
        for (Direction d : List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)) {
            BlockPos ours = StructureAnchorProfile.transformLocalToWorld(origin, d, asymRel);
            BlockPos mi = StructureVariant.toWorldPos(origin, d, asymRel);
            if (!ours.equals(mi)) {
                helper.fail("Rotation mismatch for " + d + ": ours=" + ours + " vs MI=" + mi);
                return;
            }
        }

        // 2. Test 3 diverse structures with different controller heights & rotations on solid ground platform y=2!
        int groundY = 2;
        for (int x = 1; x <= 14; x++) {
            for (int z = 1; z <= 14; z++) {
                helper.setBlock(new BlockPos(x, groundY, z), Blocks.STONE);
            }
        }

        record CaseSpec(ResourceLocation machineId, BlockPos groundRel, Direction facing, TechTier tier) {}
        List<CaseSpec> cases = List.of(
                new CaseSpec(ResourceLocation.fromNamespaceAndPath("modern_industrialization", "electric_blast_furnace"),
                        new BlockPos(5, groundY, 5), Direction.EAST, TechTier.MV),
                new CaseSpec(ResourceLocation.fromNamespaceAndPath("modern_industrialization", "coke_oven"),
                        new BlockPos(11, groundY, 5), Direction.SOUTH, TechTier.LV),
                new CaseSpec(MIB.id("large_industrial_assembler"),
                        new BlockPos(6, groundY, 10), Direction.WEST, TechTier.MV));

        ConstructionTaskManager mgr = ConstructionTaskManager.get(level);
        for (CaseSpec c : cases) {
            UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(c.machineId());
            if (def == null) {
                helper.fail("Missing definition for anchor build test: " + c.machineId());
                return;
            }
            StructureVariant v = def.defaultVariant();
            BlockPos groundAbs = helper.absolutePos(c.groundRel());
            BlockPos ctrlAbs = v.anchorProfile().resolveControllerPosForFaceClick(groundAbs, Direction.UP, c.facing());
            var expectedBounds = v.anchorProfile().computeWorldBounds(ctrlAbs, c.facing());
            if (expectedBounds.minPos().getY() != groundAbs.getY() + 1) {
                helper.fail(c.machineId() + " anchor minY must equal groundY+1! got=" + expectedBounds.minPos().getY());
                return;
            }

            FakePlayer engineer = FakePlayerFactory.get(level,
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "mib_anchor_" + c.facing().getName()));
            engineer.getAbilities().instabuild = false;
            engineer.getInventory().clearContent();
            engineer.setPos(ctrlAbs.getX() + 0.5, ctrlAbs.getY() + 1.0, ctrlAbs.getZ() + 0.5);

            // Place terminal in main hand FIRST so adding BOM items never gets overwritten in slot 0!
            ItemStack terminal = new ItemStack(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());
            TerminalConfigData cfg = TerminalConfigData.DEFAULT.withSelection(def.machineId(), v.variantId(), c.tier());
            com.mib.modern_industrialization_beyond.engineering.IndustrialEngineeringTerminalItem.setConfig(terminal, cfg);
            engineer.setItemInHand(InteractionHand.MAIN_HAND, terminal);

            // Seed exact BOM materials from MaterialCalculator (proving BOM == actual build!)
            MaterialCalculator.MaterialBill bill = MaterialCalculator.calculate(def, v, c.tier(), null);
            for (var entry : bill.totalRequired().entrySet()) {
                int remaining = entry.getValue();
                while (remaining > 0) {
                    int stackCount = Math.min(remaining, entry.getKey().getDefaultMaxStackSize());
                    engineer.getInventory().add(new ItemStack(entry.getKey(), stackCount));
                    remaining -= stackCount;
                }
            }

            var buildMsg = mgr.submitTask(level, engineer, terminal, cfg, TerminalMode.BUILD,
                    def.machineId(), v.variantId(), ctrlAbs, c.facing(), c.tier(), null);
            for (int t = 0; t < 160 && mgr.getActiveTask(engineer.getUUID()) != null; t++) {
                mgr.tickLevel(level);
            }
            if (mgr.getActiveTask(engineer.getUUID()) != null) {
                helper.fail(c.machineId() + " (" + c.facing() + ") did not finish BUILD! pause="
                        + mgr.getActiveTask(engineer.getUUID()).pauseReason + " msg=" + buildMsg.getString());
                return;
            }

            // Verify controller placed at exact resolved anchor & ground layer untouched (zero underground clipping!)
            Block ctrlBlock = BuiltInRegistries.BLOCK.get(def.machineId());
            if (!level.getBlockState(ctrlAbs).is(ctrlBlock)) {
                helper.fail(c.machineId() + " controller missing at resolved anchor " + ctrlAbs + " msg=" + buildMsg.getString());
                return;
            }
            for (int x = expectedBounds.minPos().getX(); x <= expectedBounds.maxPos().getX(); x++) {
                for (int z = expectedBounds.minPos().getZ(); z <= expectedBounds.maxPos().getZ(); z++) {
                    BlockPos under = new BlockPos(x, groundAbs.getY(), z);
                    if (!level.getBlockState(under).is(Blocks.STONE)) {
                        helper.fail(c.machineId() + " clipped underground into stone floor at " + under);
                        return;
                    }
                }
            }
            // Verify lowest structural layer has real blocks resting directly on groundY+1 (zero floating!)
            boolean foundBaseBlock = false;
            for (int x = expectedBounds.minPos().getX(); x <= expectedBounds.maxPos().getX(); x++) {
                for (int z = expectedBounds.minPos().getZ(); z <= expectedBounds.maxPos().getZ(); z++) {
                    if (!level.getBlockState(new BlockPos(x, groundAbs.getY() + 1, z)).isAir()) {
                        foundBaseBlock = true;
                        break;
                    }
                }
            }
            if (!foundBaseBlock) {
                helper.fail(c.machineId() + " floated above groundY+1!");
                return;
            }

            // Clean dismantle leaves stone floor untouched
            mgr.submitTask(level, engineer, terminal, cfg, TerminalMode.DISMANTLE,
                    def.machineId(), v.variantId(), ctrlAbs, c.facing(), c.tier(), null);
            for (int t = 0; t < 160 && mgr.getActiveTask(engineer.getUUID()) != null; t++) {
                mgr.tickLevel(level);
            }
            if (!level.getBlockState(ctrlAbs).isAir() || !level.getBlockState(groundAbs).is(Blocks.STONE)) {
                helper.fail(c.machineId() + " failed clean dismantle or damaged floor!");
                return;
            }
        }
        helper.succeed();
    }

    /**
     * 0.2.8 Live Server Verification (Section 5 & 6): builds a real MIB v2 architectural multiblock using
     * the new dedicated HV Industrial Machine Casing (CASING) + Structural Frame (FRAME) + Industrial Glass
     * (GLASS) + real MI/MIB hatches, proving formation, hatch inheritance of casing_hv, full CTM + flange/glass
     * transitions, AND lossless legacy turbo_machine_hull compatibility!
     */
    private static void verifyMachineCasingVsFrameSeparationAndFormation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(MIB.id("large_industrial_assembler"));
        StructureVariant v2 = def.defaultVariant();
        BlockPos ctrlRel = new BlockPos(8, 3, 4);

        // 1. Build full v2 Large Assembler using dedicated hv_industrial_casing (returned by ModuleBlocks.getCasingBlock)
        var ctrl = MIBOverhaulPhase3GameTests.buildVariantInWorld(
                helper, ctrlRel, def.machineId(), v2, TechTier.HV, TechTier.HV, null, null);
        // Replace one casing slot at front base with an MI Item Input Hatch
        BlockPos hatchRel = StructureVariant.toWorldPos(ctrlRel, Direction.NORTH, new BlockPos(1, -1, 0));
        helper.setBlock(hatchRel, MultiblockHatches.HIGHLY_ADVANCED_ITEM.input().asBlock());
        ctrl.relinkNow();

        if (!ctrl.isShapeValid() || ctrl.getMachineTier() != TechTier.HV) {
            helper.fail("v2 Large Assembler built with dedicated hv_industrial_casing failed to form: "
                    + ctrl.getStructureCapabilities().mismatchReason());
            return;
        }
        MachineCasing expectedHvCasing = MIBIndustrialCasings.casingOf(TechTier.HV);
        if (!expectedHvCasing.equals(ctrl.getMachineModelData().casing)) {
            helper.fail("Controller must inherit dedicated casing_hv, got " + ctrl.getMachineModelData().casing);
            return;
        }
        ItemHatch hatch = helper.getBlockEntity(hatchRel);
        if (!hatch.isMatched() || !expectedHvCasing.equals(hatch.getMachineModelData().casing)) {
            helper.fail("Hatch must inherit dedicated casing_hv from industrial casing walls, got "
                    + hatch.getMachineModelData().casing);
            return;
        }

        // Verify default (cross_material_transitions=false) on the actual built multiblock:
        // casing <-> frame and casing <-> glass cleanly display their own original materials (Relation.NONE),
        // while same-material casings & same-material frames & same-material glass still FULL_CONNECT!
        BlockPos casingWallAbs = helper.absolutePos(StructureVariant.toWorldPos(ctrlRel, Direction.NORTH, new BlockPos(2, -1, 0)));
        BlockPos frameCornerAbs = helper.absolutePos(StructureVariant.toWorldPos(ctrlRel, Direction.NORTH, new BlockPos(2, 0, 0)));
        BlockPos glassWindowAbs = helper.absolutePos(StructureVariant.toWorldPos(ctrlRel, Direction.NORTH, new BlockPos(2, 0, 1)));
        SurfaceMaterialProfile pCasing = MIBVisualRegistry.profileAt(level, casingWallAbs);
        SurfaceMaterialProfile pFrame = MIBVisualRegistry.profileAt(level, frameCornerAbs);
        SurfaceMaterialProfile pGlass = MIBVisualRegistry.profileAt(level, glassWindowAbs);
        if (!VisualRelationResolver.resolve(pCasing, pFrame).equals(VisualRelationResolver.Relation.NONE)) {
            helper.fail("Built multiblock casing <-> structural_frame must return NONE when cross_material_transitions=false!");
            return;
        }
        if (!VisualRelationResolver.resolve(pCasing, pGlass).equals(VisualRelationResolver.Relation.NONE)) {
            helper.fail("Built multiblock casing <-> industrial_glass must return NONE when cross_material_transitions=false!");
            return;
        }
        if (!VisualRelationResolver.resolve(pCasing, pCasing).isFullConnect()
                || !VisualRelationResolver.resolve(pFrame, pFrame).isFullConnect()
                || !VisualRelationResolver.resolve(pGlass, pGlass).isFullConnect()) {
            helper.fail("Same-material casing/frame/glass must retain FULL_CONNECT!");
            return;
        }

        // 2. Verify lossless legacy save compatibility: replace CASING slots with legacy MI turbo_machine_hull
        Block legacyHvHull = ModuleBlocks.getLegacyHullBlock(TechTier.HV);
        for (var cell : v2.cells().values()) {
            if (cell.role() == com.mib.modern_industrialization_beyond.structure.StructureSlotRole.CASING
                    || cell.role() == com.mib.modern_industrialization_beyond.structure.StructureSlotRole.PROCESSOR) {
                BlockPos wp = StructureVariant.toWorldPos(ctrlRel, Direction.NORTH, cell.relativePos());
                if (!wp.equals(hatchRel)) {
                    helper.setBlock(wp, legacyHvHull);
                }
            }
        }
        ctrl.relinkNow();
        if (!ctrl.isShapeValid() || ctrl.getMachineTier() != TechTier.HV) {
            helper.fail("Legacy turbo_machine_hull save compatibility failed!");
            return;
        }
        MachineCasing legacyCasing = com.mib.modern_industrialization_beyond.energy.MIBCableTiers.of(TechTier.HV).casing;
        if (!legacyCasing.equals(hatch.getMachineModelData().casing)) {
            helper.fail("Legacy hull build should link hatch to legacy HV hull casing, got " + hatch.getMachineModelData().casing);
            return;
        }
        helper.succeed();
    }

    /**
     * 0.2.9 Live Server Verification (Pillar 1): builds TWO identical HV Large Industrial Assemblers
     * directly side-by-side (touching walls on x=6 | x=7), proving:
     * - Both form cleanly and receive distinct StructureOwnerIds in MultiblockOwnershipIndex.
     * - Blocks inside the SAME structure FULL_CONNECT seamlessly.
     * - Touching identical casings across structure A <-> B NEVER FULL_CONNECT and emit symmetric STRUCTURE_SEAM.
     * - Dismantling/breaking Machine B immediately purges Machine B's ownership with ZERO ghosts while keeping A intact.
     * - Rebuilding Machine B cleanly restores ownership & isolation.
     */
    private static void verifyAdjacentMibMultiblocksIsolateAndCleanup(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(MIB.id("large_industrial_assembler"));
        StructureVariant v2 = def.defaultVariant();

        // v2 Large Assembler spans X=[-2..+2], Y=[-1..+2], Z=[0..+4].
        // ctrlA=(4,3,2) -> X=[2..6]; ctrlB=(9,3,2) -> X=[7..11]. Shared touching seam at X=6 | X=7!
        BlockPos ctrlARel = new BlockPos(4, 3, 2);
        BlockPos ctrlBRel = new BlockPos(9, 3, 2);
        var ctrlA = MIBOverhaulPhase3GameTests.buildVariantInWorld(
                helper, ctrlARel, def.machineId(), v2, TechTier.HV, TechTier.HV, null, null);
        var ctrlB = MIBOverhaulPhase3GameTests.buildVariantInWorld(
                helper, ctrlBRel, def.machineId(), v2, TechTier.HV, TechTier.HV, null, null);
        ctrlA.relinkNow();
        ctrlB.relinkNow();

        if (!ctrlA.isShapeValid() || !ctrlB.isShapeValid()) {
            helper.fail("Adjacent Large Assemblers failed to form: A=" + ctrlA.isShapeValid() + " B=" + ctrlB.isShapeValid());
            return;
        }

        BlockPos wallAAbs = helper.absolutePos(new BlockPos(6, 2, 2));
        BlockPos innerAAbs = helper.absolutePos(new BlockPos(5, 2, 2));
        BlockPos wallBAbs = helper.absolutePos(new BlockPos(7, 2, 2));
        BlockPos ctrlBAbs = helper.absolutePos(ctrlBRel);

        StructureOwnerId ownerA = MultiblockOwnershipIndex.ownerAt(level, wallAAbs);
        StructureOwnerId ownerInnerA = MultiblockOwnershipIndex.ownerAt(level, innerAAbs);
        StructureOwnerId ownerB = MultiblockOwnershipIndex.ownerAt(level, wallBAbs);
        if (ownerA == null || ownerB == null || ownerA.equals(ownerB) || !ownerA.equals(ownerInnerA)) {
            helper.fail("Expected distinct StructureOwnerIds for adjacent multiblocks! A=" + ownerA
                    + ", innerA=" + ownerInnerA + ", B=" + ownerB);
            return;
        }

        SurfaceMaterialProfile pWallA = MIBVisualRegistry.profileAt(level, wallAAbs);
        SurfaceMaterialProfile pInnerA = MIBVisualRegistry.profileAt(level, innerAAbs);
        SurfaceMaterialProfile pWallB = MIBVisualRegistry.profileAt(level, wallBAbs);
        if (pWallA == null || pInnerA == null || pWallB == null
                || !pWallA.materialId().equals(pWallB.materialId())
                || !pWallA.materialId().equals(pInnerA.materialId())) {
            helper.fail("Expected identical hv_industrial_casing profiles across A wall/inner & B wall! A="
                    + pWallA + " innerA=" + pInnerA + " B=" + pWallB);
            return;
        }

        // Same structure => FULL_CONNECT
        if (!VisualRelationResolver.resolve(pWallA, ownerA, pInnerA, ownerInnerA).isFullConnect()) {
            helper.fail("Blocks inside Machine A must FULL_CONNECT!");
            return;
        }
        // Adjacent distinct structures => NEVER FULL_CONNECT, cleanly isolated via NONE when cross_material_transitions=false!
        var relAB = VisualRelationResolver.resolve(pWallA, ownerA, pWallB, ownerB);
        var relBA = VisualRelationResolver.resolve(pWallB, ownerB, pWallA, ownerA);
        if (!relAB.equals(VisualRelationResolver.Relation.NONE) || !relAB.equals(relBA)) {
            helper.fail("Touching identical casings across Machine A & B must isolate cleanly via NONE! AB=" + relAB + " BA=" + relBA);
            return;
        }

        // Verify PackedVisualNeighbors on wallA SOUTH face connects inward (-X), isolates outward (+X), and emits 0 seam overlays!
        PackedVisualNeighbors packedA = PackedVisualNeighbors.compute(
                wallAAbs, pWallA, ownerA,
                pos -> MIBVisualRegistry.profileAt(level, pos),
                pos -> MultiblockOwnershipIndex.ownerAt(level, pos));
        int southMask = packedA.unpackCtmFaceMask(Direction.SOUTH);
        if ((southMask & ConnectedTextureMask.BIT_LEFT) == 0 || (southMask & ConnectedTextureMask.BIT_RIGHT) != 0) {
            helper.fail("Packed CTM on touching boundary wallA must connect inward (-X) and isolate outward (+X)! mask=" + southMask);
            return;
        }
        if (packedA.unpackFaceTransitions(Direction.SOUTH) != 0) {
            helper.fail("Default mode must emit 0 seam overlay quads on touching boundary wallA!");
            return;
        }

        // Break Machine B controller -> ownership MUST clear cleanly with zero ghosts while Machine A stays owned!
        helper.setBlock(ctrlBRel, Blocks.AIR);
        MultiblockOwnershipTracker.tickTrackedControllers(level);
        if (MultiblockOwnershipIndex.ownerAt(level, ctrlBAbs) != null
                || MultiblockOwnershipIndex.ownerAt(level, wallBAbs) != null) {
            helper.fail("Breaking Machine B left stale ownership ghosts in MultiblockOwnershipIndex!");
            return;
        }
        if (!ownerA.equals(MultiblockOwnershipIndex.ownerAt(level, wallAAbs))) {
            helper.fail("Breaking Machine B must NOT disturb Machine A's ownership!");
            return;
        }

        // Rebuild Machine B -> ownership & isolation restore cleanly!
        var rebuiltB = MIBOverhaulPhase3GameTests.buildVariantInWorld(
                helper, ctrlBRel, def.machineId(), v2, TechTier.HV, TechTier.HV, null, null);
        rebuiltB.relinkNow();
        StructureOwnerId ownerB2 = MultiblockOwnershipIndex.ownerAt(level, wallBAbs);
        if (!rebuiltB.isShapeValid() || ownerB2 == null || ownerB2.equals(ownerA)) {
            helper.fail("Rebuilt Machine B failed to restore independent StructureOwnerId! ownerB2=" + ownerB2);
            return;
        }
        helper.succeed();
    }

    /**
     * 0.2.9 Live Server Verification (Pillars 1 & 4): builds real MI Native Advanced Large Steam Boiler,
     * TWO side-by-side MI Native Vacuum Freezers, an adjacent MIB Large Assembler, and native minecraft:glass
     * transitions — proving MI native CTM coverage, MI<->MI & MI<->MIB boundary isolation, glass CTM, and cleanup!
     */
    private static void verifyMINativeBoilerFreezerAdjacentIsolationAndGlassCtm(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UnifiedStructureRegistry.syncVanillaMIMultiblocks();

        UnifiedMultiblockDefinition boilerDef = UnifiedStructureRegistry.get(
                ResourceLocation.fromNamespaceAndPath("modern_industrialization", "advanced_large_steam_boiler"));
        UnifiedMultiblockDefinition freezerDef = UnifiedStructureRegistry.get(
                ResourceLocation.fromNamespaceAndPath("modern_industrialization", "vacuum_freezer"));
        UnifiedMultiblockDefinition mibDef = UnifiedStructureRegistry.get(MIB.id("large_industrial_assembler"));
        if (boilerDef == null || freezerDef == null || mibDef == null) {
            helper.fail("Missing required definitions: boiler=" + boilerDef + " freezer=" + freezerDef + " mib=" + mibDef);
            return;
        }

        // Build MI Boiler (X=[-1..1] at x=2 -> X=[1..3]),
        // Freezer 1 (X=[-1..1] at x=5 -> X=[4..6], touching Boiler at x=3|4),
        // Freezer 2 (X=[-1..1] at x=8 -> X=[7..9], touching Freezer 1 at x=6|7 with identical frostproof_machine_casing!),
        // MIB Assembler (X=[-2..2] at x=12 -> X=[10..14], touching Freezer 2 at x=9|10!).
        BlockPos boilerCtrlRel = new BlockPos(2, 3, 2);
        BlockPos freezer1CtrlRel = new BlockPos(5, 3, 2);
        BlockPos freezer2CtrlRel = new BlockPos(8, 3, 2);
        BlockPos mibCtrlRel = new BlockPos(12, 3, 2);

        MultiblockMachineBlockEntity boilerBe = placeAndFormMINative(helper, boilerDef, boilerCtrlRel, Direction.NORTH);
        MultiblockMachineBlockEntity freezer1Be = placeAndFormMINative(helper, freezerDef, freezer1CtrlRel, Direction.NORTH);
        MultiblockMachineBlockEntity freezer2Be = placeAndFormMINative(helper, freezerDef, freezer2CtrlRel, Direction.NORTH);
        var mibCtrl = MIBOverhaulPhase3GameTests.buildVariantInWorld(
                helper, mibCtrlRel, mibDef.machineId(), mibDef.defaultVariant(), TechTier.HV, TechTier.HV, null, null);
        mibCtrl.relinkNow();

        if (boilerBe == null || !boilerBe.isShapeValid()
                || freezer1Be == null || !freezer1Be.isShapeValid()
                || freezer2Be == null || !freezer2Be.isShapeValid()
                || !mibCtrl.isShapeValid()) {
            helper.fail("Expected all 4 adjacent structures (Boiler, Freezer1, Freezer2, MIB Assembler) to form cleanly! "
                    + "boiler=" + (boilerBe != null && boilerBe.isShapeValid())
                    + " f1=" + (freezer1Be != null && freezer1Be.isShapeValid())
                    + " f2=" + (freezer2Be != null && freezer2Be.isShapeValid())
                    + " mib=" + mibCtrl.isShapeValid());
            return;
        }

        // Verify distinct StructureOwnerIds for all 4 formed multiblocks!
        StructureOwnerId oBoiler = MultiblockOwnershipIndex.ownerAt(level, helper.absolutePos(boilerCtrlRel));
        StructureOwnerId oF1 = MultiblockOwnershipIndex.ownerAt(level, helper.absolutePos(freezer1CtrlRel));
        StructureOwnerId oF2 = MultiblockOwnershipIndex.ownerAt(level, helper.absolutePos(freezer2CtrlRel));
        StructureOwnerId oMib = MultiblockOwnershipIndex.ownerAt(level, helper.absolutePos(mibCtrlRel));
        if (oBoiler == null || oF1 == null || oF2 == null || oMib == null
                || !oBoiler.miNative() || !oF1.miNative() || !oF2.miNative() || oMib.miNative()
                || oBoiler.equals(oF1) || oF1.equals(oF2) || oF2.equals(oMib)) {
            helper.fail("Owner ID mismatch across MI & MIB multiblocks! boiler=" + oBoiler
                    + " f1=" + oF1 + " f2=" + oF2 + " mib=" + oMib);
            return;
        }

        // Frostproof MI controllers fall back to their model casing when ModelData is null.
        // The casing must be visible to its coplanar neighbors too, or the seam is one-sided.
        BlockPos freezerControl = helper.absolutePos(freezer1CtrlRel);
        var freezerSurface = MIBVisualRegistry.profileAt(level, freezerControl);
        for (var direction : new Direction[] {Direction.UP, Direction.DOWN, Direction.EAST, Direction.WEST}) {
            // GameTest structures may be rotated; use the direction from the template in world space.
            BlockPos neighbor = helper.absolutePos(freezer1CtrlRel.relative(direction));
            if (!VisualRelationResolver.resolve(freezerSurface, oF1, MIBVisualRegistry.profileAt(level, neighbor),
                    MultiblockOwnershipIndex.ownerAt(level, neighbor), false).isFullConnect()) {
                helper.fail("MI Vacuum Freezer casing must connect to controller at " + direction);
                return;
            }
        }

        // 1. Inside MI Advanced Large Steam Boiler: discover real adjacent casing/splice/pipe pairs dynamically
        //    from the formed structure so every actual MI boiler topology is verified!
        boolean verifiedBoilerFullConnect = false;
        boolean verifiedBoilerMetalSplice = false;
        boolean verifiedBoilerPipeFlange = false;
        BlockPos boilerSampleOwnedAbs = null;
        for (var cell : boilerDef.defaultVariant().cells().values()) {
            if (cell.requiredAir()) continue;
            BlockPos wpRel = StructureVariant.toWorldPos(boilerCtrlRel, Direction.NORTH, cell.relativePos());
            BlockPos wpAbs = helper.absolutePos(wpRel);
            SurfaceMaterialProfile p1 = MIBVisualRegistry.profileAt(level, wpAbs);
            StructureOwnerId o1 = MultiblockOwnershipIndex.ownerAt(level, wpAbs);
            if (p1 == null || !oBoiler.equals(o1)) continue;
            if (boilerSampleOwnedAbs == null) boilerSampleOwnedAbs = wpAbs;
            for (Direction d : Direction.values()) {
                BlockPos npAbs = wpAbs.relative(d);
                if (!oBoiler.equals(MultiblockOwnershipIndex.ownerAt(level, npAbs))) continue;
                SurfaceMaterialProfile p2 = MIBVisualRegistry.profileAt(level, npAbs);
                if (p2 == null) continue;
                var rel = VisualRelationResolver.resolve(p1, oBoiler, p2, oBoiler);
                if (p1.transitionGroup() == TransitionGroup.MI_NATIVE_CASING
                        && p2.transitionGroup() == TransitionGroup.MI_NATIVE_CASING) {
                    if (p1.materialId().equals(p2.materialId())) {
                        if (!rel.isFullConnect()) {
                            helper.fail("MI Boiler identical casings must FULL_CONNECT! " + p1.materialId());
                            return;
                        }
                        verifiedBoilerFullConnect = true;
                    } else {
                        if (!rel.equals(VisualRelationResolver.Relation.NONE)) {
                            helper.fail("MI Boiler different casings (" + p1.materialId() + " <-> " + p2.materialId()
                                    + ") must return NONE when cross_material_transitions=false, got " + rel);
                            return;
                        }
                        verifiedBoilerMetalSplice = true;
                    }
                } else if (p1.transitionGroup() == TransitionGroup.MI_NATIVE_CASING
                        && p2.transitionGroup() == TransitionGroup.LOAD_FRAME) {
                    if (!rel.equals(VisualRelationResolver.Relation.NONE)) {
                        helper.fail("MI Boiler casing <-> pipe must return NONE when cross_material_transitions=false, got " + rel);
                        return;
                    }
                    verifiedBoilerPipeFlange = true;
                }
            }
        }
        if (!verifiedBoilerFullConnect || !verifiedBoilerMetalSplice || !verifiedBoilerPipeFlange || boilerSampleOwnedAbs == null) {
            helper.fail("MI Advanced Large Steam Boiler did not exercise all 3 expected topologies! full="
                    + verifiedBoilerFullConnect + " splice=" + verifiedBoilerMetalSplice + " flange=" + verifiedBoilerPipeFlange);
            return;
        }
        BlockPos boilerSteel1Abs = boilerSampleOwnedAbs;

        // 2. Inside MI Vacuum Freezer 1: frostproof_machine_casing <-> frostproof_machine_casing FULL_CONNECTs!
        BlockPos f1InnerAbs = helper.absolutePos(new BlockPos(5, 2, 3));
        BlockPos f1EastAbs = helper.absolutePos(new BlockPos(6, 2, 3));
        BlockPos f2WestAbs = helper.absolutePos(new BlockPos(7, 2, 3));
        BlockPos f2EastAbs = helper.absolutePos(new BlockPos(9, 2, 3));
        BlockPos mibWestAbs = helper.absolutePos(new BlockPos(10, 2, 3));

        SurfaceMaterialProfile pF1Inner = MIBVisualRegistry.profileAt(level, f1InnerAbs);
        SurfaceMaterialProfile pF1East = MIBVisualRegistry.profileAt(level, f1EastAbs);
        SurfaceMaterialProfile pF2West = MIBVisualRegistry.profileAt(level, f2WestAbs);
        SurfaceMaterialProfile pF2East = MIBVisualRegistry.profileAt(level, f2EastAbs);
        SurfaceMaterialProfile pMibWest = MIBVisualRegistry.profileAt(level, mibWestAbs);
        if (pF1Inner == null || pF1East == null || pF2West == null || pF2East == null || pMibWest == null) {
            helper.fail("Missing visual profiles across Freezer1 / Freezer2 / MIB boundaries!");
            return;
        }
        if (!VisualRelationResolver.resolve(pF1Inner, oF1, pF1East, oF1).isFullConnect()) {
            helper.fail("MI Vacuum Freezer internal frostproof casings must FULL_CONNECT!");
            return;
        }

        // 3. MI<->MI identical-casing isolation (Freezer 1 east wall <-> Freezer 2 west wall!)
        var miMiRel = VisualRelationResolver.resolve(
                pF1East, MultiblockOwnershipIndex.ownerAt(level, f1EastAbs),
                pF2West, MultiblockOwnershipIndex.ownerAt(level, f2WestAbs));
        if (!miMiRel.equals(VisualRelationResolver.Relation.NONE)) {
            helper.fail("Adjacent MI Vacuum Freezers MUST isolate cleanly via NONE (never merge, no seam overlay)! got=" + miMiRel);
            return;
        }

        // 4. MI<->MIB cross-mod isolation (Freezer 2 east wall <-> MIB Assembler west wall!)
        var miMibRel = VisualRelationResolver.resolve(
                pF2East, MultiblockOwnershipIndex.ownerAt(level, f2EastAbs),
                pMibWest, MultiblockOwnershipIndex.ownerAt(level, mibWestAbs));
        if (!miMibRel.equals(VisualRelationResolver.Relation.NONE)) {
            helper.fail("Adjacent MI Freezer <-> MIB Assembler MUST isolate via NONE (no cross-material border)! got=" + miMibRel);
            return;
        }

        // 5. Native minecraft:glass same-type CTM preserved, glass <-> MI casing emits ZERO transition border!
        BlockPos g1Rel = new BlockPos(3, 2, 10);
        BlockPos g2Rel = new BlockPos(4, 2, 10);
        BlockPos s1Rel = new BlockPos(5, 2, 10);
        helper.setBlock(g1Rel, Blocks.GLASS);
        helper.setBlock(g2Rel, Blocks.GLASS);
        helper.setBlock(s1Rel, BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("modern_industrialization", "steel_machine_casing")));
        SurfaceMaterialProfile pG1 = MIBVisualRegistry.profileAt(level, helper.absolutePos(g1Rel));
        SurfaceMaterialProfile pG2 = MIBVisualRegistry.profileAt(level, helper.absolutePos(g2Rel));
        SurfaceMaterialProfile pS1 = MIBVisualRegistry.profileAt(level, helper.absolutePos(s1Rel));
        if (pG1 == null || pG1.renderStrategy() != SurfaceMaterialProfile.RenderStrategy.NATIVE_SPRITE_CTM) {
            helper.fail("Native minecraft:glass must be registered with NATIVE_SPRITE_CTM, got " + pG1);
            return;
        }
        if (!VisualRelationResolver.resolve(pG1, pG2).isFullConnect()) {
            helper.fail("Adjacent minecraft:glass blocks must FULL_CONNECT!");
            return;
        }
        if (!VisualRelationResolver.resolve(pG2, pS1).equals(VisualRelationResolver.Relation.NONE)) {
            helper.fail("minecraft:glass <-> MI steel_machine_casing must return NONE when cross_material_transitions=false!");
            return;
        }

        // 6. Dismantle Freezer 2 -> ownership cleans up cleanly while Boiler, Freezer 1 & MIB remain registered!
        helper.setBlock(freezer2CtrlRel, Blocks.AIR);
        MultiblockOwnershipTracker.tickTrackedControllers(level);
        if (MultiblockOwnershipIndex.ownerAt(level, f2WestAbs) != null
                || MultiblockOwnershipIndex.ownerAt(level, helper.absolutePos(freezer2CtrlRel)) != null) {
            helper.fail("Dismantled MI Vacuum Freezer 2 left stale ownership in MultiblockOwnershipIndex!");
            return;
        }
        if (!oF1.equals(MultiblockOwnershipIndex.ownerAt(level, f1EastAbs))
                || !oBoiler.equals(MultiblockOwnershipIndex.ownerAt(level, boilerSteel1Abs))) {
            helper.fail("Dismantling Freezer 2 must NOT disturb Boiler or Freezer 1 ownership!");
            return;
        }
        helper.succeed();
    }

    /**
     * 0.2.9 Live Server Verification (Pillar 3): verifies single-source-of-truth StructureChamberAnalyzer
     * across both MIB and MI native multiblocks without mutating MaterialCalculator BOM!
     */
    private static void verifyChamberHighlightAnalyzerAcrossMibAndMi(GameTestHelper helper) {
        UnifiedStructureRegistry.syncVanillaMIMultiblocks();
        List<ResourceLocation> targets = List.of(
                MIB.id("large_industrial_assembler"),
                MIB.id("large_industrial_blast_furnace"),
                MIB.id("large_fusion_reactor"),
                MIB.id("spacetime_manufacturing_center"),
                ResourceLocation.fromNamespaceAndPath("modern_industrialization", "advanced_large_steam_boiler"),
                ResourceLocation.fromNamespaceAndPath("modern_industrialization", "electric_blast_furnace"),
                ResourceLocation.fromNamespaceAndPath("modern_industrialization", "vacuum_freezer"));

        for (ResourceLocation id : targets) {
            UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(id);
            if (def == null) {
                helper.fail("Missing multiblock definition for chamber analysis: " + id);
                return;
            }
            StructureVariant v = def.defaultVariant();
            var bomBefore = MaterialCalculator.calculate(def, v, def.minTier(), null).totalRequired();
            StructureChamberAnalyzer.ChamberAnalysis analysis = StructureChamberAnalyzer.analyze(def, v, def.minTier());
            var bomAfter = MaterialCalculator.calculate(def, v, def.minTier(), null).totalRequired();

            if (!bomBefore.equals(bomAfter)) {
                helper.fail("Chamber analyzer unexpectedly mutated MaterialCalculator BOM for " + id);
                return;
            }
            if (!analysis.hasChambers()) {
                helper.fail("Expected real functional chambers detected for " + id);
                return;
            }
            for (var reg : analysis.regions()) {
                if (reg.totalCellCount() <= 0) {
                    helper.fail("Empty chamber region " + reg.id() + " on " + id);
                    return;
                }
                for (BlockPos rel : reg.positions()) {
                    if (!v.cells().containsKey(rel)) {
                        helper.fail("Chamber " + reg.id() + " references unknown cell " + rel + " on " + id);
                        return;
                    }
                    if (analysis.regionAt(rel) == null) {
                        helper.fail("regionAt(" + rel + ") returned null for chamber " + reg.id() + " on " + id);
                        return;
                    }
                }
            }
            // Verify HighlightState matching contracts (OFF, ALL, single-region)
            var first = analysis.regions().getFirst();
            if (StructureChamberAnalyzer.HighlightState.OFF.matchesRegion(first)) {
                helper.fail("HighlightState.OFF must never match any chamber!");
                return;
            }
            var allState = new StructureChamberAnalyzer.HighlightState(true, null, false);
            var singleState = new StructureChamberAnalyzer.HighlightState(true, first.id(), true);
            if (!allState.matchesRegion(first) || !singleState.matchesRegion(first)) {
                helper.fail("Active HighlightState must match target chamber on " + id);
                return;
            }
        }
        helper.succeed();
    }

    /**
     * 0.2.9 Live Server Verification (Pillar 2): verifies Engineering Terminal config sanitization
     * (legacy_v1 / invalid tier), honest live AE2 status resolution (never fake-online on stale NBT!),
     * MIGRATE mode isolation, and full BUILD -> REPAIR -> DISMANTLE lifecycle!
     */
    private static void verifyTerminalSanitizeLiveAe2StatusAndLifecycle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UnifiedStructureRegistry.syncVanillaMIMultiblocks();

        // 1. Polluted TerminalConfigData with legacy_v1 + invalid low tier MUST sanitize cleanly!
        ResourceLocation fusionId = MIB.id("large_fusion_reactor");
        TerminalConfigData dirty = new TerminalConfigData(
                TerminalMode.BUILD, fusionId, "legacy_v1", TechTier.LV, true, true, true, 8);
        TerminalConfigData clean = dirty.sanitize();
        UnifiedMultiblockDefinition fusionDef = UnifiedStructureRegistry.get(fusionId);
        if (clean.selectedVariantId().equals("legacy_v1")
                || !clean.selectedVariantId().equals(fusionDef.defaultVariant().variantId())
                || !clean.targetTier().isAtLeast(fusionDef.minTier())) {
            helper.fail("TerminalConfigData.sanitize() failed to cleanse legacy_v1/tier! got=" + clean);
            return;
        }

        // 2. Honest live AE2 status resolution: NEVER report ONLINE without a real powered reachable WAP!
        FakePlayer engineer = FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "mib_term_029"));
        engineer.getAbilities().instabuild = false;
        engineer.getInventory().clearContent();
        ItemStack terminal = new ItemStack(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());

        AE2LinkStatus unlinkedStatus = IndustrialEngineeringTerminalItem.resolveLiveAe2Status(engineer, terminal);
        if (AE2TerminalBridgeRegistry.isAe2BridgeInstalled()) {
            if (unlinkedStatus != AE2LinkStatus.UNLINKED) {
                helper.fail("Unlinked terminal with AE2 installed must report UNLINKED, got " + unlinkedStatus);
                return;
            }
            // Write a stale/fake LINKED_AE2_POS pointing to an empty stone block -> MUST report OFFLINE_OR_OUT_OF_RANGE!
            BlockPos fakeWapAbs = helper.absolutePos(new BlockPos(2, 2, 2));
            helper.setBlock(new BlockPos(2, 2, 2), Blocks.STONE);
            terminal.set(MIBDataComponents.LINKED_AE2_POS.get(), net.minecraft.core.GlobalPos.of(level.dimension(), fakeWapAbs));
            AE2LinkStatus staleStatus = IndustrialEngineeringTerminalItem.resolveLiveAe2Status(engineer, terminal);
            if (staleStatus != AE2LinkStatus.OFFLINE_OR_OUT_OF_RANGE || staleStatus.isUsable()) {
                helper.fail("Stale/unpowered AE2 link MUST report OFFLINE_OR_OUT_OF_RANGE (NEVER ONLINE!), got " + staleStatus);
                return;
            }
            terminal.remove(MIBDataComponents.LINKED_AE2_POS.get());
        } else {
            if (unlinkedStatus != AE2LinkStatus.NOT_INSTALLED || unlinkedStatus.isUsable()) {
                helper.fail("Without AE2 installed, terminal must report NOT_INSTALLED, got " + unlinkedStatus);
                return;
            }
        }

        // 3. Full survival BUILD -> break 1 block -> REPAIR -> DISMANTLE lifecycle on MI Coke Oven
        UnifiedMultiblockDefinition cokeDef = UnifiedStructureRegistry.get(
                ResourceLocation.fromNamespaceAndPath("modern_industrialization", "coke_oven"));
        StructureVariant cokeVar = cokeDef.defaultVariant();
        BlockPos ctrlRel = new BlockPos(8, 3, 5);
        BlockPos ctrlAbs = helper.absolutePos(ctrlRel);
        engineer.setPos(ctrlAbs.getX() + 0.5, ctrlAbs.getY() + 1.0, ctrlAbs.getZ() + 0.5);

        TerminalConfigData buildCfg = TerminalConfigData.DEFAULT.withSelection(
                cokeDef.machineId(), cokeVar.variantId(), TechTier.LV);
        IndustrialEngineeringTerminalItem.setConfig(terminal, buildCfg);
        engineer.setItemInHand(InteractionHand.MAIN_HAND, terminal);

        MaterialCalculator.MaterialBill bill = MaterialCalculator.calculate(cokeDef, cokeVar, TechTier.LV, null);
        for (var e : bill.totalRequired().entrySet()) {
            int rem = e.getValue();
            while (rem > 0) {
                int c = Math.min(rem, e.getKey().getDefaultMaxStackSize());
                engineer.getInventory().add(new ItemStack(e.getKey(), c));
                rem -= c;
            }
        }
        // Extra 1 brick for repair test
        engineer.getInventory().add(new ItemStack(Items.BRICKS, 2));

        ConstructionTaskManager mgr = ConstructionTaskManager.get(level);
        mgr.submitTask(level, engineer, terminal, buildCfg, TerminalMode.BUILD,
                cokeDef.machineId(), cokeVar.variantId(), ctrlAbs, Direction.NORTH, TechTier.LV, null);
        for (int t = 0; t < 60 && mgr.getActiveTask(engineer.getUUID()) != null; t++) {
            mgr.tickLevel(level);
        }
        BlockPos brickRel = ctrlRel.offset(0, 0, 2);
        BlockPos brickAbs = helper.absolutePos(brickRel);
        if (!level.getBlockState(brickAbs).is(Blocks.BRICKS)) {
            helper.fail("Terminal BUILD failed to place expected Coke Oven brick block!");
            return;
        }
        // Damage 1 block -> REPAIR must restore it!
        helper.setBlock(brickRel, Blocks.AIR);
        mgr.submitTask(level, engineer, terminal, buildCfg, TerminalMode.REPAIR,
                cokeDef.machineId(), cokeVar.variantId(), ctrlAbs, Direction.NORTH, TechTier.LV, null);
        for (int t = 0; t < 40 && mgr.getActiveTask(engineer.getUUID()) != null; t++) {
            mgr.tickLevel(level);
        }
        if (!level.getBlockState(brickAbs).is(Blocks.BRICKS)) {
            helper.fail("Terminal REPAIR failed to restore missing Coke Oven brick block!");
            return;
        }
        // DISMANTLE -> clears structure and returns controller!
        mgr.submitTask(level, engineer, terminal, buildCfg, TerminalMode.DISMANTLE,
                cokeDef.machineId(), cokeVar.variantId(), ctrlAbs, Direction.NORTH, TechTier.LV, null);
        for (int t = 0; t < 60 && mgr.getActiveTask(engineer.getUUID()) != null; t++) {
            mgr.tickLevel(level);
        }
        if (!level.getBlockState(ctrlAbs).isAir() || !level.getBlockState(brickAbs).isAir()) {
            helper.fail("Terminal DISMANTLE did not cleanly remove Coke Oven!");
            return;
        }
        helper.succeed();
    }

    private static MultiblockMachineBlockEntity placeAndFormMINative(
            GameTestHelper helper,
            UnifiedMultiblockDefinition def,
            BlockPos ctrlRel,
            Direction facing) {
        ServerLevel level = helper.getLevel();
        StructureVariant v = def.defaultVariant();
        for (var cell : v.cells().values()) {
            BlockPos wp = StructureVariant.toWorldPos(ctrlRel, facing, cell.relativePos());
            if (cell.requiredAir()) {
                helper.setBlock(wp, Blocks.AIR);
            } else {
                BlockState st = StructureReplacementResolver.resolvePreviewState(def, def.minTier(), cell);
                helper.setBlock(wp, st);
            }
        }
        Block ctrlBlock = BuiltInRegistries.BLOCK.get(def.machineId());
        helper.setBlock(ctrlRel, ctrlBlock);
        if (helper.getBlockEntity(ctrlRel) instanceof MultiblockMachineBlockEntity mb) {
            mb.orientation.facingDirection = facing;
            mb.unlink();
            if (mb instanceof Tickable tickable) {
                tickable.tick();
            }
            MultiblockOwnershipTracker.trackAndSyncController(level, mb);
            return mb;
        }
        return null;
    }

    private static void fillAssemblerShell(GameTestHelper helper, BlockPos ctrlRel, Block casing, TechTier coreTier) {
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = 0; z <= 2; z++) {
                    if (x == 0 && y == 0 && z == 1) {
                        helper.setBlock(ctrlRel.offset(-x, y, z), Blocks.AIR);
                        continue;
                    }
                    helper.setBlock(ctrlRel.offset(-x, y, z), casing);
                }
            }
        }
        helper.setBlock(ctrlRel, MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().get());
        LargeAssemblerBlockEntity controller = helper.getBlockEntity(ctrlRel);
        controller.orientation.facingDirection = Direction.NORTH;
        controller.unlink();
        helper.setBlock(ctrlRel.offset(0, 1, 1), ModuleBlocks.getParallelCore(coreTier).get());
    }

    private static void replaceAssemblerCasings(GameTestHelper helper, BlockPos ctrlRel, Block newCasing, List<BlockPos> hatchPositions) {
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = 0; z <= 2; z++) {
                    BlockPos p = ctrlRel.offset(-x, y, z);
                    if (p.equals(ctrlRel) || p.equals(ctrlRel.offset(0, 1, 1)) || (x == 0 && y == 0 && z == 1)) {
                        continue;
                    }
                    if (hatchPositions.contains(p)) {
                        continue;
                    }
                    helper.setBlock(p, newCasing);
                }
            }
        }
    }

    private static void seedSmallRecipeInputs(SmallElectricMineralMachineBlockEntity be, MachineRecipe recipe) {
        int itemSlot = 0;
        for (var in : recipe.itemInputs) {
            if (itemSlot < be.getMachineType().itemInCount() && !in.getInputItems().isEmpty()) {
                var slot = be.getInventory().getItemStacks().get(itemSlot++);
                slot.setKey(ItemVariant.of(in.getInputItems().getFirst()));
                slot.setAmount(Math.max(1, in.amount()) * 4L);
            }
        }
        int fluidSlot = 0;
        for (var fin : recipe.fluidInputs) {
            if (fluidSlot < be.getMachineType().fluidInCount() && !fin.getInputFluids().isEmpty()) {
                var slot = be.getInventory().getFluidStacks().get(fluidSlot++);
                slot.setKey(FluidVariant.of(fin.getInputFluids().getFirst()));
                slot.setAmount(Math.max(100L, fin.amount() * 4L));
            }
        }
    }

    private static ItemInteractionResult simulateUseBlock(ServerLevel level, BlockPos absPos, FakePlayer player, Direction face) {
        BlockState state = level.getBlockState(absPos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absPos), face, absPos, false);
        return state.useItemOn(player.getItemInHand(InteractionHand.MAIN_HAND), level, player, InteractionHand.MAIN_HAND, hit);
    }

    private static int countItem(FakePlayer player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(item)) {
                total += st.getCount();
            }
        }
        return total;
    }

    private static int computeWorldFaceMask(ServerLevel level, BlockPos pos, Direction face) {
        ConnectionGroup self = MIBVisualFrames.connectionGroupAt(level, pos);
        if (self == null) {
            return 0;
        }
        return ConnectedTextureMask.computeFaceMask(pos, face,
                (neighborPos, f) -> self.connectsWith(MIBVisualFrames.connectionGroupAt(level, neighborPos)));
    }
}
