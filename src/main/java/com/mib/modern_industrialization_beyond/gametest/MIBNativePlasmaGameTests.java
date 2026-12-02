package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.MIComponents;
import aztech.modern_industrialization.MIItem;
import aztech.modern_industrialization.machines.blockentities.ElectricWaterPumpBlockEntity;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.multiblocks.FusionReactorBlockEntity;
import aztech.modern_industrialization.machines.components.EnergyComponent;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.pipes.api.PipeConfigType;
import aztech.modern_industrialization.pipes.api.PipeEndpointType;
import aztech.modern_industrialization.pipes.api.SavedPipeConfig;
import aztech.modern_industrialization.pipes.fluid.FluidPipeInterface;
import aztech.modern_industrialization.pipes.gui.PipeScreenHandler;
import aztech.modern_industrialization.pipes.electricity.ElectricityNetworkNode;
import aztech.modern_industrialization.pipes.fluid.FluidNetworkNode;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.pipes.impl.PipeBlockEntity;
import aztech.modern_industrialization.util.Simulation;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;

/** The first stock helium-plasma batch, piped from the MI reactor to the MI turbine. */
@GameTestHolder(MIB.ID)
public final class MIBNativePlasmaGameTests {
    private static final int ISOTOPE_MB = 1_000;
    private static final long FUSION_WORK_EU = 14_400_000L;
    private static final long TURBINE_GROSS_EU = 100_000_000L;

    private enum Feed { SINGLE_SEEDED_BATCH, DEUTERIUM_TANKS, RAW_WATER, ENDURANCE }

    private MIBNativePlasmaGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> nativePlasma() {
        var suite = new ArrayList<>(List.of(new TestFunction("defaultBatch", MIB.ID + ".native_helium_plasma_fuel_bridge",
                MIB.id("empty_industrial_line").toString(), Rotation.NONE, 1_850, 0, true, false, 1, 1, false,
                h -> verify(h, Feed.SINGLE_SEEDED_BATCH)),
                new TestFunction("defaultBatch", MIB.ID + ".native_plasma_automated_repeat_fuel",
                        MIB.id("empty_industrial_line").toString(), Rotation.NONE, 4_500, 0, true, false, 1, 1, false,
                        h -> verify(h, Feed.DEUTERIUM_TANKS)),
                pairedFuelRestart(true), pairedFuelRestart(false),
                new TestFunction("defaultBatch", MIB.ID + ".water_pump_to_deuterium",
                        MIB.id("empty_industrial_line").toString(), Rotation.NONE, 18_000, 0, true, false, 1, 1, false,
                        MIBNativePlasmaGameTests::verifyWaterToDeuterium),
                new TestFunction("defaultBatch", MIB.ID + ".water_to_native_fusion_to_qt_uu",
                        MIB.id("empty_fusion_plant").toString(), Rotation.NONE, 22_000, 0, true, false, 1, 1, false,
                        h -> verify(h, Feed.RAW_WATER))));
        if (Boolean.getBoolean("mib.endurance")) {
            suite.add(new TestFunction("endurance", MIB.ID + ".water_to_spacetime_alloy",
                    "mib_endurance:empty_endurance_plant", Rotation.NONE, 600_000, 0, true, false, 1, 1, false,
                    h -> verify(h, Feed.ENDURANCE)));
        }
        return suite;
    }

    private static TestFunction pairedFuelRestart(boolean blockDeuterium) {
        String name = blockDeuterium ? "paired_fuel_blocked_deuterium_reload" : "paired_fuel_blocked_tritium_reload";
        return new TestFunction("defaultBatch", MIB.ID + "." + name, MIB.id("empty_industrial_line").toString(),
                Rotation.NONE, 2_500, 0, true, false, 1, 1, false, h -> verifyBlockedOutlet(h, blockDeuterium));
    }

