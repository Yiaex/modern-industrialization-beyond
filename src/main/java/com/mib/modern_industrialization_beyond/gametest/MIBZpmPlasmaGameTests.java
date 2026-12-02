package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.components.EnergyComponent;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.pipes.electricity.ElectricityNetworkNode;
import aztech.modern_industrialization.pipes.impl.PipeBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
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
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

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
                MIBZpmPlasmaGameTests::verifyFirstPlasma));
    }

    private static void verifyFirstPlasma(GameTestHelper helper) {
        var sources = List.of(2, 6, 10, 14).stream()
                .map(x -> MIBEvPowerGameTests.buildNativeEvGenerator(helper, new BlockPos(x, 2, 2))).toList();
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
        for (var p : hatchPositions) helper.setBlock(p, MultiblockHatches.EV_ENERGY.input().asBlock());
        var inputPos = new BlockPos(5, 4, 14);
        var tritiumPos = new BlockPos(11, 4, 14);
        var outputPos = new BlockPos(10, 4, 14);
        helper.setBlock(inputPos, MultiblockHatches.HIGHLY_ADVANCED_FLUID.input().asBlock());
        helper.setBlock(tritiumPos, MultiblockHatches.HIGHLY_ADVANCED_FLUID.input().asBlock());
        helper.setBlock(outputPos, MultiblockHatches.HIGHLY_ADVANCED_FLUID.output().asBlock());
        var input = ((FluidHatch) helper.getBlockEntity(inputPos)).getInventory().fluidStorage.fluidHandler;
        var tritiumInput = ((FluidHatch) helper.getBlockEntity(tritiumPos)).getInventory().fluidStorage.fluidHandler;
        var output = ((FluidHatch) helper.getBlockEntity(outputPos)).getInventory().fluidStorage.fluidHandler;
        var stores = hatchPositions.stream()
                .map(p -> ((EnergyHatch) helper.getBlockEntity(p)).getEnergyComponent()).toList();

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
        for (int x = 2; x < 14; x++) wire.extend(new BlockPos(x, 2, 6), Direction.EAST);
        for (var source : sources.subList(1, sources.size())) wire.extend(source.outputPos(), Direction.SOUTH);
        wire.extend(new BlockPos(8, 2, 6), Direction.UP);
        for (int z = 6; z < 14; z++) wire.extend(new BlockPos(8, 3, z), Direction.SOUTH);
        for (int x = 8; x > 5; x--) wire.extend(new BlockPos(x, 3, 6), Direction.WEST);
        for (int x = 8; x < 11; x++) wire.extend(new BlockPos(x, 3, 6), Direction.EAST);
        for (int x = 8; x > 6; x--) wire.extend(new BlockPos(x, 3, 14), Direction.WEST);
        wire.extend(new BlockPos(8, 3, 14), Direction.EAST);
        for (var p : hatchPositions) {
            // Clicking the hatch adds a connection to the existing pipe, including after a branch was extended.
            MIBEvPowerGameTests.usePipeItem(helper, p, Direction.DOWN, cable);
        }

        var deuterium = MIFluids.DEUTERIUM.asFluid();
        var tritium = MIFluids.TRITIUM.asFluid();
        var plasma = MIBFluids.HIGH_ENERGY_PLASMA.source().get();
        var config = reactor.getUserConfig();
        config.setLockedRecipeId(MIB.id("large_fusion/high_energy_plasma"));
        config.setMaxParallelLimit(1);
        config.setPowerCapEuPerTick(RATE);
        var meter = new Draw();
        helper.onEachTick(() -> {
            long draw = reactor.getProcessingEngine().getLastTickTotalPower();
            if (draw == 0) return;
            long t = helper.getTick();
            meter.uninterrupted &= draw == RATE && (meter.last == -1 || t == meter.last + 1);
            meter.last = t;
            meter.ticks++;
            meter.paid += draw;
        });

        helper.startSequence().thenExecuteAfter(8, () -> {
                    helper.assertTrue(buffered(stores) == 0 && sourceAndCable(helper, sources, rails) == 0
                                    && dieselRemaining(sources) == 0 && meter.paid == 0,
                            "The four generators, cable and 11 hatches must start cold");
                    fill(helper, input, new FluidStack(deuterium, 500));
                    fill(helper, tritiumInput, new FluidStack(tritium, 499));
                    for (var s : sources) {
                        fill(helper, s.fuel().fluidStorage.fluidHandler, new FluidStack(MIFluids.DIESEL.asFluid(), DIESEL_PER_SOURCE));
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(buffered(stores) == 11 * HATCH_CAPACITY
                                && dieselRemaining(sources) == 0 && sourceAndCable(helper, sources, rails) == 0,
                        "Native diesel must fully precharge every inlet; stored=" + buffered(stores)
                                + " fuel=" + dieselRemaining(sources) + " cable+source=" + sourceAndCable(helper, sources, rails)))
                .thenExecuteAfter(8, () -> {
                    helper.assertTrue(meter.paid == 0 && buffered(stores) == 11 * HATCH_CAPACITY
                                    && output.drain(1, FluidAction.SIMULATE).isEmpty(),
                            "Even a fully charged reactor must not run short 1 mB of tritium");
                    fill(helper, tritiumInput, new FluidStack(tritium, 1));
                })
                .thenWaitUntil(() -> helper.assertTrue(output.drain(new FluidStack(plasma, 1_001), FluidAction.SIMULATE).getAmount() == 1_000,
                        "No actual 1,000 mB high-energy plasma from charged Tokamak; work=" + meter.paid))
                .thenIdle(1)
                .thenExecute(() -> {
                    long remaining = buffered(stores);
                    helper.assertTrue(meter.ticks == WORK_TICKS && meter.paid == (long) RATE * WORK_TICKS && meter.uninterrupted,
                            "The recipe must pay the full 524288 EU on 100 consecutive ticks");
                    helper.assertTrue(sourceAndCable(helper, sources, rails) == 0 && dieselRemaining(sources) == 0
                                    && (long) DIESEL_PER_SOURCE * sources.size() * 800 == meter.paid + remaining,
                            "The batch must balance only against the EU actually stored from diesel");
                    helper.assertTrue(input.drain(1, FluidAction.SIMULATE).isEmpty()
                                    && tritiumInput.drain(1, FluidAction.SIMULATE).isEmpty(), "Both isotope inputs must be spent");
                    MIB.LOGGER.info("ZPM first real plasma: t{}, {} paid ticks, {} EU paid, {} EU left, 1000 mB made",
                            helper.getTick(), meter.ticks, meter.paid, remaining);
                })
                .thenSucceed();
    }

    private static void fill(GameTestHelper helper, IFluidHandler target, FluidStack stack) {
        helper.assertTrue(target.fill(stack, FluidAction.EXECUTE) == stack.getAmount(), "Rejected " + stack);
    }

    private static long buffered(List<EnergyComponent> inlets) {
        return inlets.stream().mapToLong(EnergyComponent::getEu).sum();
    }

    private static long dieselRemaining(List<MIBEvPowerGameTests.NativeEvGenerator> sources) {
        return sources.stream().flatMap(s -> s.fuel().getFluidStacks().stream()).mapToLong(s -> s.getAmount()).sum();
    }

    private static long sourceAndCable(GameTestHelper helper, List<MIBEvPowerGameTests.NativeEvGenerator> sources,
                                       Iterable<BlockPos> rails) {
        long total = sources.stream().mapToLong(s -> s.out().getEu()).sum();
        for (var p : rails) {
            var pipe = (PipeBlockEntity) helper.getBlockEntity(p);
            var node = pipe.getNodes().stream().filter(ElectricityNetworkNode.class::isInstance).findFirst().orElseThrow();
            total += node.toTag(new CompoundTag(), helper.getLevel().registryAccess()).getLong("eu");
        }
        return total;
    }

    private static final class Draw {
        long last = -1;
        long paid;
        int ticks;
        boolean uninterrupted = true;
    }
}
