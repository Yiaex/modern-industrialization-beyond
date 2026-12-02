package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.inventory.MIInventory;
import aztech.modern_industrialization.machines.blockentities.ElectricCraftingMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
import aztech.modern_industrialization.machines.blockentities.multiblocks.ElectricBlastFurnaceBlockEntity;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.multiblocks.ShapeMatcher;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.material.MIBOres;
import com.mib.modern_industrialization_beyond.smallmachine.SmallElectricMineralMachineBlockEntity;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Actual native steam-to-wire power at the two starting voltage tiers, without injected EU. */
@GameTestHolder(MIB.ID)
public final class MIBVoltageBootstrapGameTests {
    private MIBVoltageBootstrapGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateVoltageBootstrap() {
        return List.of(
                test("voltage_bootstrap_lv_cupronickel_furnace", 32_000, MIBVoltageBootstrapGameTests::verifyLvFurnace),
                test("voltage_bootstrap_mv_chromite_roaster", 250, MIBVoltageBootstrapGameTests::verifyMvStartup),
                test("voltage_bootstrap_lv_creosote_lubricant", 350, MIBVoltageBootstrapGameTests::verifyCreosoteLubricant));
    }

    private static TestFunction test(String name, int ticks, Consumer<GameTestHelper> test) {
        return new TestFunction("defaultBatch", MIB.ID + "." + name, MIB.id("empty_large").toString(),
                Rotation.NONE, ticks, 0, true, false, 1, 1, false, test);
    }

