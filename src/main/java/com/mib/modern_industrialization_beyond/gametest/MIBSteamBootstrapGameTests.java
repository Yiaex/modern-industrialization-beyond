package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIBlock;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.inventory.MIInventory;
import aztech.modern_industrialization.machines.blockentities.ElectricCraftingMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.SteamCraftingMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.multiblocks.SteamCraftingMultiblockBlockEntity;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.ShapeMatcher;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.material.MIBOres;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Focused first-steel check. World materials and pre-steel components are fixtures; steel and rubber are not. */
@GameTestHolder(MIB.ID)
public final class MIBSteamBootstrapGameTests {
    private MIBSteamBootstrapGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateSteamBootstrap() {
        return List.of(
                new TestFunction("defaultBatch", MIB.ID + ".steam_bootstrap_first_steel_and_rubber",
                        MIB.id("empty_large").toString(), Rotation.NONE, 200, 0, true, false, 1, 1, false,
                        MIBSteamBootstrapGameTests::verifyFirstSteelAndRubber),
                new TestFunction("defaultBatch", MIB.ID + ".steam_bootstrap_first_wired_lv_macerator",
                        MIB.id("empty_large").toString(), Rotation.NONE, 300, 0, true, false, 1, 1, false,
                        MIBSteamBootstrapGameTests::verifyFirstWiredLvMacerator));
    }

    private static void verifyFirstSteelAndRubber(GameTestHelper helper) {
        Item bricks = Items.BRICKS;
        Item coke = miItem("coke_dust");
        Item fireBrick = miItem("fire_clay_brick");
        Item fireBlocks = MIBlock.BLOCK_FIRE_CLAY_BRICKS.asItem();
        ItemStack ovenItem = craft(helper, MI.id("steam_age/fireclay/coke_oven"), miItem("coke_oven"),
                bricks, bricks, bricks, bricks, Items.FURNACE, bricks, bricks, bricks, bricks);
        SteamRig oven = buildSteamRig(helper, new BlockPos(2, 3, 4), ovenItem, Blocks.BRICKS, 1);
        insert(helper, oven.itemIn(), new ItemStack(miItem("coal_dust"), 4));
        tickWithSteam(helper, "coke oven", oven.controller()::tick, oven.steamIn(), 2600,
                () -> count(oven.itemOut(), coke) == 4);

        Item bronzePlate = miItem("bronze_plate");
        Item bronzeRod = miItem("bronze_rod");
        ItemStack frame = craft(helper, MIB.id("crafting/bronze_industrial_frame"),
                BuiltInRegistries.ITEM.get(MIB.id("bronze_industrial_frame")),
                bronzePlate, bronzeRod, bronzePlate, bronzeRod, Items.AIR, bronzeRod,
                bronzePlate, bronzeRod, bronzePlate);
        ItemStack gasketFeedstock = take(oven.itemOut(), coke, 1);
        helper.assertTrue(gasketFeedstock.getCount() == 1, "Missing coke dust for first refractory gasket");
        ItemStack gasket = craft(helper, MIB.id("crafting/refractory_gasket"),
                BuiltInRegistries.ITEM.get(MIB.id("refractory_gasket")),
                Items.AIR, fireBrick, Items.AIR, fireBrick, gasketFeedstock.getItem(), fireBrick,
                Items.AIR, fireBrick, Items.AIR);
        helper.assertTrue(gasket.getCount() >= 2 && frame.getCount() >= 2, "Bootstrap crafts did not provide two components");
        ItemStack furnaceItem = craft(helper, MI.id("steam_age/fireclay/steam_blast_furnace"), miItem("steam_blast_furnace"),
                fireBlocks, gasket.getItem(), fireBlocks, frame.getItem(), Items.BLAST_FURNACE, frame.getItem(),
                fireBlocks, gasket.getItem(), fireBlocks);
        SteamRig furnace = buildSteamRig(helper, new BlockPos(7, 3, 4), furnaceItem,
                MIBlock.BLOCK_FIRE_CLAY_BRICKS.asBlock(), 2);

        Item iron = miItem("iron_dust");
        ItemStack steelFeedstock = take(oven.itemOut(), coke, 2);
        helper.assertTrue(steelFeedstock.getCount() == 2, "Missing actual oven coke for first steel blend");
        ItemStack blend = craft(helper, MI.id("materials/uncooked_steel_dust"), miItem("uncooked_steel_dust"),
                iron, iron, iron, iron, iron, iron, iron, steelFeedstock.getItem(), steelFeedstock.getItem());
        insert(helper, furnace.itemIn(), blend.copyWithCount(1));
        Item steel = miItem("steel_ingot");
        tickWithSteam(helper, "first steel", furnace.controller()::tick, furnace.steamIn(), 700,
                () -> count(furnace.itemOut(), steel) == 1);

        // Take the last actual coke dust, turn it into crude synthetic oil, refine it in the
        // newly bootstrapped furnace, and use the returned refined oil for the first rubber sheets.
        BlockPos mixerPos = new BlockPos(12, 3, 4);
        helper.setBlock(mixerPos, BuiltInRegistries.BLOCK.get(MI.id("bronze_mixer")));
        var mixer = (SteamCraftingMachineBlockEntity) helper.getBlockEntity(mixerPos);
        var mixerInv = mixer.getInventory();
        Fluid rawOil = BuiltInRegistries.FLUID.get(MI.id("raw_synthetic_oil"));
        Fluid syntheticOil = BuiltInRegistries.FLUID.get(MI.id("synthetic_oil"));
        Item rubberSheet = miItem("rubber_sheet");
        insert(helper, mixerInv, take(oven.itemOut(), coke, 1));
        fill(helper, mixerInv, new FluidStack(Fluids.WATER, 100));
        tickWithSteam(helper, "raw synthetic oil", mixer::tick, mixerInv, 500,
                () -> fluidAmount(mixerInv, rawOil) == 200);
        fill(helper, furnace.fluidIn(), drain(mixerInv, rawOil, 100));
        tickWithSteam(helper, "refined synthetic oil", furnace.controller()::tick, furnace.steamIn(), 300,
                () -> fluidAmount(furnace.fluidOut(), syntheticOil) == 100);
        insert(helper, mixerInv, new ItemStack(Items.PAPER));
        fill(helper, mixerInv, drain(furnace.fluidOut(), syntheticOil, 100));
        tickWithSteam(helper, "first rubber sheets", mixer::tick, mixerInv, 200,
                () -> count(mixerInv, rubberSheet) == 2);
        helper.succeed();
    }

