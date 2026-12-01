package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.inventory.MIInventory;
import aztech.modern_industrialization.machines.blockentities.ElectricCraftingMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
import aztech.modern_industrialization.machines.blockentities.multiblocks.AbstractElectricCraftingMultiblockBlockEntity;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.multiblocks.ShapeMatcher;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.material.MIBOres;
import com.mib.modern_industrialization_beyond.smallmachine.SmallElectricMineralMachineBlockEntity;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** First stainless ingot with real MV roasting and a wired native MI alloy line; no injected EU. */
@GameTestHolder(MIB.ID)
public final class MIBStainlessBootstrapGameTests {
    private MIBStainlessBootstrapGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateFirstStainless() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_first_stainless_ingot",
                MIB.id("empty_large").toString(), Rotation.NONE, 1250, 0, true, false, 1, 1, false,
                MIBStainlessBootstrapGameTests::verifyFirstStainless));
    }

    private static void verifyFirstStainless(GameTestHelper helper) {
        // Fixtures: installed machines, steam, washed chromite, and the three other base dusts.
        // Chromium dust, blended stainless, hot ingot, and finished ingot must come from this run.
        BlockPos roastPos = new BlockPos(2, 2, 5);
        helper.setBlock(roastPos, block(MIB.id("small_roaster")));
        var roaster = (SmallElectricMineralMachineBlockEntity) helper.getBlockEntity(roastPos);
        var mvTurbine = wireSteamTurbine(helper, roastPos, "mv_steam_turbine", "electrum_cable");

        BlockPos mixerPos = new BlockPos(5, 2, 5);
        helper.setBlock(mixerPos, block(MI.id("electric_mixer")));
        var mixer = (ElectricCraftingMachineBlockEntity) helper.getBlockEntity(mixerPos);
        var mixingTurbine = wireSteamTurbine(helper, mixerPos, "lv_steam_turbine", "tin_cable");
        var furnace = placeChamber(helper, new BlockPos(9, 3, 4), true);
        var freezer = placeChamber(helper, new BlockPos(14, 3, 4), false);

        Item chromium = miItem("chromium_dust");
        Item blend = miItem("stainless_steel_dust");
        Item hot = miItem("stainless_steel_hot_ingot");
        Item ingot = miItem("stainless_steel_ingot");
        insert(helper, roaster.getInventory(), 0, new ItemStack(MIBOres.WASHED_CHROMITE_DUST.get(), 2));
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    helper.assertTrue(furnace.controller().isShapeValid() && freezer.controller().isShapeValid(),
                            "Native LV cupronickel furnace or vacuum freezer failed to form");
                    helper.assertTrue(roaster.getEnergyComponent().getEu() == 0 && roaster.getCompletedCycles() == 0,
                            "The MV roaster ran without turbine steam");
                    fillSteam(helper, mvTurbine, 8000);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(roaster.getInventory(), chromium) == 2,
                        "Actual MV roasting did not yield two chromium dust"))
                .thenExecute(() -> {
                    MIB.LOGGER.info("First stainless: MV roaster delivered chromium at GameTest tick {}", helper.getTick());
                    insert(helper, mixer.getInventory(), 0, new ItemStack(miItem("iron_dust"), 6));
                    insert(helper, mixer.getInventory(), 1, take(roaster.getInventory(), chromium, 1));
                    insert(helper, mixer.getInventory(), 2, new ItemStack(miItem("nickel_dust")));
                    insert(helper, mixer.getInventory(), 3, new ItemStack(miItem("manganese_dust")));
                    fillSteam(helper, mixingTurbine, 1000);
                })
                .thenWaitUntil(() -> helper.assertTrue(mixer.getCrafterComponent().matchesMultipleRecipes(),
                        "Native LV mixer did not report its Invar/stainless input overlap"))
                .thenExecute(() -> {
                    // Match the native recipe viewer's slot-lock action; no input or energy is granted here.
                    var player = FakePlayerFactory.getMinecraft(helper.getLevel());
                    mixer.getCrafterComponent().lockRecipe(MI.id("alloy/mixer/stainless_steel/dust"), player.getInventory());
                })
                .thenWaitUntil(() -> helper.assertTrue(count(mixer.getInventory(), blend) == 9,
                        "Native LV mixer did not yield nine stainless steel dust"))
                .thenExecute(() -> {
                    MIB.LOGGER.info("First stainless: LV mixer delivered alloy dust at GameTest tick {}", helper.getTick());
                    insert(helper, furnace.input(), 0, take(mixer.getInventory(), blend, 1));
                    fillSteam(helper, furnace.turbine(), 14_000);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(furnace.output(), hot) == 1,
                        "Native LV cupronickel furnace did not yield the first hot stainless ingot"))
                .thenExecute(() -> {
                    MIB.LOGGER.info("First stainless: LV furnace delivered hot ingot at GameTest tick {}", helper.getTick());
                    insert(helper, freezer.input(), 0, take(furnace.output(), hot, 1));
                    fillSteam(helper, freezer.turbine(), 10_000);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(freezer.output(), ingot) == 1,
                        "Native LV vacuum freezer did not yield the first stainless ingot"))
                .thenExecute(() -> MIB.LOGGER.info("First stainless: LV vacuum freezer delivered the ingot at GameTest tick {}",
                        helper.getTick()))
                .thenSucceed();
    }

    private static Chamber placeChamber(GameTestHelper helper, BlockPos origin, boolean furnace) {
        helper.setBlock(origin, block(MI.id(furnace ? "electric_blast_furnace" : "vacuum_freezer")));
        var controller = (AbstractElectricCraftingMultiblockBlockEntity) helper.getBlockEntity(origin);
        Direction facing = controller.orientation.facingDirection;
        Block casing = block(MI.id(furnace ? "heatproof_machine_casing" : "frostproof_machine_casing"));
        Block coil = block(MI.id("cupronickel_coil"));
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
        helper.setBlock(power, MultiblockHatches.LV_ENERGY.input().asBlock());
        helper.setBlock(input, MultiblockHatches.BRONZE_ITEM.input().asBlock());
        helper.setBlock(output, MultiblockHatches.BRONZE_ITEM.output().asBlock());
        var turbine = wireSteamTurbine(helper, power, "lv_steam_turbine", "tin_cable");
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
            fakePlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(miItem(cableItem)));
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

    private static void fillSteam(GameTestHelper helper, GeneratorMachineBlockEntity turbine, int amount) {
        var steam = new FluidStack(MIFluids.STEAM.asFluid(), amount);
        helper.assertTrue(turbine.getInventory().fluidStorage.fluidHandler.fill(steam, FluidAction.EXECUTE) == amount,
                "Native steam turbine tank did not accept its steam supply");
    }

    private static void insert(GameTestHelper helper, MIInventory inventory, int slot, ItemStack input) {
        helper.assertTrue(!input.isEmpty() && inventory.itemStorage.itemHandler.insertItem(slot, input, false).isEmpty(),
                "Could not insert alloy chain input " + input + " into slot " + slot);
    }

    private static long count(MIInventory inventory, Item item) {
        return inventory.getItemStacks().stream().filter(s -> s.getResource().getItem() == item)
                .mapToLong(s -> s.getAmount()).sum();
    }

    private static ItemStack take(MIInventory inventory, Item item, int amount) {
        var handler = inventory.itemStorage.itemHandler;
        int extracted = 0;
        for (int slot = 0; slot < handler.getSlots() && extracted < amount; slot++) {
            if (handler.getStackInSlot(slot).is(item)) {
                extracted += handler.extractItem(slot, amount - extracted, false).getCount();
            }
        }
        return new ItemStack(item, extracted);
    }

    private static Item miItem(String path) {
        return BuiltInRegistries.ITEM.get(MI.id(path));
    }

    private static Block block(ResourceLocation id) {
        return BuiltInRegistries.BLOCK.get(id);
    }

    private record Chamber(AbstractElectricCraftingMultiblockBlockEntity controller, GeneratorMachineBlockEntity turbine,
                           MIInventory input, MIInventory output) {}
}
