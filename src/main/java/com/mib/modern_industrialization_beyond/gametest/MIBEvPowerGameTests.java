package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.TransformerMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** A 512 EU/t lithography recipe needs an EV connection, not a new generator. */
@GameTestHolder(MIB.ID)
public final class MIBEvPowerGameTests {
    private MIBEvPowerGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateEvPower() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_ev_lithography_feedstocks",
                MIB.id("empty_large").toString(), Rotation.NONE, 660, 0, true, false, 1, 1, false,
                MIBEvPowerGameTests::verifyEvLithography));
    }

    private static void verifyEvLithography(GameTestHelper helper) {
        var aluminum = miItem("aluminum_cable");
        var rubber = miItem("rubber_sheet");
        var wire = miItem("annealed_copper_wire");
        var annealed = craft(helper, MI.id("materials/annealed_copper/craft/cable"), miItem("annealed_copper_cable"),
                rubber, rubber, rubber, wire, wire, wire, rubber, rubber, rubber);
        var transformerItem = craft(helper, MI.id("electric_age/transformer/hv_ev/up_asbl"), miItem("hv_ev_transformer"),
                Items.AIR, annealed.getItem(), Items.AIR, aluminum, miItem("turbo_machine_hull"), aluminum,
                aluminum, Items.AIR, aluminum);
        helper.assertTrue(annealed.getCount() >= 2, "The annealed cable craft must leave cable to lay");

        BlockPos origin = new BlockPos(7, 3, 2);
        var id = MIBMachines.LARGE_DISTILLATION_TOWER.block().getId();
        var variant = UnifiedStructureRegistry.get(id).getVariant("v2_h7");
        var tower = MIBOverhaulPhase3GameTests.buildVariantInWorld(helper, origin, id, variant,
                TechTier.EV, TechTier.EV, null, null);
        BlockPos in = at(origin, -1, -1, 0);
        BlockPos out1 = at(origin, 1, -1, 0);
        BlockPos out2 = at(origin, 1, -1, 4);
        BlockPos power = at(origin, 0, -1, 4);
        helper.setBlock(in, MultiblockHatches.HIGHLY_ADVANCED_FLUID.input().asBlock());
        helper.setBlock(out1, MultiblockHatches.HIGHLY_ADVANCED_FLUID.output().asBlock());
        helper.setBlock(out2, MultiblockHatches.HIGHLY_ADVANCED_FLUID.output().asBlock());
        helper.setBlock(power, MultiblockHatches.EV_ENERGY.input().asBlock());
        tower.unlink();
        tower.tick();
        helper.assertTrue(tower.isShapeValid() && tower.getStructureCapabilities().getPropertyLevel("tower_height") == 2,
                "Expected seven-block Distillation Tower with tower_height=2");

        var recipeId = MIB.id("distillation_tower/high_purity_lithography_cracking");
        var level = helper.getLevel();
        var loaded = level.getRecipeManager().byKey(recipeId).orElseThrow().value();
        helper.assertTrue(loaded instanceof MachineRecipe recipe && recipe.eu == 512 && recipe.duration == 240,
                "Expected loaded 512 EU/t 240-tick lithography feedstock recipe");
        tower.getUserConfig().setLockedRecipeId(recipeId);
        tower.getUserConfig().setMaxParallelLimit(1);
        tower.getUserConfig().setPowerCapEuPerTick(512);

        var evHatch = (EnergyHatch) helper.getBlockEntity(power);
        var endpoint = level.getCapability(EnergyApi.SIDED, helper.absolutePos(power), Direction.SOUTH);
        helper.assertTrue(endpoint != null && endpoint.canConnect(CableTier.EV) && !endpoint.canConnect(CableTier.HV),
                "Expected native EV hatch to accept EV and reject HV");
        var crude = MIFluids.CRUDE_OIL.asFluid();
        var input = ((FluidHatch) helper.getBlockEntity(in)).getInventory().fluidStorage.fluidHandler;
        helper.assertTrue(input.fill(new FluidStack(crude, 2_000), FluidAction.EXECUTE) == 2_000,
                "Tower input did not accept prepared crude oil");

        var transformerPos = power.south(2);
        var turbinePos = transformerPos.south(2);
        helper.setBlock(turbinePos, Block.byItem(miItem("hv_steam_turbine")));
        var turbine = (GeneratorMachineBlockEntity) helper.getBlockEntity(turbinePos);
        helper.setBlock(transformerPos, Block.byItem(transformerItem.getItem()));
        var transformer = (TransformerMachineBlockEntity) helper.getBlockEntity(transformerPos);
        helper.assertTrue(turbine.orientation.outputDirection == Direction.NORTH
                        && transformer.orientation.outputDirection == Direction.NORTH,
                "HV turbine and step-up transformer outputs must face the tower");
        usePipeItem(helper, turbinePos, Direction.NORTH, aluminum.getDefaultInstance());
        usePipeItem(helper, transformerPos, Direction.NORTH, aluminum.getDefaultInstance());

        var outputs = List.of(((FluidHatch) helper.getBlockEntity(out1)).getInventory().fluidStorage.fluidHandler,
                ((FluidHatch) helper.getBlockEntity(out2)).getInventory().fluidStorage.fluidHandler);
        var photoresist = MIBFluids.PHOTORESIST_FLUID.source().get();
        var precursor = MIBFluids.CARBON_VAPOR_PRECURSOR.source().get();
        Runnable noPowerOrOutput = () -> helper.assertTrue(evHatch.getEnergyComponent().getEu() == 0
                        && outputs.stream().allMatch(h -> h.drain(new FluidStack(photoresist, 1_000), FluidAction.SIMULATE).isEmpty()
                                && h.drain(new FluidStack(precursor, 1_000), FluidAction.SIMULATE).isEmpty()),
                "EV hatch or tower ran dry or with the wrong cable");
        var steam = turbine.getInventory().fluidStorage.fluidHandler;
        var steamFluid = MIFluids.STEAM.asFluid();

        var engine = tower.getProcessingEngine();
        var metrics = new PowerMetrics();
        helper.onEachTick(() -> {
            long draw = engine.getLastTickTotalPower();
            if (draw > 0) {
                metrics.paidTicks++;
                metrics.energy += draw;
                metrics.maximumDraw = Math.max(metrics.maximumDraw, draw);
            }
        });

        helper.startSequence()
                .thenExecuteAfter(15, () -> {
                    noPowerOrOutput.run();
                    helper.assertTrue(transformer.getEnergyComponent().getEu() == 0, "Dry transformer gained EU");
                    helper.assertTrue(steam.fill(new FluidStack(steamFluid, 64_000), FluidAction.EXECUTE) == 64_000,
                            "HV turbine did not accept its initial steam fixture");
                })
                .thenExecuteAfter(20, () -> {
                    noPowerOrOutput.run();
                    helper.assertTrue(transformer.getEnergyComponent().getEu() > 0,
                            "Correct HV cable did not deliver live turbine power to transformer");
                    helper.setBlock(transformerPos.north(), Blocks.AIR);
                    usePipeItem(helper, transformerPos, Direction.NORTH, annealed);
                })
                .thenExecuteAfter(125, () -> helper.assertTrue(
                        steam.fill(new FluidStack(steamFluid, 64_000), FluidAction.EXECUTE) >= 64_000 - 512,
                        "HV turbine did not consume almost a full tank by its first refill"))
                .thenExecuteAfter(110, () -> steam.fill(new FluidStack(steamFluid, 64_000), FluidAction.EXECUTE))
                .thenWaitUntil(() -> helper.assertTrue(outputs.stream().mapToInt(
                                h -> h.drain(new FluidStack(photoresist, 1_000), FluidAction.SIMULATE).getAmount()).sum() == 500
                                && outputs.stream().mapToInt(
                                        h -> h.drain(new FluidStack(precursor, 1_000), FluidAction.SIMULATE).getAmount()).sum() == 500,
                        "EV tower did not split crude oil into 500 mB each of photoresist and carbon precursor"))
                .thenIdle(1)
                .thenExecute(() -> {
                    MIB.LOGGER.info("EV tower: both feedstocks at t{}, {} paid ticks, {} EU total, {} EU/t peak",
                            helper.getTick(), metrics.paidTicks, metrics.energy, metrics.maximumDraw);
                    helper.assertTrue(metrics.maximumDraw == 512 && metrics.paidTicks == 240 && metrics.energy == 122_880,
                            "EV process must pay all 240 recipe ticks at 512 EU/t on the actual cable path");
                })
                .thenSucceed();
    }

    private static final class PowerMetrics {
        private int paidTicks;
        private long energy;
        private long maximumDraw;
    }

    private static BlockPos at(BlockPos origin, int x, int y, int z) {
        return StructureVariant.toWorldPos(origin, Direction.NORTH, new BlockPos(x, y, z));
    }

    private static void usePipeItem(GameTestHelper helper, BlockPos source, Direction face, ItemStack stack) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = player.getItemInHand(InteractionHand.MAIN_HAND);
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack.copyWithCount(1));
            BlockPos pos = helper.absolutePos(source);
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
            var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(player.getMainHandItem().useOn(context).consumesAction(),
                    "Pipe or cable did not place/connect: " + stack);
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
        }
    }

    private static ItemStack craft(GameTestHelper helper, ResourceLocation id, Item expected, Item... cells) {
        var level = helper.getLevel();
        var input = CraftingInput.of(3, 3, Arrays.stream(cells).map(Item::getDefaultInstance).toList());
        if (!(level.getRecipeManager().byKey(id).orElseThrow().value() instanceof CraftingRecipe recipe)
                || !recipe.matches(input, level)) {
            throw new AssertionError("Crafting grid did not match " + id);
        }
        ItemStack output = recipe.assemble(input, level.registryAccess());
        helper.assertTrue(output.is(expected), "Unexpected crafting output for " + id + ": " + output);
        return output;
    }

    private static Item miItem(String path) {
        return BuiltInRegistries.ITEM.get(MI.id(path));
    }
}