    /** Start with pre-LV components; verify loaded final assembly and actual steam-to-wire power transfer. */
    private static void verifyFirstWiredLvMacerator(GameTestHelper helper) {
        Item wire = miItem("tin_wire");
        Item rubber = miItem("rubber_sheet");
        ItemStack cable = craft(helper, MI.id("materials/tin/craft/cable"), miItem("tin_cable"),
                rubber, rubber, rubber, wire, wire, wire, rubber, rubber, rubber);
        Item frame = BuiltInRegistries.ITEM.get(MIB.id("bronze_industrial_frame"));
        Item battery = miItem("redstone_battery");
        Item circuit = miItem("analog_circuit");
        Item steelCasing = miItem("steel_machine_casing");
        ItemStack turbineHull = craft(helper, MI.id("electric_age/hull/lv_machine_hull_asbl"), miItem("basic_machine_hull"),
                frame, circuit, frame, battery, steelCasing, battery, cable.getItem(), cable.getItem(), cable.getItem());
        ItemStack maceratorHull = craft(helper, MI.id("electric_age/hull/lv_machine_hull_asbl"), miItem("basic_machine_hull"),
                frame, circuit, frame, battery, steelCasing, battery, cable.getItem(), cable.getItem(), cable.getItem());

        Item pipe = miItem("fluid_pipe");
        Item rotor = miItem("tin_rotor");
        Item motor = miItem("motor");
        Item piston = miItem("piston");
        ItemStack turbine = craft(helper, MI.id("electric_age/machine/lv_steam_turbine_asbl"), miItem("lv_steam_turbine"),
                pipe, circuit, pipe, rotor, turbineHull.getItem(), rotor, motor, cable.getItem(), motor);
        ItemStack electricMacerator = craft(helper, MI.id("electric_age/machine/macerator_asbl"), miItem("electric_macerator"),
                piston, miItem("invar_rotary_blade"), piston, motor, maceratorHull.getItem(), motor, circuit, cable.getItem(), circuit);

        BlockPos turbinePos = new BlockPos(3, 2, 5);
        helper.setBlock(turbinePos, Block.byItem(turbine.getItem()));
        var generator = (GeneratorMachineBlockEntity) helper.getBlockEntity(turbinePos);
        var output = generator.orientation.outputDirection;
        BlockPos cablePos = turbinePos.relative(output);
        BlockPos maceratorPos = cablePos.relative(output);
        helper.setBlock(maceratorPos, Block.byItem(electricMacerator.getItem()));
        var macerator = (ElectricCraftingMachineBlockEntity) helper.getBlockEntity(maceratorPos);

        // Actually place the cable using MI's item interaction so it registers in the live power network.
        var level = helper.getLevel();
        var fakePlayer = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = fakePlayer.getItemInHand(InteractionHand.MAIN_HAND);
        try {
            fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, cable.copyWithCount(1));
            BlockPos absTurbine = helper.absolutePos(turbinePos);
            var hit = new BlockHitResult(Vec3.atCenterOf(absTurbine), output, absTurbine, false);
            var context = new UseOnContext(fakePlayer, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(fakePlayer.getMainHandItem().useOn(context).consumesAction(), "Tin cable item did not place");
        } finally {
            fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, previous);
        }
        helper.assertTrue(level.getBlockState(helper.absolutePos(cablePos)).is(BuiltInRegistries.BLOCK.get(MI.id("pipe"))),
                "MI cable block not present between turbine and macerator");

