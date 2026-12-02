package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.components.EnergyComponent;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.energy.MIBEnergyHatches;
import com.mib.modern_industrialization_beyond.energy.MIBSpacetimePower;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import static com.mib.modern_industrialization_beyond.gametest.MIBNativePlasmaGameTests.amount;
import static com.mib.modern_industrialization_beyond.gametest.MIBZpmPlasmaGameTests.*;

final class FusionEndurance {
    private FusionEndurance() {}

    static final class Supply {
        final IFluidHandler tank;
        final Fluid fluid;
        long delivered;

        Supply(IFluidHandler tank, Fluid fluid) {
            this.tank = tank;
            this.fluid = fluid;
        }

        long consumed() {
            return delivered - amount(tank, fluid);
        }
    }

    static Supply supply(GameTestHelper h, IFluidHandler tank, Fluid fluid, int budget) {
        var supply = new Supply(tank, fluid);
        h.startSequence().thenExecuteFor(Integer.MAX_VALUE, () -> {
            if (h.getTick() < 8 || h.getTick() % 20 != 8 || supply.delivered >= budget) return;
            int remaining = (int) (budget - supply.delivered);
            supply.delivered += tank.fill(new FluidStack(fluid, Math.min(remaining, 32_000)), IFluidHandler.FluidAction.EXECUTE);
        });
        return supply;
    }

    static void run(GameTestHelper h, GameTestSequence seq, BeyondMultiblockBlockEntity electrolyzer,
            IItemHandler catalyst, IFluidHandler uuOut, Draw uuDraw, EnergyComponent electroBank,
            List<BlockPos> mainRail, IFluidHandler hydrogen, Runnable verifyInputs) {
        var q = new BlockPos(48, 5, 18);
        var sid = MIBMachines.SPACETIME_MANUFACTURING_CENTER.block().getId();
        var qid = MIBMachines.QUANTUM_MANUFACTURING_CENTER.block().getId();
        var qShape = UnifiedStructureRegistry.get(qid).getVariant("v2_standard");
        var quantum = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, q, qid, qShape, TechTier.QT, TechTier.ZPM, null, null);
        MIBEndgameGameTests.installQtStarterCasings(h, q, qShape, true);
        var qPower = q.offset(0, -1, 1);
        h.setBlock(qPower, MultiblockHatches.SUPERCONDUCTOR_ENERGY.input().asBlock());
        var qBank = ((EnergyHatch) h.getBlockEntity(qPower)).getEnergyComponent();
        var qItems = item(h, q.offset(-1, -1, 1), true);
        var qOutputs = item(h, q.offset(2, -1, 1), false);
        var qIn = fluid(h, q.offset(-2, -1, 1), true);
        var qOut = fluid(h, q.offset(-3, -1, 1), false);
        MIBEndgameGameTests.reform(h, quantum, TechTier.QT);
        configure(quantum, MIB.id("quantum_manufacturing/quantum_matrix_dense_uu"), 1_048_576);
        var qDraw = new Draw(h, quantum, 1_048_576);

