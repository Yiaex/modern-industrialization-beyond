package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.inventory.MIInventory;
import aztech.modern_industrialization.machines.blockentities.BoilerMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.ElectricCraftingMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import aztech.modern_industrialization.pipes.api.PipeNetworkType;
import aztech.modern_industrialization.pipes.impl.PipeBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import java.util.Arrays;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** A cold start from coal and water, through native MI fluid and electric networks. */
@GameTestHolder(MIB.ID)
public final class MIBCoalWaterPowerGameTests {
    private MIBCoalWaterPowerGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateCoalWaterStartup() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".steam_bootstrap_coal_and_water_to_lv_power",
                MIB.id("empty_large").toString(), Rotation.NONE, 800, 0, true, false, 1, 1, false,
                MIBCoalWaterPowerGameTests::verifyColdStart));
    }

    private static void verifyColdStart(GameTestHelper helper) {
        Item bronze = miItem("bronze_plate");
        Item fireclay = miItem("fire_clay_bricks");
        Item boilerItem = craft(helper, MI.id("steam_age/bronze/boiler_asbl"),
                bronze, miItem("bronze_tank"), bronze, bronze, Items.FURNACE, bronze, fireclay, fireclay, fireclay);
        helper.assertTrue(boilerItem == miItem("bronze_boiler"), "Unexpected bronze boiler recipe output");

        BlockPos boilerPos = new BlockPos(5, 2, 8);
        helper.setBlock(boilerPos, Block.byItem(boilerItem));
        var boiler = (BoilerMachineBlockEntity) helper.getBlockEntity(boilerPos);
        Direction steamFace = boiler.orientation.outputDirection;
        BlockPos turbinePos = boilerPos.relative(steamFace, 2);
        helper.setBlock(turbinePos, BuiltInRegistries.BLOCK.get(MI.id("lv_steam_turbine")));
        var turbine = (GeneratorMachineBlockEntity) helper.getBlockEntity(turbinePos);
        Direction euFace = turbine.orientation.outputDirection;
        BlockPos maceratorPos = turbinePos.relative(euFace, 2);
        helper.setBlock(maceratorPos, BuiltInRegistries.BLOCK.get(MI.id("electric_macerator")));
        var macerator = (ElectricCraftingMachineBlockEntity) helper.getBlockEntity(maceratorPos);

        // Use the game item to place the pipe, then use it on both machine faces to add native endpoints.
        usePipeItem(helper, boilerPos, steamFace, miItem("fluid_pipe"));
        usePipeItem(helper, boilerPos, steamFace, miItem("fluid_pipe"));
        usePipeItem(helper, turbinePos, steamFace.getOpposite(), miItem("fluid_pipe"));
        usePipeItem(helper, turbinePos, euFace, miItem("tin_cable"));
        var pipe = BuiltInRegistries.BLOCK.get(MI.id("pipe"));
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(boilerPos.relative(steamFace))).is(pipe)
                        && helper.getLevel().getBlockState(helper.absolutePos(turbinePos.relative(euFace))).is(pipe),
                "Both native fluid pipe and tin cable must be physically present");

        // Control: a second, separate boiler has water but never receives a fuel item.
        BlockPos waterControlPos = new BlockPos(10, 2, 8);
        helper.setBlock(waterControlPos, Block.byItem(boilerItem));
        var waterControl = (BoilerMachineBlockEntity) helper.getBlockEntity(waterControlPos);
        fillWater(helper, waterControlPos);
        insert(helper, boiler.getInventory(), new ItemStack(Items.COAL));
        insert(helper, macerator.getInventory(), new ItemStack(Items.COAL, 2));
        var steam = MIFluids.STEAM.asFluid();
        Item coalDust = miItem("coal_dust");

        helper.startSequence()
                .thenExecuteAfter(300, () -> {
                    helper.assertTrue(countItem(boiler.getInventory(), Items.COAL) == 0,
                            "Dry boiler did not consume its coal");
                    helper.assertTrue(countFluid(boiler.getInventory(), steam) == 0
                                    && countFluid(turbine.getInventory(), steam) == 0
                                    && macerator.getEnergyComponent().getEu() == 0
                                    && countItem(macerator.getInventory(), coalDust) == 0,
                            "The dry coal boiler powered a load without water");
                    helper.assertTrue(countFluid(waterControl.getInventory(), Fluids.WATER) == 1000
                                    && countFluid(waterControl.getInventory(), steam) == 0,
                            "Cold water-only control produced steam without fuel");
                    fillWater(helper, boilerPos);
                })
                .thenWaitUntil(() -> helper.assertTrue(countFluid(boiler.getInventory(), steam) >= 20,
                        "Coal and water have not produced steam inside the connected boiler"))
                .thenExecute(() -> {
                    helper.assertTrue(countFluid(turbine.getInventory(), steam) == 0
                                    && macerator.getEnergyComponent().getEu() == 0
                                    && countItem(macerator.getInventory(), coalDust) == 0,
                            "Steam reached the load before the boiler-side pipe endpoint could extract");
                    // Cycle the native fluid connection in the same API the MI wrench uses:
                    // Insert -> Insert + Extract -> Extract. The turbine side stays Insert.
                    var pipeEntity = (PipeBlockEntity) helper.getBlockEntity(boilerPos.relative(steamFace));
                    var fluidType = PipeNetworkType.get(MI.id("fluid_pipe"));
                    pipeEntity.removeConnection(fluidType, steamFace.getOpposite());
                    pipeEntity.removeConnection(fluidType, steamFace.getOpposite());
                })
                .thenWaitUntil(() -> helper.assertTrue(countItem(macerator.getInventory(), coalDust) == 1,
                        "Steam from coal and water has not powered the LV coal macerator"))
                .thenExecute(() -> MIB.LOGGER.info("Coal-water bootstrap: first coal dust at GameTest tick {}", helper.getTick()))
                .thenWaitUntil(() -> helper.assertTrue(countItem(macerator.getInventory(), coalDust) == 2,
                        "Coal-water boiler did not continue powering the second maceration cycle"))
                .thenExecute(() -> {
                    helper.assertTrue(countFluid(boiler.getInventory(), Fluids.WATER) < 1000,
                            "Main boiler produced steam without consuming water");
                    helper.assertTrue(countFluid(waterControl.getInventory(), Fluids.WATER) == 1000,
                            "Separate cold boiler consumed water without fuel");
                    MIB.LOGGER.info("Coal-water bootstrap: second coal dust at GameTest tick {}, {} mB water drawn from the boiler input",
                            helper.getTick(), 1000 - countFluid(boiler.getInventory(), Fluids.WATER));
                })
                .thenSucceed();
    }

    private static void usePipeItem(GameTestHelper helper, BlockPos source, Direction face, Item item) {
        var level = helper.getLevel();
        var fakePlayer = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = fakePlayer.getItemInHand(InteractionHand.MAIN_HAND);
        try {
            fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            BlockPos pos = helper.absolutePos(source);
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
            var context = new UseOnContext(fakePlayer, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(fakePlayer.getMainHandItem().useOn(context).consumesAction(),
                    "Could not place or connect " + item + " at " + source + " facing " + face);
        } finally {
            fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, previous);
        }
    }

    private static Item craft(GameTestHelper helper, ResourceLocation id, Item... cells) {
        var level = helper.getLevel();
        var input = CraftingInput.of(3, 3, Arrays.stream(cells).map(Item::getDefaultInstance).toList());
        if (!(level.getRecipeManager().byKey(id).orElseThrow().value() instanceof CraftingRecipe recipe)
                || !recipe.matches(input, level)) {
            throw new AssertionError("Crafting grid did not match " + id);
        }
        return recipe.assemble(input, level.registryAccess()).getItem();
    }

    private static void fillWater(GameTestHelper helper, BlockPos relative) {
        var capability = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(relative), Direction.WEST);
        helper.assertTrue(capability != null
                        && capability.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE) == 1000,
                "Boiler fluid port did not accept one bucket of water");
    }

    private static void insert(GameTestHelper helper, MIInventory inv, ItemStack stack) {
        helper.assertTrue(inv.itemStorage.itemHandler.insertItem(0, stack, false).isEmpty(),
                "Could not insert " + stack + " into native MI inventory");
    }

    private static long countItem(MIInventory inv, Item item) {
        return inv.getItemStacks().stream().filter(s -> s.getResource().getItem() == item)
                .mapToLong(s -> s.getAmount()).sum();
    }

    private static long countFluid(MIInventory inv, Fluid fluid) {
        return inv.getFluidStacks().stream().filter(s -> s.getResource().getFluid() == fluid)
                .mapToLong(s -> s.getAmount()).sum();
    }

    private static Item miItem(String name) {
        return BuiltInRegistries.ITEM.get(MI.id(name));
    }
}
