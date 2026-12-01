package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.inventory.MIInventory;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.material.MIBMaterials;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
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
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Fully formed MV processing machines produce the new inputs to the first HV hull. */
@GameTestHolder(MIB.ID)
public final class MIBMvFabricationGameTests {
    private MIBMvFabricationGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateMvFabrication() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_mv_components_to_first_hv_hull",
                MIB.id("empty_large").toString(), Rotation.NONE, 850, 0, true, false, 1, 1, false,
                MIBMvFabricationGameTests::verifyMvFabrication));
    }

    private static void verifyMvFabrication(GameTestHelper helper) {
        var grinder = build(helper, new BlockPos(3, 3, 2), "large_industrial_macerator",
                "grinding_tier", "macerator/ultrafine_industrial_slurry_dust", false);
        var press = build(helper, new BlockPos(10, 3, 2), "large_industrial_compressor",
                "pressure_tier", "compressor/high_density_alloy_billet", false);
        var assembler = build(helper, new BlockPos(3, 3, 9), "large_industrial_assembler",
                "assembly_precision", "assembler/precision_servo_assembly", true);

        Item slurry = MIBMaterials.ULTRAFINE_INDUSTRIAL_SLURRY_DUST.get();
        Item billet = MIBMaterials.HIGH_DENSITY_ALLOY_BILLET.get();
        Item servo = MIBMaterials.PRECISION_SERVO_ASSEMBLY.get();
        insert(helper, grinder.inputs(), 0, miItem("steel_dust"), 2);
        insert(helper, grinder.inputs(), 1, miItem("aluminum_dust"), 2);
        insert(helper, press.inputs(), 1, miItem("stainless_steel_dust"), 2);
        insert(helper, assembler.inputs(), 0, miItem("advanced_motor"), 2);
        insert(helper, assembler.inputs(), 1, miItem("electronic_circuit"), 1);
        insert(helper, assembler.inputs(), 2, miItem("aluminum_plate"), 2);

        var lubricant = new FluidStack(MIFluids.LUBRICANT.asFluid(), 100);
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    assertReady(helper, grinder);
                    assertReady(helper, press);
                    assertReady(helper, assembler);
                    helper.assertTrue(count(grinder.outputs(), slurry) == 0, "Dry turbine cannot produce slurry");
                    fillSteam(helper, grinder);
                    fillSteam(helper, press);
                    fillSteam(helper, assembler);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(grinder.outputs(), slurry) == 4,
                        "MV macerator did not produce exactly four slurry dust"))
                .thenExecute(() -> {
                    helper.assertTrue(count(press.outputs(), billet) == 0, "Press produced billet without transferred slurry");
                    helper.assertTrue(count(assembler.outputs(), servo) == 0,
                            "Assembler produced servo with no lubricant");
                    var actualSlurry = take(grinder.outputs(), slurry, 4);
                    helper.assertTrue(actualSlurry.getCount() == 4
                                    && press.inputs().itemStorage.itemHandler.insertItem(0, actualSlurry, false).isEmpty(),
                            "Could not transfer all four actual slurry dust");
                    helper.assertTrue(assembler.fluids().fluidStorage.fluidHandler.fill(lubricant, FluidAction.EXECUTE) == 100,
                            "Assembly lubricant hatch did not accept exactly 100 mB");
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(count(press.outputs(), billet) == 2, "MV hydraulic press did not produce exactly two billets");
                    helper.assertTrue(count(assembler.outputs(), servo) == 2, "MV assembler did not produce exactly two servos");
                })
                .thenExecute(() -> {
                    helper.assertTrue(assembler.fluids().fluidStorage.fluidHandler.drain(lubricant, FluidAction.SIMULATE).isEmpty(),
                            "One servo batch should consume exactly the supplied 100 mB lubricant");
                    craftHvHull(helper, take(assembler.outputs(), servo, 1), take(assembler.outputs(), servo, 1),
                            take(press.outputs(), billet, 1));
                    helper.assertTrue(count(press.outputs(), billet) == 1, "First HV hull should leave one alloy billet");
                    MIB.LOGGER.info("First HV hull from 4 slurry, 2 billets, and 2 servos produced by real steam-powered MV machines at GameTest tick {}",
                            helper.getTick());
                })
                .thenSucceed();
    }

    private static Machine build(GameTestHelper helper, BlockPos origin, String controllerName, String property,
                                 String recipeName, boolean fluidInput) {
        ResourceLocation id = MIB.id(controllerName);
        var variant = UnifiedStructureRegistry.get(id).defaultVariant();
        var ctrl = MIBOverhaulPhase3GameTests.buildVariantInWorld(helper, origin, id, variant, TechTier.MV, TechTier.MV,
                null, null);
        BlockPos power = pos(origin, -1, -1, 4);
        BlockPos input = pos(origin, -1, -1, 0);
        BlockPos output = pos(origin, 1, -1, 0);
        helper.setBlock(power, MultiblockHatches.MV_ENERGY.input().asBlock());
        helper.setBlock(input, MultiblockHatches.ADVANCED_ITEM.input().asBlock());
        helper.setBlock(output, MultiblockHatches.ADVANCED_ITEM.output().asBlock());
        MIInventory fluidInventory = MIInventory.EMPTY;
        if (fluidInput) {
            BlockPos fluid = pos(origin, 2, -1, 2);
            helper.setBlock(fluid, MultiblockHatches.ADVANCED_FLUID.input().asBlock());
            fluidInventory = ((FluidHatch) helper.getBlockEntity(fluid)).getInventory();
        }
        ctrl.unlink();
        ctrl.tick();
        ctrl.getUserConfig().setMaxParallelLimit(1);
        // The normal recipe lock isolates these progression recipes from any unrelated MI recipes.
        ctrl.getUserConfig().setLockedRecipeId(MIB.id(recipeName));
        return new Machine(ctrl, property, wireTurbine(helper, power),
                ((ItemHatch) helper.getBlockEntity(input)).getInventory(),
                ((ItemHatch) helper.getBlockEntity(output)).getInventory(), fluidInventory);
    }

    private static void assertReady(GameTestHelper helper, Machine machine) {
        var caps = machine.controller().getStructureCapabilities();
        helper.assertTrue(machine.controller().isShapeValid() && caps.valid() && caps.machineTier() == TechTier.MV
                        && caps.getPropertyLevel(machine.property()) == 1 && caps.singleRecipeMaxEu() >= 64,
                "Expected formed MV multiblock with " + machine.property() + "=1 and at least 64 EU/t recipe capacity: " + caps);
    }

    private static BlockPos pos(BlockPos origin, int x, int y, int z) {
        return StructureVariant.toWorldPos(origin, Direction.NORTH, new BlockPos(x, y, z));
    }

    private static GeneratorMachineBlockEntity wireTurbine(GameTestHelper helper, BlockPos target) {
        BlockPos source = target.south(2);
        helper.setBlock(source, BuiltInRegistries.BLOCK.get(MI.id("mv_steam_turbine")));
        var turbine = (GeneratorMachineBlockEntity) helper.getBlockEntity(source);
        Direction side = turbine.orientation.outputDirection;
        helper.assertTrue(source.relative(side, 2).equals(target), "MV turbine output does not face the energy hatch");
        var fake = FakePlayerFactory.getMinecraft(helper.getLevel());
        ItemStack previous = fake.getMainHandItem();
        try {
            fake.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(miItem("electrum_cable")));
            BlockPos worldPos = helper.absolutePos(source);
            var hit = new BlockHitResult(Vec3.atCenterOf(worldPos), side, worldPos, false);
            helper.assertTrue(fake.getMainHandItem().useOn(new UseOnContext(fake, InteractionHand.MAIN_HAND, hit)).consumesAction(),
                    "Could not place the native electrum cable");
        } finally {
            fake.setItemInHand(InteractionHand.MAIN_HAND, previous);
        }
        return turbine;
    }

    private static void fillSteam(GameTestHelper helper, Machine machine) {
        int amount = 16_000;
        helper.assertTrue(machine.turbine().getInventory().fluidStorage.fluidHandler
                        .fill(new FluidStack(MIFluids.STEAM.asFluid(), amount), FluidAction.EXECUTE) == amount,
                "MV turbine did not accept supplied steam");
    }

    private static void craftHvHull(GameTestHelper helper, ItemStack servoA, ItemStack servoB, ItemStack billet) {
        ResourceLocation id = MI.id("electric_age/hull/turbo_machine_hull_asbl");
        var level = helper.getLevel();
        var input = CraftingInput.of(3, 3, List.of(
                servoA, new ItemStack(miItem("digital_circuit")), servoB,
                new ItemStack(miItem("sodium_battery")), new ItemStack(miItem("turbo_machine_casing")), new ItemStack(miItem("sodium_battery")),
                billet, new ItemStack(miItem("aluminum_cable")), new ItemStack(miItem("aluminum_cable"))));
        var loaded = level.getRecipeManager().byKey(id).orElseThrow().value();
        helper.assertTrue(loaded instanceof CraftingRecipe && ((CraftingRecipe) loaded).matches(input, level),
                "Loaded first HV hull recipe rejected the actual MV components");
        helper.assertTrue(((CraftingRecipe) loaded).assemble(input, level.registryAccess()).is(miItem("turbo_machine_hull")),
                "Loaded shaped recipe produced the wrong hull");
    }

    private static void insert(GameTestHelper helper, MIInventory inventory, int slot, Item item, int amount) {
        helper.assertTrue(inventory.itemStorage.itemHandler.insertItem(slot, new ItemStack(item, amount), false).isEmpty(),
                "Unable to insert test input: " + item);
    }

    private static ItemStack take(MIInventory inventory, Item item, int amount) {
        var handler = inventory.itemStorage.itemHandler;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (handler.getStackInSlot(slot).is(item)) return handler.extractItem(slot, amount, false);
        }
        return ItemStack.EMPTY;
    }

    private static long count(MIInventory inventory, Item item) {
        return inventory.getItemStacks().stream().filter(stack -> stack.getResource().getItem() == item)
                .mapToLong(stack -> stack.getAmount()).sum();
    }

    private static Item miItem(String name) {
        return BuiltInRegistries.ITEM.get(MI.id(name));
    }

    private record Machine(BeyondMultiblockBlockEntity controller, String property, GeneratorMachineBlockEntity turbine,
                           MIInventory inputs, MIInventory outputs, MIInventory fluids) {}
}
