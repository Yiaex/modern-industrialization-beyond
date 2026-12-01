package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(MIB.ID)
public final class MIBIvPrecisionGameTests {
    private MIBIvPrecisionGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateIvPrecision() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_first_iv_precision_chip",
                MIB.id("empty_large").toString(), Rotation.NONE, 1500, 0, true, false, 1, 1, false,
                MIBIvPrecisionGameTests::verifyIvStartup));
    }

    private static void verifyIvStartup(GameTestHelper helper) {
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