    /** LV era alloys, coal products and ground ores are fixtures; the target outputs are not. */
    private static void verifyLvFurnace(GameTestHelper helper) {
        Item magneticWire = miItem("cupronickel_wire_magnetic");
        ItemStack furnaceItem = craft(helper, MI.id("electric_age/machine/electric_blast_furnace_asbl"),
                miItem("electric_blast_furnace"), magneticWire, magneticWire, magneticWire,
                magneticWire, miItem("basic_machine_hull"), magneticWire, magneticWire, Items.BLAST_FURNACE, magneticWire);

        BlockPos controllerPos = new BlockPos(4, 3, 4);
        helper.setBlock(controllerPos, Block.byItem(furnaceItem.getItem()));
        var furnace = (ElectricBlastFurnaceBlockEntity) helper.getBlockEntity(controllerPos);
        Direction front = furnace.orientation.facingDirection;
        Block casing = BuiltInRegistries.BLOCK.get(MI.id("heatproof_machine_casing"));
        Block coil = BuiltInRegistries.BLOCK.get(MI.id("cupronickel_coil"));
        for (int y = 0; y <= 3; y++) {
            boolean coilLayer = y == 1 || y == 2;
            for (int x = -1; x <= 1; x++) {
                for (int z = 0; z <= 2; z++) {
                    if ((y == 0 && x == 0 && z == 0) || (coilLayer && x == 0 && z == 1)) continue;
                    helper.setBlock(ShapeMatcher.toWorldPos(controllerPos, front, new BlockPos(x, y, z)), coilLayer ? coil : casing);
                }
            }
        }

        BlockPos energyPos = ShapeMatcher.toWorldPos(controllerPos, front, new BlockPos(-1, 0, 2));
        BlockPos inputA = ShapeMatcher.toWorldPos(controllerPos, front, new BlockPos(-1, 0, 0));
        BlockPos inputB = ShapeMatcher.toWorldPos(controllerPos, front, new BlockPos(1, 0, 0));
        BlockPos output = ShapeMatcher.toWorldPos(controllerPos, front, new BlockPos(1, 0, 2));
        helper.setBlock(energyPos, MultiblockHatches.LV_ENERGY.input().asBlock());
        helper.setBlock(inputA, MultiblockHatches.BRONZE_ITEM.input().asBlock());
        helper.setBlock(inputB, MultiblockHatches.BRONZE_ITEM.input().asBlock());
        helper.setBlock(output, MultiblockHatches.BRONZE_ITEM.output().asBlock());
        var power = (EnergyHatch) helper.getBlockEntity(energyPos);
        MIInventory inA = ((ItemHatch) helper.getBlockEntity(inputA)).getInventory();
        MIInventory inB = ((ItemHatch) helper.getBlockEntity(inputB)).getInventory();
        MIInventory out = ((ItemHatch) helper.getBlockEntity(output)).getInventory();

        // Hatch is at the back of the structure; default turbine output faces north toward it.
        BlockPos turbinePos = energyPos.south(2);
        helper.setBlock(turbinePos, BuiltInRegistries.BLOCK.get(MI.id("lv_steam_turbine")));
        var turbine = (GeneratorMachineBlockEntity) helper.getBlockEntity(turbinePos);
        placeCable(helper, turbinePos, turbine.orientation.outputDirection, new ItemStack(miItem("tin_cable")), energyPos);
        insert(helper, inA, new ItemStack(miItem("bauxite_dust")));
        Item aluminum = miItem("aluminum_nugget");
        Item silicon = miItem("silicon_dust");
        ItemStack[] producedSilicon = {ItemStack.EMPTY};

        BlockPos pressPos = new BlockPos(12, 2, 4);
        helper.setBlock(pressPos, BuiltInRegistries.BLOCK.get(MI.id("electric_compressor")));
        var press = (ElectricCraftingMachineBlockEntity) helper.getBlockEntity(pressPos);
        BlockPos pressTurbinePos = pressPos.south(2);
        helper.setBlock(pressTurbinePos, BuiltInRegistries.BLOCK.get(MI.id("lv_steam_turbine")));
        var pressTurbine = (GeneratorMachineBlockEntity) helper.getBlockEntity(pressTurbinePos);
        placeCable(helper, pressTurbinePos, Direction.NORTH, new ItemStack(miItem("tin_cable")), pressPos);
        helper.onEachTick(() -> {
            if (helper.getTick() < 700 || helper.getTick() % 100 != 0) return;
            for (var source : List.of(turbine, pressTurbine)) {
                source.getInventory().fluidStorage.fluidHandler.fill(new FluidStack(MIFluids.STEAM.asFluid(), 32_000), FluidAction.EXECUTE);
            }
        });
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(furnace.isShapeValid(), "Native MI cupronickel furnace did not form");
                    helper.assertTrue(power.getEnergyComponent().getEu() == 0 && count(out, aluminum) == 0,
                            "LV furnace ran without steam");
                    fillSteam(helper, turbine, 8000);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(out, aluminum) == 1,
                        "Cupronickel LV furnace has not made its first aluminum nugget"))
                .thenExecute(() -> {
                    var extracted = out.itemStorage.itemHandler.extractItem(0, 1, false);
                    helper.assertTrue(extracted.is(aluminum) && extracted.getCount() == 1, "First aluminum could not be extracted");
                    insert(helper, inA, new ItemStack(miItem("quartz_dust"), 4));
                    insert(helper, inB, new ItemStack(miItem("coke_dust"), 4));
                    fillSteam(helper, turbine, 14_000);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(out, silicon) == 4, "Four silicon dust for the two batteries"))
                .thenExecute(() -> {
                    producedSilicon[0] = extractReal(out, silicon, 4);
                    insert(helper, inA, new ItemStack(miItem("bauxite_block"), 11));
                })
                .thenWaitUntil(() -> helper.assertTrue(count(out, miItem("aluminum_ingot")) == 11,
                        "Eleven aluminum ingots for the board and casing"))
                .thenExecute(() -> insert(helper, press.getInventory(), extractReal(out, miItem("aluminum_ingot"), 11)))
                .thenWaitUntil(() -> helper.assertTrue(count(press.getInventory(), miItem("aluminum_plate")) == 11,
                        "Press all eleven LV-produced ingots"))
                .thenExecute(() -> assembleFirstMvHull(helper, extractReal(press.getInventory(), miItem("aluminum_plate"), 11),
                        producedSilicon[0]))
                .thenSucceed();
    }

    private static ItemStack extractReal(MIInventory inv, Item item, int count) {
        var slots = inv.itemStorage.itemHandler;
        for (int i = 0; i < slots.getSlots(); i++) {
            if (slots.getStackInSlot(i).is(item) && slots.getStackInSlot(i).getCount() >= count) {
                return slots.extractItem(i, count, false);
            }
        }
        throw new AssertionError("Missing actual " + count + " " + item);
    }

    private static void assembleFirstMvHull(GameTestHelper h, ItemStack plates, ItemStack silicon) {
        var cable = miItem("electrum_cable");
        var shell = miItem("battery_alloy_curved_plate");
        var batteries = new ItemStack[2];
        for (int i = 0; i < batteries.length; i++) {
            batteries[i] = craft(h, MI.id("electric_age/battery/silicon_battery_asbl"), miItem("silicon_battery"),
                    cable, miItem("battery_alloy_plate"), cable, shell, silicon.split(1).getItem(), shell,
                    shell, silicon.split(1).getItem(), shell);
        }
        var board = craft(h, MI.id("electric_age/circuit/craft/electronic_circuit_board_asbl"), miItem("electronic_circuit_board"),
                cable, plates.split(1).getItem(), cable, plates.split(1).getItem(), miItem("analog_circuit_board"), plates.split(1).getItem(),
                cable, miItem("redstone_battery"), cable);
        var analog = miItem("analog_circuit");
        var diode = miItem("diode");
        var transistor = miItem("transistor");
        var circuit = craft(h, MI.id("electric_age/circuit/craft/electronic_circuit_asbl"), miItem("electronic_circuit"),
                analog, diode, analog, transistor, board.getItem(), transistor, analog, diode, analog);
        Item[] casingGrid = new Item[9];
        for (int i = 0; i < casingGrid.length; i++) casingGrid[i] = i == 4 ? miItem("basic_machine_hull") : plates.split(1).getItem();
        var casing = craft(h, MI.id("electric_age/casing/advanced_machine_casing_asbl"), miItem("advanced_machine_casing"), casingGrid);
        Item frame = BuiltInRegistries.ITEM.get(MIB.id("structural_frame"));
        craft(h, MI.id("electric_age/hull/advanced_machine_hull_asbl"), miItem("advanced_machine_hull"), frame, circuit.getItem(), frame,
                batteries[0].getItem(), casing.getItem(), batteries[1].getItem(), cable, cable, cable);
        h.assertTrue(plates.isEmpty() && silicon.isEmpty(), "Each intermediate must be allocated once");
    }

    /**
     * Verify final MV assembly and wiring separately, starting from preworked component fixtures.
     * Does not grant the MV hull, turbine, cable or roaster as fixtures.
     */
    private static void verifyMvStartup(GameTestHelper helper) {
        Item electrumWire = miItem("electrum_wire");
        Item rubber = miItem("rubber_sheet");
        ItemStack cable = craft(helper, MI.id("materials/electrum/craft/cable"), miItem("electrum_cable"),
                rubber, rubber, rubber, electrumWire, electrumWire, electrumWire, rubber, rubber, rubber);
        Item frame = BuiltInRegistries.ITEM.get(MIB.id("structural_frame"));
        Item circuit = miItem("electronic_circuit");
        Item battery = miItem("silicon_battery");
        Item casing = miItem("advanced_machine_casing");
        ItemStack hullA = craft(helper, MI.id("electric_age/hull/advanced_machine_hull_asbl"), miItem("advanced_machine_hull"),
                frame, circuit, frame, battery, casing, battery, cable.getItem(), cable.getItem(), cable.getItem());
        ItemStack hullB = craft(helper, MI.id("electric_age/hull/advanced_machine_hull_asbl"), miItem("advanced_machine_hull"),
                frame, circuit, frame, battery, casing, battery, cable.getItem(), cable.getItem(), cable.getItem());
        Item rotor = miItem("aluminum_rotor");
        Item motor = miItem("large_motor");
        Item pipe = miItem("fluid_pipe");
        ItemStack turbine = craft(helper, MI.id("electric_age/machine/mv_steam_turbine_asbl"), miItem("mv_steam_turbine"),
                pipe, circuit, pipe, rotor, hullA.getItem(), rotor, motor, cable.getItem(), motor);
        Item aluminum = miItem("aluminum_plate");
        Item gasket = BuiltInRegistries.ITEM.get(MIB.id("refractory_gasket"));
        ItemStack roasterItem = craft(helper, MIB.id("crafting/small_roaster"),
                BuiltInRegistries.ITEM.get(MIB.id("small_roaster")),
                aluminum, gasket, aluminum, Items.FURNACE, hullB.getItem(), Items.FURNACE, aluminum, circuit, aluminum);

        BlockPos turbinePos = new BlockPos(3, 2, 5);
        helper.setBlock(turbinePos, Block.byItem(turbine.getItem()));
        var generator = (GeneratorMachineBlockEntity) helper.getBlockEntity(turbinePos);
        Direction output = generator.orientation.outputDirection;
        BlockPos roasterPos = turbinePos.relative(output, 2);
        helper.setBlock(roasterPos, Block.byItem(roasterItem.getItem()));
        var roaster = (SmallElectricMineralMachineBlockEntity) helper.getBlockEntity(roasterPos);
        placeCable(helper, turbinePos, output, cable, roasterPos);
        insert(helper, roaster.getInventory(), new ItemStack(MIBOres.WASHED_CHROMITE_DUST.get(), 2));

        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(roaster.getEnergyComponent().getEu() == 0 && roaster.getCompletedCycles() == 0,
                            "MV roaster ran without steam");
                    fillSteam(helper, generator, 16_000);
                })
                .thenWaitUntil(() -> helper.assertTrue(roaster.getCompletedCycles() == 1
                                && count(roaster.getInventory(), miItem("chromium_dust")) == 2,
                        "MV Steam Turbine and electrum cable have not powered chromite roasting"))
                .thenSucceed();
    }

    /** Use a measured Coke Oven coproduct fixture instead of requiring a successful random roll. */
    private static void verifyCreosoteLubricant(GameTestHelper helper) {
        BlockPos turbinePos = new BlockPos(3, 2, 5);
        helper.setBlock(turbinePos, BuiltInRegistries.BLOCK.get(MI.id("lv_steam_turbine")));
        var turbine = (GeneratorMachineBlockEntity) helper.getBlockEntity(turbinePos);
        Direction output = turbine.orientation.outputDirection;
        BlockPos mixerPos = turbinePos.relative(output, 2);
        helper.setBlock(mixerPos, BuiltInRegistries.BLOCK.get(MI.id("electric_mixer")));
        var mixer = (ElectricCraftingMachineBlockEntity) helper.getBlockEntity(mixerPos);
        placeCable(helper, turbinePos, output, new ItemStack(miItem("tin_cable")), mixerPos);

        MIInventory inventory = mixer.getInventory();
        var creosote = new FluidStack(MIFluids.CREOSOTE.asFluid(), 500);
        var lubricant = new FluidStack(MIFluids.LUBRICANT.asFluid(), 500);
        var fluids = inventory.fluidStorage.fluidHandler;
        helper.assertTrue(fluids.fill(creosote, FluidAction.EXECUTE) == 500,
                "Native mixer rejected 500 mB of creosote");

        helper.startSequence()
                .thenExecuteAfter(10, () -> fillSteam(helper, turbine, 1024))
                .thenExecuteAfter(120, () -> {
                    helper.assertTrue(fluids.drain(lubricant, FluidAction.SIMULATE).isEmpty(),
                            "Native mixer produced lubricant without redstone");
                    insert(helper, inventory, new ItemStack(Items.REDSTONE));
                })
                .thenWaitUntil(() -> helper.assertTrue(
                        fluids.drain(lubricant.copyWithAmount(501), FluidAction.SIMULATE).getAmount() == 500,
                        "Steam-powered mixer must produce exactly 500 mB of lubricant"))
                .thenSucceed();
    }

    private static void placeCable(GameTestHelper helper, BlockPos source, Direction output, ItemStack cable,
                                   BlockPos target) {
        helper.assertTrue(source.relative(output, 2).equals(target), "Cable path is not between source and consumer");
        var level = helper.getLevel();
        var fakePlayer = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = fakePlayer.getItemInHand(InteractionHand.MAIN_HAND);
        try {
            fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, cable.copyWithCount(1));
            BlockPos pos = helper.absolutePos(source);
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), output, pos, false);
            var context = new UseOnContext(fakePlayer, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(fakePlayer.getMainHandItem().useOn(context).consumesAction(), "Cable item did not place");
        } finally {
            fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, previous);
        }
        var cableState = level.getBlockState(helper.absolutePos(source.relative(output)));
        helper.assertTrue(cableState.is(BuiltInRegistries.BLOCK.get(MI.id("pipe"))), "Native MI cable block did not appear");
    }

    private static ItemStack craft(GameTestHelper helper, ResourceLocation id, Item expected, Item... cells) {
        var level = helper.getLevel();
        var input = CraftingInput.of(3, 3, Arrays.stream(cells).map(Item::getDefaultInstance).toList());
        if (!(level.getRecipeManager().byKey(id).orElseThrow().value() instanceof CraftingRecipe recipe)
                || !recipe.matches(input, level)) {
            throw new AssertionError("Crafting grid did not match " + id);
        }
        ItemStack product = recipe.assemble(input, level.registryAccess());
        helper.assertTrue(product.is(expected), "Unexpected crafting output for " + id + ": " + product);
        return product;
    }

    private static Item miItem(String name) {
        return BuiltInRegistries.ITEM.get(MI.id(name));
    }

    private static void insert(GameTestHelper helper, MIInventory inventory, ItemStack stack) {
        helper.assertTrue(!stack.isEmpty() && inventory.itemStorage.itemHandler.insertItem(0, stack, false).isEmpty(),
                "Could not insert voltage bootstrap input " + stack);
    }

    private static int count(MIInventory inventory, Item item) {
        return (int) inventory.getItemStacks().stream().filter(s -> s.getResource().getItem() == item)
                .mapToLong(s -> s.getAmount()).sum();
    }

    private static void fillSteam(GameTestHelper helper, GeneratorMachineBlockEntity generator, int amount) {
        var steam = new FluidStack(MIFluids.STEAM.asFluid(), amount);
        helper.assertTrue(generator.getInventory().fluidStorage.fluidHandler.fill(steam, FluidAction.EXECUTE) == amount,
                "Steam turbine tank did not accept the bootstrap steam amount");
    }
}
