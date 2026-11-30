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
import com.mib.modern_industrialization_beyond.core.MIBBlocks;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.machines.BeyondShapeFactory;
import com.mib.modern_industrialization_beyond.multiblock.machines.GenericBeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.processing.BatchState;
import com.mib.modern_industrialization_beyond.progression.TechTier;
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
public final class MIBPhase5GameTests {
    private MIBPhase5GameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generatePhase5Tests() {
        return List.of(
                test("phase5_all_rei_shapes_and_layouts_form", MIBPhase5GameTests::verifyAllShapesAndLayouts),
                test("phase5_macerator_and_fluid_solidifier_recipes", MIBPhase5GameTests::verifyMaceratorAndSolidifier),
                test("phase5_blast_furnace_coil_tier_gate_and_upgrade", MIBPhase5GameTests::verifyBlastFurnaceCoils),
                test("phase5_assembly_line_and_freezer_tower", MIBPhase5GameTests::verifyAssemblyLineFreezerAndTower));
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

    private static void verifyAllShapesAndLayouts(GameTestHelper helper) {
        Set<ResourceLocation> reiMachines = ReiMachineRecipes.multiblockShapes.stream()
                .map(ReiMachineRecipes.MultiblockShape::machine)
                .collect(Collectors.toSet());

        for (var blockHolder : MIBMachines.allControllerBlocks()) {
            if (!reiMachines.contains(blockHolder.getId())) {
                helper.fail("Missing REI multiblock shape preview for machine: " + blockHolder.getId());
                return;
            }
        }

        // Verify all 4 new MV compact machines form cleanly
        List<Block> mvMachines = List.of(
                MIBMachines.LARGE_INDUSTRIAL_MACERATOR.block().get(),
                MIBMachines.LARGE_INDUSTRIAL_COMPRESSOR.block().get(),
                MIBMachines.LARGE_INDUSTRIAL_CUTTING_MACHINE.block().get(),
                MIBMachines.LARGE_INDUSTRIAL_MIXER.block().get());
        for (Block machine : mvMachines) {
            Rig rig = buildMachine(helper, machine, BeyondShapeFactory.Layout.COMPACT_3X3X3, TechTier.MV, TechTier.MV, null, null);
            if (rig == null) {
                return;
            }
        }

        // Verify HV tall reactor machines form cleanly
        List<Block> hvMachines = List.of(
                MIBMachines.LARGE_INDUSTRIAL_ELECTROLYZER.block().get(),
                MIBMachines.LARGE_INDUSTRIAL_CENTRIFUGE.block().get(),
                MIBMachines.LARGE_INDUSTRIAL_CHEMICAL_REACTOR.block().get(),
                MIBMachines.LARGE_FLUID_SOLIDIFIER.block().get());
        for (Block machine : hvMachines) {
            Rig rig = buildMachine(helper, machine, BeyondShapeFactory.Layout.TALL_3X4X3, TechTier.HV, TechTier.HV, null, null);
            if (rig == null) {
                return;
            }
        }

        helper.succeed();
    }

    private static void verifyMaceratorAndSolidifier(GameTestHelper helper) {
        // 1. Large Industrial Macerator running real vanilla MI MACERATOR recipe
        Rig macRig = buildMachine(
                helper,
                MIBMachines.LARGE_INDUSTRIAL_MACERATOR.block().get(),
                BeyondShapeFactory.Layout.COMPACT_3X3X3,
                TechTier.MV,
                TechTier.MV,
                null,
                null);
        if (macRig == null) {
            return;
        }
        RecipeHolder<MachineRecipe> macRecipe = findSimpleItemRecipe(helper, MIMachineRecipeTypes.MACERATOR);
        if (macRecipe == null) {
            helper.fail("No simple vanilla MI MACERATOR recipe found");
            return;
        }
        var in0 = macRecipe.value().itemInputs.getFirst();
        macRig.itemInput.getInventory().getItemStacks().getFirst().setKey(ItemVariant.of(in0.ingredient().getItems()[0]));
        macRig.itemInput.getInventory().getItemStacks().getFirst().setAmount(in0.amount());
        if (!runUntilIdle(helper, macRig, 400)) {
            return;
        }
        long macOut = totalItemsInHatch(macRig.itemOutput);
        if (macOut < macRecipe.value().itemOutputs.getFirst().amount() || macRig.controller.getMemoryDatabase().size() != 1) {
            helper.fail("Large Industrial Macerator failed: out=" + macOut + ", mem=" + macRig.controller.getMemoryDatabase().size());
            return;
        }

        // 2. Large Fluid Solidifier running MIB fluid_solidifier water -> ice recipe
        Rig solRig = buildMachine(
                helper,
                MIBMachines.LARGE_FLUID_SOLIDIFIER.block().get(),
                BeyondShapeFactory.Layout.TALL_3X4X3,
                TechTier.HV,
                TechTier.HV,
                null,
                null);
        if (solRig == null) {
            return;
        }
        solRig.fluidInput.getInventory().getFluidStacks().getFirst().setKey(FluidVariant.of(Fluids.WATER));
        solRig.fluidInput.getInventory().getFluidStacks().getFirst().setAmount(1000L);
        if (!runUntilIdle(helper, solRig, 400)) {
            return;
        }
        ItemStack iceOut = solRig.itemOutput.getInventory().getItemStacks().getFirst().getResource().toStack(
                (int) solRig.itemOutput.getInventory().getItemStacks().getFirst().getAmount());
        if (!iceOut.is(Items.ICE) || iceOut.getCount() != 1) {
            helper.fail("Large Fluid Solidifier expected 1x Ice, got " + iceOut);
            return;
        }
        helper.succeed();
    }

    private static void verifyBlastFurnaceCoils(GameTestHelper helper) {
        Block cupronickel = BuiltInRegistries.BLOCK.get(ModuleBlocks.VANILLA_CUPRONICKEL_COIL);
        Block kanthal = BuiltInRegistries.BLOCK.get(ModuleBlocks.VANILLA_KANTHAL_COIL);

        Rig ebfRig = buildMachine(
                helper,
                MIBMachines.LARGE_INDUSTRIAL_BLAST_FURNACE.block().get(),
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3,
                TechTier.HV,
                TechTier.HV,
                null,
                cupronickel);
        if (ebfRig == null) {
            return;
        }
        if (ebfRig.controller.getStructureCapabilities().coilTemperatureK() != 1800) {
            helper.fail("Expected 1800K with Cupronickel coils, got "
                    + ebfRig.controller.getStructureCapabilities().coilTemperatureK());
            return;
        }

        // Insert inputs for nichrome_coil recipe (requires >= 2700K)
        ebfRig.itemInput.getInventory().getItemStacks().get(0).setKey(ItemVariant.of(kanthal.asItem()));
        ebfRig.itemInput.getInventory().getItemStacks().get(0).setAmount(1);
        ebfRig.itemInput.getInventory().getItemStacks().get(1).setKey(
                ItemVariant.of(BuiltInRegistries.ITEM.get(MI.id("titanium_plate"))));
        ebfRig.itemInput.getInventory().getItemStacks().get(1).setAmount(4);

        for (int i = 0; i < 10; i++) {
            refillEnergy(ebfRig.energyInput);
            ebfRig.controller.tick();
        }
        if (ebfRig.controller.getProcessingEngine().getCurrentState() != BatchState.IDLE) {
            helper.fail("2700K blast furnace recipe MUST NOT start with 1800K Cupronickel coils!");
            return;
        }

        // Mixed coil check: replacing only 1 coil breaks structure with mixed_special_modules
        helper.setBlock(ebfRig.ctrlRel.offset(-1, 1, 0), kanthal);
        ebfRig.controller.unlink();
        ebfRig.controller.tick();
        if (ebfRig.controller.isShapeValid()) {
            helper.fail("Mixed heating coils must invalidate blast furnace structure!");
            return;
        }

        // Upgrade full 8-block coil ring in-place to Kanthal (2700K)
        for (int x = -1; x <= 1; x++) {
            for (int z = 0; z <= 2; z++) {
                if (x == 0 && z == 1) {
                    continue;
                }
                helper.setBlock(ebfRig.ctrlRel.offset(-x, 1, z), kanthal);
            }
        }
        ebfRig.controller.unlink();
        ebfRig.controller.tick();
        if (!ebfRig.controller.isShapeValid()
                || ebfRig.controller.getStructureCapabilities().coilTemperatureK() != 2700) {
            helper.fail("Expected valid 2700K blast furnace after in-place coil upgrade, valid="
                    + ebfRig.controller.isShapeValid() + ", K="
                    + ebfRig.controller.getStructureCapabilities().coilTemperatureK());
            return;
        }

        if (!runUntilIdle(helper, ebfRig, 500)) {
            return;
        }
        var outSlot = ebfRig.itemOutput.getInventory().getItemStacks().getFirst();
        if (outSlot.getAmount() != 1
                || !outSlot.getResource().isOf(ModuleBlocks.NICHROME_COIL.asItem())) {
            helper.fail("Expected 1x Nichrome Coil output after 2700K smelt, got "
                    + outSlot.getResource() + " x" + outSlot.getAmount());
            return;
        }
        helper.succeed();
    }

    private static void verifyAssemblyLineFreezerAndTower(GameTestHelper helper) {
        // 1. Industrial Assembly Line (5x3x3 EV gantry) producing IV Machine Hull
        Rig lineRig = buildMachine(
                helper,
                MIBMachines.INDUSTRIAL_ASSEMBLY_LINE.block().get(),
                BeyondShapeFactory.Layout.ASSEMBLY_LINE_5X3X3,
                TechTier.EV,
                TechTier.EV,
                null,
                null);
        if (lineRig == null) {
            return;
        }
        lineRig.itemInput.getInventory().getItemStacks().get(0).setKey(
                ItemVariant.of(BuiltInRegistries.ITEM.get(MI.id("highly_advanced_machine_hull"))));
        lineRig.itemInput.getInventory().getItemStacks().get(0).setAmount(1);
        lineRig.itemInput.getInventory().getItemStacks().get(1).setKey(
                ItemVariant.of(BuiltInRegistries.ITEM.get(MI.id("processing_unit"))));
        lineRig.itemInput.getInventory().getItemStacks().get(1).setAmount(2);
        lineRig.itemInput.getInventory().getItemStacks().get(2).setKey(
                ItemVariant.of(BuiltInRegistries.ITEM.get(MI.id("tungsten_plate"))));
        lineRig.itemInput.getInventory().getItemStacks().get(2).setAmount(4);
        lineRig.fluidInput.getInventory().getFluidStacks().get(0).setKey(
                FluidVariant.of(BuiltInRegistries.FLUID.get(MI.id("soldering_alloy"))));
        lineRig.fluidInput.getInventory().getFluidStacks().get(0).setAmount(250L);

        if (!runUntilIdle(helper, lineRig, 500)) {
            return;
        }
        var hullOut = lineRig.itemOutput.getInventory().getItemStacks().getFirst();
        if (hullOut.getAmount() != 1 || !hullOut.getResource().isOf(MIBBlocks.IV_MACHINE_HULL.asItem())) {
            helper.fail("Industrial Assembly Line expected 1x IV Machine Hull, got "
                    + hullOut.getResource() + " x" + hullOut.getAmount());
            return;
        }

        // 2. Large Vacuum Freezer with Cooling Module upgrade (Level 1 -> Level 2)
        Rig freezerRig = buildMachine(
                helper,
                MIBMachines.LARGE_VACUUM_FREEZER.block().get(),
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3,
                TechTier.HV,
                TechTier.HV,
                null,
                ModuleBlocks.SUPERCONDUCTING_COOLING_MODULE.get());
        if (freezerRig == null) {
            return;
        }
        if (freezerRig.controller.getStructureCapabilities().coolingLevel() != 1) {
            helper.fail("Expected coolingLevel=1, got " + freezerRig.controller.getStructureCapabilities().coolingLevel());
            return;
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = 0; z <= 2; z++) {
                if (x == 0 && z == 1) {
                    continue;
                }
                helper.setBlock(freezerRig.ctrlRel.offset(-x, 1, z), ModuleBlocks.CRYOGENIC_FLUX_COOLING_MODULE.get());
            }
        }
        freezerRig.controller.unlink();
        freezerRig.controller.tick();
        if (!freezerRig.controller.isShapeValid()
                || freezerRig.controller.getStructureCapabilities().coolingLevel() != 2) {
            helper.fail("Expected coolingLevel=2 after in-place cooler upgrade");
            return;
        }

        // 3. Large Distillation Tower (3x5x3 EV tall tower)
        Rig towerRig = buildMachine(
                helper,
                MIBMachines.LARGE_DISTILLATION_TOWER.block().get(),
                BeyondShapeFactory.Layout.TOWER_3X5X3,
                TechTier.EV,
                TechTier.EV,
                null,
                null);
        if (towerRig == null) {
            return;
        }
        if (towerRig.controller.getStructureCapabilities().machineTier() != TechTier.EV) {
            helper.fail("Expected EV Large Distillation Tower");
            return;
        }
        helper.succeed();
    }

