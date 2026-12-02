package com.mib.modern_industrialization_beyond.gametest;

import static com.mib.modern_industrialization_beyond.gametest.MIBZpmPlasmaGameTests.configure;
import static com.mib.modern_industrialization_beyond.gametest.MIBZpmPlasmaGameTests.fill;
import static com.mib.modern_industrialization_beyond.gametest.MIBZpmPlasmaGameTests.fluid;
import static com.mib.modern_industrialization_beyond.gametest.MIBZpmPlasmaGameTests.item;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.machines.blockentities.multiblocks.GeneratorMultiblockBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.energy.MIBEnergyHatches;
import com.mib.modern_industrialization_beyond.energy.MIBSpacetimePower;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;

/** Actual MI helium plasma generation and QT/ST recipes; no EU written to a machine or cable. */
@GameTestHolder(MIB.ID)
public final class MIBEndgameGameTests {
    private static final int TURBINE_RATE = 1_048_576;
    private static final int RACK_RATE = 4 * TURBINE_RATE;
    private static final long FUEL_EU_PER_MB = 100_000;
    private static final int UU_BATCHES = 19;
    private static final long QT_BUDGET = UU_BATCHES * 8_388_608L * 240
            + 7 * 8_388_608L * 300 + 4 * 8_388_608L * 240
            + 2 * 8_388_608L * 400 + 4_194_304L * 300 + 16_777_216L * 600;
    private static final long ST_BUDGET = 4 * 134_217_728L * 100
            + 134_217_728L * 320 + 268_435_456L * 440;
    private static final Fluid NORMAL_UU = MIFluids.UU_MATTER.asFluid();

