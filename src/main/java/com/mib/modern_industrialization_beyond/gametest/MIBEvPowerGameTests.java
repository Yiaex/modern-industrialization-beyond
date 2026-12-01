package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.TransformerMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.multiblocks.GeneratorMultiblockBlockEntity;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Distinguishes an EV connection fed by HV from generation on a native EV circuit. */
@GameTestHolder(MIB.ID)
public final class MIBEvPowerGameTests {
    private MIBEvPowerGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateEvPower() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_ev_lithography_feedstocks",
                MIB.id("empty_large").toString(), Rotation.NONE, 660, 0, true, false, 1, 1, false,
                MIBEvPowerGameTests::verifyEvLithography),
                new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_native_ev_parallel_load",
                        MIB.id("empty_large").toString(), Rotation.NONE, 500, 0, true, false, 1, 1, false,
                        MIBEvPowerGameTests::verifyNativeEvLoad));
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

        var load = buildEvLoad(helper, new BlockPos(7, 3, 2));
        BlockPos power = load.power();
        var evHatch = load.hatch();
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

        Runnable noPowerOrOutput = () -> helper.assertTrue(evHatch.getEnergyComponent().getEu() == 0
                        && load.photoresist() == 0 && load.precursor() == 0,
                "EV hatch or tower ran dry or with the wrong cable");
        var steam = turbine.getInventory().fluidStorage.fluidHandler;
        var steamFluid = MIFluids.STEAM.asFluid();
        var metrics = new PowerMetrics();
        helper.onEachTick(() -> metrics.sample(load.tower().getProcessingEngine().getLastTickTotalPower()));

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
                .thenWaitUntil(() -> helper.assertTrue(load.complete(),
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

    private static void verifyNativeEvLoad(GameTestHelper helper) {
        Item pump = miItem("advanced_pump");
        Item motor = miItem("advanced_motor");
        Item gears = miItem("titanium_gear");
        var controller = craft(helper, MI.id("electric_age/machine/large_diesel_generator_asbl"),
                miItem("large_diesel_generator"), pump, miItem("processing_unit"), pump,
                gears, miItem("highly_advanced_machine_hull"), gears, motor, miItem("hv_diesel_generator"), motor);

        BlockPos origin = new BlockPos(8, 2, 2);
        BlockPos fuelPos = origin.west().south();
        BlockPos outputPos = origin.south(3);
        helper.setBlock(origin, Block.byItem(controller.getItem()));
        var generator = (GeneratorMultiblockBlockEntity) helper.getBlockEntity(origin);
        var registry = BuiltInRegistries.BLOCK;
        Block solid = registry.get(MI.id("solid_titanium_machine_casing"));
        Block pipe = registry.get(MI.id("titanium_machine_casing_pipe"));
        for (int z = 0; z < 4; z++) {
            for (int y = -1; y <= 1; y++) {
                for (int x = -1; x <= 1; x++) {
                    if (z == 0 && x == 0 && y == 0) continue;
                    helper.setBlock(at(origin, x, y, z),
                            z == 0 || (z < 3 && x == 0 && y == 0) ? pipe : solid);
                }
            }
        }
        helper.setBlock(fuelPos, MultiblockHatches.HIGHLY_ADVANCED_FLUID.input().asBlock());
        helper.setBlock(outputPos, MultiblockHatches.EV_ENERGY.output().asBlock());
        generator.tick();
        helper.assertTrue(generator.isShapeValid(), "Native large diesel generator did not form");
        var out = ((EnergyHatch) helper.getBlockEntity(outputPos)).getEnergyComponent();
        faceOutputHatchSouth(helper, outputPos);
        var fuel = (FluidHatch) helper.getBlockEntity(fuelPos);
        var fuelTank = fuel.getInventory().fluidStorage.fluidHandler;
        var creosote = MIFluids.CREOSOTE.asFluid();

        var left = buildEvLoad(helper, new BlockPos(5, 3, 7));
        var right = buildEvLoad(helper, new BlockPos(11, 3, 7));
        var cable = miItem("annealed_copper_cable").getDefaultInstance();
        // One physical T junction, no transformer or second source. The two rear ports
        // sit on the north side of the east-west branch.
        for (BlockPos p = outputPos; p.getZ() <= 11; p = p.south()) {
            usePipeItem(helper, p, Direction.SOUTH, cable);
        }
        BlockPos junction = new BlockPos(8, 2, 12);
        for (Direction side : List.of(Direction.WEST, Direction.EAST)) {
            for (int i = 0; i < 3; i++) usePipeItem(helper, junction.relative(side, i), side, cable);
        }
        for (var load : List.of(left, right)) usePipeItem(helper, load.power(), Direction.SOUTH, cable);

        var leftMetrics = new PowerMetrics();
        var rightMetrics = new PowerMetrics();
        int[] simultaneousTicks = { 0 };
        helper.onEachTick(() -> {
            long l = left.tower().getProcessingEngine().getLastTickTotalPower();
            long r = right.tower().getProcessingEngine().getLastTickTotalPower();
            leftMetrics.sample(l);
            rightMetrics.sample(r);
            if (l == 512 && r == 512) simultaneousTicks[0]++;
        });

        // The budget covers exactly two 240-tick loads; no initial or spare energy
        // can hide a miswired tower or an incorrect fuel conversion rate.
        int suppliedMb = 768;
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(out.getEu() == 0 && left.hatch().getEnergyComponent().getEu() == 0
                                    && right.hatch().getEnergyComponent().getEu() == 0
                                    && leftMetrics.energy == 0 && rightMetrics.energy == 0
                                    && left.photoresist() == 0 && right.photoresist() == 0
                                    && left.precursor() == 0 && right.precursor() == 0,
                            "Dry EV generator circuit should have no EU, paid work or products");
                    helper.assertTrue(fuelTank.fill(new FluidStack(creosote, suppliedMb), FluidAction.EXECUTE) == suppliedMb,
                            "Could not add measured creosote to native generator fuel hatch");
                })
                .thenWaitUntil(() -> helper.assertTrue(left.complete() && right.complete(),
                        "Two EV distillation loads did not complete from the same native generator; EU paid left/right "
                                + leftMetrics.energy + "/" + rightMetrics.energy + ", output hatch " + out.getEu()))
                .thenIdle(1)
                .thenExecute(() -> {
                    long remainingFuel = fuel.getInventory().getFluidStacks().stream()
                            .filter(stack -> stack.getResource().isOf(creosote)).mapToLong(stack -> stack.getAmount()).sum();
                    long remainingHatchEu = out.getEu() + left.hatch().getEnergyComponent().getEu()
                            + right.hatch().getEnergyComponent().getEu();
                    long paidEu = leftMetrics.energy + rightMetrics.energy;
                    MIB.LOGGER.info("Native EV generator: t{}, {} mB creosote drawn, {} EU paid, {} EU in hatches; "
                                    + "left/right paid ticks {}/{}, {} simultaneous ticks at 1024 EU/t",
                            helper.getTick(), suppliedMb - remainingFuel, paidEu, remainingHatchEu,
                            leftMetrics.paidTicks, rightMetrics.paidTicks, simultaneousTicks[0]);
                    helper.assertTrue(leftMetrics.paidTicks == 240 && leftMetrics.energy == 122_880
                                    && rightMetrics.paidTicks == 240 && rightMetrics.energy == 122_880
                                    && simultaneousTicks[0] >= 230,
                            "Expected both 512 EU/t loads for 240 ticks each, overlapping by at least 230 ticks");
                    helper.assertTrue(remainingFuel == 0 && remainingHatchEu == 0 && suppliedMb * 320L == paidEu,
                            "Creosote conversion must match the measured paid work with no spare EU");
                })
                .thenSucceed();
    }

    private static void faceOutputHatchSouth(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        var abs = helper.absolutePos(pos);
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = player.getItemInHand(InteractionHand.MAIN_HAND);
        boolean previousShift = player.isShiftKeyDown();
        try {
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, miItem("wrench").getDefaultInstance());
            var hit = new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0, 0.5), Direction.SOUTH, abs, false);
            var click = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, abs, hit);
            NeoForge.EVENT_BUS.post(click);
            var exposed = level.getCapability(EnergyApi.SIDED, abs, Direction.SOUTH);
            helper.assertTrue(click.isCanceled() && exposed != null && exposed.canConnect(CableTier.EV)
                            && !exposed.canConnect(CableTier.HV),
                    "Sneak-wrench must expose the rear output to annealed copper, not aluminum");
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            player.setShiftKeyDown(previousShift);
        }
    }

    private static EvLoad buildEvLoad(GameTestHelper helper, BlockPos origin) {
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

        var outputs = List.of(((FluidHatch) helper.getBlockEntity(out1)).getInventory().fluidStorage.fluidHandler,
                ((FluidHatch) helper.getBlockEntity(out2)).getInventory().fluidStorage.fluidHandler);
        return new EvLoad(tower, power, evHatch, outputs);
    }

    private record EvLoad(BeyondMultiblockBlockEntity tower,
                          BlockPos power, EnergyHatch hatch,
                          List<IFluidHandler> outputs) {
        int photoresist() {
            return amount(MIBFluids.PHOTORESIST_FLUID.source().get());
        }

        int precursor() {
            return amount(MIBFluids.CARBON_VAPOR_PRECURSOR.source().get());
        }

        boolean complete() {
            return photoresist() == 500 && precursor() == 500;
        }

        private int amount(Fluid fluid) {
            return outputs.stream().mapToInt(
                    tank -> tank.drain(new FluidStack(fluid, 1_000), FluidAction.SIMULATE).getAmount()).sum();
        }
    }

    private static final class PowerMetrics {
        private int paidTicks;
        private long energy;
        private long maximumDraw;

        void sample(long draw) {
            if (draw > 0) {
                paidTicks++;
                energy += draw;
                maximumDraw = Math.max(maximumDraw, draw);
            }
        }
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
