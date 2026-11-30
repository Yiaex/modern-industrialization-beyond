package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.compat.rei.machines.ReiMachineRecipes;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
import aztech.modern_industrialization.machines.init.MIMachineRecipeTypes;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import aztech.modern_industrialization.util.Simulation;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBItems;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.energy.MIBEnergyHatches;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.material.MIBMaterials;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.machines.BeyondShapeFactory;
import com.mib.modern_industrialization_beyond.multiblock.machines.GenericBeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.processing.BatchState;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.progression.TierGateValidator;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import org.jetbrains.annotations.Nullable;

@GameTestHolder(MIB.ID)
public final class MIBPhase6GameTests {
    private MIBPhase6GameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generatePhase6Tests() {
        return List.of(
                test("phase6_iv_to_st_centers_and_energy_hatches", MIBPhase6GameTests::verifyCentersAndEnergyHatches),
                test("phase6_iv_zpm_st_progression_execution", MIBPhase6GameTests::verifyProgressionExecution),
                test("phase6_anti_bypass_vanilla_rebind_and_blacklist", MIBPhase6GameTests::verifyAntiBypassAndBlacklist));
    }

    private static TestFunction test(String name, Consumer<GameTestHelper> body) {
        return new TestFunction(
                "defaultBatch",
                MIB.ID + "." + name,
                MIB.id("empty").toString(),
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

    private static void verifyCentersAndEnergyHatches(GameTestHelper helper) {
        // Confirm all 20 registered MIB machines have REI shape previews
        Set<ResourceLocation> reiMachines = ReiMachineRecipes.multiblockShapes.stream()
                .map(ReiMachineRecipes.MultiblockShape::machine)
                .collect(Collectors.toSet());
        if (MIBMachines.allControllerBlocks().size() < 20) {
            helper.fail("Expected at least 20 registered MIB multiblock machines, got "
                    + MIBMachines.allControllerBlocks().size());
            return;
        }
        for (var ctrl : MIBMachines.allControllerBlocks()) {
            if (!reiMachines.contains(ctrl.getId())) {
                helper.fail("Missing REI shape preview for " + ctrl.getId());
                return;
            }
        }

        // Form all 7 Phase 6 IV..ST centers using matching tier MIB Energy Hatches
        if (buildCenter(helper, MIBMachines.PRECISION_MANUFACTURING_CENTER.block().get(),
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, TechTier.IV, ModuleBlocks.CLEANROOM_FILTER_MODULE.get(),
                MIBEnergyHatches.IV_ENERGY.input().block().get()) == null) return;
        if (buildCenter(helper, MIBMachines.NANO_MANUFACTURING_CENTER.block().get(),
                BeyondShapeFactory.Layout.TALL_3X4X3, TechTier.LUV, null,
                MIBEnergyHatches.LUV_ENERGY.input().block().get()) == null) return;
        if (buildCenter(helper, MIBMachines.PLASMA_PROCESSING_CENTER.block().get(),
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, TechTier.ZPM, ModuleBlocks.SUPERALLOY_COIL.get(),
                MIBEnergyHatches.ZPM_ENERGY.input().block().get()) == null) return;
        if (buildCenter(helper, MIBMachines.LARGE_FUSION_REACTOR.block().get(),
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, TechTier.ZPM, ModuleBlocks.CRYOGENIC_FLUX_COOLING_MODULE.get(),
                MIBEnergyHatches.ZPM_ENERGY.input().block().get()) == null) return;
        if (buildCenter(helper, MIBMachines.QUANTUM_MANUFACTURING_CENTER.block().get(),
                BeyondShapeFactory.Layout.ASSEMBLY_LINE_5X3X3, TechTier.QT, null,
                MultiblockHatches.SUPERCONDUCTOR_ENERGY.input().asBlock()) == null) return;
        if (buildCenter(helper, MIBMachines.LARGE_MATTER_REPLICATOR.block().get(),
                BeyondShapeFactory.Layout.TALL_3X4X3, TechTier.QT, null,
                MultiblockHatches.SUPERCONDUCTOR_ENERGY.input().asBlock()) == null) return;

        Rig stRig = buildCenter(helper, MIBMachines.SPACETIME_MANUFACTURING_CENTER.block().get(),
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, TechTier.ST, ModuleBlocks.DIMENSIONAL_ANCHOR_MODULE.get(),
                MIBEnergyHatches.ST_ENERGY.input().block().get());
        if (stRig == null) return;

        // Verify ST Energy Hatch 64-bit capacity (> 600 billion EU without overflow!)
        long stCapacity = stRig.energyInput.getEnergyComponent().getCapacity();
        if (stCapacity < 600_000_000_000L) {
            helper.fail("ST Energy Input Hatch capacity overflowed or too low: " + stCapacity);
            return;
        }
        helper.succeed();
    }

    private static void verifyProgressionExecution(GameTestHelper helper) {
        // 1. IV Precision Manufacturing Center (Cleanroom 1)
        Rig ivRig = buildCenter(helper, MIBMachines.PRECISION_MANUFACTURING_CENTER.block().get(),
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, TechTier.IV, ModuleBlocks.CLEANROOM_FILTER_MODULE.get(),
                MIBEnergyHatches.IV_ENERGY.input().block().get());
        if (ivRig == null) return;
        ivRig.itemInput.getInventory().getItemStacks().get(0)
                .setKey(ItemVariant.of(BuiltInRegistries.ITEM.get(MI.id("silicon_ingot"))));
        ivRig.itemInput.getInventory().getItemStacks().get(0).setAmount(2);
        if (!runUntilIdle(helper, ivRig, 400)) return;
        var ivOut = ivRig.itemOutput.getInventory().getItemStacks().getFirst();
        if (ivOut.getAmount() != 1 || !ivOut.getResource().isOf(MIBMaterials.HIGH_PURITY_SILICON_INGOT.get())) {
            helper.fail("IV Precision Center expected High-Purity Silicon Ingot, got " + ivOut.getResource());
            return;
        }

        // 2. ZPM Large Fusion Reactor (Cooling Level 2)
        Rig fusionRig = buildCenter(helper, MIBMachines.LARGE_FUSION_REACTOR.block().get(),
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, TechTier.ZPM, ModuleBlocks.CRYOGENIC_FLUX_COOLING_MODULE.get(),
                MIBEnergyHatches.ZPM_ENERGY.input().block().get());
        if (fusionRig == null) return;
        fusionRig.fluidInput1.getInventory().getFluidStacks().get(0)
                .setKey(FluidVariant.of(BuiltInRegistries.FLUID.get(MI.id("deuterium"))));
        fusionRig.fluidInput1.getInventory().getFluidStacks().get(0).setAmount(500L);
        fusionRig.fluidInput2.getInventory().getFluidStacks().get(0)
                .setKey(FluidVariant.of(BuiltInRegistries.FLUID.get(MI.id("tritium"))));
        fusionRig.fluidInput2.getInventory().getFluidStacks().get(0).setAmount(500L);
        if (!runUntilIdle(helper, fusionRig, 400)) return;
        long plasmaAmount = 0L;
        for (FluidHatch fh : List.of(fusionRig.fluidOutput1, fusionRig.fluidOutput2)) {
            for (var fs : fh.getInventory().getFluidStacks()) {
                if (fs.getResource().isOf(MIBFluids.HIGH_ENERGY_PLASMA.source().get())) {
                    plasmaAmount += fs.getAmount();
                }
            }
        }
        if (plasmaAmount != 1000L) {
            helper.fail("ZPM Large Fusion Reactor expected 1000mB High-Energy Plasma across fluid output hatches, got "
                    + plasmaAmount);
            return;
        }

        // 3. ST Spacetime Manufacturing Center (Dimensional Anchor 1, 134,217,728 EU/t recipe!)
        Rig stRig = buildCenter(helper, MIBMachines.SPACETIME_MANUFACTURING_CENTER.block().get(),
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, TechTier.ST, ModuleBlocks.DIMENSIONAL_ANCHOR_MODULE.get(),
                MIBEnergyHatches.ST_ENERGY.input().block().get());
        if (stRig == null) return;
        stRig.itemInput.getInventory().getItemStacks().get(0)
                .setKey(ItemVariant.of(MIBMaterials.DENSE_UU_CRYSTAL.get()));
        stRig.itemInput.getInventory().getItemStacks().get(0).setAmount(2);
        stRig.itemInput.getInventory().getItemStacks().get(1)
                .setKey(ItemVariant.of(MIBMaterials.NEUTRON_RESISTANT_ALLOY_PLATE.get()));
        stRig.itemInput.getInventory().getItemStacks().get(1).setAmount(4);
        stRig.fluidInput1.getInventory().getFluidStacks().get(0)
                .setKey(FluidVariant.of(MIBFluids.DENSE_UU_MATTER.source().get()));
        stRig.fluidInput1.getInventory().getFluidStacks().get(0).setAmount(1000L);
        if (!runUntilIdle(helper, stRig, 400)) return;

        boolean gotAntimatter = false;
        boolean gotExotic = false;
        boolean gotSpacetimeAlloy = false;
        for (var s : stRig.itemOutput.getInventory().getItemStacks()) {
            if (s.getResource().isOf(MIBMaterials.ANTIMATTER_CONTAINMENT_CELL.get()) && s.getAmount() >= 1) gotAntimatter = true;
            if (s.getResource().isOf(MIBMaterials.EXOTIC_MATTER_CORE.get()) && s.getAmount() >= 1) gotExotic = true;
            if (s.getResource().isOf(MIBMaterials.SPACETIME_STABILIZED_ALLOY_PLATE.get()) && s.getAmount() >= 2) gotSpacetimeAlloy = true;
        }
        if (!gotAntimatter || !gotExotic || !gotSpacetimeAlloy) {
            helper.fail("ST Spacetime Center missing expected endgame outputs!");
            return;
        }
        helper.succeed();
    }

    private static void verifyAntiBypassAndBlacklist(GameTestHelper helper) {
        // 1. Verify vanilla MI high-tier assembler recipes CANNOT bypass on EV tier (#21)
        List<ResourceLocation> zpmOrHigherVanillaRecipes = List.of(
                MI.id("assembler_generated/electric_age/machine/fusion_reactor"),
                MI.id("assembler_generated/electric_age/casing/quantum_machine_casing"),
                MI.id("electric_age/circuit/assembler/quantum_circuit_board"),
                MI.id("assembler_generated/electric_age/circuit/craft/quantum_circuit"),
                MI.id("assembler_generated/electric_age/hull/quantum_machine_hull"),
                MI.id("electric_age/upgrades/quantum"),
                MI.id("electric_age/machine/assembler/replicator"));

        for (ResourceLocation id : zpmOrHigherVanillaRecipes) {
            RecipeHolder<MachineRecipe> holder =
                    RecipeLookupCache.getById(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, id);
            if (holder == null) {
                helper.fail("Expected overridden vanilla MI recipe to exist: " + id);
                return;
            }
            if (TierGateValidator.canMachineRunRecipe(TechTier.EV, MIBCableTiers.getEffectiveEu(TechTier.EV), holder.value())) {
                helper.fail("Anti-bypass violation (#21): EV tier must NOT be able to run " + id);
                return;
            }
            if (TierGateValidator.canMachineRunRecipe(TechTier.IV, MIBCableTiers.getEffectiveEu(TechTier.IV), holder.value())) {
                helper.fail("Anti-bypass violation (#21): IV tier must NOT be able to run " + id);
                return;
            }
        }

        // Confirm QT tier CAN run replicator & quantum_upgrade, while ZPM CANNOT run QT-gated replicator
        RecipeHolder<MachineRecipe> replicatorHolder = RecipeLookupCache.getById(
                helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, MI.id("electric_age/machine/assembler/replicator"));
        if (TierGateValidator.canMachineRunRecipe(TechTier.ZPM, MIBCableTiers.getEffectiveEu(TechTier.ZPM), replicatorHolder.value())) {
            helper.fail("Anti-bypass violation (#21): ZPM tier must NOT be able to run QT-gated replicator recipe");
            return;
        }
        if (!TierGateValidator.canMachineRunRecipe(TechTier.QT, MIBCableTiers.getEffectiveEu(TechTier.QT), replicatorHolder.value())) {
            helper.fail("QT tier MUST be able to run replicator recipe");
            return;
        }

        // 2. Verify crafting table overrides require MIB progression prerequisites (no EV shortcut)
        var craftingFusion = helper.getLevel().getRecipeManager().byKey(MI.id("electric_age/machine/fusion_reactor_asbl"));
        if (craftingFusion.isEmpty()
                || craftingFusion.get().value().getIngredients().stream()
                        .noneMatch(ing -> ing.test(new ItemStack(MIBMaterials.FUSION_CONTROL_CORE.get())))) {
            helper.fail("Vanilla crafting fusion_reactor_asbl must require MIB Fusion Control Core!");
            return;
        }
        var craftingQuantumHull = helper.getLevel().getRecipeManager().byKey(MI.id("electric_age/hull/quantum_machine_hull_asbl"));
        if (craftingQuantumHull.isEmpty()
                || craftingQuantumHull.get().value().getIngredients().stream()
                        .noneMatch(ing -> ing.test(new ItemStack(MIBMaterials.QUANTUM_COMPUTE_CORE.get())))) {
            helper.fail("Vanilla crafting quantum_machine_hull_asbl must require MIB Quantum Compute Core!");
            return;
        }

        // 3. Verify Replicator Item & Fluid Blacklist enforcement (#21)
        List<ItemStack> blacklistedItems = List.of(
                new ItemStack(MIBMaterials.ANTIMATTER_CONTAINMENT_CELL.get()),
                new ItemStack(MIBMaterials.EXOTIC_MATTER_CORE.get()),
                new ItemStack(MIBMaterials.SPACETIME_STABILIZED_ALLOY_PLATE.get()),
                new ItemStack(MIBMaterials.QUANTUM_COMPUTE_CORE.get()),
                new ItemStack(ModuleBlocks.getMulticoreProcessor(TechTier.ST).get()),
                new ItemStack(MIBMachines.SPACETIME_MANUFACTURING_CENTER.block().get()),
                new ItemStack(MIBItems.PROCESS_MEMORY_CHIP.get()));
        for (ItemStack stack : blacklistedItems) {
            if (TierGateValidator.canReplicateItem(stack)) {
                helper.fail("Replicator blacklist violation (#21): item must be blacklisted: " + stack);
                return;
            }
        }
        if (!TierGateValidator.canReplicateItem(new ItemStack(Items.IRON_INGOT))) {
            helper.fail("Normal iron ingot should remain replicable");
            return;
        }

        if (TierGateValidator.canReplicateFluid(MIBFluids.HIGH_ENERGY_PLASMA.source().get())
                || TierGateValidator.canReplicateFluid(MIBFluids.DENSE_UU_MATTER.source().get())
                || TierGateValidator.canReplicateFluid(MIBFluids.LIQUID_ANTIMATTER.source().get())
                || TierGateValidator.canReplicateFluid(MIBFluids.SPACETIME_FLUX.source().get())) {
            helper.fail("Replicator fluid blacklist violation (#21): ZPM/QT/ST fluids must be blacklisted!");
            return;
        }
        if (!TierGateValidator.canReplicateFluid(Fluids.WATER)) {
            helper.fail("Normal water should not be fluid-blacklisted");
            return;
        }

        helper.succeed();
    }

    private record Rig(
            GenericBeyondMultiblockBlockEntity controller,
            ItemHatch itemInput,
            ItemHatch itemOutput,
            FluidHatch fluidInput1,
            FluidHatch fluidInput2,
            FluidHatch fluidOutput1,
            FluidHatch fluidOutput2,
            EnergyHatch energyInput) {}

    @Nullable
    private static Rig buildCenter(
            GameTestHelper helper,
            Block controllerBlock,
            BeyondShapeFactory.Layout layout,
            TechTier tier,
            @Nullable Block specialModuleBlock,
            Block energyHatchBlock) {
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 8; y++) {
                for (int z = 0; z < 8; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }

        BlockPos ctrlRel = new BlockPos(3, 2, 2);
        Block casing = ModuleBlocks.getCasingBlock(tier);
        int xHalf = layout == BeyondShapeFactory.Layout.ASSEMBLY_LINE_5X3X3 ? 2 : 1;
        int maxY = switch (layout) {
            case COMPACT_3X3X3, ASSEMBLY_LINE_5X3X3 -> 1;
            case TALL_3X4X3, RING_MODULE_3X4X3 -> 2;
            case TOWER_3X5X3 -> 3;
        };

        for (int y = -1; y <= maxY; y++) {
            for (int x = -xHalf; x <= xHalf; x++) {
                for (int z = 0; z <= 2; z++) {
                    boolean hollow = y >= 0 && y < maxY && (layout == BeyondShapeFactory.Layout.ASSEMBLY_LINE_5X3X3
                            ? (x >= -1 && x <= 1 && z == 1)
                            : (x == 0 && z == 1));
                    if (hollow) continue;
                    Block place = (layout == BeyondShapeFactory.Layout.RING_MODULE_3X4X3 && y == 1 && specialModuleBlock != null)
                            ? specialModuleBlock
                            : casing;
                    helper.setBlock(ctrlRel.offset(-x, y, z), place);
                }
            }
        }

        helper.setBlock(ctrlRel, controllerBlock);
        GenericBeyondMultiblockBlockEntity controller = helper.getBlockEntity(ctrlRel);
        controller.orientation.facingDirection = Direction.NORTH;
        controller.unlink();

        var v1 = controller.getMultiblockDefinition().legacyV1Variant();
        BlockPos corePos = v1 != null ? v1.parallelCorePos() : controller.getParallelCoreTemplatePos();
        helper.setBlock(ctrlRel.offset(-corePos.getX(), corePos.getY(), corePos.getZ()),
                ModuleBlocks.getParallelCore(tier).get());
        if (tier.isMultithreadingAllowed()) {
            BlockPos procPos = v1 != null ? v1.processorPos() : controller.getProcessorTemplatePos();
            helper.setBlock(ctrlRel.offset(-procPos.getX(), procPos.getY(), procPos.getZ()),
                    ModuleBlocks.getMulticoreProcessor(tier).get());
        }

        // Place hatches on bottom layer y = -1
        BlockPos itemInRel = ctrlRel.offset(1, -1, 0);
        BlockPos itemOutRel = ctrlRel.offset(-1, -1, 0);
        BlockPos fluidIn1Rel = ctrlRel.offset(1, -1, 1);
        BlockPos fluidIn2Rel = ctrlRel.offset(1, -1, 2);
        BlockPos fluidOut1Rel = ctrlRel.offset(-1, -1, 1);
        BlockPos fluidOut2Rel = ctrlRel.offset(-1, -1, 2);
        BlockPos energyRel = ctrlRel.offset(0, -1, 1);

        helper.setBlock(itemInRel, MultiblockHatches.HIGHLY_ADVANCED_ITEM.input().asBlock());
        helper.setBlock(itemOutRel, MultiblockHatches.HIGHLY_ADVANCED_ITEM.output().asBlock());
        helper.setBlock(fluidIn1Rel, MultiblockHatches.HIGHLY_ADVANCED_FLUID.input().asBlock());
        helper.setBlock(fluidIn2Rel, MultiblockHatches.HIGHLY_ADVANCED_FLUID.input().asBlock());
        helper.setBlock(fluidOut1Rel, MultiblockHatches.HIGHLY_ADVANCED_FLUID.output().asBlock());
        helper.setBlock(fluidOut2Rel, MultiblockHatches.HIGHLY_ADVANCED_FLUID.output().asBlock());
        helper.setBlock(energyRel, energyHatchBlock);

        controller.tick();
        if (!controller.isShapeValid()) {
            helper.fail("Phase 6 center " + BuiltInRegistries.BLOCK.getKey(controllerBlock)
                    + " failed to form! reason=" + controller.getStructureCapabilities().mismatchReason());
            return null;
        }
        return new Rig(
                controller,
                helper.getBlockEntity(itemInRel),
                helper.getBlockEntity(itemOutRel),
                helper.getBlockEntity(fluidIn1Rel),
                helper.getBlockEntity(fluidIn2Rel),
                helper.getBlockEntity(fluidOut1Rel),
                helper.getBlockEntity(fluidOut2Rel),
                helper.getBlockEntity(energyRel));
    }

    private static void refillEnergy(EnergyHatch hatch) {
        long rem = hatch.getEnergyComponent().getRemainingCapacity();
        if (rem > 0L) {
            hatch.getEnergyComponent().insertEu(rem, Simulation.ACT);
        }
    }

    private static boolean runUntilIdle(GameTestHelper helper, Rig rig, int maxTicks) {
        boolean started = false;
        for (int t = 0; t < maxTicks; t++) {
            refillEnergy(rig.energyInput);
            rig.controller.tick();
            if (rig.controller.getProcessingEngine().getCurrentState() != BatchState.IDLE) {
                started = true;
            }
            if (started && rig.controller.getProcessingEngine().getCurrentState() == BatchState.IDLE) {
                return true;
            }
        }
        helper.fail("Phase 6 center " + rig.controller.getSpec().blockId()
                + " did not finish within " + maxTicks + " ticks (started=" + started
                + ", state=" + rig.controller.getProcessingEngine().getCurrentState() + ")");
        return false;
    }
}
