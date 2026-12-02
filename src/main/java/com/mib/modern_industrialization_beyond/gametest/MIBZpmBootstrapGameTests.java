package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
import aztech.modern_industrialization.machines.components.EnergyComponent;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.pipes.electricity.ElectricityNetworkNode;
import aztech.modern_industrialization.pipes.impl.PipeBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;

/** Real MI generators, cable and hatches; the controller receives the actual interim outputs. */
@GameTestHolder(MIB.ID)
public final class MIBZpmBootstrapGameTests {
    private static final int RATE = 65_536;
    private static final String PROCESSOR = "luv_multicore_processor";
    private static final String HULL = "zpm_machine_hull";
    private static final String CENTER = "plasma_processing_center";

    private MIBZpmBootstrapGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateZpmBootstrap() {
        return List.of(test("first_luv_processor_buffered", 800, h -> verifyProcessors(h, true)),
                test("repeat_luv_processor_cold", 900, h -> verifyProcessors(h, false)),
                test("first_zpm_plasma_controller", 1500, MIBZpmBootstrapGameTests::verifyZpmController));
    }

    private static TestFunction test(String name, int timeout, Consumer<GameTestHelper> action) {
        return new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_" + name,
                MIB.id("empty_large").toString(), Rotation.NONE, timeout, 0, true, false, 1, 1, false, action);
    }

    private static void verifyProcessors(GameTestHelper helper, boolean buffered) {
        var rig = new Rig(helper, buffered ? List.of(3, 8, 13) : List.of(2, 6, 10, 14));
        int count = buffered ? 1 : 2;
        rig.select(PROCESSOR);
        rig.put(0, "iv_multicore_processor", count);
        rig.put(1, "luv_machine_hull", count);
        rig.put(2, "nano_superconductor_wire", 4 * count);
        rig.put(3, "carbon_nanotube_fiber", 4 * count);
        int fuel = buffered ? 6_554 : 13_200;
        var sequence = helper.startSequence().thenExecuteAfter(10, () -> {
            rig.assertCold();
            if (buffered) rig.fuel(4_096);
        });
        if (buffered) {
            sequence.thenWaitUntil(() -> helper.assertTrue(
                    rig.inlets.stream().allMatch(h -> h.getEu() == 4_915_200)
                            && rig.fuelRemaining() == 0 && rig.stored() == 9_830_400,
                    "Three diesel sources must naturally fill both EV inlets"))
                    .thenExecuteAfter(5, () -> rig.assertBlocked(PROCESSOR));
        }
        sequence.thenExecute(() -> {
                    rig.precursor(500 * count);
                    rig.fuel(fuel);
                })
                .thenWaitUntil(() -> rig.awaitOutput(PROCESSOR, count))
                .thenIdle(1)
                .thenExecute(() -> rig.verifyWork(PROCESSOR, 320 * count, (buffered ? 3 : 4) * 16_384))
                .thenWaitUntil(rig::awaitExhaustion)
                .thenExecute(() -> rig.assertBalance(fuel + (buffered ? 4_096 : 0), 320 * count))
                .thenSucceed();
    }

    private static void verifyZpmController(GameTestHelper helper) {
        var rig = new Rig(helper, List.of(2, 6, 10, 14));
        rig.select(PROCESSOR);
        rig.put(0, "iv_multicore_processor", 1);
        rig.put(1, "luv_machine_hull", 1);
        rig.put(2, "nano_superconductor_wire", 4);
        rig.put(3, "carbon_nanotube_fiber", 4);
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    rig.assertCold();
                    rig.precursor(500);
                    rig.fuel(21_200);
                })
                .thenWaitUntil(() -> rig.awaitOutput(PROCESSOR, 1))
                .thenIdle(1)
                .thenExecute(() -> {
                    rig.verifyWork(PROCESSOR, 320, RATE);
                    rig.assertPrecursorSpent();
                    rig.select(HULL);
                    rig.put(0, "luv_machine_hull", 1);
                    rig.put(1, "nano_superconductor_wire", 4);
                    rig.put(2, "carbon_nanotube_fiber", 4);
                })
                .thenWaitUntil(() -> rig.awaitOutput(HULL, 1))
                .thenIdle(1)
                .thenExecute(() -> {
                    rig.verifyWork(HULL, 300, RATE);
                    rig.assertPrecursorSpent(); // This stage did not need another fill.
                    rig.select(CENTER);
                    rig.transfer(HULL, 0);
                    rig.put(1, "nano_superconductor_wire", 4);
                    rig.put(2, "superalloy_coil", 2);
                    rig.transfer(PROCESSOR, 3);
                })
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(rig.inlets.stream().mapToLong(h -> h.getEu()).sum() >= RATE,
                            "Missing-fluid test must have enough input power");
                    rig.assertBlocked(CENTER);
                    rig.precursor(500);
                })
                .thenWaitUntil(() -> rig.awaitOutput(CENTER, 1))
                .thenIdle(1)
                .thenExecute(() -> {
                    rig.verifyWork(CENTER, 400, RATE);
                    rig.assertPrecursorSpent();
                    helper.assertTrue(rig.count(rig.input, PROCESSOR) == 0 && rig.count(rig.output, PROCESSOR) == 0
                                    && rig.count(rig.input, HULL) == 0 && rig.count(rig.output, HULL) == 0,
                            "Both actual intermediates must have been consumed, not merely crafted alongside the controller");
                })
                .thenWaitUntil(rig::awaitExhaustion)
                .thenExecute(() -> rig.assertBalance(21_200, 1_020))
                .thenSucceed();
    }

    private static final class Rig {
        final GameTestHelper helper;
        final List<MIBEvPowerGameTests.NativeEvGenerator> sources;
        final List<BlockPos> rail;
        final List<EnergyComponent> inlets;
        final IItemHandler input;
        final IItemHandler output;
        final IFluidHandler fluids;
        final BeyondMultiblockBlockEntity machine;
        long previousStored;
        long paid;
        long stagePaid;
        long lastWorkTick = -1;
        int ratedThree;
        int ratedFour;
        boolean uninterrupted = true;

        Rig(GameTestHelper helper, List<Integer> sourceX) {
            this.helper = helper;
            sources = sourceX.stream().map(x -> MIBEvPowerGameTests.buildNativeEvGenerator(helper, new BlockPos(x, 2, 2))).toList();
            var machineId = MIBMachines.NANO_MANUFACTURING_CENTER.block().getId();
            var variant = UnifiedStructureRegistry.get(machineId).getVariant("v2_standard");
            machine = MIBOverhaulPhase3GameTests.buildVariantInWorld(helper, new BlockPos(8, 3, 7), machineId, variant,
                    TechTier.LUV, TechTier.IV, null, null);
            var power = new BlockPos(8, 2, 7);
            var second = new BlockPos(6, 2, 7);
            var itemIn = new BlockPos(7, 2, 7);
            var itemOut = new BlockPos(9, 2, 7);
            var fluidIn = new BlockPos(10, 2, 7);
            for (var p : List.of(power, second)) helper.setBlock(p, MultiblockHatches.EV_ENERGY.input().asBlock());
            helper.setBlock(itemIn, MultiblockHatches.HIGHLY_ADVANCED_ITEM.input().asBlock());
            helper.setBlock(itemOut, MultiblockHatches.HIGHLY_ADVANCED_ITEM.output().asBlock());
            helper.setBlock(fluidIn, MultiblockHatches.HIGHLY_ADVANCED_FLUID.input().asBlock());
            inlets = List.of(((EnergyHatch) helper.getBlockEntity(power)).getEnergyComponent(),
                    ((EnergyHatch) helper.getBlockEntity(second)).getEnergyComponent());
            input = ((ItemHatch) helper.getBlockEntity(itemIn)).getInventory().itemStorage.itemHandler;
            output = ((ItemHatch) helper.getBlockEntity(itemOut)).getInventory().itemStorage.itemHandler;
            fluids = ((FluidHatch) helper.getBlockEntity(fluidIn)).getInventory().fluidStorage.fluidHandler;
            machine.unlink();
            machine.tick();
            helper.assertTrue(machine.isShapeValid() && machine.getStructureCapabilities().machineTier() == TechTier.LUV,
                    "LuV center must form with the native EV inputs and the IV core");
            machine.getUserConfig().setMaxParallelLimit(1);
            machine.getUserConfig().setPowerCapEuPerTick(RATE);

            var cable = BuiltInRegistries.ITEM.get(MI.id("annealed_copper_cable")).getDefaultInstance();
            var first = sources.getFirst().outputPos();
            MIBEvPowerGameTests.usePipeItem(helper, first, Direction.SOUTH, cable);
            rail = new ArrayList<>();
            for (BlockPos p = first.south(); p.getX() <= sourceX.getLast(); p = p.east()) {
                rail.add(p);
                if (p.getX() < sourceX.getLast()) MIBEvPowerGameTests.usePipeItem(helper, p, Direction.EAST, cable);
            }
            for (var source : sources.subList(1, sources.size())) {
                MIBEvPowerGameTests.usePipeItem(helper, source.outputPos(), Direction.SOUTH, cable);
            }
            for (var p : List.of(power, second)) MIBEvPowerGameTests.usePipeItem(helper, p, Direction.NORTH, cable);
            previousStored = stored();
            helper.onEachTick(this::sample);
        }

        void select(String recipe) {
            machine.getUserConfig().setLockedRecipeId(MIB.id("nano_manufacturing/" + recipe));
            stagePaid = 0;
            lastWorkTick = -1;
            ratedThree = 0;
            ratedFour = 0;
            uninterrupted = true;
        }

        void put(int slot, String path, int amount) {
            helper.assertTrue(input.insertItem(slot, new ItemStack(BuiltInRegistries.ITEM.get(MIB.id(path)), amount), false).isEmpty(),
                    "Failed to insert " + path);
        }

        void transfer(String path, int slot) {
            var item = BuiltInRegistries.ITEM.get(MIB.id(path));
            for (int i = 0; i < output.getSlots(); i++) {
                if (!output.getStackInSlot(i).is(item)) continue;
                var actual = output.extractItem(i, 1, false);
                helper.assertTrue(actual.is(item) && actual.getCount() == 1 && input.insertItem(slot, actual, false).isEmpty(),
                        "Could not route actual " + path);
                return;
            }
            helper.fail("Missing actual intermediate " + path);
        }

        int count(IItemHandler handler, String path) {
            var item = BuiltInRegistries.ITEM.get(MIB.id(path));
            int count = 0;
            for (int i = 0; i < handler.getSlots(); i++) {
                var stack = handler.getStackInSlot(i);
                if (stack.is(item)) count += stack.getCount();
            }
            return count;
        }

        void precursor(int amount) {
            fill(fluids, new FluidStack(MIBFluids.CARBON_VAPOR_PRECURSOR.source().get(), amount));
        }

        void fuel(int perSource) {
            for (var s : sources) fill(s.fuel().fluidStorage.fluidHandler, new FluidStack(MIFluids.DIESEL.asFluid(), perSource));
        }

        void fill(IFluidHandler handler, FluidStack stack) {
            helper.assertTrue(handler.fill(stack, FluidAction.EXECUTE) == stack.getAmount(), "Rejected " + stack);
        }

        long fuelRemaining() {
            return sources.stream().flatMap(s -> s.fuel().getFluidStacks().stream())
                    .mapToLong(s -> s.getAmount()).sum();
        }

        long sourceAndRail() {
            long eu = sources.stream().mapToLong(s -> s.out().getEu()).sum();
            for (var p : rail) {
                var pipe = (PipeBlockEntity) helper.getBlockEntity(p);
                var node = pipe.getNodes().stream().filter(ElectricityNetworkNode.class::isInstance).findFirst().orElseThrow();
                eu += node.toTag(new CompoundTag(), helper.getLevel().registryAccess()).getLong("eu");
            }
            return eu;
        }

        long stored() {
            return sourceAndRail() + inlets.stream().mapToLong(h -> h.getEu()).sum();
        }

        void sample() {
            long draw = machine.getProcessingEngine().getLastTickTotalPower();
            long current = stored();
            long generated = draw + current - previousStored;
            previousStored = current;
            if (draw == 0) return;
            paid += draw;
            stagePaid += draw;
            long tick = helper.getTick();
            uninterrupted &= draw == RATE && (lastWorkTick == -1 || tick == lastWorkTick + 1);
            lastWorkTick = tick;
            if (generated == 49_152) ratedThree++;
            if (generated == RATE) ratedFour++;
        }

        void assertCold() {
            helper.assertTrue(stored() == 0 && paid == 0 && fuelRemaining() == 0, "The circuit must start uncharged");
        }

        void assertBlocked(String product) {
            helper.assertTrue(stagePaid == 0 && count(output, product) == 0,
                    "Powered recipe must not start without its carbon vapor precursor: " + product);
        }

        void assertPrecursorSpent() {
            helper.assertTrue(fluids.drain(500, FluidAction.SIMULATE).isEmpty(), "Unexpected remaining precursor");
        }

        void awaitOutput(String path, int amount) {
            helper.assertTrue(count(output, path) == amount,
                    "Missing output " + path + " at t" + helper.getTick() + "; stage paid=" + stagePaid + ", stored=" + stored());
        }

        void verifyWork(String path, int ticks, int generationRate) {
            int samples = generationRate == RATE ? ratedFour : ratedThree;
            MIB.LOGGER.info("ZPM bootstrap {}: t{}, {} paid EU, {}/{} samples at {} EU/t, uninterrupted={}",
                    path, helper.getTick(), stagePaid, samples, ticks, generationRate, uninterrupted);
            helper.assertTrue(stagePaid == (long) RATE * ticks && uninterrupted && samples == ticks,
                    "Incorrect paid work or live generation for " + path);
        }

        void awaitExhaustion() {
            helper.assertTrue(fuelRemaining() == 0 && sourceAndRail() == 0, "Waiting for test diesel and supply buffer to drain");
        }

        void assertBalance(int fuelPerSource, int ticks) {
            long remaining = stored();
            long generated = (long) fuelPerSource * sources.size() * 800;
            MIB.LOGGER.info("ZPM bootstrap power balance: {} sources, {} mB each, {} paid EU, {} EU left",
                    sources.size(), fuelPerSource, paid, remaining);
            helper.assertTrue(paid == (long) RATE * ticks && generated == paid + remaining, "Energy must balance without injection");
        }
    }
}
