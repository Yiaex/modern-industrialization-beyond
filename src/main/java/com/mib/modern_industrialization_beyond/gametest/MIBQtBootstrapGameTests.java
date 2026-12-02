package com.mib.modern_industrialization_beyond.gametest;

import static com.mib.modern_industrialization_beyond.gametest.MIBZpmPlasmaGameTests.configure;
import static com.mib.modern_industrialization_beyond.gametest.MIBZpmPlasmaGameTests.connectBank;
import static com.mib.modern_industrialization_beyond.gametest.MIBZpmPlasmaGameTests.energy;
import static com.mib.modern_industrialization_beyond.gametest.MIBZpmPlasmaGameTests.fill;
import static com.mib.modern_industrialization_beyond.gametest.MIBZpmPlasmaGameTests.fluid;
import static com.mib.modern_industrialization_beyond.gametest.MIBZpmPlasmaGameTests.item;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;

/** Build the first native QT hull without using any QT or higher-tier machine. */
@GameTestHolder(MIB.ID)
public final class MIBQtBootstrapGameTests {
    private static final int CORE_RATE = 524_288;
    private static final int CORE_TICKS = 240;
    private static final long CORE_COST = (long) CORE_RATE * CORE_TICKS;
    private static final int INITIAL_DIESEL = 39_936;
    private static final int REFILL_DIESEL = 39_320;