        var s = new BlockPos(64, 5, 18);
        var st = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, s, sid,
                UnifiedStructureRegistry.get(sid).getVariant("v2_armillary"), TechTier.ST, TechTier.QT, null, null);
        var stPower = s.offset(0, -1, 2);
        h.setBlock(stPower, MIBEnergyHatches.ST_ENERGY.input().block().get());
        var stBank = ((EnergyHatch) h.getBlockEntity(stPower)).getEnergyComponent();
        var stItems = item(h, s.offset(-1, -1, 0), true);
        var stOutputs = item(h, s.offset(1, -1, 0), false);
        var stIn = fluid(h, s.offset(-1, -1, 1), true);
        var left = fluid(h, s.offset(1, -1, 1), false);
        var right = fluid(h, s.below(), false);
        MIBEndgameGameTests.reform(h, st, TechTier.ST);
        configure(st, MIB.id("spacetime_manufacturing/spacetime_synthesis"), 1_048_576);
        var stDraw = new Draw(h, st, 1_048_576);

        var qtCable = new ItemStack(BuiltInRegistries.ITEM.get(MI.id("superconductor_cable")));
        var stCable = new ItemStack(MIBSpacetimePower.CABLE.get());
        var tap = new BlockPos(27, 4, 15);
        var wiring = new ArrayList<BlockPos>();
        line(h, tap, Direction.DOWN, 2, qtCable, wiring);
        var transformer = new BlockPos(64, 2, 15);
        h.setBlock(transformer, MIBSpacetimePower.TRANSFORMER.get());
        MIBEvPowerGameTests.faceEnergyOutput(h, transformer, Direction.SOUTH, MIBCableTiers.ST);
        line(h, tap.below(2), Direction.EAST, 36, qtCable, wiring);
        MIBEvPowerGameTests.usePipeItem(h, transformer, Direction.WEST, qtCable);
        var qBranch = new BlockPos(48, 2, 15);
        line(h, qBranch, Direction.SOUTH, 4, qtCable, wiring);
        line(h, qPower.below(2), Direction.UP, 1, qtCable, wiring);
        MIBEvPowerGameTests.usePipeItem(h, qPower, Direction.DOWN, qtCable);
        line(h, transformer, Direction.SOUTH, 5, stCable, wiring);
        line(h, stPower.below(2), Direction.UP, 1, stCable, wiring);
        MIBEvPowerGameTests.usePipeItem(h, stPower, Direction.DOWN, stCable);

        var uu = MIFluids.UU_MATTER.asFluid();
        var dense = MIBFluids.DENSE_UU_MATTER.source().get();
        var crystals = BuiltInRegistries.ITEM.get(MIB.id("dense_uu_crystal"));
        var alloy = BuiltInRegistries.ITEM.get(MIB.id("spacetime_stabilized_alloy_plate"));
        var h2 = MIFluids.HYDROGEN.asFluid();
        long[] firstPulse = {-1};
        long[] lastPulse = {-1};
        h.startSequence().thenExecuteFor(Integer.MAX_VALUE, () -> {
            int produced = amount(hydrogen, h2);
            if (firstPulse[0] < 0 && produced > 0) firstPulse[0] = h.getTick();
            if (lastPulse[0] < 0 && produced == 432_000) lastPulse[0] = h.getTick();
            if (h.getTick() % 20_000 == 0) MIB.LOGGER.info("Endurance t{} H={} UU={} QT={} ST={} banks={}/{}/{}",
                    h.getTick(), produced, amount(uuOut, uu), qDraw.paid, stDraw.paid, electroBank.getEu(), qBank.getEu(), stBank.getEu());
        });
        seq.thenWaitUntil(() -> h.assertTrue(amount(uuOut, uu) == 4_000, "First four UU batches from the common bus"))
                .thenExecute(() -> {
                    electrolyzer.getUserConfig().setEnabled(false);
                    h.assertTrue(catalyst.getStackInSlot(0).is(BuiltInRegistries.ITEM.get(MI.id("singularity"))),
                            "The singularity must remain in the input hatch");
                    fill(h, qIn, uuOut.drain(new FluidStack(uu, 4_000), IFluidHandler.FluidAction.EXECUTE));
                    h.assertTrue(qItems.insertItem(0, new ItemStack(BuiltInRegistries.ITEM.get(MIB.id("quantum_compute_core")), 2), false).isEmpty(),
                            "QT accepts the two prepared compute cores");
                }).thenWaitUntil(() -> h.assertTrue(amount(qOut, dense) == 2_000, "Await two batches of dense UU"))
                .thenExecute(() -> {
                    fill(h, stIn, qOut.drain(new FluidStack(dense, 2_000), IFluidHandler.FluidAction.EXECUTE));
                    var actual = qOutputs.extractItem(0, 4, false);
                    h.assertTrue(actual.is(crystals) && actual.getCount() == 4 && stItems.insertItem(0, actual, false).isEmpty(),
                            "ST receives actual QT crystals");
                    h.assertTrue(stItems.insertItem(1, new ItemStack(BuiltInRegistries.ITEM.get(MIB.id("neutron_resistant_alloy_plate")), 8),
                            false).isEmpty(), "ST accepts prepared alloy plates");
                }).thenWaitUntil(() -> h.assertTrue(lastPulse[0] >= 0 && stDraw.paid >= 13_421_772_800L,
                        "Require all 432 fusion pulses and one real ST synthesis"))
                .thenWaitUntil(() -> h.assertTrue(lastPulse[0] + 1_000 < h.getTick() && stDraw.last + 100 < h.getTick(), "Await exhaustion of the finite power supply"))
                .thenExecute(() -> {
                    var antimatter = MIBFluids.LIQUID_ANTIMATTER.source().get();
                    var flux = MIBFluids.SPACETIME_FLUX.source().get();
                    int plates = 0;
                    for (int i = 0; i < stOutputs.getSlots(); i++) {
                        var stack = stOutputs.getStackInSlot(i);
                        if (stack.is(alloy)) plates += stack.getCount();
                    }
                    h.assertTrue(plates == 2 && amount(left, antimatter) + amount(right, antimatter) == 500
                                    && amount(left, flux) + amount(right, flux) == 500 && qDraw.paid == 4_026_531_840L,
                            "One ST batch yields two alloy plates and both fluids; both QT batches are paid in full");
                    verifyInputs.run();
                    long gross = 43_200_000_000L;
                    long paid = uuDraw.paid + qDraw.paid + stDraw.paid;
                    long stored = electroBank.getEu() + qBank.getEu() + stBank.getEu()
                            + MIBNativePlasmaGameTests.rail(h, wiring) + MIBNativePlasmaGameTests.rail(h, mainRail);
                    MIB.LOGGER.info("Endurance finished at t{} (first/last reactor output {}/{}), gross {} EU, "
                                    + "UU/QT/ST work {}/{}/{}, load banks and cables {}, other plant storage {}, ST working ticks {}",
                            h.getTick(), firstPulse[0], lastPulse[0], gross, uuDraw.paid, qDraw.paid, stDraw.paid,
                            stored, gross - paid - stored, stDraw.ticks);
                    h.assertTrue(paid + stored == gross && firstPulse[0] > 0, "All generated EU must be accounted for in work and storage");
                }).thenSucceed();
    }

    private static void line(GameTestHelper h, BlockPos start, Direction direction, int length,
            ItemStack cable, List<BlockPos> nodes) {
        for (int i = 0; i < length; i++) {
            MIBEvPowerGameTests.usePipeItem(h, start, direction, cable);
            start = start.relative(direction);
            nodes.add(start);
        }
    }
}