    private static void verifyBlockedOutlet(GameTestHelper h, boolean blockDeuterium) {
        var origin = new BlockPos(8, 3, 8);
        var id = MIBMachines.LARGE_INDUSTRIAL_CENTRIFUGE.block().getId();
        var machine = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, origin, id,
                UnifiedStructureRegistry.get(id).getVariant("v2_standard"), TechTier.HV, TechTier.HV, null, null);
        var deuterium = MIFluids.DEUTERIUM.asFluid();
        var tritium = MIFluids.TRITIUM.asFluid();
        var input = MIBZpmPlasmaGameTests.fluid(h, origin.below().west(), true);
        var direct = MIBZpmPlasmaGameTests.fluid(h, origin.west(), false);
        var converted = MIBZpmPlasmaGameTests.fluid(h, origin.below().east(), false);
        var selector = MIBZpmPlasmaGameTests.item(h, origin.east(), true);
        var power = MIBZpmPlasmaGameTests.energy(h, origin.below());
        lock(h, origin.west(), deuterium);
        lock(h, origin.below().east(), tritium);
        machine.unlink();
        machine.tick();
        h.assertTrue(machine.isShapeValid(), "Two dedicated isotope outlets and one selector hatch must form");
        var recipe = MIB.id("centrifuge/paired_fusion_fuel");
        MIBZpmPlasmaGameTests.configure(machine, recipe, 256);
        var blockedPos = blockDeuterium ? origin.west() : origin.below().east();
        var blocked = blockDeuterium ? direct : converted;
        var isotope = blockDeuterium ? deuterium : tritium;
        var tank = ((FluidHatch) h.getBlockEntity(blockedPos)).getInventory().getFluidStacks().getFirst();
        int capacity = blocked.getTankCapacity(0);
        h.startSequence().thenExecuteAfter(8, () -> {
                    MIBZpmPlasmaGameTests.fill(h, input, new FluidStack(deuterium, 9_000));
                    selector.insertItem(0, stack(MI.id("fluid_pipe")), false);
                    power.insertEu(276_480, Simulation.ACT);
                })
                .thenWaitUntil(() -> h.assertTrue(machine.getProcessingEngine().getActiveBatch() != null,
                        "First complete feed dose must start"))
                .thenExecute(() -> {
                    tank.setKey(FluidVariant.of(isotope));
                    tank.setAmount(capacity);
                })
                .thenExecuteAfter(400, () -> {
                    h.assertTrue(amount(blocked, isotope) == capacity, "Blocked outlet cannot accept fluid");
                    var level = h.getLevel();
                    var pos = machine.getBlockPos();
                    var saved = machine.saveWithFullMetadata(level.registryAccess());
                    var restored = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
                            pos, machine.getBlockState(), saved, level.registryAccess());
                    h.assertTrue(restored instanceof BeyondMultiblockBlockEntity, "Reload saved centrifuge");
                    level.removeBlockEntity(pos);
                    level.setBlockEntity(restored);
                    h.assertTrue(blocked.drain(new FluidStack(isotope, capacity), IFluidHandler.FluidAction.EXECUTE)
                            .getAmount() == capacity, "Remove exactly the initial obstruction after reload");
                })
                .thenWaitUntil(() -> h.assertTrue(amount(direct, deuterium) == 3_000 && amount(converted, tritium) == 3_000,
                        "Await both reserved outputs from all three doses"))
                .thenIdle(10)
                .thenExecute(() -> {
                    BeyondMultiblockBlockEntity restored = h.getBlockEntity(origin);
                    h.assertTrue(restored != machine && restored.getMemoryDatabase().getEntry(recipe).orElseThrow()
                                    .totalOperationsCompleted() == 3 && amount(input, deuterium) == 0
                                    && amount(direct, deuterium) == 3_000 && amount(converted, tritium) == 3_000
                                    && selector.getStackInSlot(0).getCount() == 1 && power.getEu() == 0,
                            "Reload must preserve all three doses, both products, the pipe and the energy balance");
                }).thenSucceed();
    }

    private static void verify(GameTestHelper h, Feed feed) {
        boolean waterFed = feed == Feed.RAW_WATER || feed == Feed.ENDURANCE;
        var origin = new BlockPos(15, 4, 1);
        var id = MI.id("fusion_reactor");
        var shape = UnifiedStructureRegistry.get(id).defaultVariant();
        var chambers = BuiltInRegistries.BLOCK.get(MI.id("fusion_chamber"));
        var frames = BuiltInRegistries.BLOCK.get(MI.id("highly_advanced_machine_hull"));
        h.assertTrue(shape.cells().values().stream().filter(c -> c.previewState().is(chambers)).count() == 40
                        && shape.cells().values().stream().filter(c -> c.previewState().is(frames)).count() == 203,
                "Pinned native reactor ring must have 40 chambers and 203 hatch-or-frame/structural frame cells");
        for (var cell : shape.cells().values()) {
            if (cell.role() != StructureSlotRole.CONTROLLER) {
                h.setBlock(StructureVariant.toWorldPos(origin, Direction.NORTH, cell.relativePos()), cell.previewState());
            }
        }
        var chamber = new ItemStack(chambers);
        var core = stack(MIB.id("fusion_control_core"));
        var hull = stack(MIB.id("zpm_machine_hull"));
        var grid = CraftingInput.of(3, 3, List.of(chamber, chamber, chamber, core, hull, core, chamber, chamber, chamber));
        var recipe = h.getLevel().getRecipeManager().byKey(MI.id("electric_age/machine/fusion_reactor_asbl")).orElseThrow().value();
        h.assertTrue(recipe instanceof CraftingRecipe r && r.matches(grid, h.getLevel()),
                "Use the actual loaded MIB-native reactor controller crafting recipe");
        var controller = ((CraftingRecipe) recipe).assemble(grid, h.getLevel().registryAccess());
        h.assertTrue(controller.is(BuiltInRegistries.ITEM.get(id)), "Did not craft native fusion controller");
        h.setBlock(origin, Block.byItem(controller.getItem()));
        var reactor = (FusionReactorBlockEntity) h.getBlockEntity(origin);

        var deuterium = MIFluids.DEUTERIUM.asFluid();
        var tritium = MIFluids.TRITIUM.asFluid();
        var plasma = MIFluids.HELIUM_PLASMA.asFluid();
        var hydrogen = MIFluids.HYDROGEN.asFluid();
        var d = MIBZpmPlasmaGameTests.fluid(h, origin.above(), true);
        var t = MIBZpmPlasmaGameTests.fluid(h, origin.below(), true);
        var gasPos = origin.south(14);
        var plasmaPos = origin.east(7).south(7);
        var gas = MIBZpmPlasmaGameTests.fluid(h, gasPos, false);
        var plasmaOutput = MIBZpmPlasmaGameTests.fluid(h, plasmaPos, false);
        lock(h, gasPos, hydrogen);
        lock(h, plasmaPos, plasma);
        var inlet = origin.west(7).south(7).below();
        h.setBlock(inlet, MultiblockHatches.EV_ENERGY.input().asBlock());
        var reactorPower = ((EnergyHatch) h.getBlockEntity(inlet)).getEnergyComponent();

        reactor.orientation.facingDirection = Direction.NORTH;
        reactor.unlink();
        reactor.tick();
        h.assertTrue(reactor.isShapeValid() && reactor.getEnergyComponents().size() == 1,
                "Original ring must accept the real split fluid ports plus EV energy inlet");
        var diesel = MIBEvPowerGameTests.buildNativeEvGenerator(h, new BlockPos(2, 2, 2));
        var ev = stack(MI.id("annealed_copper_cable"));
        var evRoute = new ArrayList<BlockPos>();
        pipe(h, diesel.outputPos(), Direction.SOUTH, ev, evRoute);
        for (int x = 2; x < inlet.getX(); x++) pipe(h, new BlockPos(x, 2, 6), Direction.EAST, ev, evRoute);
        pipe(h, new BlockPos(inlet.getX(), 2, 6), Direction.SOUTH, ev, evRoute);
        pipe(h, new BlockPos(inlet.getX(), 2, 7), Direction.SOUTH, ev, evRoute);
        pipe(h, inlet, Direction.DOWN, ev, evRoute);

        var turbinePos = new BlockPos(27, 4, 8);
        var turbineFuel = MIBEndgameGameTests.buildNativePlasmaTurbine(h, turbinePos);
        var turbineOutput = turbinePos.south(3);
        var qt = stack(MI.id("superconductor_cable"));
        var qtIn = waterFed ? new BlockPos(27, 4, 18) : turbineOutput.south(2);
        QtLoad load = waterFed ? setupQtLoad(h, qtIn.above()) : null;
        h.setBlock(qtIn, MultiblockHatches.SUPERCONDUCTOR_ENERGY.input().asBlock());
        var qtPower = ((EnergyHatch) h.getBlockEntity(qtIn)).getEnergyComponent();
        var qtRail = new ArrayList<BlockPos>();
        if (load != null) MIBEndgameGameTests.reform(h, load.machine(), TechTier.QT);
        pipe(h, turbineOutput, Direction.SOUTH, qt, qtRail);
        for (int z = turbineOutput.getZ() + 1; z < qtIn.getZ() - 1; z++) {
            pipe(h, new BlockPos(qtIn.getX(), qtIn.getY(), z), Direction.SOUTH, qt, qtRail);
        }
        MIBEvPowerGameTests.usePipeItem(h, qtIn, Direction.NORTH, qt);

        // Don't put any plasma into the fixture, even to prime the pipe. It must all come from fusion.
        var fluidPipe = stack(MI.id("fluid_pipe"));
        for (int x = 22; x < 25; x++) {
            MIBEvPowerGameTests.usePipeItem(h, new BlockPos(x, 4, 8), Direction.EAST, fluidPipe);
        }
        MIBEvPowerGameTests.usePipeItem(h, turbinePos.west(), Direction.WEST, fluidPipe);
        MIBEvPowerGameTests.usePipeItem(h, plasmaPos, Direction.EAST, fluidPipe);
        setExtraction(h, plasmaPos.east(), Direction.WEST, plasma);
        if (feed != Feed.SINGLE_SEEDED_BATCH) {
            verifyAutomaticFeed(h, origin, d, t, gas, plasmaOutput, turbineFuel, qtPower, reactorPower,
                    diesel, evRoute, fluidPipe, ev, load, qtRail, feed == Feed.ENDURANCE);
            return;
        }
        var fuel = MIFluids.DIESEL.asFluid();
        var dieselTank = diesel.fuel().fluidStorage.fluidHandler;
        long[] peak = {0};
        long[] prior = {0};
        h.startSequence().thenExecuteFor(Integer.MAX_VALUE, () -> {
            long now = qtPower.getEu();
            peak[0] = Math.max(peak[0], now - prior[0]);
            prior[0] = now;
        });

        h.startSequence().thenExecuteAfter(8, () -> {
                    h.assertTrue(amount(gas, hydrogen) == 0 && amount(plasmaOutput, plasma) == 0
                                    && amount(turbineFuel, plasma) == 0 && qtPower.getEu() == 0 && reactorPower.getEu() == 0,
                            "All buses and plasma ports must start cold");
                    MIBZpmPlasmaGameTests.fill(h, d, new FluidStack(deuterium, ISOTOPE_MB));
                    MIBZpmPlasmaGameTests.fill(h, dieselTank, new FluidStack(fuel, 18_000));
                })
                .thenWaitUntil(() -> h.assertTrue(reactorPower.getEu() >= 500_000,
                        "EV diesel supply never reached real native fusion input"))
                .thenExecute(() -> {
                    h.assertTrue(amount(d, deuterium) == ISOTOPE_MB && qtPower.getEu() == 0,
                            "Fusion must not start without tritium");
                    MIBZpmPlasmaGameTests.fill(h, t, new FluidStack(tritium, ISOTOPE_MB));
                })
                .thenWaitUntil(() -> h.assertTrue(qtPower.getEu() == TURBINE_GROSS_EU
                                && amount(gas, hydrogen) == ISOTOPE_MB && amount(dieselTank, fuel) == 0,
                        "Await paired plasma and hydrogen outputs and 100M gross EU: bank=" + qtPower.getEu()
                                + ", hydrogen=" + amount(gas, hydrogen) + ", source plasma=" + amount(plasmaOutput, plasma)
                                + ", turbine plasma=" + amount(turbineFuel, plasma)))
                .thenIdle(5)
                .thenExecute(() -> {
                    long remaining = reactorPower.getEu() + diesel.out().getEu() + rail(h, evRoute);
                    h.assertTrue(remaining == 0 && 18_000L * 800 - remaining == FUSION_WORK_EU,
                            "The exact diesel supply must pay native fusion; leftover=" + remaining);
                    h.assertTrue(amount(gas, hydrogen) == ISOTOPE_MB && amount(plasmaOutput, plasma) == 0
                                    && amount(turbineFuel, plasma) == 0
                                    && amount(d, deuterium) == 0 && amount(t, tritium) == 0
                                    && qtPower.getEu() == TURBINE_GROSS_EU && peak[0] == 1_048_576,
                            "Native products and turbine output must balance at pinned rates");
                    MIB.LOGGER.info("Native plasma bridge: t{}, 18,000 mB diesel paid {} EU, 1,000 mB native plasma piped and burned, "
                                    + "1,000 mB hydrogen retained, {} gross EU in QT bank ({} EU/t peak)",
                            h.getTick(), FUSION_WORK_EU, qtPower.getEu(), peak[0]);
                }).thenSucceed();
    }

    /** Two deuterium-only external tanks; no transferred-by-hand intermediate or prefilled power. */
    private static void verifyAutomaticFeed(GameTestHelper h, BlockPos origin, IFluidHandler d, IFluidHandler t,
            IFluidHandler gas, IFluidHandler plasmaOutput, IFluidHandler turbineFuel,
            EnergyComponent qtPower,
            EnergyComponent reactorPower,
            MIBEvPowerGameTests.NativeEvGenerator diesel, List<BlockPos> evRoute, ItemStack fluidPipe, ItemStack ev,
            QtLoad load, List<BlockPos> qtRail, boolean endurance) {
        var deuterium = MIFluids.DEUTERIUM.asFluid();
        var tritium = MIFluids.TRITIUM.asFluid();
        var plasma = MIFluids.HELIUM_PLASMA.asFluid();
        var hydrogen = MIFluids.HYDROGEN.asFluid();
        var fuel = MIFluids.DIESEL.asFluid();
        var ringFeedPos = origin.above(3);
        var ringFeed = load == null ? tank(h, ringFeedPos, Direction.DOWN) : null;
        MIBEvPowerGameTests.usePipeItem(h, origin.above(), Direction.UP, fluidPipe);
        var ringEndpoint = origin.above(2);
        if (load == null) setExtraction(h, ringEndpoint, Direction.UP, deuterium);
        setEndpoint(h, ringEndpoint, Direction.DOWN, deuterium, PipeEndpointType.BLOCK_IN);

        var rotorPos = new BlockPos(39, 3, 7);
        var centrifugeId = MIBMachines.LARGE_INDUSTRIAL_CENTRIFUGE.block().getId();
        var centrifuge = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, rotorPos, centrifugeId,
                UnifiedStructureRegistry.get(centrifugeId).getVariant("v2_standard"),
                TechTier.HV, TechTier.HV, null, null);
        var rotorIn = rotorPos.below().west();
        var rotorOut = rotorPos.below().east();
        var rotorPowerPos = rotorPos.below();
        var rotorPower = MIBZpmPlasmaGameTests.energy(h, rotorPowerPos);
        var rotorInput = MIBZpmPlasmaGameTests.fluid(h, rotorIn, true);
        var rotorOutput = MIBZpmPlasmaGameTests.fluid(h, rotorOut, false);
        lock(h, rotorOut, tritium);
        var bypassOut = rotorPos.west();
        if (load != null) {
            MIBZpmPlasmaGameTests.fluid(h, bypassOut, false);
            lock(h, bypassOut, deuterium);
            var selector = MIBZpmPlasmaGameTests.item(h, rotorPos.east(), true);
            h.assertTrue(selector.insertItem(0, fluidPipe.copyWithCount(1), false).isEmpty(), "Fit the reusable routing pipe");
        }
        centrifuge.unlink();
        centrifuge.tick();
        h.assertTrue(centrifuge.isShapeValid(), "The piped HV isotope centrifuge must really form");
        MIBZpmPlasmaGameTests.configure(centrifuge, MIB.id(load == null ? "centrifuge/industrial_tritium_separation" : "centrifuge/paired_fusion_fuel"), 256);
        var rotorDraw = new MIBZpmPlasmaGameTests.Draw(h, centrifuge, 256);
        var rotorDiesel = MIBEvPowerGameTests.buildNativeEvGenerator(h, new BlockPos(39, 2, 2));
        var rotorRail = new ArrayList<BlockPos>();
        pipe(h, rotorDiesel.outputPos(), Direction.SOUTH, ev, rotorRail);
        pipe(h, rotorPowerPos, Direction.NORTH, ev, rotorRail);

        var rotorFeedPos = rotorIn.west(2);
        var rotorFeed = load == null ? tank(h, rotorFeedPos, Direction.EAST) : null;
        MIBEvPowerGameTests.usePipeItem(h, rotorIn, Direction.WEST, fluidPipe);
        var rotorEndpoint = rotorIn.west();
        if (load == null) setExtraction(h, rotorEndpoint, Direction.WEST, deuterium);
        setEndpoint(h, rotorEndpoint, Direction.EAST, deuterium, PipeEndpointType.BLOCK_IN);

        // Independent return pipe below the floor, so neither input branch can accept the wrong isotope.
        MIBEvPowerGameTests.usePipeItem(h, rotorOut, Direction.DOWN, fluidPipe);
        for (int x = 40; x < 43; x++) {
            MIBEvPowerGameTests.usePipeItem(h, new BlockPos(x, 1, 7), Direction.EAST, fluidPipe);
        }
        for (int z = 7; z > 1; z--) {
            MIBEvPowerGameTests.usePipeItem(h, new BlockPos(43, 1, z), Direction.NORTH, fluidPipe);
        }
        for (int x = 43; x > origin.getX(); x--) {
            MIBEvPowerGameTests.usePipeItem(h, new BlockPos(x, 1, 1), Direction.WEST, fluidPipe);
        }
        MIBEvPowerGameTests.usePipeItem(h, origin.below(), Direction.DOWN, fluidPipe);
        setEndpoint(h, origin.below(2), Direction.UP, tritium, PipeEndpointType.BLOCK_IN);

        var ringDieselTank = diesel.fuel().fluidStorage.fluidHandler;
        var rotorDieselTank = rotorDiesel.fuel().fluidStorage.fluidHandler;
        if (load != null) {
            setExtraction(h, rotorOut.below(), Direction.UP, tritium);
            verifyIntegratedPlant(h, bypassOut, rotorEndpoint, ringEndpoint, d, t, rotorInput, rotorOutput, gas,
                    plasmaOutput, turbineFuel, qtPower, reactorPower, rotorPower, diesel, rotorDiesel,
                    evRoute, rotorRail, qtRail, rotorDraw, load, fluidPipe, endurance);
            return;
        }
        long[] delivered = {0};
        long[] loadTicks = {0};
        long[] missed = {0};
        long[] primed = {-1};
        long loadRate = 32_768;
        long grossExpected = 3 * TURBINE_GROSS_EU;
        h.startSequence().thenExecuteFor(Integer.MAX_VALUE, () -> {
            if (primed[0] == -1 && qtPower.getEu() >= 4_000_000) primed[0] = h.getTick();
            if (primed[0] >= 0) {
                var accepted = qtPower.consumeEu(loadRate, Simulation.ACT);
                delivered[0] += accepted;
                loadTicks[0]++;
                if (accepted != loadRate) missed[0]++;
            }
        });
        h.startSequence().thenExecuteAfter(8, () -> {
                    h.assertTrue(qtPower.getEu() == 0 && reactorPower.getEu() == 0 && rotorPower.getEu() == 0
                                    && amount(t, tritium) == 0 && amount(rotorOutput, tritium) == 0
                                    && amount(turbineFuel, plasma) == 0 && amount(plasmaOutput, plasma) == 0,
                            "Power and all intermediate fluids must start empty");
                    MIBZpmPlasmaGameTests.fill(h, ringFeed, new FluidStack(deuterium, 3_000));
                    MIBZpmPlasmaGameTests.fill(h, rotorFeed, new FluidStack(deuterium, 6_000));
                    MIBZpmPlasmaGameTests.fill(h, ringDieselTank, new FluidStack(fuel, 54_000));
                    MIBZpmPlasmaGameTests.fill(h, rotorDieselTank, new FluidStack(fuel, 346));
                })
                .thenWaitUntil(() -> h.assertTrue(amount(rotorOutput, tritium) >= 500,
                        "The cold diesel/centrifuge feed must produce original tritium: work=" + rotorDraw.paid
                                + ", feed remaining=" + amount(rotorFeed, deuterium)))
                .thenIdle(30)
                .thenExecute(() -> {
                    h.assertTrue(amount(t, tritium) == 0 && amount(d, deuterium) == 3_000 && qtPower.getEu() == 0,
                            "With tritium delivery disabled, fusion must wait despite available deuterium");
                    setExtraction(h, rotorOut.below(), Direction.UP, tritium);
                })
                .thenWaitUntil(() -> h.assertTrue(qtPower.getEu() + delivered[0] == grossExpected
                                && amount(gas, hydrogen) == 3_000,
                        "Await three complete batches: gross=" + (qtPower.getEu() + delivered[0])
                                + " hydrogen=" + amount(gas, hydrogen) + " tritium=" + amount(t, tritium)
                                + " centrifuge paid=" + rotorDraw.paid))
                .thenExecute(() -> {
                    h.assertTrue(amount(ringFeed, deuterium) == 0 && amount(rotorFeed, deuterium) == 0
                                    && amount(d, deuterium) == 0 && amount(rotorInput, deuterium) == 0
                                    && amount(t, tritium) == 0 && amount(rotorOutput, tritium) == 0
                                    && amount(turbineFuel, plasma) == 0 && amount(plasmaOutput, plasma) == 0,
                            "All 9,000 mB deuterium must be accounted for, with no intermediate residues");
                    long ringResidual = reactorPower.getEu() + diesel.out().getEu() + rail(h, evRoute);
                    long rotorResidual = rotorPower.getEu() + rotorDiesel.out().getEu() + rail(h, rotorRail);
                    h.assertTrue(amount(ringDieselTank, fuel) == 0 && ringResidual == 0
                                    && amount(rotorDieselTank, fuel) == 0 && rotorResidual == 320
                                    && rotorDraw.paid == 276_480,
                            "Fuel must pay only measured work: ring remaining=" + ringResidual
                                    + " centrifuge remaining=" + rotorResidual + " paid=" + rotorDraw.paid);
                    h.assertTrue(missed[0] == 0 && loadTicks[0] >= 1_700
                                    && delivered[0] == loadRate * loadTicks[0],
                            "The routed QT reserve must sustain the stated metered load across all three batches");
                    MIB.LOGGER.info("Native automated plasma: t{}, 9000 mB D -> 3000 mB T (spent), 3000 mB plasma (burned), "
                                    + "3000 mB H retained; {} gross EU, load {} EU/t for {} ticks with {} missed ticks, "
                                    + "{} EU delivered, {} buffered, centrifuge {} EU, fusion {} EU, 320 EU cold-start residue",
                            h.getTick(), grossExpected, loadRate, loadTicks[0], missed[0], delivered[0], qtPower.getEu(),
                            rotorDraw.paid, 3 * FUSION_WORK_EU);
                }).thenSucceed();
    }

    private record WaterPlant(GameTestSequence sequence, BlockPos outlet, IFluidHandler output, Runnable verifyLedger) {}

    private static void verifyWaterToDeuterium(GameTestHelper h) {
        var plant = setupWaterToDeuterium(h, BlockPos.ZERO, 9, false);
        plant.sequence.thenWaitUntil(() -> h.assertTrue(amount(plant.output, MIFluids.DEUTERIUM.asFluid()) == 9_000,
                        "Exact recipe lock must turn the first 9,000 mB of captured heavy water into 9,000 mB deuterium"))
                .thenExecute(plant.verifyLedger)
                .thenSucceed();
    }

    /** One cold electric pump and two prepared large machines; never seeds an intermediate fluid. */
    private static WaterPlant setupWaterToDeuterium(GameTestHelper h, BlockPos offset, int width, boolean endurance) {
        var steam = MIFluids.STEAM.asFluid();
        var diesel = MIFluids.DIESEL.asFluid();
        var heavyWater = MIFluids.HEAVY_WATER.asFluid();
        var deuterium = MIFluids.DEUTERIUM.asFluid();
        var pumpPos = offset.offset(6, 4, 3);
        h.setBlock(pumpPos, Block.byItem(stack(MI.id("electric_water_pump")).getItem()));
        var waterPump = (ElectricWaterPumpBlockEntity) h.getBlockEntity(pumpPos);
        var pumpWater = waterPump.getInventory().fluidStorage.fluidHandler;
        var sources = new ArrayList<BlockPos>();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (dx != 0 || dz != 0) {
                var pos = pumpPos.offset(dx, 0, dz);
                sources.add(pos);
                h.setBlock(pos.below(), Blocks.STONE);
                h.setBlock(pos, Blocks.WATER);
            }
        }
        var turbinePos = pumpPos.above().south();
        h.setBlock(turbinePos, Block.byItem(stack(MI.id("lv_steam_turbine")).getItem()));
        var turbine = (GeneratorMachineBlockEntity) h.getBlockEntity(turbinePos);
        var steamInput = turbine.getInventory().fluidStorage.fluidHandler;
        var lv = stack(MI.id("tin_cable"));
        MIBEvPowerGameTests.usePipeItem(h, turbinePos, Direction.NORTH, lv);
        MIBEvPowerGameTests.usePipeItem(h, pumpPos, Direction.UP, lv);

        var rotor = offset.offset(12, 3, 8);
        var electro = offset.offset(26, 3, 8);
        var rotorId = MIBMachines.LARGE_INDUSTRIAL_CENTRIFUGE.block().getId();
        var electroId = MIBMachines.LARGE_INDUSTRIAL_ELECTROLYZER.block().getId();
        var separator = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, rotor, rotorId,
                UnifiedStructureRegistry.get(rotorId).defaultVariant(), TechTier.LUV, TechTier.LUV, null, null);
        var enrichment = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, electro, electroId,
                UnifiedStructureRegistry.get(electroId).defaultVariant(), TechTier.EV, TechTier.EV, null, null);
        var rotorIn = rotor.below().west();
        var rotorOut = rotor.below().east();
        var electroIn = electro.below().west();
        var electroOut = electro.below().east();
        var water = MIBZpmPlasmaGameTests.fluid(h, rotorIn, true);
        var separated = MIBZpmPlasmaGameTests.fluid(h, rotorOut, false);
        var enrichedInput = MIBZpmPlasmaGameTests.fluid(h, electroIn, true);
        var result = MIBZpmPlasmaGameTests.fluid(h, electroOut, false);
        lock(h, rotorIn, Fluids.WATER);
        lock(h, rotorOut, heavyWater);
        lock(h, electroIn, heavyWater);
        lock(h, electroOut, deuterium);
        var rotorEnergy = MIBZpmPlasmaGameTests.energy(h, rotor.below());
        var electroEnergy = MIBZpmPlasmaGameTests.energy(h, electro.below());
        separator.unlink();
        enrichment.unlink();
        separator.tick();
        enrichment.tick();
        h.assertTrue(separator.isShapeValid() && separator.getStructureCapabilities().effectiveMaxParallel() >= 64
                        && enrichment.isShapeValid() && enrichment.getStructureCapabilities().effectiveMaxParallel() >= 9,
                "The stock-recipe centrifuge and industrial electrolyzer must be formed");
        var separationId = MI.id("materials/centrifuge/heavy_water");
        var enrichmentId = MIB.id("electrolyzer/industrial_deuterium_enrichment");
        MIBZpmPlasmaGameTests.configure(separator, separationId, endurance ? 16_384 : 2_048);
        MIBZpmPlasmaGameTests.configure(enrichment, enrichmentId, 2_304);
        separator.getUserConfig().setMaxParallelLimit(64);
        enrichment.getUserConfig().setMaxParallelLimit(width);
        separator.getUserConfig().setEnabled(endurance);
        enrichment.getUserConfig().setEnabled(endurance);

        var ev = stack(MI.id("annealed_copper_cable"));
        var rotorGenerator = MIBEvPowerGameTests.buildNativeEvGenerator(h, offset.offset(12, 2, 2));
        var electroGenerator = MIBEvPowerGameTests.buildNativeEvGenerator(h, offset.offset(26, 2, 2));
        var rotorRail = wireShortEv(h, rotorGenerator, rotor.below(), ev);
        var electroRail = wireShortEv(h, electroGenerator, electro.below(), ev);
        var rotorFuel = rotorGenerator.fuel().fluidStorage.fluidHandler;
        var electroFuel = electroGenerator.fuel().fluidStorage.fluidHandler;

        var fluidPipe = stack(MI.id("fluid_pipe"));
        var waterRoute = new ArrayList<BlockPos>();
        pipe(h, pumpPos, Direction.DOWN, fluidPipe, waterRoute);
        pipe(h, pumpPos.below(), Direction.DOWN, fluidPipe, waterRoute);
        for (int x = 6; x < 10; x++) pipe(h, offset.offset(x, 2, 3), Direction.EAST, fluidPipe, waterRoute);
        for (int z = 3; z < 8; z++) pipe(h, offset.offset(10, 2, z), Direction.SOUTH, fluidPipe, waterRoute);
        var waterInlet = rotorIn.west();
        setExtraction(h, pumpPos.below(), Direction.UP, Fluids.WATER);
        setEndpoint(h, waterInlet, Direction.EAST, Fluids.WATER, PipeEndpointType.BLOCK_IN);

        var heavyRoute = new ArrayList<BlockPos>();
        pipe(h, rotorOut, Direction.NORTH, fluidPipe, heavyRoute);
        for (int x = 13; x < 25; x++) pipe(h, offset.offset(x, 2, 7), Direction.EAST, fluidPipe, heavyRoute);
        setExtraction(h, rotorOut.north(), Direction.SOUTH, heavyWater);
        setEndpoint(h, electroIn.north(), Direction.SOUTH, heavyWater, PipeEndpointType.BLOCK_IN);

        if (endurance) {
            var steamFeed = FusionEndurance.supply(h, steamInput, steam, 500_000);
            var separatorFuel = FusionEndurance.supply(h, rotorFuel, diesel, 3_110_400);
            var enrichmentFuel = FusionEndurance.supply(h, electroFuel, diesel, 66_356);
            // Each accepted stroke produces 16 buckets. Stop pumping at 4,050 strokes.
            boolean[] stopped = {false};
            h.startSequence().thenExecuteFor(Integer.MAX_VALUE, () -> {
                if (stopped[0] || h.getTick() % 10 != 0) return;
                var memory = separator.getMemoryDatabase().getEntry(separationId);
                long recipes = memory.map(m -> m.totalOperationsCompleted()).orElse(0L);
                var active = separator.getProcessingEngine().getActiveBatch();
                if (active != null) recipes += active.getBatchParallel();
                long total = recipes * 1_000L + amount(water, Fluids.WATER) + amount(pumpWater, Fluids.WATER) + pipeFluid(h, waterRoute);
                if (total >= 64_800_000L) {
                    h.assertTrue(total == 64_800_000L, "Endurance feedwater ledger: " + total);
                    for (var source : sources) h.setBlock(source, Blocks.STONE);
                    stopped[0] = true;
                }
            });
            return new WaterPlant(h.startSequence(), electroOut, result, () -> {
                long waterOps = separator.getMemoryDatabase().getEntry(separationId).orElseThrow().totalOperationsCompleted();
                long enriched = enrichment.getMemoryDatabase().getEntry(enrichmentId).orElseThrow().totalOperationsCompleted();
                h.assertTrue(stopped[0] && waterOps == 64_800 && enriched == 1_296 && amount(pumpWater, Fluids.WATER) == 0
                                && amount(water, Fluids.WATER) == 0 && amount(separated, heavyWater) == 0
                                && amount(enrichedInput, heavyWater) == 0 && pipeFluid(h, waterRoute) + pipeFluid(h, heavyRoute) == 0,
                        "All pump strokes must be accounted for through enriched deuterium");
                MIB.LOGGER.info("Endurance intake: {} water, {} heavy water converted; steam drawn {}, diesel drawn {} + {} mB",
                        waterOps * 1000, enriched * 1000, steamFeed.consumed(), separatorFuel.consumed(), enrichmentFuel.consumed());
            });
        }
        long[] firstWater = {-1};
        int[] widest = {0};
        var separationDraw = new MIBZpmPlasmaGameTests.Draw(h, separator, 2_048);
        var enrichmentDraw = new MIBZpmPlasmaGameTests.Draw(h, enrichment, 2_304);
        h.startSequence().thenExecuteFor(Integer.MAX_VALUE, () -> {
            if (firstWater[0] < 0 && amount(water, Fluids.WATER) > 0) firstWater[0] = h.getTick();
            var batch = separator.getProcessingEngine().getActiveBatch();
            if (batch != null) widest[0] = Math.max(widest[0], batch.getBatchParallel());
        });
        var sequence = h.startSequence().thenExecuteAfter(8, () -> {
                    h.assertTrue(amount(pumpWater, Fluids.WATER) == 0 && waterPump.getEnergyComponent().getEu() == 0
                                    && separated.drain(1, IFluidHandler.FluidAction.SIMULATE).isEmpty()
                                    && enrichedInput.drain(1, IFluidHandler.FluidAction.SIMULATE).isEmpty()
                                    && result.drain(1, IFluidHandler.FluidAction.SIMULATE).isEmpty()
                                    && rotorEnergy.getEu() == 0 && electroEnergy.getEu() == 0,
                            "No test intermediate or stored EU may enter the cold water-to-deuterium chain");
                    MIBZpmPlasmaGameTests.fill(h, steamInput, new FluidStack(steam, 4_000));
                    MIBZpmPlasmaGameTests.fill(h, rotorFuel, new FluidStack(diesel, 22_272));
                    MIBZpmPlasmaGameTests.fill(h, electroFuel, new FluidStack(diesel, 461));
                })
                .thenWaitUntil(() -> h.assertTrue(amount(water, Fluids.WATER) >= 450_000,
                        "Await collected water from native electric pump: " + amount(water, Fluids.WATER)
                                + ", pump water " + amount(pumpWater, Fluids.WATER)
                                + ", pump EU " + waterPump.getEnergyComponent().getEu()
                                + ", steam " + amount(steamInput, steam)))
                .thenExecute(() -> {
                    // Stop collection between strokes rather than assuming an endpoint transfers 1,000 mB/t.
                    for (var source : sources) h.setBlock(source, Blocks.STONE);
                    long total = amount(water, Fluids.WATER) + amount(pumpWater, Fluids.WATER) + pipeFluid(h, waterRoute);
                    h.assertTrue(total == 464_000, "Expected 29 real pump strokes, got " + total);
                    h.assertTrue(firstWater[0] >= 108 && h.getTick() >= 2_908,
                            "Cold pump must pay for the native stroke cadence, got first " + firstWater[0] + " last " + h.getTick());
                    MIB.LOGGER.info("Native pump: first water t{}, target t{}; 29 strokes supply {} mB (all processed)",
                            firstWater[0], h.getTick(), total);
                })
                .thenWaitUntil(() -> h.assertTrue(amount(water, Fluids.WATER) == 464_000,
                        "All of the last pump stroke must drain through the real pipe"))
                .thenExecute(() -> separator.getUserConfig().setEnabled(true))
                .thenWaitUntil(() -> h.assertTrue(amount(enrichedInput, heavyWater) == 9_280,
                        "Await real piped heavy water: " + amount(enrichedInput, heavyWater)
                                + ", separator work " + separationDraw.paid + ", remaining water " + amount(water, Fluids.WATER)))
                .thenExecute(() -> {
                    var memory = separator.getMemoryDatabase().getEntry(separationId).orElseThrow();
                    h.assertTrue(memory.totalOperationsCompleted() == 464 && memory.totalBatchesCompleted() == 8
                                    && widest[0] == 64 && amount(water, Fluids.WATER) == 0,
                            "One controller must complete seven width-64 batches and one width-16 remainder");
                    enrichment.getUserConfig().setEnabled(true);
                });
        return new WaterPlant(sequence, electroOut, result, () -> {
            var memory = enrichment.getMemoryDatabase().getEntry(enrichmentId).orElseThrow();
            h.assertTrue(memory.totalOperationsCompleted() == 9 && memory.totalBatchesCompleted() == (9 + width - 1) / width
                            && amount(separated, heavyWater) == 0 && amount(enrichedInput, heavyWater) == 280
                            && pipeFluid(h, heavyRoute) == 0,
                    "All nine heavy-water doses should reach the locked enrichment recipe");
            long rotorResidual = rotorEnergy.getEu() + rotorGenerator.out().getEu() + rail(h, rotorRail);
            long electroResidual = electroEnergy.getEu() + electroGenerator.out().getEu() + rail(h, electroRail);
            h.assertTrue(amount(rotorFuel, diesel) == 0 && amount(electroFuel, diesel) == 0
                            && rotorResidual == 0 && electroResidual == 160
                            && separationDraw.paid == 17_817_600 && enrichmentDraw.paid == 368_640,
                    "Exact cold processing energy ledger: " + separationDraw.paid + "/" + enrichmentDraw.paid
                            + ", remaining " + rotorResidual + "/" + electroResidual);
            MIB.LOGGER.info("Native water-to-deuterium: t{}, 464,000 mB water made by native pump, 9,280 mB heavy water piped, "
                            + "9,000 mB deuterium, width {}, paid {} + {} EU before pump",
                    h.getTick(), widest[0], separationDraw.paid, enrichmentDraw.paid);
        });
    }

    private record QtLoad(BeyondMultiblockBlockEntity machine, IItemHandler catalyst, IFluidHandler output,
                          MIBZpmPlasmaGameTests.Draw draw) {}

    private static QtLoad setupQtLoad(GameTestHelper h, BlockPos origin) {
        var id = MIBMachines.LARGE_INDUSTRIAL_ELECTROLYZER.block().getId();
        var shape = UnifiedStructureRegistry.get(id).getVariant("v2_standard");
        var machine = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, origin, id, shape, TechTier.QT, TechTier.ZPM, null, null);
        MIBEndgameGameTests.installQtStarterCasings(h, origin, shape, true);
        var catalyst = MIBZpmPlasmaGameTests.item(h, origin.below().west(), true);
        var output = MIBZpmPlasmaGameTests.fluid(h, origin.below().east(), false);
        lock(h, origin.below().east(), MIFluids.UU_MATTER.asFluid());
        MIBZpmPlasmaGameTests.configure(machine, MIB.id("electrolyzer/bulk_uu_matter"), 1_048_576);
        return new QtLoad(machine, catalyst, output, new MIBZpmPlasmaGameTests.Draw(h, machine, 1_048_576));
    }

    /** Supply both reactor inputs from individually locked centrifuge output hatches. */
    private static void verifyIntegratedPlant(GameTestHelper h, BlockPos bypassOut, BlockPos rotorEndpoint, BlockPos ringEndpoint,
            IFluidHandler d, IFluidHandler t, IFluidHandler rotorInput, IFluidHandler rotorOutput, IFluidHandler gas,
            IFluidHandler plasmaOutput, IFluidHandler turbineFuel, EnergyComponent qtPower, EnergyComponent reactorPower,
            EnergyComponent rotorPower, MIBEvPowerGameTests.NativeEvGenerator ringDiesel,
            MIBEvPowerGameTests.NativeEvGenerator rotorDiesel, List<BlockPos> evRoute, List<BlockPos> rotorRail,
            List<BlockPos> qtRail, MIBZpmPlasmaGameTests.Draw rotorDraw, QtLoad load, ItemStack fluidPipe, boolean endurance) {
        var deuterium = MIFluids.DEUTERIUM.asFluid();
        var tritium = MIFluids.TRITIUM.asFluid();
        var plasma = MIFluids.HELIUM_PLASMA.asFluid();
        var hydrogen = MIFluids.HYDROGEN.asFluid();
        var diesel = MIFluids.DIESEL.asFluid();
        var uu = MIFluids.UU_MATTER.asFluid();
        var ringFuel = ringDiesel.fuel().fluidStorage.fluidHandler;
        var rotorFuel = rotorDiesel.fuel().fluidStorage.fluidHandler;
        var water = setupWaterToDeuterium(h, new BlockPos(0, 0, 24), 3, endurance);
        var electroOut = water.outlet;
        var isotopeRail = new ArrayList<BlockPos>();
        pipe(h, electroOut, Direction.DOWN, fluidPipe, isotopeRail);
        extend(h, electroOut.below(), new BlockPos(35, 1, 32), Direction.EAST, fluidPipe, isotopeRail);
        var branch = new BlockPos(35, 1, 7);
        extend(h, new BlockPos(35, 1, 32), branch, Direction.NORTH, fluidPipe, isotopeRail);
        extend(h, branch, rotorEndpoint.below(), Direction.EAST, fluidPipe, isotopeRail);
        pipe(h, rotorEndpoint.below(), Direction.UP, fluidPipe, isotopeRail);

        // Keep the reserved deuterium above the centrifuge feed and tritium return.
        pipe(h, bypassOut, Direction.NORTH, fluidPipe, isotopeRail);
        var high = bypassOut.north().above(5);
        extend(h, bypassOut.north(), high, Direction.UP, fluidPipe, isotopeRail);
        var turn = new BlockPos(high.getX(), high.getY(), ringEndpoint.getZ());
        extend(h, high, turn, Direction.NORTH, fluidPipe, isotopeRail);
        extend(h, turn, ringEndpoint.above(2), Direction.WEST, fluidPipe, isotopeRail);
        extend(h, ringEndpoint.above(2), ringEndpoint.above(), Direction.DOWN, fluidPipe, isotopeRail);
        isotopeRail.add(ringEndpoint);
        joinFluidPipes(h, ringEndpoint, Direction.UP);
        setExtraction(h, bypassOut.north(), Direction.SOUTH, deuterium);
        setExtraction(h, electroOut.below(), Direction.UP, deuterium);

        var singularity = stack(MI.id("singularity"));
        h.assertTrue(load.catalyst.insertItem(0, singularity, false).isEmpty(),
                "The real QT electrolyzer catalyst must be accepted");

        if (endurance) {
            var ringSupply = FusionEndurance.supply(h, ringFuel, diesel, 7_776_000);
            var rotorSupply = FusionEndurance.supply(h, rotorFuel, diesel, 49_767);
            FusionEndurance.run(h, water.sequence, load.machine, load.catalyst, load.output, load.draw,
                    qtPower, qtRail, gas, () -> {
                        water.verifyLedger.run();
                        h.assertTrue(amount(water.output, deuterium) + amount(d, deuterium) + amount(t, tritium)
                                        + amount(rotorInput, deuterium) + amount(rotorOutput, tritium)
                                        + amount(plasmaOutput, plasma) + amount(turbineFuel, plasma) + pipeFluid(h, isotopeRail) == 0,
                                "No intermediate isotope left after the final pulse");
                        MIB.LOGGER.info("Endurance isotope/MI reactor diesel drawn {} + {} mB", rotorSupply.consumed(), ringSupply.consumed());
                    });
            return;
        }
        final long gross = 3 * TURBINE_GROSS_EU;
        final long qtWork = 2 * 104_857_600L;
        h.startSequence().thenExecuteFor(Integer.MAX_VALUE, () -> {
            if (load.draw.paid <= TURBINE_GROSS_EU) {
                h.assertTrue(amount(load.output, uu) == 0, "One fusion pulse cannot pay for a UU batch");
            }
        });
        // The upstream setup creates the shared sequence and proves the raw-water and heavy-water account.
        water.sequence.thenExecute(() -> {
                    h.assertTrue(qtPower.getEu() == 0 && load.draw.paid == 0, "Cold QT load");
                    MIBZpmPlasmaGameTests.fill(h, ringFuel, new FluidStack(diesel, 54_000));
                    MIBZpmPlasmaGameTests.fill(h, rotorFuel, new FluidStack(diesel, 346));
                })
                .thenWaitUntil(() -> h.assertTrue(amount(load.output, uu) == 2_000
                                && amount(gas, hydrogen) == 3_000
                                && qtPower.getEu() + rail(h, qtRail) + load.draw.paid == gross,
                        "Await two completed QT outputs and the third fusion batch: UU=" + amount(load.output, uu)
                                + ", work=" + load.draw.paid + ", QT bank=" + qtPower.getEu()
                                + ", QT rail=" + rail(h, qtRail) + ", H=" + amount(gas, hydrogen)))
                .thenIdle(20)
                .thenExecute(() -> {
                    long reserve = qtPower.getEu() + rail(h, qtRail);
                    var entry = load.machine.getMemoryDatabase().getEntry(MIB.id("electrolyzer/bulk_uu_matter")).orElseThrow();
                    var pending = load.machine.getProcessingEngine().getActiveBatch();
                    h.assertTrue(load.draw.paid == gross && reserve == 0 && entry.totalOperationsCompleted() == 2
                                    && amount(load.output, uu) == 2_000
                                    && pending != null && pending.getUsedEnergy() == gross - qtWork
                                    && pending.getRemainingEnergy() == 14_572_800L
                                    && load.catalyst.getStackInSlot(0).getCount() == 1
                                    && load.catalyst.getStackInSlot(0).is(singularity.getItem()),
                            "Two QT operations must complete; all other EU stays as unfinished third-batch progress");
                    water.verifyLedger.run();
                    h.assertTrue(amount(water.output, deuterium) == 0
                                    && amount(d, deuterium) + amount(t, tritium) + amount(rotorInput, deuterium)
                                    + amount(rotorOutput, tritium) + amount(plasmaOutput, plasma) + amount(turbineFuel, plasma) == 0
                                    && pipeFluid(h, isotopeRail) == 0,
                            "Every acquired deuterium dose must be spent with no residual tritium or plasma");
                    h.assertTrue(amount(ringFuel, diesel) == 0 && amount(rotorFuel, diesel) == 0
                                    && reactorPower.getEu() + ringDiesel.out().getEu() + rail(h, evRoute) == 0
                                    && rotorPower.getEu() + rotorDiesel.out().getEu() + rail(h, rotorRail) == 320
                                    && rotorDraw.paid == 276_480,
                            "The EV fusion/tritium plant must keep the original fuel and work ledger");
                    MIB.LOGGER.info("Integrated native fusion plant: t{}, 464,000 mB water -> 9,000 mB D -> 3,000 mB plasma burned,"
                                    + " 3,000 mB H retained -> {} gross QT EU -> 2,000 mB actual UU; {} EU in two completed batches, "
                                    + "{} EU in the unfinished third batch",
                            h.getTick(), gross, qtWork, pending.getUsedEnergy());
                }).thenSucceed();
    }

    private static void extend(GameTestHelper h, BlockPos start, BlockPos end, Direction direction,
            ItemStack item, List<BlockPos> positions) {
        for (var pos = start; !pos.equals(end); pos = pos.relative(direction)) pipe(h, pos, direction, item, positions);
    }

    private static List<BlockPos> wireShortEv(GameTestHelper h, MIBEvPowerGameTests.NativeEvGenerator source,
            BlockPos target, ItemStack ev) {
        var route = new ArrayList<BlockPos>();
        for (int z = source.outputPos().getZ(); z < target.getZ() - 1; z++) {
            pipe(h, new BlockPos(target.getX(), target.getY(), z), Direction.SOUTH, ev, route);
        }
        MIBEvPowerGameTests.usePipeItem(h, target, Direction.NORTH, ev);
        return route;
    }

    private static long pipeFluid(GameTestHelper h, List<BlockPos> positions) {
        return positions.stream().map(h::getBlockEntity).map(PipeBlockEntity.class::cast)
                .flatMap(pipe -> pipe.getNodes().stream()).filter(FluidNetworkNode.class::isInstance)
                .map(FluidNetworkNode.class::cast).mapToLong(FluidNetworkNode::getAmount).sum();
    }

    private static IFluidHandler tank(GameTestHelper h, BlockPos p, Direction side) {
        h.setBlock(p, BuiltInRegistries.BLOCK.get(MI.id("steel_tank")));
        return java.util.Objects.requireNonNull(h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                h.absolutePos(p), side), "No external MI tank fluid capability");
    }

    private static void joinFluidPipes(GameTestHelper h, BlockPos pos, Direction side) {
        var pipe = (PipeBlockEntity) h.getBlockEntity(pos);
        var node = pipe.getNodes().stream().filter(FluidNetworkNode.class::isInstance).findFirst().orElseThrow();
        var player = FakePlayerFactory.getMinecraft(h.getLevel());
        pipe.addConnection(player, node.getType(), side);
    }

    private static void setExtraction(GameTestHelper h, BlockPos pos, Direction side, Fluid fluid) {
        setEndpoint(h, pos, side, fluid, PipeEndpointType.BLOCK_OUT);
    }

    private static void setEndpoint(GameTestHelper h, BlockPos pos, Direction side, Fluid fluid, PipeEndpointType type) {
        var pipe = (PipeBlockEntity) h.getBlockEntity(pos);
        var node = pipe.getNodes().stream().filter(FluidNetworkNode.class::isInstance).findFirst().orElseThrow();
        var player = FakePlayerFactory.getMinecraft(h.getLevel());
        var previous = player.getMainHandItem();
        boolean shifted = player.isShiftKeyDown();
        try {
            player.setShiftKeyDown(false);
            if (node.getConnections(h.absolutePos(pos))[side.get3DDataValue()] == null) {
                pipe.addConnection(player, node.getType(), side);
            }
            if (!BuiltInRegistries.DATA_COMPONENT_TYPE.containsKey(MI.id("saved_config"))) {
                // Older MI versions expose the same settings through the fluid connection menu.
                var menu = (PipeScreenHandler) node.getConnectionGui(side, pipe).createMenu(1, player.getInventory(), player);
                var connection = menu.getInterface(FluidPipeInterface.class);
                connection.setNetworkFluid(FluidVariant.of(fluid));
                connection.setConnectionType(type.getId() - PipeEndpointType.BLOCK_IN.getId());
                h.assertTrue(node.getConnections(h.absolutePos(pos))[side.get3DDataValue()] == type
                        && connection.getNetworkFluid().equals(FluidVariant.of(fluid)), "Set fluid and direction through MI's pipe menu");
                return;
            }
            var card = new ItemStack(MIItem.CONFIG_CARD.asItem());
            card.set(MIComponents.SAVED_CONFIG, new SavedPipeConfig(PipeConfigType.FLUID, type,
                    true, 0, 0, List.of(), ItemStack.EMPTY, FluidVariant.of(fluid)));
            player.setItemInHand(InteractionHand.MAIN_HAND, card);
            h.assertTrue(node.customUse(pipe, player, InteractionHand.MAIN_HAND, side),
                    "Normal MI config card must set " + type + " at " + pos + " toward " + side);
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            player.setShiftKeyDown(shifted);
        }
    }

    private static void lock(GameTestHelper h, BlockPos pos, Fluid liquid) {
        var hatch = (FluidHatch) h.getBlockEntity(pos);
        h.assertTrue(hatch.getInventory().getFluidStacks().getFirst().playerLock(liquid, Simulation.ACT),
                "Fluid output hatch must accept the normal one-fluid lock");
    }

    private static ItemStack stack(net.minecraft.resources.ResourceLocation id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(id));
    }

    private static void pipe(GameTestHelper h, BlockPos from, Direction side, ItemStack stack, List<BlockPos> positions) {
        MIBEvPowerGameTests.usePipeItem(h, from, side, stack);
        var pipe = from.relative(side);
        if (!positions.contains(pipe)) positions.add(pipe);
    }

    static long rail(GameTestHelper h, List<BlockPos> positions) {
        long total = 0;
        for (var p : positions) {
            var be = (PipeBlockEntity) h.getBlockEntity(p);
            var electricity = be.getNodes().stream().filter(ElectricityNetworkNode.class::isInstance).findFirst().orElseThrow();
            total += electricity.toTag(new CompoundTag(), h.getLevel().registryAccess()).getLong("eu");
        }
        return total;
    }

    static int amount(IFluidHandler h, Fluid fluid) {
        int total = 0;
        for (int tank = 0; tank < h.getTanks(); tank++) {
            var s = h.getFluidInTank(tank);
            if (s.is(fluid)) total += s.getAmount();
        }
        return total;
    }
}
