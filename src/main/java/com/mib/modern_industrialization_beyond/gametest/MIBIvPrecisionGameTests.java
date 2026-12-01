package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
import aztech.modern_industrialization.machines.components.EnergyComponent;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(MIB.ID)
public final class MIBIvPrecisionGameTests {
    private MIBIvPrecisionGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateIvPrecision() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_first_iv_precision_chip",
                MIB.id("empty_large").toString(), Rotation.NONE, 1500, 0, true, false, 1, 1, false,
                MIBIvPrecisionGameTests::verifyIvStartup),
                new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_iv_distinct_threads",
                        MIB.id("empty_large").toString(), Rotation.NONE, 2800, 0, true, false, 1, 1, false,
                        MIBIvPrecisionGameTests::verifyIvThreads));
    }

    private static PrecisionRig buildRig(GameTestHelper helper, boolean dualFluids) {
        var generator = MIBEvPowerGameTests.buildNativeEvGenerator(helper);
        var origin = new BlockPos(8, 3, 7);
        var id = MIBMachines.PRECISION_MANUFACTURING_CENTER.block().getId();
        var variant = UnifiedStructureRegistry.get(id).getVariant("v2_standard");
        var center = MIBOverhaulPhase3GameTests.buildVariantInWorld(helper, origin, id, variant,
                TechTier.IV, TechTier.EV, null, null);
        var filters = variant.cells().values().stream().filter(c -> c.role() == StructureSlotRole.SPECIAL_MODULE).toList();
        helper.assertTrue(filters.size() == 16, "The actual cleanroom layout must have sixteen filters");

        var power = at(origin, 0, -1, 0);
        var itemIn = at(origin, -1, -1, 0);
        var itemOut = at(origin, 1, -1, 0);
        var fluidIn = at(origin, 2, -1, 0);
        helper.setBlock(power, MultiblockHatches.EV_ENERGY.input().asBlock());
        helper.setBlock(itemIn, MultiblockHatches.HIGHLY_ADVANCED_ITEM.input().asBlock());
        helper.setBlock(itemOut, MultiblockHatches.HIGHLY_ADVANCED_ITEM.output().asBlock());
        helper.setBlock(fluidIn, MultiblockHatches.HIGHLY_ADVANCED_FLUID.input().asBlock());
        var secondFluidIn = at(origin, -2, -1, 0);
        if (dualFluids) helper.setBlock(secondFluidIn, MultiblockHatches.HIGHLY_ADVANCED_FLUID.input().asBlock());
        var h = ((EnergyHatch) helper.getBlockEntity(power)).getEnergyComponent();
        var input = ((ItemHatch) helper.getBlockEntity(itemIn)).getInventory().itemStorage.itemHandler;
        var output = ((ItemHatch) helper.getBlockEntity(itemOut)).getInventory().itemStorage.itemHandler;
        var fluids = ((FluidHatch) helper.getBlockEntity(fluidIn)).getInventory().fluidStorage.fluidHandler;
        var port = helper.getLevel().getCapability(EnergyApi.SIDED, helper.absolutePos(power), Direction.NORTH);
        helper.assertTrue(port != null && port.canConnect(CableTier.EV) && !port.canConnect(CableTier.HV),
                "IV structure's actual inlet is an EV hatch, not a tier-bypassing cable connection");
        var cable = BuiltInRegistries.ITEM.get(MI.id("annealed_copper_cable")).getDefaultInstance();
        MIBEvPowerGameTests.usePipeItem(helper, generator.outputPos(), Direction.SOUTH, cable);
        helper.assertTrue(generator.outputPos().south(2).equals(power), "The EV cable must physically bridge the hatches");

        var removed = filters.getFirst();
        var filterPos = StructureVariant.toWorldPos(origin, Direction.NORTH, removed.relativePos());
        helper.setBlock(filterPos, Blocks.AIR);
        rematch(center);
        helper.assertTrue(!center.isShapeValid(), "An incomplete filter ring should not form the cleanroom");
        helper.setBlock(filterPos, removed.previewState().getBlock());
        rematch(center);
        helper.assertTrue(center.isShapeValid(), "Full IV cleanroom with an EV core and EV input did not form");

        helper.assertTrue(center.getThreadScheduler().computeAllowedThreads(center.getStructureCapabilities(),
                        center.getUserConfig()) == 1,
                "The EV core and IV casing alone must not unlock a second thread");

        var second = dualFluids
                ? ((FluidHatch) helper.getBlockEntity(secondFluidIn)).getInventory().fluidStorage.fluidHandler : null;
        return new PrecisionRig(center, generator, h, input, output, fluids, second, at(origin, 0, 0, 6));
    }

    private static void verifyIvStartup(GameTestHelper helper) {
        var rig = buildRig(helper, false);
        var center = rig.center();
        var generator = rig.generator();
        var h = rig.energyIn();
        var input = rig.itemsIn();
        var output = rig.itemsOut();
        var fluids = rig.solderIn();

        var silicon = BuiltInRegistries.ITEM.get(MI.id("silicon_ingot"));
        var processingUnit = BuiltInRegistries.ITEM.get(MI.id("processing_unit"));
        var pure = BuiltInRegistries.ITEM.get(MIB.id("high_purity_silicon_ingot"));
        var wafer = BuiltInRegistries.ITEM.get(MIB.id("monocrystalline_silicon_wafer"));
        var chip = BuiltInRegistries.ITEM.get(MIB.id("photolithography_microprocessor"));
        var diesel = MIFluids.DIESEL.asFluid();
        var spent = new long[1];
        helper.onEachTick(() -> spent[0] += center.getProcessingEngine().getLastTickTotalPower());

        select(center, "high_purity_silicon_ingot", 512);
        helper.assertTrue(input.insertItem(0, new ItemStack(silicon, 4), false).isEmpty(), "Silicon input full");
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(h.getEu() == 0 && generator.out().getEu() == 0 && spent[0] == 0
                                    && output.getStackInSlot(0).isEmpty(),
                            "Dry diesel network must not power the formed IV center");
                    // 2 x 512 x 200 + 1,024 x 240 + 2,048 x 300 = 1,064,960 EU.
                    fill(helper, generator.fuel().fluidStorage.fluidHandler, diesel, 1_332);
                })
                .thenWaitUntil(() -> helper.assertTrue(output.getStackInSlot(0).is(pure)
                                && output.getStackInSlot(0).getCount() == 2,
                        "Actual EV-fed center did not purify the four silicon ingots twice"))
                .thenExecute(() -> {
                    select(center, "monocrystalline_silicon_wafer", 1_024);
                    var stack = output.extractItem(0, 2, false);
                    helper.assertTrue(input.insertItem(0, stack, false).isEmpty(), "Purified silicon transfer failed");
                    fill(helper, fluids, MIBFluids.PHOTORESIST_FLUID.source().get(), 100);
                })
                .thenWaitUntil(() -> helper.assertTrue(output.getStackInSlot(0).is(wafer)
                                && output.getStackInSlot(0).getCount() == 4,
                        "Actual purification products did not make four wafers"))
                .thenExecute(() -> {
                    select(center, "photolithography_microprocessor", 2_048);
                    helper.assertTrue(input.insertItem(0, output.extractItem(0, 2, false), false).isEmpty()
                                    && input.insertItem(1, new ItemStack(processingUnit, 2), false).isEmpty(),
                            "Base photolithography recipe inputs did not fit");
                    fill(helper, fluids, MIFluids.SOLDERING_ALLOY.asFluid(), 200);
                })
                .thenWaitUntil(() -> {
                    int chips = 0;
                    for (int i = 0; i < output.getSlots(); i++) {
                        ItemStack stack = output.getStackInSlot(i);
                        if (stack.is(chip)) chips += stack.getCount();
                    }
                    helper.assertTrue(chips == 1, "No base lithography chip on the real EV diesel circuit");
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    long stored = generator.out().getEu() + h.getEu();
                    MIB.LOGGER.info("IV first chip: t{}, {} EU paid ({} stored), 1332 mB diesel, two wafers spare",
                            helper.getTick(), spent[0], stored);
                    helper.assertTrue(spent[0] == 1_064_960 && stored == 640 && output.getStackInSlot(0).is(wafer)
                                    && output.getStackInSlot(0).getCount() == 2,
                            "Wrong unoverclocked first-chip energy total or spare wafer count");
                })
                .thenSucceed();
    }

    private static void verifyIvThreads(GameTestHelper helper) {
        var rig = buildRig(helper, true);
        var center = rig.center();
        var config = center.getUserConfig();
        var engine = center.getProcessingEngine();
        var scheduler = center.getThreadScheduler();
        var processor = BuiltInRegistries.ITEM.get(MIB.id("iv_multicore_processor"));
        var chip = BuiltInRegistries.ITEM.get(MIB.id("photolithography_microprocessor"));
        var wafer = BuiltInRegistries.ITEM.get(MIB.id("monocrystalline_silicon_wafer"));
        var hull = BuiltInRegistries.ITEM.get(MIB.id("iv_machine_hull"));
        var pure = BuiltInRegistries.ITEM.get(MIB.id("high_purity_silicon_ingot"));
        var unit = BuiltInRegistries.ITEM.get(MI.id("processing_unit"));
        var solder = MIFluids.SOLDERING_ALLOY.asFluid();
        var resist = MIBFluids.PHOTORESIST_FLUID.source().get();
        var diesel = MIFluids.DIESEL.asFluid();
        var waferId = MIB.id("precision_manufacturing/monocrystalline_silicon_wafer");
        var chipId = MIB.id("precision_manufacturing/photolithography_microprocessor");
        long[] spent = {0};
        int[] phase = {0};
        int[] singlePaidTicks = {0};
        int[] duplicateControlTicks = {0};
        int[] overlapTicks = {0};
        long[] peakOverlapPower = {0};

        config.setMaxThreadsLimit(2);
        config.setMaxParallelLimit(2);
        config.setPowerCapEuPerTick(4_096);
        config.setLockedRecipeId(chipId);
        offer(helper, rig.itemsIn(), 0, new ItemStack(wafer, 8));
        offer(helper, rig.itemsIn(), 1, new ItemStack(unit, 8));
        fill(helper, rig.solderIn(), solder, 800);

        helper.onEachTick(() -> {
            spent[0] += engine.getLastTickTotalPower();
            var active = scheduler.getSlots().stream().filter(slot -> slot.getLastTickPower() > 0
                    && slot.getActiveBatch() != null).map(slot -> slot.getActiveBatch()).toList();
            if (active.isEmpty()) return;
            if (phase[0] == 0) {
                helper.assertTrue(active.size() == 1 && active.getFirst().getRecipeId().equals(chipId)
                                && active.getFirst().getBatchParallel() == 2,
                        "Before installing the multicore, one thread must actually run two copies");
                singlePaidTicks[0]++;
            } else if (phase[0] == 1) {
                helper.assertTrue(engine.getActiveThreadCount() == 1 && active.getFirst().getRecipeId().equals(waferId)
                                && active.getFirst().getBatchParallel() == 2,
                        "Single-recipe feed must not claim the second thread, even with four complete sets");
                duplicateControlTicks[0]++;
            } else if (phase[0] == 2 && active.size() == 2) {
                helper.assertTrue(active.stream().map(b -> b.getRecipeId()).collect(Collectors.toSet())
                                .equals(Set.of(waferId, chipId))
                                && active.stream().allMatch(b -> b.getBatchParallel() == 2),
                        "The two working threads must have different recipes and two copies each");
                overlapTicks[0]++;
                peakOverlapPower[0] = Math.max(peakOverlapPower[0], engine.getLastTickTotalPower());
            }
        });

        helper.startSequence().thenExecuteAfter(20, () -> {
                    helper.assertTrue(spent[0] == 0 && rig.energyIn().getEu() == 0 && rig.generator().out().getEu() == 0,
                            "Multicore fixture must start without stored energy or work");
                    fill(helper, rig.generator().fuel().fluidStorage.fluidHandler, diesel, 7_988);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(rig.itemsOut(), chip) == 4,
                        "The original one-thread machine did not make four chips"))
                .thenExecute(() -> {
                    helper.assertTrue(singlePaidTicks[0] >= 590, "Need both actual two-copy chip batches before upgrade");
                    phase[0] = -1;
                    select(center, "iv_multicore_processor", 4_096);
                    offer(helper, rig.itemsIn(), 0, take(helper, rig.itemsOut(), chip, 4));
                    offer(helper, rig.itemsIn(), 1, new ItemStack(unit, 4));
                    offer(helper, rig.itemsIn(), 2, new ItemStack(hull));
                    fill(helper, rig.solderIn(), solder, 500);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(rig.itemsOut(), processor) == 1,
                        "Actual four chips did not make the IV multicore processor"))
                .thenExecute(() -> {
                    var actualProcessor = take(helper, rig.itemsOut(), processor, 1);
                    helper.setBlock(rig.processorPos(), Block.byItem(actualProcessor.getItem()));
                    rematch(center);
                    config.setLockedRecipeId(null);
                    config.setMaxParallelLimit(2);
                    helper.assertTrue(center.isShapeValid()
                                    && scheduler.computeAllowedThreads(center.getStructureCapabilities(), config) == 2,
                            "Installing the produced processor must unlock two threads");
                    phase[0] = 1;
                    offer(helper, rig.itemsIn(), 0, new ItemStack(pure, 8));
                    fill(helper, rig.resistIn(), resist, 400);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(rig.itemsOut(), wafer) == 16,
                        "Four wafer copies must complete as successive pairs on one thread"))
                .thenExecute(() -> {
                    helper.assertTrue(duplicateControlTicks[0] >= 400, "Missing full second-thread duplicate control");
                    var actualWaferFeed = take(helper, rig.itemsOut(), wafer, 4);
                    take(helper, rig.itemsOut(), wafer, 12);
                    phase[0] = 2;
                    config.setPowerCapEuPerTick(6_144);
                    offer(helper, rig.itemsIn(), 0, new ItemStack(pure, 4));
                    offer(helper, rig.itemsIn(), 1, actualWaferFeed);
                    offer(helper, rig.itemsIn(), 2, new ItemStack(unit, 4));
                    fill(helper, rig.resistIn(), resist, 200);
                    fill(helper, rig.solderIn(), solder, 400);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(rig.itemsOut(), wafer) == 8 && count(rig.itemsOut(), chip) == 2,
                        "Distinct parallel recipes did not yield eight wafers and two chips"))
                .thenIdle(1)
                .thenExecute(() -> {
                    long stored = rig.energyIn().getEu() + rig.generator().out().getEu();
                    MIB.LOGGER.info("IV distinct threads: {} one-thread chip ticks, {} duplicate-control ticks, "
                                    + "{} overlapping ticks peaking at {} EU/t, {} EU paid, {} stored, t{}",
                            singlePaidTicks[0], duplicateControlTicks[0], overlapTicks[0], peakOverlapPower[0],
                            spent[0], stored, helper.getTick());
                    helper.assertTrue(overlapTicks[0] >= 200 && peakOverlapPower[0] == 6_144
                                    && spent[0] == 6_389_760 && stored == 640,
                            "Need measured sustained two-recipe work and balanced diesel energy");
                }).thenSucceed();
    }

    private static void offer(GameTestHelper helper, IItemHandler inventory, int slot, ItemStack stack) {
        helper.assertTrue(inventory.insertItem(slot, stack, false).isEmpty(), "Item input rejected " + stack);
    }

    private static int count(IItemHandler inventory, Item item) {
        int total = 0;
        for (int i = 0; i < inventory.getSlots(); i++) {
            var stack = inventory.getStackInSlot(i);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    private static ItemStack take(GameTestHelper helper, IItemHandler inventory, Item item, int amount) {
        ItemStack taken = ItemStack.EMPTY;
        for (int i = 0; i < inventory.getSlots() && taken.getCount() < amount; i++) {
            if (!inventory.getStackInSlot(i).is(item)) continue;
            var extracted = inventory.extractItem(i, amount - taken.getCount(), false);
            if (taken.isEmpty()) {
                taken = extracted;
            } else if (!extracted.isEmpty()) {
                helper.assertTrue(ItemStack.isSameItemSameComponents(taken, extracted), "Unexpected mixed output stacks");
                taken.grow(extracted.getCount());
            }
        }
        helper.assertTrue(taken.getCount() == amount, "Did not retrieve actual output " + item);
        return taken;
    }

    private record PrecisionRig(BeyondMultiblockBlockEntity center, MIBEvPowerGameTests.NativeEvGenerator generator,
                                EnergyComponent energyIn, IItemHandler itemsIn, IItemHandler itemsOut,
                                IFluidHandler solderIn, IFluidHandler resistIn, BlockPos processorPos) {}

    private static void select(BeyondMultiblockBlockEntity center, String name, long cap) {
        center.getUserConfig().setLockedRecipeId(MIB.id("precision_manufacturing/" + name));
        center.getUserConfig().setMaxParallelLimit(1);
        center.getUserConfig().setPowerCapEuPerTick(cap);
    }

    private static void fill(GameTestHelper helper, IFluidHandler target, Fluid fluid, int mb) {
        helper.assertTrue(target.fill(new FluidStack(fluid, mb), FluidAction.EXECUTE) == mb,
                "Fluid input rejected " + mb + " mB of " + fluid);
    }

    private static void rematch(BeyondMultiblockBlockEntity controller) {
        controller.unlink();
        controller.tick();
    }

    private static BlockPos at(BlockPos origin, int x, int y, int z) {
        return StructureVariant.toWorldPos(origin, Direction.NORTH, new BlockPos(x, y, z));
    }
}