    private record Rig(
            BlockPos ctrlRel,
            GenericBeyondMultiblockBlockEntity controller,
            ItemHatch itemInput,
            ItemHatch itemOutput,
            FluidHatch fluidInput,
            EnergyHatch energyInput) {}

    @Nullable
    private static Rig buildMachine(
            GameTestHelper helper,
            Block controllerBlock,
            BeyondShapeFactory.Layout layout,
            TechTier casingTier,
            TechTier coreTier,
            @Nullable TechTier procTier,
            @Nullable Block specialModuleBlock) {
        // Clear 8x8x8 test volume
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 8; y++) {
                for (int z = 0; z < 8; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }

        BlockPos ctrlRel = new BlockPos(3, 2, 2);
        Block casing = ModuleBlocks.getCasingBlock(casingTier);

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
                    if (hollow) {
                        continue;
                    }
                    Block place = casing;
                    if (layout == BeyondShapeFactory.Layout.RING_MODULE_3X4X3 && y == 1 && specialModuleBlock != null) {
                        place = specialModuleBlock;
                    }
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
                ModuleBlocks.getParallelCore(coreTier).get());
        if (procTier != null) {
            BlockPos procPos = v1 != null ? v1.processorPos() : controller.getProcessorTemplatePos();
            helper.setBlock(ctrlRel.offset(-procPos.getX(), procPos.getY(), procPos.getZ()),
                    ModuleBlocks.getMulticoreProcessor(procTier).get());
        }

