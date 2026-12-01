package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Runs an actual EV coproduct through a cold-start LuV production circuit. */
@GameTestHolder(MIB.ID)
public final class MIBLuvGrapheneGameTests {
    private MIBLuvGrapheneGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateLuvGraphene() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_first_luv_graphene",
                MIB.id("empty_large").toString(), Rotation.NONE, 900, 0, true, false, 1, 1, false,
                MIBLuvGrapheneGameTests::verifyGraphene));
    }

    private static void verifyGraphene(GameTestHelper helper) {
        var towerSource = MIBEvPowerGameTests.buildNativeEvGenerator(helper, new BlockPos(2, 2, 2));
        var tower = MIBEvPowerGameTests.buildEvLoad(helper, new BlockPos(2, 3, 7), true);
        var source = MIBEvPowerGameTests.buildNativeEvGenerator(helper);
        var origin = new BlockPos(8, 3, 7);
        var machineId = MIBMachines.NANO_MANUFACTURING_CENTER.block().getId();
        var variant = UnifiedStructureRegistry.get(machineId).getVariant("v2_standard");
        var center = MIBOverhaulPhase3GameTests.buildVariantInWorld(helper, origin, machineId, variant,
                TechTier.LUV, TechTier.IV, null, null);
        var modules = variant.cells().values().stream().filter(c -> c.role() == StructureSlotRole.MECHANICAL).toList();
        helper.assertTrue(modules.size() == 28 && modules.stream().allMatch(c -> c.previewState().is(
                        BuiltInRegistries.BLOCK.get(MIB.id("vacuum_chamber_module")))),
                "Expected 28 vacuum modules in the loaded LuV structure");

        var power = at(origin, 0, -1, 0);
        var itemIn = at(origin, -1, -1, 0);
        var itemOut = at(origin, 1, -1, 0);
        // x=2,y=-1,z=0 is included in the chamfered octagonal base.
        var fluidIn = at(origin, 2, -1, 0);
        helper.setBlock(power, MultiblockHatches.EV_ENERGY.input().asBlock());
        helper.setBlock(itemIn, MultiblockHatches.HIGHLY_ADVANCED_ITEM.input().asBlock());
        helper.setBlock(itemOut, MultiblockHatches.HIGHLY_ADVANCED_ITEM.output().asBlock());
        helper.setBlock(fluidIn, MultiblockHatches.HIGHLY_ADVANCED_FLUID.input().asBlock());
        var hatch = ((EnergyHatch) helper.getBlockEntity(power)).getEnergyComponent();
        var input = ((ItemHatch) helper.getBlockEntity(itemIn)).getInventory().itemStorage.itemHandler;
        var output = ((ItemHatch) helper.getBlockEntity(itemOut)).getInventory().itemStorage.itemHandler;
        var fluids = ((FluidHatch) helper.getBlockEntity(fluidIn)).getInventory().fluidStorage.fluidHandler;
        var damaged = modules.getFirst();
        var damagePos = StructureVariant.toWorldPos(origin, Direction.NORTH, damaged.relativePos());
        helper.setBlock(damagePos, Blocks.AIR);
        center.unlink();
        center.tick();
        helper.assertTrue(!center.isShapeValid(), "Nano center must reject a missing vacuum module");
        helper.setBlock(damagePos, damaged.previewState().getBlock());
        center.unlink();
        center.tick();
        helper.assertTrue(center.isShapeValid() && center.getStructureCapabilities().machineTier() == TechTier.LUV
                        && center.getStructureCapabilities().getPropertyLevel("vacuum_tier") >= 1,
                "Restored LuV shell with IV core and EV inlet should form");

        var cable = BuiltInRegistries.ITEM.get(MI.id("annealed_copper_cable")).getDefaultInstance();
        helper.assertTrue(towerSource.outputPos().south(2).equals(tower.power()) && source.outputPos().south(2).equals(power),
                "Each generator needs its own physically adjacent load");
        MIBEvPowerGameTests.usePipeItem(helper, towerSource.outputPos(), Direction.SOUTH, cable);
        MIBEvPowerGameTests.usePipeItem(helper, source.outputPos(), Direction.SOUTH, cable);

        var diesel = MIFluids.DIESEL.asFluid();
        var precursor = MIBFluids.CARBON_VAPOR_PRECURSOR.source().get();
        var sheets = BuiltInRegistries.ITEM.get(MIB.id("graphene_sheet"));
        var carbon = BuiltInRegistries.ITEM.get(MI.id("carbon_dust"));
        helper.assertTrue(input.insertItem(0, new ItemStack(carbon, 8), false).isEmpty(), "Carbon did not fit input hatch");
        center.getUserConfig().setLockedRecipeId(MIB.id("nano_manufacturing/graphene_sheet"));
        center.getUserConfig().setMaxParallelLimit(1);
        center.getUserConfig().setPowerCapEuPerTick(16_384);

        var generatorFuel = source.fuel().fluidStorage.fluidHandler;
        var engine = center.getProcessingEngine();
        var meter = new PowerWindow();
        helper.onEachTick(() -> {
            long draw = engine.getLastTickTotalPower();
            long stored = hatch.getEu() + source.out().getEu();
            long inferredDelivery = draw + stored - meter.previousStored;
            meter.previousStored = stored;
            if (draw > 0) {
                meter.paid += draw;
                meter.ticks++;
                if (inferredDelivery == 16_384) meter.ratedWhileWorking++;
            }
        });

        helper.startSequence().thenExecuteAfter(20, () -> {
                    helper.assertTrue(!tower.complete() && towerSource.out().getEu() == 0
                                    && meter.previousStored == 0 && meter.paid == 0,
                            "Both isolated source circuits must start cold");
                    fill(helper, towerSource.fuel().fluidStorage.fluidHandler, new FluidStack(diesel, 154));
                })
                .thenWaitUntil(() -> helper.assertTrue(tower.complete(),
                        "Actual EV crude distillation did not yield its carbon vapor precursor"))
                .thenExecute(() -> {
                    helper.assertTrue(meter.previousStored == 0 && meter.paid == 0 && output.getStackInSlot(0).isEmpty(),
                            "EV distillation circuit must not charge the LuV inlet");
                    var recovered = tower.outputs().stream()
                            .map(tank -> tank.drain(new FluidStack(precursor, 250), FluidAction.EXECUTE))
                            .filter(stack -> !stack.isEmpty()).findFirst().orElseThrow();
                    helper.assertTrue(recovered.getAmount() == 250 && tower.precursor() == 250 && tower.photoresist() == 500,
                            "Transfer must use 250 mB of the measured 500 mB precursor, keeping its other coproduct");
                    fill(helper, fluids, recovered);
                    fill(helper, generatorFuel, new FluidStack(diesel, 4_096));
                })
                .thenWaitUntil(() -> helper.assertTrue(output.getStackInSlot(0).is(sheets)
                                && output.getStackInSlot(0).getCount() == 2,
                        "Actual EV distillation coproduct did not produce two LuV graphene sheets"))
                .thenIdle(1)
                .thenExecute(() -> {
                    int remainingFuel = source.fuel().getFluidStacks().stream().filter(s -> s.getResource().isOf(diesel))
                            .mapToInt(s -> (int) s.getAmount()).sum();
                    long remainingEu = hatch.getEu() + source.out().getEu();
                    MIB.LOGGER.info("LuV first graphene: t{}, {} paid ticks, {} EU work, {} full-rate network samples under work, "
                                    + "{} EU and {} mB diesel left",
                            helper.getTick(), meter.ticks, meter.paid, meter.ratedWhileWorking, remainingEu, remainingFuel);
                    helper.assertTrue(meter.ticks == 200 && meter.paid == 3_276_800
                                    && meter.ratedWhileWorking >= 190 && remainingFuel == 0 && remainingEu == 0,
                            "Graphene must use a full 200-tick batch from exactly 4,096 mB fresh diesel");
                }).thenSucceed();
    }

    private static void fill(GameTestHelper helper, IFluidHandler handler, FluidStack stack) {
        helper.assertTrue(handler.fill(stack, FluidAction.EXECUTE) == stack.getAmount(), "Rejected actual " + stack);
    }

    private static BlockPos at(BlockPos origin, int x, int y, int z) {
        return StructureVariant.toWorldPos(origin, Direction.NORTH, new BlockPos(x, y, z));
    }

    private static final class PowerWindow {
        long previousStored;
        long paid;
        int ticks;
        int ratedWhileWorking;
    }
}
