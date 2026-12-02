package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
import aztech.modern_industrialization.machines.blockentities.multiblocks.AbstractElectricCraftingMultiblockBlockEntity;
import aztech.modern_industrialization.machines.components.ActiveShapeComponent;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.multiblocks.ShapeMatcher;
import aztech.modern_industrialization.inventory.MIInventory;
import aztech.modern_industrialization.machines.blockentities.ElectricCraftingMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import java.util.Collections;
import java.util.List;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** First native platinum plate from raw ore, with measured sulfuric acid recycling. */
@GameTestHolder(MIB.ID)
public final class MIBPlatinumBootstrapGameTests {
    private static final int TIMEOUT = 22_000;
    private MIBPlatinumBootstrapGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generatePlatinumBootstrap() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_platinum_recycling",
                MIB.id("empty_large").toString(), Rotation.NONE, TIMEOUT, 0, true, false, 1, 1, false,
                MIBPlatinumBootstrapGameTests::verifyPlatinum),
                new TestFunction("defaultBatch", MIB.ID + ".bauxite_ore_to_titanium_plate",
                        MIB.id("empty_large").toString(), Rotation.NONE, TIMEOUT, 0, true, false, 1, 1, false,
                        MIBPlatinumBootstrapGameTests::verifyTitanium));
    }

    private static void verifyPlatinum(GameTestHelper helper) {
        var leach = install(helper, 1, "chemical_reactor");
        var centrifuge = install(helper, 4, "centrifuge");
        var electrolyzer = install(helper, 7, "electrolyzer");
        var press = install(helper, 13, "electric_compressor");
        var furnace = placeChamber(helper, new BlockPos(4, 3, 9), true);
        var freezer = placeChamber(helper, new BlockPos(10, 3, 9), false);
        var turbines = List.of(leach.turbine(), centrifuge.turbine(), electrolyzer.turbine(), press.turbine(),
                furnace.turbine(), freezer.turbine());
        Fluid acid = MIFluids.SULFURIC_ACID.asFluid();
        Fluid solution = MIFluids.PLATINUM_SULFURIC_SOLUTION.asFluid();
        Fluid purified = MIFluids.PURIFIED_PLATINUM_SULFURIC_SOLUTION.asFluid();
        Item tiny = item("platinum_tiny_dust");
        Item hot = item("platinum_hot_ingot");
        Item cold = item("platinum_ingot");
        Item plate = item("platinum_plate");

        fill(helper, leach.inventory(), new FluidStack(acid, 9_000));
        insert(helper, leach.inventory(), 0, stack("raw_platinum", 1));
        // Top up only ordinary prepared steam, never energy, on the actual LV/MV cable networks.
        helper.onEachTick(() -> {
            if (helper.getTick() >= 250 && helper.getTick() % 200 == 0) {
                turbines.forEach(MIBPlatinumBootstrapGameTests::topUpSteam);
            }
        });

        helper.startSequence()
                .thenExecuteAfter(12, () -> {
                    helper.assertTrue(leach.machine().getEnergyComponent().getEu() == 0
                                    && fluidCount(leach.inventory(), solution) == 0,
                            "Dry leaching machine gained EU or produced solution");
                    helper.assertTrue(furnace.controller().isShapeValid() && freezer.controller().isShapeValid(),
                            "Native Kanthal furnace or Vacuum Freezer did not form");
                    turbines.forEach(MIBPlatinumBootstrapGameTests::topUpSteam);
                })
                .thenWaitUntil(() -> helper.assertTrue(fluidCount(leach.inventory(), solution) == 9_000,
                        "Raw platinum and 9,000 mB acid did not make 9,000 mB leach solution"))
                .thenExecute(() -> transferFluid(helper, leach.inventory(), centrifuge.inventory(), solution, 9_000))
                .thenWaitUntil(() -> helper.assertTrue(fluidCount(centrifuge.inventory(), purified) == 9_000,
                        "Native centrifuge did not purify the full batch"))
                .thenExecute(() -> transferFluid(helper, centrifuge.inventory(), electrolyzer.inventory(), purified, 9_000))
                .thenWaitUntil(() -> helper.assertTrue(fluidCount(electrolyzer.inventory(), acid) == 8_100
                                && itemCount(electrolyzer.inventory(), tiny) == 27,
                        "Electrolysis of one raw platinum did not yield 27 tiny dust and 8,100 mB recovered acid"))
                .thenExecute(() -> {
                    helper.assertTrue(fluidCount(leach.inventory(), acid) == 0, "First leach left acid in reactor");
                    transferFluid(helper, electrolyzer.inventory(), leach.inventory(), acid, 8_100);
                    helper.assertTrue(fluidCount(electrolyzer.inventory(), acid) == 0, "Recovered acid transfer was incomplete");
                    insert(helper, leach.inventory(), 0, stack("raw_platinum", 1));
                    insert(helper, furnace.input(), 0, craftDust(helper, electrolyzer.inventory(), "platinum"));
                })
                .thenExecuteAfter(250, () -> {
                    helper.assertTrue(fluidCount(leach.inventory(), acid) == 8_100
                                    && fluidCount(leach.inventory(), solution) == 0
                                    && itemCount(leach.inventory(), item("raw_platinum")) == 1
                                    && leach.machine().getEnergyComponent().getEu() > 0,
                            "A second raw platinum ran with less than the required acid despite live power");
                    fill(helper, leach.inventory(), new FluidStack(acid, 900));
                })
                .thenWaitUntil(() -> helper.assertTrue(fluidCount(leach.inventory(), solution) == 9_000
                                && itemCount(leach.inventory(), item("raw_platinum")) == 0,
                        "8,100 mB recovered plus 900 mB fresh acid did not leach the second raw platinum"))
                .thenWaitUntil(() -> helper.assertTrue(itemCount(furnace.output(), hot) == 1,
                        "Native MV Kanthal furnace did not produce an actual hot platinum ingot"))
                .thenExecute(() -> insert(helper, freezer.input(), 0, take(furnace.output(), hot)))
                .thenWaitUntil(() -> helper.assertTrue(itemCount(freezer.output(), cold) == 1,
                        "Native LV Vacuum Freezer did not cool the actual platinum ingot"))
                .thenExecute(() -> insert(helper, press.inventory(), 0, take(freezer.output(), cold)))
                .thenWaitUntil(() -> helper.assertTrue(itemCount(press.inventory(), plate) == 1,
                        "Native LV Compressor did not press the actual platinum ingot into a plate"))
                .thenExecute(() -> MIB.LOGGER.info("First platinum plate at t{}: 27 tiny dust, 8100 mB acid reused + 900 mB makeup to leach second raw",
                        helper.getTick()))
                .thenSucceed();
    }

    private static void verifyTitanium(GameTestHelper h) {
        var crusher = install(h, 1, "electric_macerator");
        var mill = install(h, 4, "electric_macerator");
        var electro = install(h, 7, "electrolyzer");
        var press = install(h, 13, "electric_compressor");
        var furnace = placeChamber(h, new BlockPos(4, 3, 9), true);
        var freezer = placeChamber(h, new BlockPos(10, 3, 9), false);
        var turbines = List.of(crusher.turbine(), mill.turbine(), electro.turbine(), press.turbine(),
                furnace.turbine(), freezer.turbine());
        var crushed = item("bauxite_crushed_dust");
        var dust = item("bauxite_dust");
        var tiny = item("titanium_tiny_dust");
        h.onEachTick(() -> {
            if (h.getTick() % 200 == 20) turbines.forEach(MIBPlatinumBootstrapGameTests::topUpSteam);
        });
        h.startSequence().thenExecute(() -> insert(h, crusher.inventory(), 0, stack("bauxite_ore", 10)))
                .thenWaitUntil(() -> h.assertTrue(itemCount(crusher.inventory(), crushed) == 30, "Await crushed bauxite"))
                .thenExecute(() -> transferItems(h, crusher.inventory(), mill.inventory(), crushed, 30))
                .thenWaitUntil(() -> h.assertTrue(itemCount(mill.inventory(), dust) >= 30, "Await ground bauxite"))
                .thenExecute(() -> transferItems(h, mill.inventory(), electro.inventory(), dust, 30))
                .thenWaitUntil(() -> h.assertTrue(itemCount(electro.inventory(), tiny) == 9
                                && itemCount(electro.inventory(), item("aluminum_dust")) == 12,
                        "Three real bauxite electrolysis cycles must produce both metals"))
                .thenExecute(() -> insert(h, furnace.input(), 0, craftDust(h, electro.inventory(), "titanium")))
                .thenWaitUntil(() -> h.assertTrue(itemCount(furnace.output(), item("titanium_hot_ingot")) == 1, "Hot titanium"))
                .thenExecute(() -> insert(h, freezer.input(), 0, take(furnace.output(), item("titanium_hot_ingot"))))
                .thenWaitUntil(() -> h.assertTrue(itemCount(freezer.output(), item("titanium_ingot")) == 1, "Cooled titanium"))
                .thenExecute(() -> insert(h, press.inventory(), 0, take(freezer.output(), item("titanium_ingot"))))
                .thenWaitUntil(() -> h.assertTrue(itemCount(press.inventory(), item("titanium_plate")) == 1, "First titanium plate"))
                .thenSucceed();
    }

    private static void transferItems(GameTestHelper h, MIInventory from, MIInventory to, Item item, int count) {
        for (int i = 0; i < count; i++) {
            var extracted = take(from, item);
            h.assertTrue(extracted.is(item), "Missing upstream " + item);
            insert(h, to, 0, extracted);
        }
    }

    private static ItemStack craftDust(GameTestHelper helper, MIInventory inventory, String material) {
        var tiny = item(material + "_tiny_dust");
        var level = helper.getLevel();
        var grid = CraftingInput.of(3, 3, Collections.nCopies(9, tiny.getDefaultInstance()));
        var loaded = level.getRecipeManager().byKey(MI.id("materials/" + material + "/craft/dust_from_tiny_dust")).orElseThrow().value();
        helper.assertTrue(loaded instanceof CraftingRecipe recipe && recipe.matches(grid, level),
                "Native crafting did not accept nine tiny dusts of " + material);
        var actual = new java.util.ArrayList<ItemStack>();
        for (int i = 0; i < 9; i++) {
            var extracted = take(inventory, tiny);
            helper.assertTrue(extracted.is(tiny), "Missing actual electrolysis dust for crafting");
            actual.add(extracted);
        }
        var crafted = ((CraftingRecipe) loaded).assemble(CraftingInput.of(3, 3, actual), level.registryAccess());
        helper.assertTrue(crafted.is(item(material + "_dust")) && crafted.getCount() == 1, "Wrong consolidated dust");
        return crafted;
    }

    private static void topUpSteam(GeneratorMachineBlockEntity turbine) {
        turbine.getInventory().fluidStorage.fluidHandler
                .fill(new FluidStack(MIFluids.STEAM.asFluid(), 32_000), FluidAction.EXECUTE);
    }

    private static Block block(net.minecraft.resources.ResourceLocation id) {
        return BuiltInRegistries.BLOCK.get(id);
    }

    private record Chamber(AbstractElectricCraftingMultiblockBlockEntity controller,
                           GeneratorMachineBlockEntity turbine, MIInventory input, MIInventory output) {}

    private static Rig install(GameTestHelper helper, int x, String machine) {
        BlockPos target = new BlockPos(x, 2, 5);
        helper.setBlock(target, block(MI.id(machine)));
        var consumer = (ElectricCraftingMachineBlockEntity) helper.getBlockEntity(target);
        return new Rig(consumer, wireSteamTurbine(helper, target, "lv_steam_turbine", "tin_cable"));
    }

    private static Chamber placeChamber(GameTestHelper helper, BlockPos origin, boolean furnace) {
        helper.setBlock(origin, block(MI.id(furnace ? "electric_blast_furnace" : "vacuum_freezer")));
        var controller = (AbstractElectricCraftingMultiblockBlockEntity) helper.getBlockEntity(origin);
        // Same shape switch the native EBF GUI uses when selecting Kanthal.
        if (furnace) controller.components.getOrThrow(ActiveShapeComponent.class).setShape(controller, 1);
        Direction facing = controller.orientation.facingDirection;
        Block casing = block(MI.id(furnace ? "heatproof_machine_casing" : "frostproof_machine_casing"));
        Block coil = block(MI.id("kanthal_coil"));
        int bottom = furnace ? 0 : -1;
        int top = bottom + 3;
        for (int y = bottom; y <= top; y++) {
            boolean inner = y != bottom && y != top;
            for (int x = -1; x <= 1; x++) {
                for (int z = 0; z <= 2; z++) {
                    if ((x == 0 && y == 0 && z == 0) || (inner && x == 0 && z == 1)) continue;
                    helper.setBlock(ShapeMatcher.toWorldPos(origin, facing, new BlockPos(x, y, z)),
                            inner && furnace ? coil : casing);
                }
            }
        }

        BlockPos power = ShapeMatcher.toWorldPos(origin, facing, new BlockPos(-1, bottom, 2));
        BlockPos input = ShapeMatcher.toWorldPos(origin, facing, new BlockPos(-1, bottom, 0));
        BlockPos output = ShapeMatcher.toWorldPos(origin, facing, new BlockPos(1, bottom, 2));
        helper.setBlock(power, (furnace ? MultiblockHatches.MV_ENERGY : MultiblockHatches.LV_ENERGY).input().asBlock());
        helper.setBlock(input, MultiblockHatches.BRONZE_ITEM.input().asBlock());
        helper.setBlock(output, MultiblockHatches.BRONZE_ITEM.output().asBlock());
        var turbine = wireSteamTurbine(helper, power, furnace ? "mv_steam_turbine" : "lv_steam_turbine",
                furnace ? "electrum_cable" : "tin_cable");
        return new Chamber(controller, turbine, ((ItemHatch) helper.getBlockEntity(input)).getInventory(),
                ((ItemHatch) helper.getBlockEntity(output)).getInventory());
    }

    private static GeneratorMachineBlockEntity wireSteamTurbine(GameTestHelper helper, BlockPos target, String id,
                                                                String cableItem) {
        BlockPos source = target.south(2);
        helper.setBlock(source, block(MI.id(id)));
        var turbine = (GeneratorMachineBlockEntity) helper.getBlockEntity(source);
        Direction side = turbine.orientation.outputDirection;
        helper.assertTrue(source.relative(side, 2).equals(target), "Native turbine does not face target");

        var level = helper.getLevel();
        var fakePlayer = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = fakePlayer.getItemInHand(InteractionHand.MAIN_HAND);
        try {
            fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item(cableItem)));
            BlockPos pos = helper.absolutePos(source);
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), side, pos, false);
            var context = new UseOnContext(fakePlayer, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(fakePlayer.getMainHandItem().useOn(context).consumesAction(), "Native power cable did not place");
        } finally {
            fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, previous);
        }
        helper.assertTrue(level.getBlockState(helper.absolutePos(source.relative(side))).is(block(MI.id("pipe"))),
                "Power cable needs to be physically between turbine and consumer");
        return turbine;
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