    private MIBQtBootstrapGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateQt() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_first_qt_machine_hull",
                MIB.id("empty_industrial_line").toString(), Rotation.NONE, 14_000, 0, true, false, 1, 1, false,
                MIBQtBootstrapGameTests::verifyQt));
    }

    private static void verifyQt(GameTestHelper helper) {
        var centerId = MIBMachines.PLASMA_PROCESSING_CENTER.block().getId();
        var center = MIBOverhaulPhase3GameTests.buildVariantInWorld(helper, new BlockPos(8, 5, 5), centerId,
                UnifiedStructureRegistry.get(centerId).getVariant("v2_standard"),
                TechTier.ZPM, TechTier.LUV, null, ModuleBlocks.SUPERALLOY_COIL.get());
        var itemInPos = new BlockPos(7, 4, 8);
        var fluidInPos = new BlockPos(8, 4, 8);
        var power = new ArrayList<BlockPos>();
        for (int z = 6; z <= 9; z++) {
            for (int x = 5; x <= 11; x++) {
                var p = new BlockPos(x, 4, z);
                if (p.equals(itemInPos) || p.equals(fluidInPos)) continue;
                power.add(p);
                energy(helper, p);
            }
        }
        var centerItems = item(helper, itemInPos, true);
        var centerFluid = fluid(helper, fluidInPos, true);
        var centerOutput = item(helper, new BlockPos(9, 4, 10), false);
        center.unlink();
        center.tick();
        helper.assertTrue(center.isShapeValid() && center.getStructureCapabilities().coilTemperatureK() == 5_400
                        && center.getEnergyComponents().size() == 26,
                "ZPM plasma center must fit 26 EV hatches without sacrificing inputs/casing");
        var coreBank = connectBank(helper, 8, power);
        configure(center, MIB.id("plasma_processing/quantum_compute_core"), CORE_RATE);
        var coreDraw = new MIBZpmPlasmaGameTests.Draw(helper, center, CORE_RATE);

        var assemblerId = MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().getId();
        var assembler = MIBOverhaulPhase3GameTests.buildVariantInWorld(helper, new BlockPos(24, 5, 7), assemblerId,
                UnifiedStructureRegistry.get(assemblerId).getVariant("v2_standard"),
                TechTier.ZPM, TechTier.LUV, null, null);
        var assemblyPower = List.of(new BlockPos(23, 4, 7), new BlockPos(24, 4, 7));
        for (var p : assemblyPower) energy(helper, p);
        var assemblerItems = item(helper, new BlockPos(22, 4, 7), true);
        var assemblerExtraItems = item(helper, new BlockPos(25, 4, 7), true);
        var assemblyOutput = item(helper, new BlockPos(26, 4, 7), false);
        var assemblyFluid1 = fluid(helper, new BlockPos(22, 4, 8), true);
        var assemblyFluid2 = fluid(helper, new BlockPos(26, 4, 8), true);
        assembler.unlink();
        assembler.tick();
        helper.assertTrue(assembler.isShapeValid() && assembler.getStructureCapabilities().machineTier() == TechTier.ZPM,
                "First QT board must be buildable on a ZPM assembler");

        // Adapt a real independent 4-source EV line to the assembler's base.
        // connectBank expects hatches at y=4 and at z≥6; z=7 attaches via its vertical spine.
        var assemblyBank = connectBank(helper, 24, assemblyPower);
        configure(assembler, MI.id("electric_age/component/assembler/qubit"), 20);
        var qubitDraw = new MIBZpmPlasmaGameTests.Draw(helper, assembler, 20);
        long[] boardWork = { 0 };
        helper.onEachTick(() -> {
            long d = assembler.getProcessingEngine().getLastTickTotalPower();
            if (d == 65_536) boardWork[0] += d;
        });

        var controllerStage = new EndgameControllerStage(helper);
        var plasma = MIBFluids.HIGH_ENERGY_PLASMA.source().get();
        var core = mib("quantum_compute_core");
        var qubit = mi("qubit");
        var board = mi("quantum_circuit_board");
        var litho = mib("photolithography_microprocessor");
        var alloy = mib("neutron_resistant_alloy_plate");
        var wire = mib("nano_superconductor_wire");
        var fuelCold = 4L * 800 * INITIAL_DIESEL;
        var fuelRefill = 4L * 800 * REFILL_DIESEL;

        var sequence = helper.startSequence()
                .thenExecuteAfter(8, () -> {
                    coreBank.assertCold();
                    assemblyBank.assertCold();
                    put(helper, assemblerItems, 0, mi("arithmetic_logic_unit"), 4);
                    put(helper, assemblerItems, 1, mi("carbon_plate"), 4);
                    put(helper, assemblerItems, 2, Items.GLASS_PANE, 4);
                    put(helper, assemblerExtraItems, 0, mi("superconductor_wire"), 12);
                    fill(helper, assemblyFluid1, new FluidStack(MIFluids.CRYOFLUID.asFluid(), 500));
                    fill(helper, assemblyFluid2, new FluidStack(MIFluids.TRITIUM.asFluid(), 100));
                    assemblyBank.charge(5); // 20 mB across four sources supplies exactly 16,000 EU.
                    coreBank.charge(INITIAL_DIESEL);
                    put(helper, centerItems, 0, mib("fusion_control_core"), 8);
                    put(helper, centerItems, 1, litho, 16);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(assemblyOutput, qubit) == 2,
                        "Native assembler did not produce the two qubits; paid=" + qubitDraw.paid))
                .thenIdle(1)
                .thenExecute(() -> {
                    helper.assertTrue(qubitDraw.ticks == 800 && qubitDraw.paid == 16_000, "Qubits must pay 16,000 EU");
                    assemblyBank.assertBalance(5, qubitDraw.paid);
                    configure(assembler, MI.id("electric_age/circuit/assembler/quantum_circuit_board"), 65_536);
                    put(helper, assemblerItems, 0, wire, 8);
                    put(helper, assemblerItems, 1, litho, 4);
                    put(helper, assemblerItems, 2, mi("processing_unit_board"), 1);
                    put(helper, assemblerExtraItems, 0, alloy, 4);
                    fill(helper, assemblyFluid1, new FluidStack(plasma, 250));
                    assemblyBank.charge(20_500);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(assemblyOutput, board) == 1,
                        "Actual ZPM board production did not finish; work=" + boardWork[0]))
                .thenIdle(1)
                .thenWaitUntil(() -> helper.assertTrue(assemblyBank.dieselRemaining() == 0 && assemblyBank.sourceAndCable() == 0,
                        "Board source must settle"))
                .thenExecute(() -> {
                    helper.assertTrue(boardWork[0] == 65_536_000, "QT board must pay 65,536 EU/t × 1,000");
                    assemblyBank.assertBalance(20_500, boardWork[0]);
                })
                .thenWaitUntil(coreBank::awaitFull)
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(coreDraw.paid == 0 && coreBank.stored() == fuelCold && count(centerOutput, core) == 0,
                            "Charged ZPM center without plasma must not make quantum cores");
                    fill(helper, centerFluid, new FluidStack(plasma, 1_000));
                });
        for (int i = 1; i <= 4; i++) {
            int batches = i;
            sequence.thenWaitUntil(() -> helper.assertTrue(count(centerOutput, core) == batches,
                            "Missing actual compute core " + batches + "; paid=" + coreDraw.paid))
                    .thenIdle(1)
                    .thenExecute(() -> {
                        helper.assertTrue(coreDraw.ticks == batches * CORE_TICKS
                                        && coreDraw.paid == batches * CORE_COST && coreDraw.uninterrupted,
                                "Core " + batches + " must spend 240 consecutive work ticks at 524288 EU/t");
                        coreBank.assertBalance(INITIAL_DIESEL + (batches - 1) * REFILL_DIESEL, coreDraw.paid);
                    });
            if (batches < 4) {
                sequence.thenExecute(() -> {
                            coreBank.charge(REFILL_DIESEL);
                            coreDraw.last = -1; // Start a new work window after deliberately recharging.
                        })
                        .thenWaitUntil(() -> helper.assertTrue(coreBank.stored() == fuelCold + batches * (fuelRefill - CORE_COST)
                                        && coreBank.dieselRemaining() == 0 && coreBank.sourceAndCable() == 0,
                                "Natural recharge must reach the next-batch budget; energy=" + coreBank.stored()))
                        .thenExecute(() -> fill(helper, centerFluid, new FluidStack(plasma, 1_000)));
            }
        }

        sequence.thenExecute(() -> {
                    var circuit = craft(helper, MI.id("electric_age/circuit/craft/quantum_circuit_asbl"), mi("quantum_circuit"),
                            stack(litho), take(helper, centerOutput, core), stack(litho),
                            take(helper, assemblyOutput, qubit), take(helper, assemblyOutput, board), take(helper, assemblyOutput, qubit),
                            stack(litho), take(helper, centerOutput, core), stack(litho));

                    var casing = craft(helper, MI.id("electric_age/casing/quantum_machine_casing_asbl"), mi("quantum_machine_casing"),
                            stack(alloy), stack(alloy), stack(alloy),
                            stack(alloy), stack(mib("zpm_machine_hull")), stack(alloy),
                            stack(alloy), stack(alloy), stack(alloy));

                    var hull = craft(helper, MI.id("electric_age/hull/quantum_machine_hull_asbl"), mi("quantum_machine_hull"),
                            ItemStack.EMPTY, circuit, ItemStack.EMPTY,
                            take(helper, centerOutput, core), casing, take(helper, centerOutput, core),
                            stack(wire), stack(wire), stack(wire));
                    helper.assertTrue(hull.is(mi("quantum_machine_hull")) && count(centerOutput, core) == 0
                                    && count(assemblyOutput, qubit) == 0 && count(assemblyOutput, board) == 0,
                            "Four real cores, the two qubits and the one board must have been routed into the first QT hull");
                    MIB.LOGGER.info("QT first native hull t{}: 4 actual cores, 2 qubits and 1 board; core {} EU, board {} EU, "
                                    + "qubits {} EU, with {} EU remaining across the two circuits",
                            helper.getTick(), coreDraw.paid, boardWork[0], 16_000, coreBank.stored() + assemblyBank.stored());
                    controllerStage.start(hull);
                })
                .thenWaitUntil(controllerStage::verify)
                .thenSucceed();
    }

    private static final class EndgameControllerStage {
        private final GameTestHelper helper;
        private final IItemHandler items;
        private final IItemHandler output;
        private final net.neoforged.neoforge.fluids.capability.IFluidHandler fluidInput;
        private final MIBZpmPlasmaGameTests.Bank bank;
        private final MIBZpmPlasmaGameTests.Draw draw;

        EndgameControllerStage(GameTestHelper helper) {
            this.helper = helper;
            var id = MIBMachines.PLASMA_PROCESSING_CENTER.block().getId();
            var machine = MIBOverhaulPhase3GameTests.buildVariantInWorld(helper, new BlockPos(39, 5, 5), id,
                    UnifiedStructureRegistry.get(id).getVariant("v2_standard"), TechTier.ZPM, TechTier.LUV,
                    null, ModuleBlocks.SUPERALLOY_COIL.get());
            var power = List.of(new BlockPos(39, 4, 6), new BlockPos(38, 4, 6));
            for (var p : power) energy(helper, p);
            items = item(helper, new BlockPos(38, 4, 7), true);
            var extras = item(helper, new BlockPos(40, 4, 7), true);
            output = item(helper, new BlockPos(40, 4, 6), false);
            fluidInput = fluid(helper, new BlockPos(39, 4, 7), true);
            put(helper, items, 1, mib("quantum_compute_core"), 4);
            put(helper, items, 2, mi("quantum_circuit"), 2);
            put(helper, extras, 0, mib("zpm_multicore_processor"), 1);
            machine.unlink();
            machine.tick();
            helper.assertTrue(machine.isShapeValid() && machine.getEnergyComponents().size() == 2,
                    "QT controller bootstrap only uses two EV hatches");
            configure(machine, MIB.id("plasma_processing/quantum_manufacturing_center"), 65_536);
            bank = connectBank(helper, 39, power);
            draw = new MIBZpmPlasmaGameTests.Draw(helper, machine, 65_536);
        }

        void start(ItemStack hull) {
            bank.assertCold();
            helper.assertTrue(items.insertItem(0, hull, false).isEmpty(), "Actual QT hull must enter the controller recipe");
            fill(helper, fluidInput, new FluidStack(MIBFluids.HIGH_ENERGY_PLASMA.source().get(), 1_000));
            bank.charge(78_644);
        }

        void verify() {
            var result = mib("quantum_manufacturing_center");
            helper.assertTrue(count(output, result) == 1 && bank.sourceAndCable() == 0 && bank.dieselRemaining() == 0,
                    "First QT controller still cooking; work=" + draw.paid + " stored=" + bank.stored());
            helper.assertTrue(draw.paid == 251_658_240 && items.getStackInSlot(0).isEmpty(),
                    "Controller must use the full energy and the actual .32 hull; draw=" + draw.paid);
            bank.assertBalance(78_644, draw.paid);
            MIB.LOGGER.info("QT controller from actual hull: t{}, {} EU, {} paid samples on two EV inlets ({}/t cap), {} EU left",
                    helper.getTick(), draw.paid, draw.ticks, 65_536, bank.stored());
        }
    }

    private static ItemStack craft(GameTestHelper helper, ResourceLocation id, Item expected, ItemStack... cells) {
        var level = helper.getLevel();
        var input = CraftingInput.of(3, 3, List.of(cells));
        var holder = level.getRecipeManager().byKey(id).orElseThrow();
        if (!(holder.value() instanceof CraftingRecipe recipe) || !recipe.matches(input, level)) {
            throw new AssertionError("Actual crafting grid did not match " + id);
        }
        var result = recipe.assemble(input, level.registryAccess());
        helper.assertTrue(result.is(expected) && result.getCount() == 1, "Incorrect output from " + id);
        return result;
    }

    private static ItemStack stack(Item item) {
        return new ItemStack(item);
    }

    private static ItemStack take(GameTestHelper helper, IItemHandler h, Item item) {
        for (int i = 0; i < h.getSlots(); i++) {
            if (!h.getStackInSlot(i).is(item)) continue;
            var actual = h.extractItem(i, 1, false);
            helper.assertTrue(actual.is(item) && actual.getCount() == 1, "Could not move actual " + item);
            return actual;
        }
        throw new AssertionError("Missing actual craft ingredient " + item);
    }

    private static Item mi(String path) {
        return BuiltInRegistries.ITEM.get(MI.id(path));
    }

    private static Item mib(String path) {
        return BuiltInRegistries.ITEM.get(MIB.id(path));
    }

    private static void put(GameTestHelper helper, IItemHandler h, int slot, Item item, int count) {
        helper.assertTrue(h.insertItem(slot, new ItemStack(item, count), false).isEmpty(), "Input rejected " + item);
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }
}
