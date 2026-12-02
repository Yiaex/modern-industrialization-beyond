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
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;

/** A survival-supply test of the real Tokamak, not the compact legacy shape or injected EU. */
@GameTestHolder(MIB.ID)
public final class MIBZpmPlasmaGameTests {
    private static final int RATE = 524_288;
    private static final int WORK_TICKS = 100;
    private static final long HATCH_CAPACITY = 4_915_200;
    private static final int DIESEL_PER_SOURCE = 16_896;

    private MIBZpmPlasmaGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateFirstPlasma() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_first_zpm_plasma",
                MIB.id("empty_large").toString(), Rotation.NONE, 1550, 0, true, false, 1, 1, false,
                helper -> verifyFirstPlasma(helper, false)),
                new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_zpm_isotope_to_components",
                        MIB.id("empty_industrial_line").toString(), Rotation.NONE, 1750, 0, true, false, 1, 1, false,
                        helper -> verifyFirstPlasma(helper, true)),
                new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_repeated_high_yield_tokamak",
                        MIB.id("empty_large").toString(), Rotation.NONE, 10_000, 0, true, false, 1, 1, false,
                        MIBZpmPlasmaGameTests::verifyHighYield));
    }

    private record Tokamak(BeyondMultiblockBlockEntity reactor, Bank bank, IFluidHandler deuterium,
            IFluidHandler tritium, IFluidHandler output) {}

    private static Tokamak buildTokamak(GameTestHelper helper) {
        var id = MIBMachines.LARGE_FUSION_REACTOR.block().getId();
        var variant = UnifiedStructureRegistry.get(id).getVariant("v2_tokamak");
        var origin = new BlockPos(8, 5, 5);
        var coolingCells = variant.cells().values().stream().filter(c -> c.role() == StructureSlotRole.SPECIAL_MODULE).toList();
        var coil = BuiltInRegistries.BLOCK.get(MIB.id("magnetic_confinement_coil"));
        long coils = variant.cells().values().stream().filter(c -> c.previewState().is(coil)).count();
        helper.assertTrue(coolingCells.size() == 16 && coils == 39,
                "Unexpected native v2 Tokamak module count");
        var reactor = MIBOverhaulPhase3GameTests.buildVariantInWorld(helper, origin, id, variant,
                TechTier.ZPM, TechTier.LUV, null, ModuleBlocks.CRYOGENIC_FLUX_COOLING_MODULE.get());
        var coolantPos = StructureVariant.toWorldPos(origin, Direction.NORTH, coolingCells.getFirst().relativePos());

        // Two reachable rows in the bottom ring; the y=3 cable comb is outside the structure.
        var hatchPositions = new ArrayList<BlockPos>();
        for (int x = 5; x <= 11; x++) hatchPositions.add(new BlockPos(x, 4, 6));
        for (int x = 6; x <= 9; x++) hatchPositions.add(new BlockPos(x, 4, 14));
        for (var p : hatchPositions) energy(helper, p);
        var input = fluid(helper, new BlockPos(5, 4, 14), true);
        var tritiumInput = fluid(helper, new BlockPos(11, 4, 14), true);
        var output = fluid(helper, new BlockPos(10, 4, 14), false);

        helper.setBlock(coolantPos, ModuleBlocks.SUPERCONDUCTING_COOLING_MODULE.get());
        reactor.unlink();
        reactor.tick();
        helper.assertTrue(!reactor.isShapeValid(), "The lower-tier coolant must not form the v2 Tokamak");
        helper.setBlock(coolantPos, ModuleBlocks.CRYOGENIC_FLUX_COOLING_MODULE.get());
        reactor.unlink();
        reactor.tick();
        var caps = reactor.getStructureCapabilities();
        helper.assertTrue(reactor.isShapeValid() && caps.machineTier() == TechTier.ZPM
                        && caps.coolingLevel() >= 2 && caps.getPropertyLevel("magnetic_confinement") >= 1
                        && reactor.getEnergyComponents().size() == 11,
                "Restored v2 Tokamak must form with LuV core and 11 EV inlets: " + caps.mismatchReason());

        return new Tokamak(reactor, connectBank(helper, 8, hatchPositions), input, tritiumInput, output);
    }

    private static void verifyFirstPlasma(GameTestHelper helper, boolean fullLine) {
        var plant = buildTokamak(helper);
        var reactor = plant.reactor;
        var bank = plant.bank;
        var input = plant.deuterium;
        var tritiumInput = plant.tritium;
        var output = plant.output;
        var downstream = fullLine ? buildDownstream(helper) : null;

        var deuterium = MIFluids.DEUTERIUM.asFluid();
        var tritium = MIFluids.TRITIUM.asFluid();
        var plasma = MIBFluids.HIGH_ENERGY_PLASMA.source().get();
        configure(reactor, MIB.id("large_fusion/high_energy_plasma"), RATE);
        var meter = new Draw(helper, reactor, RATE);

        var sequence = helper.startSequence().thenExecuteAfter(8, () -> {
                    bank.assertCold();
                    if (downstream != null) downstream.start();
                    fill(helper, input, new FluidStack(deuterium, 500));
                    bank.charge();
                })
                .thenWaitUntil(() -> {
                    if (downstream != null) downstream.awaitTritium();
                })
                .thenExecute(() -> fill(helper, tritiumInput, downstream != null
                        ? extract(helper, downstream.tritiumOutput, new FluidStack(tritium, 499))
                        : new FluidStack(tritium, 499)))
                .thenWaitUntil(bank::awaitFull)
                .thenExecuteAfter(8, () -> {
                    helper.assertTrue(meter.paid == 0 && bank.stored() == 11 * HATCH_CAPACITY
                                    && output.drain(1, FluidAction.SIMULATE).isEmpty(),
                            "Even a fully charged reactor must not run short 1 mB of tritium");
                    fill(helper, tritiumInput, downstream != null
                            ? extract(helper, downstream.tritiumOutput, new FluidStack(tritium, 1))
                            : new FluidStack(tritium, 1));
                })
                .thenWaitUntil(() -> helper.assertTrue(output.drain(new FluidStack(plasma, 1_001), FluidAction.SIMULATE).getAmount() == 1_000,
                        "No actual 1,000 mB high-energy plasma from charged Tokamak; work=" + meter.paid))
                .thenIdle(1)
                .thenExecute(() -> {
                    long remaining = bank.stored();
                    helper.assertTrue(meter.ticks == WORK_TICKS && meter.paid == (long) RATE * WORK_TICKS && meter.uninterrupted,
                            "The recipe must pay the full 524288 EU on 100 consecutive ticks");
                    bank.assertBalance(meter.paid);
                    helper.assertTrue(input.drain(1, FluidAction.SIMULATE).isEmpty()
                                    && tritiumInput.drain(1, FluidAction.SIMULATE).isEmpty(), "Both isotope inputs must be spent");
                    MIB.LOGGER.info("ZPM first real plasma: t{}, {} paid ticks, {} EU paid, {} EU left, 1000 mB made",
                            helper.getTick(), meter.ticks, meter.paid, remaining);
                });
        if (downstream != null) {
            sequence.thenWaitUntil(downstream.bank::awaitFull)
                    .thenExecute(() -> downstream.acceptPlasma(output))
                    .thenWaitUntil(downstream::awaitProducts)
                    .thenIdle(1)
                    .thenExecute(() -> downstream.verifyProducts(output));
        }
        sequence.thenSucceed();
    }

    private static void verifyHighYield(GameTestHelper helper) {
        var plant = buildTokamak(helper);
        int rate = 1_048_576;
        configure(plant.reactor, MIB.id("large_fusion/tokamak_high_yield_plasma"), rate);
        var meter = new Draw(helper, plant.reactor, rate);
        var sequence = helper.startSequence().thenExecuteAfter(8, () -> {
            plant.bank.assertCold();
            fill(helper, plant.deuterium, new FluidStack(MIFluids.DEUTERIUM.asFluid(), 2_000));
            fill(helper, plant.tritium, new FluidStack(MIFluids.TRITIUM.asFluid(), 2_000));
        });
        int fuelLot = 16_400;
        for (int i = 0; i < 8; i++) {
            sequence.thenWaitUntil(() -> helper.assertTrue(plant.bank.dieselRemaining() == 0, "Consume the previous diesel lot"))
                    .thenExecute(() -> plant.bank.charge(fuelLot)).thenIdle(1);
        }
        var plasma = new FluidStack(MIBFluids.HIGH_ENERGY_PLASMA.source().get(), 5_001);
        sequence.thenWaitUntil(() -> helper.assertTrue(plant.output.drain(plasma, FluidAction.SIMULATE).getAmount() == 5_000,
                        "Produce both high-yield batches on the EV diesel supply; paid=" + meter.paid))
                .thenWaitUntil(() -> plant.bank.assertBalance(8 * fuelLot, meter.paid))
                .thenExecute(() -> {
                    helper.assertTrue(meter.paid == 2L * rate * 200 && plant.deuterium.drain(1, FluidAction.SIMULATE).isEmpty()
                            && plant.tritium.drain(1, FluidAction.SIMULATE).isEmpty(), "High-yield isotope and EU balance");
                    MIB.LOGGER.info("High-yield Tokamak: 5000 mB, {} EU paid at tick {}, {} EU reserve", meter.paid,
                            helper.getTick(), plant.bank.stored());
                }).thenSucceed();
    }

    static void fill(GameTestHelper helper, IFluidHandler target, FluidStack stack) {
        helper.assertTrue(target.fill(stack, FluidAction.EXECUTE) == stack.getAmount(), "Rejected " + stack);
    }

    private static FluidStack extract(GameTestHelper helper, IFluidHandler from, FluidStack request) {
        var actual = from.drain(request, FluidAction.EXECUTE);
        helper.assertTrue(actual.getAmount() == request.getAmount() && actual.is(request.getFluid()),
                "Missing actual upstream " + request);
        return actual;
    }

    static void configure(BeyondMultiblockBlockEntity machine, ResourceLocation recipe, int rate) {
        var config = machine.getUserConfig();
        config.setLockedRecipeId(recipe);
        config.setMaxParallelLimit(1);
        config.setPowerCapEuPerTick(rate);
    }

    static EnergyComponent energy(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, MultiblockHatches.EV_ENERGY.input().asBlock());
        return ((EnergyHatch) helper.getBlockEntity(pos)).getEnergyComponent();
    }

    static IFluidHandler fluid(GameTestHelper helper, BlockPos pos, boolean input) {
        helper.setBlock(pos, (input ? MultiblockHatches.HIGHLY_ADVANCED_FLUID.input()
                : MultiblockHatches.HIGHLY_ADVANCED_FLUID.output()).asBlock());
        return ((FluidHatch) helper.getBlockEntity(pos)).getInventory().fluidStorage.fluidHandler;
    }

    static IItemHandler item(GameTestHelper helper, BlockPos pos, boolean input) {
        helper.setBlock(pos, (input ? MultiblockHatches.HIGHLY_ADVANCED_ITEM.input()
                : MultiblockHatches.HIGHLY_ADVANCED_ITEM.output()).asBlock());
        return ((ItemHatch) helper.getBlockEntity(pos)).getInventory().itemStorage.itemHandler;
    }

    static Bank connectBank(GameTestHelper helper, int x, List<BlockPos> hatchPositions) {
        var sources = List.of(-6, -2, 2, 6).stream()
                .map(i -> MIBEvPowerGameTests.buildNativeEvGenerator(helper, new BlockPos(x + i, 2, 2))).toList();
        var stores = hatchPositions.stream()
                .map(p -> ((EnergyHatch) helper.getBlockEntity(p)).getEnergyComponent()).toList();
        var cable = BuiltInRegistries.ITEM.get(MI.id("annealed_copper_cable")).getDefaultInstance();
        var rails = new LinkedHashSet<BlockPos>();
        class Wiring {
            void extend(BlockPos from, Direction side) {
                MIBEvPowerGameTests.usePipeItem(helper, from, side, cable);
                rails.add(from.relative(side));
            }
        }
        var wire = new Wiring();
        wire.extend(sources.getFirst().outputPos(), Direction.SOUTH);
        for (int i = x - 6; i < x + 6; i++) wire.extend(new BlockPos(i, 2, 6), Direction.EAST);
        for (var source : sources.subList(1, sources.size())) wire.extend(source.outputPos(), Direction.SOUTH);
        wire.extend(new BlockPos(x, 2, 6), Direction.UP);
        int maxZ = hatchPositions.stream().mapToInt(BlockPos::getZ).max().orElseThrow();
        for (int z = 6; z < maxZ; z++) wire.extend(new BlockPos(x, 3, z), Direction.SOUTH);
        for (int z = 6; z <= maxZ; z++) {
            final int row = z;
            var columns = hatchPositions.stream().filter(p -> p.getZ() == row).mapToInt(BlockPos::getX).summaryStatistics();
            if (columns.getCount() == 0) continue;
            for (int i = x; i > columns.getMin(); i--) wire.extend(new BlockPos(i, 3, z), Direction.WEST);
            for (int i = x; i < columns.getMax(); i++) wire.extend(new BlockPos(i, 3, z), Direction.EAST);
        }
        for (var p : hatchPositions) MIBEvPowerGameTests.usePipeItem(helper, p, Direction.DOWN, cable);
        return new Bank(helper, stores, sources, rails);
    }

    private static Downstream buildDownstream(GameTestHelper helper) {
        // The circuits are electrically isolated. Only material transfers join the three machines.
        var centrifugeId = MIBMachines.LARGE_INDUSTRIAL_CENTRIFUGE.block().getId();
        var centrifuge = MIBOverhaulPhase3GameTests.buildVariantInWorld(helper, new BlockPos(39, 3, 7), centrifugeId,
                UnifiedStructureRegistry.get(centrifugeId).getVariant("v2_standard"),
                TechTier.HV, TechTier.HV, null, null);
        var centrifugePower = new BlockPos(39, 2, 7);
        var centrifugeStore = energy(helper, centrifugePower);
        var deuterium = fluid(helper, new BlockPos(38, 2, 7), true);
        var tritium = fluid(helper, new BlockPos(40, 2, 7), false);
        centrifuge.unlink();
        centrifuge.tick();
        helper.assertTrue(centrifuge.isShapeValid() && centrifuge.getStructureCapabilities().getPropertyLevel("rotor_tier") >= 1,
                "HV industrial centrifuge must form with rotor tier 1 or above");
        configure(centrifuge, MIB.id("centrifuge/industrial_tritium_separation"), 256);
        var isotopeDraw = new Draw(helper, centrifuge, 256);
        var source = MIBEvPowerGameTests.buildNativeEvGenerator(helper, new BlockPos(39, 2, 2));
        var cable = BuiltInRegistries.ITEM.get(MI.id("annealed_copper_cable")).getDefaultInstance();
        MIBEvPowerGameTests.usePipeItem(helper, source.outputPos(), Direction.SOUTH, cable);
        MIBEvPowerGameTests.usePipeItem(helper, centrifugePower, Direction.NORTH, cable);
        var isotopeBank = new Bank(helper, List.of(centrifugeStore), List.of(source), List.of(source.outputPos().south()));

        var plasmaId = MIBMachines.PLASMA_PROCESSING_CENTER.block().getId();
        var centerVariant = UnifiedStructureRegistry.get(plasmaId).getVariant("v2_standard");
        var magneticCoil = BuiltInRegistries.BLOCK.get(MIB.id("magnetic_confinement_coil"));
        helper.assertTrue(centerVariant.cells().values().stream().filter(c -> c.role() == StructureSlotRole.SPECIAL_MODULE).count() == 16
                        && centerVariant.cells().values().stream().filter(c -> c.previewState().is(magneticCoil)).count() == 16,
                "Plasma center structure should require 16 heat coils and 16 magnetic coils");
        var center = MIBOverhaulPhase3GameTests.buildVariantInWorld(helper, new BlockPos(24, 5, 5), plasmaId,
                centerVariant, TechTier.ZPM, TechTier.LUV, null, ModuleBlocks.SUPERALLOY_COIL.get());
        var hatches = new ArrayList<BlockPos>();
        for (int i = 21; i <= 27; i++) hatches.add(new BlockPos(i, 4, 6));
        for (int i = 22; i <= 25; i++) hatches.add(new BlockPos(i, 4, 7));
        for (var p : hatches) energy(helper, p);
        var plasmaInput = fluid(helper, new BlockPos(24, 4, 8), true);
        var itemInput = item(helper, new BlockPos(23, 4, 8), true);
        var itemOutput = item(helper, new BlockPos(25, 4, 8), false);
        center.unlink();
        center.tick();
        helper.assertTrue(center.isShapeValid() && center.getStructureCapabilities().machineTier() == TechTier.ZPM
                        && center.getStructureCapabilities().coilTemperatureK() == 5_400
                        && center.getStructureCapabilities().getPropertyLevel("magnetic_confinement") >= 1
                        && center.getEnergyComponents().size() == 11,
                "ZPM plasma center must form with the 5400 K coils and 11 actual inlets: "
                        + center.getStructureCapabilities().mismatchReason());
        configure(center, MIB.id("plasma_processing/neutron_alloy_and_fusion_core"), 262_144);
        var plasmaDraw = new Draw(helper, center, 262_144);
        var bank = connectBank(helper, 24, hatches);
        return new Downstream(helper, deuterium, tritium, isotopeDraw, isotopeBank, plasmaInput, itemInput,
                itemOutput, plasmaDraw, bank);
    }

    private record Downstream(GameTestHelper helper, IFluidHandler deuteriumInput, IFluidHandler tritiumOutput,
                              Draw isotopeDraw, Bank isotopeBank, IFluidHandler plasmaInput, IItemHandler itemInput,
                              IItemHandler itemOutput, Draw plasmaDraw, Bank bank) {
        void start() {
            isotopeBank.assertCold();
            bank.assertCold();
            fill(helper, deuteriumInput, new FluidStack(MIFluids.DEUTERIUM.asFluid(), 1_000));
            isotopeBank.charge(58);
            bank.charge();
            var tungsten = new ItemStack(BuiltInRegistries.ITEM.get(MI.id("tungsten_plate")), 4);
            var wires = new ItemStack(BuiltInRegistries.ITEM.get(MIB.id("nano_superconductor_wire")), 2);
            helper.assertTrue(itemInput.insertItem(0, tungsten, false).isEmpty()
                            && itemInput.insertItem(1, wires, false).isEmpty(),
                    "Prepared plasma processing solids must fit");
        }

        void awaitTritium() {
            var tritium = new FluidStack(MIFluids.TRITIUM.asFluid(), 501);
            helper.assertTrue(tritiumOutput.drain(tritium, FluidAction.SIMULATE).getAmount() == 500
                            && isotopeDraw.ticks == 180,
                    "No measured 500 mB tritium from industrial centrifuge; paid=" + isotopeDraw.paid);
            helper.assertTrue(isotopeDraw.uninterrupted && isotopeDraw.paid == 46_080
                            && isotopeBank.stored() == 320,
                    "Real tritium production must spend 46,080 EU");
            isotopeBank.assertBalance(58, isotopeDraw.paid);
        }

        void acceptPlasma(IFluidHandler upstream) {
            helper.assertTrue(plasmaDraw.paid == 0 && count("neutron_resistant_alloy_plate") == 0 && count("fusion_control_core") == 0,
                    "Prepared solids and full power should not start the plasma center without real plasma");
            fill(helper, plasmaInput, extract(helper, upstream, new FluidStack(MIBFluids.HIGH_ENERGY_PLASMA.source().get(), 500)));
        }

        void awaitProducts() {
            helper.assertTrue(count("neutron_resistant_alloy_plate") == 2 && count("fusion_control_core") == 1,
                    "No actual 2 alloy plates and 1 control core downstream; paid=" + plasmaDraw.paid);
        }

        void verifyProducts(IFluidHandler upstream) {
            helper.assertTrue(plasmaDraw.ticks == 200 && plasmaDraw.paid == 52_428_800 && plasmaDraw.uninterrupted,
                    "Plasma center must spend 262,144 EU for each of 200 consecutive work ticks");
            bank.assertBalance(plasmaDraw.paid);
            helper.assertTrue(itemInput.getStackInSlot(0).isEmpty() && itemInput.getStackInSlot(1).isEmpty(),
                    "Both prepared solid ingredients must have been consumed");
            helper.assertTrue(plasmaInput.drain(1, FluidAction.SIMULATE).isEmpty()
                            && upstream.drain(1000, FluidAction.SIMULATE).getAmount() == 500,
                    "Exactly 500 mB of the actual plasma must have been consumed");
            helper.assertTrue(tritiumOutput.drain(1, FluidAction.SIMULATE).isEmpty()
                            && deuteriumInput.drain(1, FluidAction.SIMULATE).isEmpty(),
                    "Isotope stage liquids must actually have moved and been used");
            MIB.LOGGER.info("ZPM isotope-to-components: 500 mB tritium, 1000 mB made/500 mB spent plasma, "
                            + "2 plates and 1 core, {} EU paid across all three machines",
                    isotopeDraw.paid + 52_428_800 + plasmaDraw.paid);
        }

        int count(String path) {
            var expected = BuiltInRegistries.ITEM.get(MIB.id(path));
            int count = 0;
            for (int i = 0; i < itemOutput.getSlots(); i++) {
                var stack = itemOutput.getStackInSlot(i);
                if (stack.is(expected)) count += stack.getCount();
            }
            return count;
        }
    }

    record Bank(GameTestHelper helper, List<EnergyComponent> inlets,
                        List<MIBEvPowerGameTests.NativeEvGenerator> sources, Iterable<BlockPos> rails) {
        long stored() {
            return inlets.stream().mapToLong(EnergyComponent::getEu).sum();
        }

        long dieselRemaining() {
            return sources.stream().flatMap(s -> s.fuel().getFluidStacks().stream()).mapToLong(s -> s.getAmount()).sum();
        }

        long sourceAndCable() {
            long eu = sources.stream().mapToLong(s -> s.out().getEu()).sum();
            for (var p : rails) {
                var pipe = (PipeBlockEntity) helper.getBlockEntity(p);
                var node = pipe.getNodes().stream().filter(ElectricityNetworkNode.class::isInstance).findFirst().orElseThrow();
                eu += node.toTag(new CompoundTag(), helper.getLevel().registryAccess()).getLong("eu");
            }
            return eu;
        }

        void assertCold() {
            helper.assertTrue(stored() == 0 && sourceAndCable() == 0 && dieselRemaining() == 0,
                    "Generators, cables and hatches must start cold");
        }

        void awaitFull() {
            helper.assertTrue(inlets.stream().allMatch(h -> h.getEu() == HATCH_CAPACITY)
                            && dieselRemaining() == 0 && sourceAndCable() == 0,
                    "Native diesel must fill all inlets and empty the supply side; stored=" + stored()
                            + " fuel=" + dieselRemaining() + " supply EU=" + sourceAndCable());
        }

        void charge() {
            charge(DIESEL_PER_SOURCE);
        }

        void charge(int mb) {
            for (var s : sources) fill(helper, s.fuel().fluidStorage.fluidHandler, new FluidStack(MIFluids.DIESEL.asFluid(), mb));
        }

        void assertBalance(long paid) {
            assertBalance(DIESEL_PER_SOURCE, paid);
        }

        void assertBalance(int mb, long paid) {
            helper.assertTrue(sourceAndCable() == 0 && dieselRemaining() == 0
                            && (long) mb * sources.size() * 800 == paid + stored(),
                    "Actual diesel generated must equal paid work plus remaining hatch EU");
        }
    }

    static final class Draw {
        long last = -1;
        long paid;
        int ticks;
        boolean uninterrupted = true;

        Draw(GameTestHelper helper, BeyondMultiblockBlockEntity machine, int rate) {
            helper.startSequence().thenExecuteFor(Integer.MAX_VALUE, () -> {
                long draw = machine.getProcessingEngine().getLastTickTotalPower();
                if (draw == 0) return;
                long t = helper.getTick();
                uninterrupted &= draw == rate && (last == -1 || t == last + 1);
                last = t;
                ticks++;
                paid += draw;
            });
        }
    }
}
