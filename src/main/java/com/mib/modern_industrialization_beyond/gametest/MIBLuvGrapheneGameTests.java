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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;

/** Runs an actual EV coproduct through cold and batch-buffered LuV production. */
@GameTestHolder(MIB.ID)
public final class MIBLuvGrapheneGameTests {
    private MIBLuvGrapheneGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateLuvGraphene() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_first_luv_graphene",
                MIB.id("empty_large").toString(), Rotation.NONE, 900, 0, true, false, 1, 1, false,
                helper -> verifyGraphene(helper, false)),
                new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_first_luv_nanowire",
                        MIB.id("empty_large").toString(), Rotation.NONE, 1600, 0, true, false, 1, 1, false,
                        helper -> verifyGraphene(helper, true)));
    }

    private static void verifyGraphene(GameTestHelper helper, boolean makeWire) {
        int grapheneRuns = makeWire ? 2 : 1;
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
        helper.assertTrue(input.insertItem(0, new ItemStack(carbon, 8 * grapheneRuns), false).isEmpty(), "Carbon did not fit input hatch");
        center.getUserConfig().setLockedRecipeId(MIB.id("nano_manufacturing/graphene_sheet"));
        center.getUserConfig().setMaxParallelLimit(1);
        center.getUserConfig().setPowerCapEuPerTick(16_384);

        var wires = BuiltInRegistries.ITEM.get(MIB.id("nano_superconductor_wire"));
        var fibers = BuiltInRegistries.ITEM.get(MIB.id("carbon_nanotube_fiber"));
        var chip = BuiltInRegistries.ITEM.get(MIB.id("photolithography_microprocessor"));
        var generatorFuel = source.fuel().fluidStorage.fluidHandler;
        var engine = center.getProcessingEngine();
        var meter = new PowerWindow();
        helper.onEachTick(() -> {
            long draw = engine.getLastTickTotalPower();
            long stored = hatch.getEu() + source.out().getEu();
            long inferredDelivery = draw + stored - meter.previousStored;
            meter.previousStored = stored;
            if (draw > 0) {
                if (meter.wireStage) {
                    meter.wirePaid += draw;
                    meter.wireTicks++;
                    if (draw == 32_768) meter.wireAtTarget++;
                    if (inferredDelivery == 16_384) meter.wireGeneratorAtRate++;
                } else {
                    meter.paid += draw;
                    meter.ticks++;
                    if (inferredDelivery == 16_384) meter.ratedWhileWorking++;
                }
            }
        });

        var sequence = helper.startSequence().thenExecuteAfter(20, () -> {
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
                            .map(tank -> tank.drain(new FluidStack(precursor, 250 * grapheneRuns), FluidAction.EXECUTE))
                            .filter(stack -> !stack.isEmpty()).findFirst().orElseThrow();
                    helper.assertTrue(recovered.getAmount() == 250 * grapheneRuns
                                    && tower.precursor() == 500 - 250 * grapheneRuns && tower.photoresist() == 500,
                            "Transfer must use actual EV precursor and leave the photoresist");
                    fill(helper, fluids, recovered);
                    fill(helper, generatorFuel, new FluidStack(diesel, 4_096 * grapheneRuns));
                })
                .thenWaitUntil(() -> helper.assertTrue(output.getStackInSlot(0).is(sheets)
                                && output.getStackInSlot(0).getCount() == 2 * grapheneRuns,
                        "Actual EV distillation coproduct did not produce the expected LuV graphene sheets"))
                .thenIdle(1)
                .thenExecute(() -> {
                    long remainingFuel = fuelRemaining(source, diesel);
                    long remainingEu = hatch.getEu() + source.out().getEu();
                    MIB.LOGGER.info("{}: t{}, {} paid ticks, {} EU work, {} full-rate network samples under work, "
                                    + "{} EU and {} mB diesel left",
                            makeWire ? "LuV four graphene for wire" : "LuV first graphene",
                            helper.getTick(), meter.ticks, meter.paid, meter.ratedWhileWorking, remainingEu, remainingFuel);
                    helper.assertTrue(meter.ticks == 200 * grapheneRuns && meter.paid == 3_276_800L * grapheneRuns
                                    && meter.ratedWhileWorking >= 190 * grapheneRuns && remainingFuel == 0 && remainingEu == 0,
                            "Each graphene batch must spend 200 fully funded ticks with no leftover energy");
                });
        if (!makeWire) {
            sequence.thenSucceed();
            return;
        }

        sequence.thenExecute(() -> {
                    center.getUserConfig().setLockedRecipeId(MIB.id("nano_manufacturing/nano_superconductor_wire"));
                    center.getUserConfig().setPowerCapEuPerTick(32_768);
                    var graphene = output.extractItem(0, 4, false);
                    helper.assertTrue(graphene.is(sheets) && graphene.getCount() == 4
                                    && input.insertItem(0, graphene, false).isEmpty(),
                            "Use the four actual graphene sheets from the preceding work");
                    helper.assertTrue(hatch.getCapacity() == 4_915_200, "Unexpected native EV hatch size");
                    meter.wireStage = true;
                    // No chip: the actual generator charges the receiving EV hatch before wire work.
                    fill(helper, generatorFuel, new FluidStack(diesel, 6_144));
                })
                .thenWaitUntil(() -> helper.assertTrue(hatch.getEu() == 4_915_200
                                && source.out().getEu() == 0 && fuelRemaining(source, diesel) == 0,
                        "Native diesel must naturally fill the receiving EV input from empty"))
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(meter.wirePaid == 0 && count(output, wires) == 0 && hatch.getEu() == 4_915_200,
                            "Charged input plus graphene without IV chip must not start a wire batch");
                    helper.assertTrue(input.insertItem(1, new ItemStack(chip), false).isEmpty(), "IV chip did not fit");
                    fill(helper, generatorFuel, new FluidStack(diesel, 4_916));
                })
                .thenWaitUntil(() -> helper.assertTrue(count(output, wires) == 2 && count(output, fibers) == 2,
                        "Live diesel and its charged buffer did not turn actual sheets into first wire and fiber; work="
                                + meter.wirePaid + " stored=" + hatch.getEu()))
                .thenIdle(4)
                .thenExecute(() -> {
                    long remaining = hatch.getEu() + source.out().getEu();
                    MIB.LOGGER.info("LuV first wire: t{}, {} paid at 32768 EU/t, {} work EU, {} sampled full-rate "
                                    + "generation ticks during work; EV inlet {} EU, source {} EU",
                            helper.getTick(), meter.wireAtTarget, meter.wirePaid, meter.wireGeneratorAtRate,
                            hatch.getEu(), source.out().getEu());
                    helper.assertTrue(meter.wireTicks == 240 && meter.wireAtTarget == 240 && meter.wirePaid == 7_864_320
                                    && meter.wireGeneratorAtRate >= 230 && fuelRemaining(source, diesel) == 0
                                    && remaining == 983_680 && hatch.getEu() == remaining,
                            "Wire must retain the measured unused EV reserve and pay every 32768 EU/t tick");
                }).thenSucceed();
    }

    private static long fuelRemaining(MIBEvPowerGameTests.NativeEvGenerator source,
                                      Fluid diesel) {
        return source.fuel().getFluidStacks().stream().filter(s -> s.getResource().isOf(diesel))
                .mapToLong(s -> s.getAmount()).sum();
    }

    private static int count(IItemHandler handler, Item item) {
        int count = 0;
        for (int i = 0; i < handler.getSlots(); i++) {
            var stack = handler.getStackInSlot(i);
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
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
        boolean wireStage;
        long wirePaid;
        int wireTicks;
        int wireAtTarget;
        int wireGeneratorAtRate;
    }
}
