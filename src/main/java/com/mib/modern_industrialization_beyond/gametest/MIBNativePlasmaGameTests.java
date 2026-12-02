package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.MIComponents;
import aztech.modern_industrialization.MIItem;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.multiblocks.FusionReactorBlockEntity;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.pipes.api.PipeConfigType;
import aztech.modern_industrialization.pipes.api.PipeEndpointType;
import aztech.modern_industrialization.pipes.api.SavedPipeConfig;
import aztech.modern_industrialization.pipes.electricity.ElectricityNetworkNode;
import aztech.modern_industrialization.pipes.fluid.FluidNetworkNode;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.pipes.impl.PipeBlockEntity;
import aztech.modern_industrialization.util.Simulation;
import com.mib.modern_industrialization_beyond.MIB;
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
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** The first stock helium-plasma batch, piped from the MI reactor to the MI turbine. */
@GameTestHolder(MIB.ID)
public final class MIBNativePlasmaGameTests {
    private static final int ISOTOPE_MB = 1_000;
    private static final long FUSION_WORK_EU = 14_400_000L;
    private static final long TURBINE_GROSS_EU = 100_000_000L;

    private MIBNativePlasmaGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> nativePlasma() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".native_helium_plasma_fuel_bridge",
                MIB.id("empty_industrial_line").toString(), Rotation.NONE, 1_850, 0, true, false, 1, 1, false,
                MIBNativePlasmaGameTests::verify));
    }

    private static void verify(GameTestHelper h) {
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
        var qtIn = turbineOutput.south(2);
        h.setBlock(qtIn, MultiblockHatches.SUPERCONDUCTOR_ENERGY.input().asBlock());
        var qtPower = ((EnergyHatch) h.getBlockEntity(qtIn)).getEnergyComponent();
        var qt = stack(MI.id("superconductor_cable"));
        MIBEvPowerGameTests.usePipeItem(h, turbineOutput, Direction.SOUTH, qt);
        MIBEvPowerGameTests.usePipeItem(h, qtIn, Direction.NORTH, qt);

        // Don't put any plasma into the fixture, even to prime the pipe. It must all come from fusion.
        var fluidPipe = stack(MI.id("fluid_pipe"));
        for (int x = 22; x < 25; x++) {
            MIBEvPowerGameTests.usePipeItem(h, new BlockPos(x, 4, 8), Direction.EAST, fluidPipe);
        }
        MIBEvPowerGameTests.usePipeItem(h, turbinePos.west(), Direction.WEST, fluidPipe);
        MIBEvPowerGameTests.usePipeItem(h, plasmaPos, Direction.EAST, fluidPipe);
        setExtraction(h, plasmaPos.east(), Direction.WEST, plasma);
        var fuel = MIFluids.DIESEL.asFluid();
        var dieselTank = diesel.fuel().fluidStorage.fluidHandler;
        long[] peak = {0};
        long[] prior = {0};
        h.onEachTick(() -> {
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

    private static void setExtraction(GameTestHelper h, BlockPos pos, Direction side, Fluid plasma) {
        var pipe = (PipeBlockEntity) h.getBlockEntity(pos);
        var node = pipe.getNodes().stream().filter(FluidNetworkNode.class::isInstance).findFirst().orElseThrow();
        var card = new ItemStack(MIItem.CONFIG_CARD.asItem());
        card.set(MIComponents.SAVED_CONFIG, new SavedPipeConfig(PipeConfigType.FLUID, PipeEndpointType.BLOCK_OUT,
                true, 0, 0, List.of(), ItemStack.EMPTY, FluidVariant.of(plasma)));
        var player = FakePlayerFactory.getMinecraft(h.getLevel());
        var previous = player.getMainHandItem();
        boolean shifted = player.isShiftKeyDown();
        try {
            player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, card);
            h.assertTrue(node.customUse(pipe, player, InteractionHand.MAIN_HAND, side),
                    "Normal MI config card must set the pipe to pull from the plasma hatch");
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

    private static long rail(GameTestHelper h, List<BlockPos> positions) {
        long total = 0;
        for (var p : positions) {
            var be = (PipeBlockEntity) h.getBlockEntity(p);
            var electricity = be.getNodes().stream().filter(ElectricityNetworkNode.class::isInstance).findFirst().orElseThrow();
            total += electricity.toTag(new CompoundTag(), h.getLevel().registryAccess()).getLong("eu");
        }
        return total;
    }

    private static int amount(IFluidHandler h, Fluid fluid) {
        int total = 0;
        for (int tank = 0; tank < h.getTanks(); tank++) {
            var s = h.getFluidInTank(tank);
            if (s.is(fluid)) total += s.getAmount();
        }
        return total;
    }
}