        insert(helper, macerator.getInventory(), new ItemStack(MIBOres.RAW_CHROMITE.get()));
        // Give the fully wired network time to tick with no fuel: no fixture may supply direct EU.
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(macerator.getEnergyComponent().getEu() == 0 && count(macerator.getInventory(), MIBOres.CHROMITE_DUST.get()) == 0,
                    "LV macerator got energy or produced dust without steam");
            fill(helper, generator.getInventory(), new FluidStack(MIFluids.STEAM.asFluid(), 6400));
        });
        helper.succeedWhen(() -> helper.assertTrue(count(macerator.getInventory(), MIBOres.CHROMITE_DUST.get()) == 2,
                "Steam-driven tin cable network has not yielded two chromite dust"));
    }

    private static ItemStack craft(GameTestHelper helper, ResourceLocation id, Item expected, Item... cells) {
        var level = helper.getLevel();
        var input = CraftingInput.of(3, 3, Arrays.stream(cells).map(Item::getDefaultInstance).toList());
        if (!(level.getRecipeManager().byKey(id).orElseThrow().value() instanceof CraftingRecipe recipe)
                || !recipe.matches(input, level)) {
            throw new AssertionError("Pre-steel crafting grid did not match " + id);
        }
        ItemStack product = recipe.assemble(input, level.registryAccess());
        helper.assertTrue(product.is(expected), "Unexpected crafting output for " + id + ": " + product);
        return product;
    }

    private static SteamRig buildSteamRig(GameTestHelper helper, BlockPos rel, ItemStack controller, Block casing, int top) {
        helper.setBlock(rel, Block.byItem(controller.getItem()));
        var be = (SteamCraftingMultiblockBlockEntity) helper.getBlockEntity(rel);
        for (int y = -1; y <= top; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = 0; z <= 2; z++) {
                    if ((x == 0 && z == 1 && y != -1) || (x == 0 && y == 0 && z == 0)) continue;
                    helper.setBlock(ShapeMatcher.toWorldPos(rel, be.orientation.facingDirection, new BlockPos(x, y, z)), casing);
                }
            }
        }
        var itemInput = layHatch(helper, rel, be, -1, 0, MultiblockHatches.BRONZE_ITEM.input().asBlock());
        var itemOutput = layHatch(helper, rel, be, 1, 0, MultiblockHatches.BRONZE_ITEM.output().asBlock());
        var steamInput = layHatch(helper, rel, be, -1, 1, MultiblockHatches.BRONZE_FLUID.input().asBlock());
        var fluidInput = layHatch(helper, rel, be, 0, 1, MultiblockHatches.BRONZE_FLUID.input().asBlock());
        var fluidOutput = layHatch(helper, rel, be, 1, 1, MultiblockHatches.BRONZE_FLUID.output().asBlock());
        be.tick();
        helper.assertTrue(be.isShapeValid(), "Bronze-hatched native MI structure did not form: " + controller);
        return new SteamRig(be, itemInput, itemOutput, steamInput, fluidInput, fluidOutput);
    }

    private static MIInventory layHatch(GameTestHelper helper, BlockPos origin, SteamCraftingMultiblockBlockEntity be,
                                        int x, int z, Block block) {
        BlockPos pos = ShapeMatcher.toWorldPos(origin, be.orientation.facingDirection, new BlockPos(x, -1, z));
        helper.setBlock(pos, block);
        return ((HatchBlockEntity) helper.getBlockEntity(pos)).getInventory();
    }

    private static void tickWithSteam(GameTestHelper helper, String stage, Runnable tick, MIInventory steamIn,
                                      int limit, BooleanSupplier finished) {
        int supplied = 0;
        for (int i = 0; i < limit; i++) {
            supplied += steamIn.fluidStorage.fluidHandler.fill(new FluidStack(MIFluids.STEAM.asFluid(), 2), FluidAction.EXECUTE);
            tick.run();
            if (finished.getAsBoolean()) {
                helper.assertTrue(supplied > fluidAmount(steamIn, MIFluids.STEAM.asFluid()), stage + " did not consume steam");
                return;
            }
        }
        helper.fail("Steam bootstrap timed out at " + stage);
    }

    private static Item miItem(String name) {
        return BuiltInRegistries.ITEM.get(MI.id(name));
    }

    private static void insert(GameTestHelper helper, MIInventory inventory, ItemStack stack) {
        helper.assertTrue(!stack.isEmpty() && inventory.itemStorage.itemHandler.insertItem(0, stack, false).isEmpty(),
                "Could not insert steam bootstrap input " + stack);
    }

    private static int count(MIInventory inventory, Item item) {
        return (int) inventory.getItemStacks().stream().filter(s -> s.getResource().getItem() == item)
                .mapToLong(s -> s.getAmount()).sum();
    }

    private static ItemStack take(MIInventory inventory, Item item, int quantity) {
        var handler = inventory.itemStorage.itemHandler;
        int taken = 0;
        for (int i = 0; i < handler.getSlots() && taken < quantity; i++) {
            if (handler.getStackInSlot(i).is(item)) {
                taken += handler.extractItem(i, quantity - taken, false).getCount();
            }
        }
        return new ItemStack(item, taken);
    }

    private static int fluidAmount(MIInventory inventory, Fluid fluid) {
        return (int) inventory.getFluidStacks().stream().filter(s -> s.getResource().getFluid() == fluid)
                .mapToLong(s -> s.getAmount()).sum();
    }

    private static void fill(GameTestHelper helper, MIInventory inventory, FluidStack fluid) {
        helper.assertTrue(!fluid.isEmpty() && inventory.fluidStorage.fluidHandler.fill(fluid, FluidAction.EXECUTE) == fluid.getAmount(),
                "Could not insert steam bootstrap fluid " + fluid);
    }

    private static FluidStack drain(MIInventory inventory, Fluid fluid, int quantity) {
        return inventory.fluidStorage.fluidHandler.drain(new FluidStack(fluid, quantity), FluidAction.EXECUTE);
    }

    private record SteamRig(SteamCraftingMultiblockBlockEntity controller, MIInventory itemIn, MIInventory itemOut,
                            MIInventory steamIn, MIInventory fluidIn, MIInventory fluidOut) {}
}