    private MIBEndgameGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateEndgame() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".qt_to_st_without_injected_power",
                MIB.id("empty_industrial_line").toString(), Rotation.NONE, 90_000, 0, true, false, 1, 1, false,
                MIBEndgameGameTests::verifyEndgame),
                new TestFunction("defaultBatch", MIB.ID + ".qt_replication_uses_normal_uu",
                        MIB.id("empty_large").toString(), Rotation.NONE, 1200, 0, true, false, 1, 1, false,
                        MIBEndgameGameTests::verifyReplication));
    }

    private static void verifyReplication(GameTestHelper h) {
        var id = MIBMachines.LARGE_MATTER_REPLICATOR.block().getId();
        var origin = new BlockPos(8, 5, 7);
        var shape = UnifiedStructureRegistry.get(id).getVariant("v2_standard");
        var machine = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, origin, id, shape, TechTier.QT, TechTier.ZPM, null, null);
        installQtStarterCasings(h, origin, shape, true);
        var pos = origin.below();
        var inlet = quantumHatch(h, pos);
        var input = fluid(h, pos.west(), true);
        var out = item(h, pos.east(), false);
        reform(h, machine, TechTier.QT);
        var supply = connectTurbines(h, pos, inlet, List.of(8));
        configure(machine, MIB.id("matter_replication/iron_ingot"), 2_097_152);
        var draw = new Meter(h, machine, 2_097_152);
        long budget = 2_097_152L * 40;
        h.startSequence().thenExecuteAfter(8, () -> {
            supply.cold();
            supply.supply(budget);
            fill(h, input, new FluidStack(NORMAL_UU, 24));
        }).thenWaitUntil(() -> h.assertTrue(inlet.getEu() > 0, "Supplied QT replication power"))
                .thenExecuteAfter(8, () -> {
                    h.assertTrue(draw.paid == 0 && out.getStackInSlot(0).isEmpty(), "24 mB cannot start replication");
                    fill(h, input, new FluidStack(NORMAL_UU, 1));
                }).thenWaitUntil(() -> h.assertTrue(count(out, net.minecraft.world.item.Items.IRON_INGOT) == 16,
                        "Produce sixteen iron ingots from 25 mB of ordinary UU"))
                .thenIdle(1).thenExecute(() -> h.assertTrue(amount(input, NORMAL_UU) == 0 && draw.paid == budget,
                        "Replication consumes exactly 25 mB and 83,886,080 EU")).thenSucceed();
    }

    private static void verifyEndgame(GameTestHelper h) {
        var qtId = MIBMachines.QUANTUM_MANUFACTURING_CENTER.block().getId();
        var qtOrigin = new BlockPos(8, 5, 5);
        var qtShape = UnifiedStructureRegistry.get(qtId).getVariant("v2_standard");
        var qt = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, qtOrigin, qtId, qtShape, TechTier.QT, TechTier.ZPM, null, null);
        installQtStarterCasings(h, qtOrigin, qtShape, true);
        var qp = qtOrigin.offset(0, -1, 1);
        var qPower = quantumHatch(h, qp);
        var qi = item(h, qtOrigin.offset(-1, -1, 1), true);
        var qe = item(h, qtOrigin.offset(1, -1, 1), true);
        var qo = item(h, qtOrigin.offset(2, -1, 1), false);
        var qf = fluid(h, qtOrigin.offset(-2, -1, 1), true);
        var qfo = fluid(h, qtOrigin.offset(-3, -1, 1), false);
        reform(h, qt, TechTier.QT);
        h.assertTrue(qt.getStructureCapabilities().getPropertyLevel("quantum_compute_tier") >= 1,
                "QT center needs a working compute matrix");
        var qr = new Rig(h, qt, RACK_RATE, qi, qe, qo, qf);
        var qFuel = connectTurbines(h, qp, qPower, List.of(2, 6, 10, 14));

        var uuId = MIBMachines.LARGE_INDUSTRIAL_ELECTROLYZER.block().getId();
        var uuOrigin = new BlockPos(40, 5, 7);
        var uuShape = UnifiedStructureRegistry.get(uuId).getVariant("v2_standard");
        var uu = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, uuOrigin, uuId, uuShape, TechTier.QT, TechTier.ZPM, null, null);
        installQtStarterCasings(h, uuOrigin, uuShape, true);
        var up = uuOrigin.below();
        var uPower = quantumHatch(h, up);
        var uItems = item(h, up.west(), true);
        var uOut = fluid(h, up.east(), false);
        reform(h, uu, TechTier.QT);
        var uFuel = connectTurbines(h, up, uPower, List.of(40));
        var uDraw = new Meter(h, uu, TURBINE_RATE);
        var uuEnergy = UU_BATCHES * 2 * 104_857_600L;
        var dense = MIBFluids.DENSE_UU_MATTER.source().get();
        var crystal = mib("dense_uu_crystal");
        var stHull = mib("st_machine_hull");
        var anchor = mib("dimensional_anchor_module");
        var qtProc = mib("qt_multicore_processor");
        var qtCore = mib("qt_parallel_core");
        var stCtrl = mib("spacetime_manufacturing_center");
        var stHatch = mib("st_energy_input_hatch");
        var commissionedHatch = new ItemStack[1];

        var seq = h.startSequence().thenExecuteAfter(10, () -> {
                    uFuel.cold();
                    qFuel.cold();
                    configure(uu, MIB.id("electrolyzer/bulk_uu_matter"), TURBINE_RATE);
                    configure(qt, MIB.id("quantum_manufacturing/quantum_matrix_dense_uu"), RACK_RATE);
                    put(h, qi, 0, stack(mib("quantum_compute_core"), UU_BATCHES));
                    uFuel.supply(uuEnergy);
                    qFuel.supply(QT_BUDGET);
                })
                .thenWaitUntil(() -> h.assertTrue(uPower.getEu() > 0 && qPower.getEu() > 0,
                        "Physical QT power has not reached both loads"))
                .thenExecuteAfter(8, () -> {
                    h.assertTrue(uDraw.paid == 0 && amount(uOut, NORMAL_UU) == 0 && qr.meter.paid == 0,
                            "Neither machine may process without its required catalyst/UU");
                    put(h, uItems, 0, stack(mi("singularity"), 1));
                })
                .thenWaitUntil(() -> h.assertTrue(amount(uOut, NORMAL_UU) == 2_000 * UU_BATCHES,
                        "Bulk electrolysis needs actual UU; current " + amount(uOut, NORMAL_UU) + "; paid=" + uDraw.paid))
                .thenIdle(1)
                .thenExecute(() -> {
                    h.assertTrue(uItems.getStackInSlot(0).is(mi("singularity")) && uItems.getStackInSlot(0).getCount() == 1
                                    && uDraw.paid >= uuEnergy && uDraw.paid <= uFuel.given,
                            "The real singularity must catalyze every UU batch without being consumed");
                    fill(h, qf, takeFluid(h, uOut, NORMAL_UU, 2_000 * UU_BATCHES));
                })
                .thenWaitUntil(() -> h.assertTrue(amount(qfo, dense) == 1_000 * UU_BATCHES
                                && count(qo, crystal) == 4 * UU_BATCHES,
                        "Actual UU has not condensed; work=" + qr.meter.paid))
                .thenIdle(1)
                .thenExecute(() -> {
                    h.assertTrue(qr.meter.paid == UU_BATCHES * 8_388_608L * 240L && amount(uOut, NORMAL_UU) == 0,
                            "QT must pay for every dense UU batch, and use the actual native UU");
                });

        stage(seq, qr, "quantum_manufacturing/st_machine_hull", stHull, 6, () -> {
            put(h, qi, 0, stack(mi("quantum_machine_hull"), 6));
            put(h, qi, 1, take(h, qo, crystal, 24));
            put(h, qi, 2, stack(mib("quantum_compute_core"), 24));
            fill(h, qf, takeFluid(h, qfo, dense, 6_000));
        });
        stage(seq, qr, "quantum_manufacturing/st_energy_input_hatch", stHatch, 1, () -> {
            put(h, qi, 0, new ItemStack(MultiblockHatches.SUPERCONDUCTOR_ENERGY.input().asBlock().asItem()));
            put(h, qi, 1, take(h, qo, stHull, 1));
            put(h, qi, 2, take(h, qo, crystal, 4));
        });
        seq.thenExecute(() -> commissionedHatch[0] = take(h, qo, stHatch, 1));
        stage(seq, qr, "quantum_manufacturing/dimensional_crystal_anchor_module", anchor, 8, () -> {
            put(h, qi, 0, stack(mib("dimensional_shard_dust"), 32));
            put(h, qi, 1, take(h, qo, crystal, 8));
            put(h, qi, 2, stack(mib("cerium_ingot"), 16));
            fill(h, qf, takeFluid(h, qfo, dense, 4_000));
        });
        stage(seq, qr, "quantum_manufacturing/qt_multicore_processor", qtProc, 2, () -> {
            put(h, qi, 0, stack(mib("zpm_multicore_processor"), 2));
            put(h, qi, 1, stack(mi("quantum_machine_hull"), 2));
            put(h, qi, 2, stack(mib("quantum_compute_core"), 8));
            put(h, qe, 0, stack(mi("quantum_circuit"), 4));
            fill(h, qf, takeFluid(h, qfo, dense, 2_000));
        });
        stage(seq, qr, "quantum_manufacturing/qt_parallel_core", qtCore, 1, () -> {
            put(h, qi, 0, stack(mib("zpm_parallel_core"), 1));
            put(h, qi, 1, stack(mi("quantum_machine_hull"), 1));
            put(h, qi, 2, stack(mib("quantum_compute_core"), 2));
            fill(h, qf, takeFluid(h, qfo, dense, 500));
        });
        stage(seq, qr, "quantum_manufacturing/spacetime_manufacturing_center", stCtrl, 1, () -> {
            put(h, qi, 0, take(h, qo, stHull, 1));
            put(h, qi, 1, take(h, qo, anchor, 2));
            put(h, qi, 2, take(h, qo, crystal, 4));
            put(h, qe, 0, take(h, qo, qtProc, 1));
            fill(h, qf, takeFluid(h, qfo, dense, 2_000));
        });

        var stHolder = new Spacetime[1];
        seq.thenExecute(() -> {
                    h.assertTrue(qr.meter.paid == QT_BUDGET && qFuel.given >= QT_BUDGET,
                            "QT exact work should balance: " + qr.meter.paid + " / " + QT_BUDGET);
                    MIB.LOGGER.info("Real QT density-to-ST controller: {} paid EU at t{}", qr.meter.paid, h.getTick());
                    var actual = take(h, qo, stCtrl, 1);
                    stHolder[0] = buildSpacetime(h, actual, take(h, qo, stHull, 1), take(h, qo, crystal, 4),
                            take(h, qo, anchor, 6), take(h, qo, qtCore, 1), commissionedHatch[0],
                            take(h, qo, stHull, 1), take(h, qo, crystal, 2));
                    var rig = stHolder[0].rig;
                    configure(rig.machine, MIB.id("spacetime_manufacturing/spacetime_synthesis"), RACK_RATE);
                    put(h, rig.items, 0, take(h, qo, crystal, 8));
                    put(h, rig.items, 1, stack(mib("neutron_resistant_alloy_plate"), 16));
                    fill(h, rig.fluids, takeFluid(h, qfo, dense, 4_000));
                    stHolder[0].fuel.cold();
                    stHolder[0].fuel.supply(ST_BUDGET);
                })
                .thenExecuteAfter(20, () -> {
                    var s = stHolder[0];
                    h.assertTrue(s.rig.machine.isShapeValid() && s.rig.meter.paid > 0,
                            "ST must receive power and start, pause=" + s.rig.machine.getProcessingEngine().getPauseReason()
                                    + ", inlet=" + s.fuel.inlet.getEu() + ", formed=" + s.rig.machine.isShapeValid());
                })
                .thenWaitUntil(() -> {
                    var s = stHolder[0];
                    h.assertTrue(count(s.rig.output, mib("exotic_matter_core")) == 4
                                    && count(s.rig.output, mib("antimatter_containment_cell")) == 4
                                    && count(s.rig.output, mib("spacetime_stabilized_alloy_plate")) == 8
                                    && s.hasProducts(2_000),
                            "ST synthesis is incomplete; work=" + s.rig.meter.paid);
                }).thenIdle(1)
                .thenExecute(() -> {
                    var s = stHolder[0];
                    h.assertTrue(s.rig.meter.paid == 4 * 134_217_728L * 100, "ST must pay for four full syntheses");
                    s.rig.lock("spacetime_manufacturing/st_parallel_core");
                    put(h, s.rig.items, 0, stack(mib("qt_parallel_core"), 1));
                    put(h, s.rig.items, 1, take(h, qo, stHull, 1));
                    put(h, s.rig.items, 2, take(h, s.rig.output, mib("spacetime_stabilized_alloy_plate"), 4));
                    fill(h, s.rig.fluids, s.takeFlux(500));
                })
                .thenWaitUntil(() -> h.assertTrue(count(stHolder[0].rig.output, mib("st_parallel_core")) == 1,
                        "No actual ST parallel core"))
                .thenIdle(1)
                .thenExecute(() -> {
                    var s = stHolder[0];
                    s.rig.lock("spacetime_manufacturing/st_multicore_processor");
                    put(h, s.rig.items, 0, take(h, qo, qtProc, 1));
                    put(h, s.rig.items, 1, take(h, qo, stHull, 1));
                    put(h, s.rig.items, 2, take(h, s.rig.output, mib("exotic_matter_core"), 4));
                    put(h, s.rig.extra, 0, take(h, s.rig.output, mib("antimatter_containment_cell"), 2));
                    fill(h, s.rig.fluids, s.takeFlux(1_000));
                })
                .thenWaitUntil(() -> h.assertTrue(count(stHolder[0].rig.output, mib("st_multicore_processor")) == 1,
                        "No actual ST multicore processor"))
                .thenIdle(1)
                .thenExecute(() -> {
                    var s = stHolder[0];
                    h.assertTrue(s.rig.meter.paid == ST_BUDGET && !s.rig.meter.overdraw
                                    && s.rig.meter.max == RACK_RATE && qr.meter.max == RACK_RATE,
                            "ST and QT must balance actual QT cable supplies without overdraw; ST paid=" + s.rig.meter.paid);
                    h.setBlock(s.core, Block.byItem(take(h, s.rig.output, mib("st_parallel_core"), 1).getItem()));
                    h.setBlock(s.processor, Block.byItem(take(h, s.rig.output, mib("st_multicore_processor"), 1).getItem()));
                    reform(h, s.rig.machine, TechTier.ST);
                    var caps = s.rig.machine.getStructureCapabilities();
                    h.assertTrue(caps.effectiveMaxParallel() == 512 && caps.effectiveMaxThreads() == 32,
                            "Actual ST upgrades must unlock 512 per thread and 32 logical threads");
                    MIB.LOGGER.info("MIB endgame: real UU {}, QT {} EU, ST {} EU; four syntheses plus actual installed ST core and processor, t{}",
                            2_000 * UU_BATCHES, qr.meter.paid, s.rig.meter.paid, h.getTick());
                }).thenSucceed();
    }

    private static void stage(GameTestSequence seq, Rig rig, String recipe, Item product, int count, Runnable load) {
        seq.thenExecute(() -> { rig.lock(recipe); load.run(); })
                .thenWaitUntil(() -> rig.helper.assertTrue(count(rig.output, product) == count,
                        "Waiting for " + recipe + "; total paid=" + rig.meter.paid))
                .thenIdle(1);
    }

    private static Spacetime buildSpacetime(GameTestHelper h, ItemStack controller, ItemStack hull, ItemStack crystals,
                                            ItemStack anchors, ItemStack qtCore, ItemStack hatch, ItemStack transformerHull,
                                            ItemStack cableCrystals) {
        var id = MIBMachines.SPACETIME_MANUFACTURING_CENTER.block().getId();
        var variant = UnifiedStructureRegistry.get(id).getVariant("v2_armillary");
        var origin = new BlockPos(27, 5, 5);
        h.assertTrue(controller.is(BuiltInRegistries.ITEM.get(id)) && anchors.getCount() == 6 && crystals.getCount() == 4,
                "Actual QT-made controller, six anchors and dense crystals must be supplied");
        var machine = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, origin, id, variant,
                TechTier.ST, TechTier.QT, null, Block.byItem(anchors.getItem()));
        // buildVariantInWorld places the registered controller and core after validating actual item inputs above.
        h.assertTrue(qtCore.is(mib("qt_parallel_core")), "Expected actual QT core to commission ST");
        var cases = craft(h, MIB.id("crafting/st_industrial_casing_bootstrap"), mib("st_industrial_casing"), 16,
                stack(mib("neutron_resistant_alloy_plate"), 1), crystals.copyWithCount(1), stack(mib("neutron_resistant_alloy_plate"), 1),
                crystals.copyWithCount(1), hull, crystals.copyWithCount(1),
                stack(mib("neutron_resistant_alloy_plate"), 1), crystals.copyWithCount(1), stack(mib("neutron_resistant_alloy_plate"), 1));
        int installed = 0;
        for (var cell : variant.cells().values()) {
            if (cell.role() == StructureSlotRole.CASING && installed < cases.getCount()) {
                h.setBlock(StructureVariant.toWorldPos(origin, Direction.NORTH, cell.relativePos()), Block.byItem(cases.getItem()));
                installed++;
            }
        }
        h.assertTrue(installed == 16, "ST starter casing batch must enter the new structure");
        var powerPos = origin.offset(0, -1, 2);
        h.assertTrue(hatch.is(MIBEnergyHatches.ST_ENERGY.input().item().get()), "Use the actual ST input hatch made in QT");
        h.setBlock(powerPos, Block.byItem(hatch.getItem()));
        var power = ((EnergyHatch) h.getBlockEntity(powerPos)).getEnergyComponent();
        var transformer = craft(h, MIB.id("crafting/qt_st_transformer"), MIBSpacetimePower.TRANSFORMER.get().asItem(), 1,
                ItemStack.EMPTY, stack(mi("superconductor_cable"), 1), ItemStack.EMPTY,
                stack(mi("superconductor_coil"), 1), transformerHull, stack(mi("superconductor_coil"), 1),
                ItemStack.EMPTY, stack(mi("superconductor_cable"), 1), ItemStack.EMPTY);
        // The production recipe makes eight cables, exactly the number of nodes on this output path.
        var cables = craft(h, MIB.id("crafting/spacetime_cable"), MIBSpacetimePower.CABLE.get(), 8,
                stack(mib("neutron_resistant_alloy_plate"), 1), cableCrystals.copyWithCount(1), stack(mib("neutron_resistant_alloy_plate"), 1),
                stack(mi("superconductor_cable"), 1), stack(mi("superconductor_cable"), 1), stack(mi("superconductor_cable"), 1),
                stack(mib("neutron_resistant_alloy_plate"), 1), cableCrystals.copyWithCount(1), stack(mib("neutron_resistant_alloy_plate"), 1));
        var main = item(h, origin.offset(-1, -1, 0), true);
        var extra = item(h, origin.offset(-1, -1, 2), true);
        var out = item(h, origin.offset(1, -1, 0), false);
        var input = fluid(h, origin.offset(-1, -1, 1), true);
        var left = fluid(h, origin.offset(1, -1, 1), false);
        var right = fluid(h, origin.below(), false);
        reform(h, machine, TechTier.ST);
        h.assertTrue(machine.getStructureCapabilities().dimensionalAnchorLevel() >= 1,
                "First ST synthesis requires six real anchors installed");
        var rig = new Rig(h, machine, RACK_RATE, main, extra, out, input);
        return new Spacetime(rig, connectStPower(h, powerPos, power, transformer, cables), left, right,
                origin.offset(0, 7, 5), origin.offset(0, 0, 10));
    }

    static void installQtStarterCasings(GameTestHelper h, BlockPos origin, StructureVariant variant, boolean useAll) {
        Item plate = mib("neutron_resistant_alloy_plate");
        var empty = ItemStack.EMPTY;
        ItemStack batch = ItemStack.EMPTY;
        int installed = 0;
        for (var cell : variant.cells().values()) {
            if (cell.role() != StructureSlotRole.CASING || !useAll && installed >= 8) continue;
            if (batch.isEmpty()) batch = craft(h, MIB.id("crafting/qt_industrial_casing_bootstrap"), mib("qt_industrial_casing"), 8,
                    empty, stack(plate, 1), empty,
                    stack(plate, 1), stack(mi("quantum_machine_casing"), 1), stack(plate, 1),
                    empty, stack(plate, 1), empty);
            h.setBlock(StructureVariant.toWorldPos(origin, Direction.NORTH, cell.relativePos()), Block.byItem(batch.getItem()));
            batch.shrink(1);
            installed++;
        }
        h.assertTrue(installed >= 8, "Actual QT startup casings must be installed");
    }

    private static List<IFluidHandler> buildTurbineRail(GameTestHelper h, List<Integer> xs, ItemStack cable) {
        var fuel = new ArrayList<IFluidHandler>();
        for (int x : xs) fuel.add(buildNativePlasmaTurbine(h, new BlockPos(x, 2, 2)));
        MIBEvPowerGameTests.usePipeItem(h, new BlockPos(xs.getFirst(), 2, 5), Direction.SOUTH, cable);
        for (int x = xs.getFirst(); x < xs.getLast(); x++) {
            MIBEvPowerGameTests.usePipeItem(h, new BlockPos(x, 2, 6), Direction.EAST, cable);
        }
        for (int x : xs.subList(1, xs.size())) {
            MIBEvPowerGameTests.usePipeItem(h, new BlockPos(x, 2, 5), Direction.SOUTH, cable);
        }
        return fuel;
    }

    static IFluidHandler buildNativePlasmaTurbine(GameTestHelper h, BlockPos p) {
        var controller = craft(h, MI.id("electric_age/machine/plasma_turbine_asbl"), mi("plasma_turbine"), 1,
                stack(mi("superconductor_coil"), 1), stack(mi("quantum_circuit"), 1), stack(mi("superconductor_coil"), 1),
                stack(mi("titanium_rotor"), 1), stack(mi("quantum_machine_hull"), 1), stack(mi("titanium_rotor"), 1),
                stack(mi("superconductor_coil"), 1), stack(mi("quantum_circuit"), 1), stack(mi("superconductor_coil"), 1));
        h.setBlock(p, Block.byItem(controller.getItem()));
        var gen = (GeneratorMultiblockBlockEntity) h.getBlockEntity(p);
        var casing = BuiltInRegistries.BLOCK.get(MI.id("plasma_handling_iridium_machine_casing"));
        var pipe = BuiltInRegistries.BLOCK.get(MI.id("iridium_machine_casing_pipe"));
        for (int z = 0; z <= 3; z++) for (int y = -1; y <= 1; y++) for (int dx = -1; dx <= 1; dx++) {
            if (z == 0 && y == 0 && dx == 0) continue;
            h.setBlock(p.offset(dx, y, z), z == 0 || z == 3 ? casing : pipe);
        }
        var pt = p.south(3);
        var fuel = fluid(h, p.west(), true);
        h.setBlock(pt, MultiblockHatches.SUPERCONDUCTOR_ENERGY.output().asBlock());
        gen.tick();
        h.assertTrue(gen.isShapeValid(), "Actual native plasma turbine must form");
        MIBEvPowerGameTests.faceOutputHatchSouth(h, pt, CableTier.SUPERCONDUCTOR);
        return fuel;
    }

    private static Power connectStPower(GameTestHelper h, BlockPos target,
                                        aztech.modern_industrialization.machines.components.EnergyComponent energy,
                                        ItemStack transformer, ItemStack cable) {
        var qtCable = stack(mi("superconductor_cable"), 1);
        var fuel = buildTurbineRail(h, List.of(21, 25, 29, 33), qtCable);
        var pos = new BlockPos(34, 2, 7);
        h.setBlock(pos, Block.byItem(transformer.getItem()));
        MIBEvPowerGameTests.faceEnergyOutput(h, pos, Direction.WEST, MIBCableTiers.ST);
        var input = h.getLevel().getCapability(EnergyApi.SIDED, h.absolutePos(pos), Direction.NORTH);
        var output = h.getLevel().getCapability(EnergyApi.SIDED, h.absolutePos(pos), Direction.WEST);
        h.assertTrue(input != null && input.canConnect(CableTier.SUPERCONDUCTOR) && !input.canConnect(MIBCableTiers.ST)
                        && output != null && output.canConnect(MIBCableTiers.ST) && !output.canConnect(CableTier.SUPERCONDUCTOR),
                "The transformer must strictly separate QT and ST cable tiers");
        MIBEvPowerGameTests.usePipeItem(h, new BlockPos(33, 2, 6), Direction.EAST, qtCable);
        MIBEvPowerGameTests.usePipeItem(h, pos, Direction.NORTH, qtCable);
        var next = pos.west();
        MIBEvPowerGameTests.usePipeItem(h, pos, Direction.WEST, cable);
        while (next.getX() > target.getX()) {
            MIBEvPowerGameTests.usePipeItem(h, next, Direction.WEST, cable);
            next = next.west();
        }
        MIBEvPowerGameTests.usePipeItem(h, next, Direction.UP, cable);
        MIBEvPowerGameTests.usePipeItem(h, target, Direction.DOWN, cable);
        return new Power(h, energy, fuel);
    }

    private static Power connectTurbines(GameTestHelper h, BlockPos target,
                                         aztech.modern_industrialization.machines.components.EnergyComponent energy, List<Integer> xs) {
        var cable = stack(mi("superconductor_cable"), 1);
        var fuel = buildTurbineRail(h, xs, cable);
        int x = target.getX();
        for (int z = 6; z < target.getZ(); z++) MIBEvPowerGameTests.usePipeItem(h, new BlockPos(x, 2, z), Direction.SOUTH, cable);
        for (int y = 2; y < target.getY() - 1; y++) MIBEvPowerGameTests.usePipeItem(h, new BlockPos(x, y, target.getZ()), Direction.UP, cable);
        MIBEvPowerGameTests.usePipeItem(h, target, Direction.DOWN, cable);
        return new Power(h, energy, fuel);
    }

    static void reform(GameTestHelper h, BeyondMultiblockBlockEntity m, TechTier tier) {
        m.unlink();
        m.tick();
        h.assertTrue(m.isShapeValid() && m.getStructureCapabilities().machineTier() == tier,
                "Structure could not form at " + tier + ": " + m.getStructureCapabilities().mismatchReason());
    }

    private record Spacetime(Rig rig, Power fuel, IFluidHandler a, IFluidHandler b, BlockPos core, BlockPos processor) {
        boolean hasProducts(int mB) {
            var antimatter = MIBFluids.LIQUID_ANTIMATTER.source().get();
            var flux = MIBFluids.SPACETIME_FLUX.source().get();
            return amount(a, antimatter) + amount(b, antimatter) == mB && amount(a, flux) + amount(b, flux) == mB;
        }

        FluidStack takeFlux(int mB) {
            var flux = MIBFluids.SPACETIME_FLUX.source().get();
            return takeFluid(rig.helper, amount(a, flux) >= mB ? a : b, flux, mB);
        }
    }

    private static final class Rig {
        final GameTestHelper helper;
        final BeyondMultiblockBlockEntity machine;
        final int rate;
        final IItemHandler items, extra, output;
        final IFluidHandler fluids;
        final Meter meter;

        Rig(GameTestHelper helper, BeyondMultiblockBlockEntity machine, int rate,
            IItemHandler items, IItemHandler extra, IItemHandler output, IFluidHandler fluids) {
            this.helper = helper;
            this.machine = machine;
            this.rate = rate;
            this.items = items;
            this.extra = extra;
            this.output = output;
            this.fluids = fluids;
            this.meter = new Meter(helper, machine, rate);
        }

        void lock(String recipe) {
            configure(machine, MIB.id(recipe), rate);
        }
    }

    private static final class Meter {
        long paid, max;
        boolean overdraw;

        Meter(GameTestHelper h, BeyondMultiblockBlockEntity machine, int cap) {
            h.onEachTick(() -> {
                long draw = machine.getProcessingEngine().getLastTickTotalPower();
                paid += draw;
                max = Math.max(max, draw);
                overdraw |= draw > cap;
            });
        }
    }

    private static final class Power {
        final GameTestHelper helper;
        final aztech.modern_industrialization.machines.components.EnergyComponent inlet;
        final List<IFluidHandler> tanks;
        long given;

        Power(GameTestHelper helper, aztech.modern_industrialization.machines.components.EnergyComponent inlet, List<IFluidHandler> tanks) {
            this.helper = helper;
            this.inlet = inlet;
            this.tanks = tanks;
        }

        void cold() {
            helper.assertTrue(inlet.getEu() == 0 && tanks.stream().allMatch(t -> amount(t, MIFluids.HELIUM_PLASMA.asFluid()) == 0),
                    "Native turbines and superconductor input must start cold");
        }

        void supply(long budget) {
            int mB = (int) ((budget + (FUEL_EU_PER_MB * tanks.size() - 1)) / (FUEL_EU_PER_MB * tanks.size()));
            for (var t : tanks) fill(helper, t, new FluidStack(MIFluids.HELIUM_PLASMA.asFluid(), mB));
            given = (long) mB * tanks.size() * FUEL_EU_PER_MB;
        }
    }

    private static aztech.modern_industrialization.machines.components.EnergyComponent quantumHatch(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, MultiblockHatches.SUPERCONDUCTOR_ENERGY.input().asBlock());
        return ((EnergyHatch) h.getBlockEntity(pos)).getEnergyComponent();
    }

    private static ItemStack craft(GameTestHelper h, ResourceLocation id, Item out, int count, ItemStack... cells) {
        var level = h.getLevel();
        var input = CraftingInput.of(3, 3, List.of(cells));
        var holder = level.getRecipeManager().byKey(id).orElseThrow();
        if (!(holder.value() instanceof CraftingRecipe r) || !r.matches(input, level)) throw new AssertionError("Bad crafting grid " + id);
        var result = r.assemble(input, level.registryAccess());
        h.assertTrue(result.is(out) && result.getCount() == count, "Incorrect output from " + id);
        return result;
    }

    private static Item mi(String path) { return BuiltInRegistries.ITEM.get(MI.id(path)); }
    private static Item mib(String path) { return BuiltInRegistries.ITEM.get(MIB.id(path)); }
    private static ItemStack stack(Item item, int n) { return new ItemStack(item, n); }

    private static void put(GameTestHelper h, IItemHandler inv, int slot, ItemStack s) {
        h.assertTrue(inv.insertItem(slot, s, false).isEmpty(), "Input rejected " + s);
    }

    private static ItemStack take(GameTestHelper h, IItemHandler inv, Item want, int n) {
        var stack = ItemStack.EMPTY;
        int remaining = n;
        for (int i = 0; i < inv.getSlots() && remaining > 0; i++) {
            if (!inv.getStackInSlot(i).is(want)) continue;
            var part = inv.extractItem(i, remaining, false);
            if (stack.isEmpty()) stack = part; else stack.grow(part.getCount());
            remaining -= part.getCount();
        }
        h.assertTrue(remaining == 0, "Missing actual output " + want + " × " + n);
        return stack;
    }

    private static int count(IItemHandler inv, Item want) {
        int c = 0;
        for (int i = 0; i < inv.getSlots(); i++) if (inv.getStackInSlot(i).is(want)) c += inv.getStackInSlot(i).getCount();
        return c;
    }

    private static int amount(IFluidHandler h, Fluid fluid) {
        return h.drain(new FluidStack(fluid, Integer.MAX_VALUE), FluidAction.SIMULATE).getAmount();
    }

    private static FluidStack takeFluid(GameTestHelper h, IFluidHandler source, Fluid fluid, int amount) {
        var real = source.drain(new FluidStack(fluid, amount), FluidAction.EXECUTE);
        h.assertTrue(real.is(fluid) && real.getAmount() == amount, "Missing actual upstream liquid " + fluid + " × " + amount);
        return real;
    }
}