        // Standard hatches on bottom layer y = -1
        BlockPos itemInRel = ctrlRel.offset(1, -1, 0);
        BlockPos itemOutRel = ctrlRel.offset(-1, -1, 0);
        BlockPos fluidInRel = ctrlRel.offset(1, -1, 1);
        BlockPos energyRel = ctrlRel.offset(0, -1, 1);

        helper.setBlock(itemInRel, MultiblockHatches.HIGHLY_ADVANCED_ITEM.input().asBlock());
        helper.setBlock(itemOutRel, MultiblockHatches.HIGHLY_ADVANCED_ITEM.output().asBlock());
        helper.setBlock(fluidInRel, MultiblockHatches.HIGHLY_ADVANCED_FLUID.input().asBlock());
        helper.setBlock(energyRel, MultiblockHatches.SUPERCONDUCTOR_ENERGY.input().asBlock());

        controller.tick();
        if (!controller.isShapeValid()) {
            helper.fail("Machine " + BuiltInRegistries.BLOCK.getKey(controllerBlock)
                    + " failed to form! reason=" + controller.getStructureCapabilities().mismatchReason());
            return null;
        }
        return new Rig(
                ctrlRel,
                controller,
                helper.getBlockEntity(itemInRel),
                helper.getBlockEntity(itemOutRel),
                helper.getBlockEntity(fluidInRel),
                helper.getBlockEntity(energyRel));
    }

    @Nullable
    private static RecipeHolder<MachineRecipe> findSimpleItemRecipe(
            GameTestHelper helper,
            aztech.modern_industrialization.machines.recipe.MachineRecipeType type) {
        for (RecipeHolder<MachineRecipe> holder : RecipeLookupCache.getAll(helper.getLevel(), type)) {
            MachineRecipe r = holder.value();
            if (r.eu <= 32 && r.getTotalEu() <= 2000 && r.fluidInputs.isEmpty() && r.fluidOutputs.isEmpty()
                    && r.conditions.isEmpty() && r.itemInputs.size() == 1 && !r.itemOutputs.isEmpty()
                    && r.itemInputs.getFirst().probability() >= 1.0f
                    && r.itemInputs.getFirst().ingredient().getItems().length > 0
                    && r.itemOutputs.getFirst().probability() >= 1.0f) {
                return holder;
            }
        }
        return null;
    }

    private static long totalItemsInHatch(ItemHatch hatch) {
        long sum = 0;
        for (var s : hatch.getInventory().getItemStacks()) {
            if (!s.isResourceBlank()) {
                sum += s.getAmount();
            }
        }
        return sum;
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
        helper.fail("Machine " + rig.controller.getSpec().blockId()
                + " did not finish within " + maxTicks + " ticks (started=" + started
                + ", state=" + rig.controller.getProcessingEngine().getCurrentState() + ")");
        return false;
    }
}
