package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.inventory.MIInventory;
import aztech.modern_industrialization.machines.blockentities.ElectricCraftingMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Native MI centrifuge and polymer chemistry yield the exact precursors for the first EV hull. */
@GameTestHolder(MIB.ID)
public final class MIBEvBoardChemistryGameTests {
    private static final int TIMEOUT = 10500;
    private MIBEvBoardChemistryGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateEvBoardChemistry() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_native_ev_board_chemistry",
                MIB.id("empty_large").toString(), Rotation.NONE, TIMEOUT, 0, true, false, 1, 1, false,
                MIBEvBoardChemistryGameTests::verifyEvBoardChemistry));
    }

    private static void verifyEvBoardChemistry(GameTestHelper helper) {
        var centrifuge = install(helper, 2, "centrifuge");
        var vinylReactor = install(helper, 6, "chemical_reactor");
        var polymerReactor = install(helper, 10, "chemical_reactor");
        var assembler = install(helper, 14, "assembler");
        var electricity = List.of(centrifuge, vinylReactor, polymerReactor, assembler);
        Item cadmium = item("cadmium_dust");
        Item board = item("processing_unit_board");
        Item hull = item("highly_advanced_machine_hull");
        var remainingModules = new ArrayList<ItemStack>(2);
        Fluid vinyl = MIFluids.VINYL_CHLORIDE.asFluid();
        Fluid pvc = MIFluids.POLYVINYL_CHLORIDE.asFluid();

        // Prepared fixtures: monazite, acid, acetylene, chromium catalyst, non-cadmium battery parts,
        // non-PVC board inputs, stainless module/processor/hull precursors, and steam.
        // The first hull uses no supplied cadmium, batteries, vinyl chloride, PVC, boards, processing units, modules, hull, or EU.
        insert(helper, centrifuge.inventory(), 0, stack("monazite_dust", 27));
        fill(helper, vinylReactor.inventory(), new FluidStack(MIFluids.ACETYLENE.asFluid(), 2000));
        fill(helper, vinylReactor.inventory(), new FluidStack(MIFluids.HYDROCHLORIC_ACID.asFluid(), 2000));
        insert(helper, polymerReactor.inventory(), 0, stack("chromium_tiny_dust", 3));
        insert(helper, assembler.inventory(), 0, stack("annealed_copper_cable", 8));
        insert(helper, assembler.inventory(), 2, stack("digital_circuit_board", 1));
        insert(helper, assembler.inventory(), 3, stack("platinum_plate", 4));

        for (int tick = 400; tick < TIMEOUT; tick += 400) {
            helper.runAtTickTime(tick, () -> electricity.forEach(rig -> topUpSteam(rig.turbine())));
        }
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(electricity.stream().allMatch(rig -> rig.machine().getEnergyComponent().getEu() == 0),
                            "A native machine had EU before any turbine steam");
                    electricity.forEach(rig -> topUpSteam(rig.turbine()));
                })
                .thenWaitUntil(() -> helper.assertTrue(fluidCount(vinylReactor.inventory(), vinyl) == 2000,
                        "Native acetylene + HCl reactor did not produce two buckets of vinyl chloride"))
                .thenExecute(() -> {
                    transferFluid(helper, vinylReactor.inventory(), polymerReactor.inventory(), vinyl, 1500);
                    helper.assertTrue(fluidCount(vinylReactor.inventory(), vinyl) == 500, "Vinyl chloride transfer was not exact");
                })
                .thenWaitUntil(() -> helper.assertTrue(fluidCount(polymerReactor.inventory(), pvc) == 2100,
                        "Three chromium polymerization cycles did not produce exactly 2100 mB PVC"))
                .thenExecute(() -> {
                    transferFluid(helper, polymerReactor.inventory(), assembler.inventory(), pvc, 1500);
                    helper.assertTrue(fluidCount(polymerReactor.inventory(), pvc) == 600, "PVC transfer was not exact");
                    helper.assertTrue(itemCount(assembler.inventory(), board) == 0, "Board appeared without batteries");
                })
                .thenWaitUntil(() -> helper.assertTrue(itemCount(centrifuge.inventory(), cadmium) == 9,
                        "27 monazite dust did not produce exactly nine cadmium dust"))
                .thenExecute(() -> {
                    var boardBatteries = craftBattery(helper, take(centrifuge.inventory(), cadmium), take(centrifuge.inventory(), cadmium));
                    boardBatteries.grow(craftBattery(helper, take(centrifuge.inventory(), cadmium), take(centrifuge.inventory(), cadmium)).getCount());
                    insert(helper, assembler.inventory(), 1, boardBatteries);
                    helper.assertTrue(itemCount(centrifuge.inventory(), cadmium) == 5,
                            "Two board batteries consume four cadmium dust and leave five");
                })
                .thenWaitUntil(() -> helper.assertTrue(itemCount(assembler.inventory(), board) == 1,
                        "Native assembler did not turn both real cadmium batteries and actual PVC into an EV processing unit board"))
                .thenExecute(() -> {
                    helper.assertTrue(itemCount(assembler.inventory(), item("cadmium_battery")) == 0
                                    && fluidCount(assembler.inventory(), pvc) == 0,
                            "EV board did not consume both batteries and 1500 mB PVC");
                    var actualBoard = take(assembler.inventory(), board);
                    remainingModules.addAll(craftFirstEvHull(helper, actualBoard,
                            craftBattery(helper, take(centrifuge.inventory(), cadmium), take(centrifuge.inventory(), cadmium)),
                            craftBattery(helper, take(centrifuge.inventory(), cadmium), take(centrifuge.inventory(), cadmium))));
                    helper.assertTrue(itemCount(centrifuge.inventory(), cadmium) == 1,
                            "Four total batteries should leave one actual cadmium dust");
                    MIB.LOGGER.info("First EV hull from native LV-powered cadmium and PVC chemistry and loaded shaped processor/modules at GameTest tick {}",
                            helper.getTick());

                    // Independently check the assembler alternative using prepared non-module pieces.
                    insert(helper, assembler.inventory(), 0, stack("annealed_copper_cable", 3));
                    insert(helper, assembler.inventory(), 1, stack("cadmium_battery", 2));
                    insert(helper, assembler.inventory(), 2, stack("processing_unit", 1));
                    insert(helper, assembler.inventory(), 3, stack("highly_advanced_machine_casing", 1));
                })
                .thenExecuteAfter(225, () -> {
                    helper.assertTrue(assembler.machine().getEnergyComponent().getEu() > 0
                                    && itemCount(assembler.inventory(), hull) == 0
                                    && itemCount(assembler.inventory(), item("processing_unit")) == 1,
                            "Powered assembler advanced without either required EV module");
                    insert(helper, assembler.inventory(), 4, remainingModules.get(0));
                    insert(helper, assembler.inventory(), 5, remainingModules.get(1));
                })
                .thenWaitUntil(() -> helper.assertTrue(itemCount(assembler.inventory(), hull) == 1,
                        "Powered assembler did not craft an EV hull with both actually made leftover modules"))
                .thenExecute(() -> MIB.LOGGER.info("Powered EV hull assembler gated by both modules at GameTest tick {}", helper.getTick()))
                .thenSucceed();
    }

    private static Rig install(GameTestHelper helper, int x, String machine) {
        BlockPos target = new BlockPos(x, 2, 5);
        BlockPos source = target.south(2);
        helper.setBlock(target, BuiltInRegistries.BLOCK.get(MI.id(machine)));
        helper.setBlock(source, BuiltInRegistries.BLOCK.get(MI.id("lv_steam_turbine")));
        var consumer = (ElectricCraftingMachineBlockEntity) helper.getBlockEntity(target);
        var turbine = (GeneratorMachineBlockEntity) helper.getBlockEntity(source);
        var side = turbine.orientation.outputDirection;
        helper.assertTrue(source.relative(side, 2).equals(target), "LV turbine does not face its native consumer");
        var fake = FakePlayerFactory.getMinecraft(helper.getLevel());
        var previous = fake.getMainHandItem();
        try {
            fake.setItemInHand(InteractionHand.MAIN_HAND, stack("tin_cable", 1));
            var hitPos = helper.absolutePos(source);
            var hit = new BlockHitResult(Vec3.atCenterOf(hitPos), side, hitPos, false);
            helper.assertTrue(fake.getMainHandItem().useOn(new UseOnContext(fake, InteractionHand.MAIN_HAND, hit)).consumesAction(),
                    "Native tin cable failed to place");
        } finally {
            fake.setItemInHand(InteractionHand.MAIN_HAND, previous);
        }
        return new Rig(consumer, turbine);
    }

    private static void topUpSteam(GeneratorMachineBlockEntity turbine) {
        turbine.getInventory().fluidStorage.fluidHandler
                .fill(new FluidStack(MIFluids.STEAM.asFluid(), 16000), FluidAction.EXECUTE);
    }

    private static ItemStack craftBattery(GameTestHelper helper, ItemStack topDust, ItemStack bottomDust) {
        return craft(helper, MI.id("electric_age/battery/cadmium_battery_asbl"), item("cadmium_battery"), 1, List.of(
                stack("annealed_copper_cable", 1), stack("battery_alloy_plate", 1), stack("annealed_copper_cable", 1),
                stack("battery_alloy_curved_plate", 1), topDust, stack("battery_alloy_curved_plate", 1),
                stack("battery_alloy_curved_plate", 1), bottomDust, stack("battery_alloy_curved_plate", 1)));
    }

    private static List<ItemStack> craftFirstEvHull(GameTestHelper helper, ItemStack actualBoard, ItemStack batteryA, ItemStack batteryB) {
        var unit = craft(helper, MI.id("electric_age/circuit/craft/processing_unit_asbl"), item("processing_unit"), 1, List.of(
                stack("digital_circuit", 1), stack("memory_management_unit", 1), stack("digital_circuit", 1),
                stack("random_access_memory", 1), actualBoard, stack("random_access_memory", 1),
                stack("digital_circuit", 1), stack("arithmetic_logic_unit", 1), stack("digital_circuit", 1)));

        var electrodes = craft(helper, MIB.id("crafting/electrode_array"), BuiltInRegistries.ITEM.get(MIB.id("electrode_array")), 2, List.of(
                stack("electrum_wire", 1), stack("stainless_steel_rod", 1), stack("electrum_wire", 1),
                stack("electronic_circuit", 1), new ItemStack(BuiltInRegistries.ITEM.get(MIB.id("structural_frame"))), stack("electronic_circuit", 1),
                stack("electrum_wire", 1), stack("stainless_steel_rod", 1), stack("electrum_wire", 1)));
        var rotorCasings = craft(helper, MIB.id("crafting/centrifuge_rotor_casing"), BuiltInRegistries.ITEM.get(MIB.id("centrifuge_rotor_casing")), 2, List.of(
                stack("stainless_steel_plate", 1), stack("stainless_steel_rotor", 1), stack("stainless_steel_plate", 1),
                stack("stainless_steel_rotor", 1), stack("large_motor", 1), stack("stainless_steel_rotor", 1),
                stack("stainless_steel_plate", 1), stack("stainless_steel_rotor", 1), stack("stainless_steel_plate", 1)));

        craft(helper, MI.id("electric_age/hull/highly_advanced_machine_hull_asbl"), item("highly_advanced_machine_hull"), 1, List.of(
                electrodes.split(1), unit, rotorCasings.split(1),
                batteryA, stack("highly_advanced_machine_casing", 1), batteryB,
                stack("annealed_copper_cable", 1), stack("annealed_copper_cable", 1), stack("annealed_copper_cable", 1)));
        helper.assertTrue(electrodes.getCount() == 1 && rotorCasings.getCount() == 1,
                "First EV hull should leave one electrode array and one rotor casing from their respective batches");
        return List.of(electrodes, rotorCasings);
    }

    private static ItemStack craft(GameTestHelper helper, ResourceLocation id, Item expected, int count, List<ItemStack> cells) {
        var grid = CraftingInput.of(3, 3, cells);
        var level = helper.getLevel();
        var loaded = level.getRecipeManager().byKey(id).orElseThrow().value();
        helper.assertTrue(loaded instanceof CraftingRecipe && ((CraftingRecipe) loaded).matches(grid, level),
                "Loaded shaped recipe did not accept the fixture inputs: " + id);
        var result = ((CraftingRecipe) loaded).assemble(grid, level.registryAccess());
        helper.assertTrue(result.is(expected) && result.getCount() == count, "Wrong crafting result for " + id);
        return result;
    }

    private static void transferFluid(GameTestHelper helper, MIInventory from, MIInventory to, Fluid fluid, int amount) {
        var extracted = from.fluidStorage.fluidHandler.drain(new FluidStack(fluid, amount), FluidAction.EXECUTE);
        helper.assertTrue(extracted.getAmount() == amount, "Actual precursor extraction failed for " + fluid);
        fill(helper, to, extracted);
    }

    private static void fill(GameTestHelper helper, MIInventory inventory, FluidStack input) {
        helper.assertTrue(inventory.fluidStorage.fluidHandler.fill(input, FluidAction.EXECUTE) == input.getAmount(),
                "Native fluid input did not accept " + input);
    }

    private static void insert(GameTestHelper helper, MIInventory inventory, int slot, ItemStack input) {
        helper.assertTrue(inventory.itemStorage.itemHandler.insertItem(slot, input, false).isEmpty(),
                "Native item input did not accept " + input);
    }

    private static ItemStack take(MIInventory inventory, Item item) {
        var handler = inventory.itemStorage.itemHandler;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (handler.getStackInSlot(slot).is(item)) return handler.extractItem(slot, 1, false);
        }
        return ItemStack.EMPTY;
    }

    private static long itemCount(MIInventory inventory, Item item) {
        return inventory.getItemStacks().stream().filter(stack -> stack.getResource().getItem() == item)
                .mapToLong(stack -> stack.getAmount()).sum();
    }

    private static long fluidCount(MIInventory inventory, Fluid fluid) {
        return inventory.getFluidStacks().stream().filter(stack -> stack.getResource().isOf(fluid))
                .mapToLong(stack -> stack.getAmount()).sum();
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.get(MI.id(path));
    }

    private static ItemStack stack(String path, int count) {
        return new ItemStack(item(path), count);
    }

    private record Rig(ElectricCraftingMachineBlockEntity machine, GeneratorMachineBlockEntity turbine) {
        MIInventory inventory() { return machine.getInventory(); }
    }
}
