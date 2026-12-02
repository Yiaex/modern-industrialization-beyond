package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.inventory.MIInventory;
import aztech.modern_industrialization.machines.blockentities.ElectricCraftingMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.TransformerMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.multiblocks.GeneratorMultiblockBlockEntity;
import aztech.modern_industrialization.machines.components.EnergyComponent;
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
                        MIBEvPowerGameTests::verifyNativeEvLoad),
                new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_diesel_and_platinum_makeup",
                        MIB.id("empty_large").toString(), Rotation.NONE, 15_000, 0, true, false, 1, 1, false,
                        MIBEvPowerGameTests::verifyRefinery));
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

    static NativeEvGenerator buildNativeEvGenerator(GameTestHelper helper) {
        return buildNativeEvGenerator(helper, new BlockPos(8, 2, 2));
    }

    static NativeEvGenerator buildNativeEvGenerator(GameTestHelper helper, BlockPos origin) {
        var generatorRecipe = MI.id("electric_age/machine/large_diesel_generator_asbl");
        // Early MI 2.5 releases use large pumps and motors in this same shaped recipe.
        boolean largeParts = helper.getLevel().getRecipeManager().byKey(generatorRecipe).orElseThrow().value()
                .getIngredients().getFirst().test(miItem("large_advanced_pump").getDefaultInstance());
        Item pump = miItem(largeParts ? "large_advanced_pump" : "advanced_pump");
        Item motor = miItem(largeParts ? "large_advanced_motor" : "advanced_motor");
        Item gears = miItem("titanium_gear");
        var controller = craft(helper, generatorRecipe,
                miItem("large_diesel_generator"), pump, miItem("processing_unit"), pump,
                gears, miItem("highly_advanced_machine_hull"), gears, motor, miItem("hv_diesel_generator"), motor);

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
        return new NativeEvGenerator(fuel.getInventory(), out, outputPos);
    }

    private static NativeEvCircuit buildNativeEvCircuit(GameTestHelper helper) {
        var generator = buildNativeEvGenerator(helper);
        var outputPos = generator.outputPos();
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

        return new NativeEvCircuit(generator.fuel(), generator.out(), left, right);
    }

    private static void verifyNativeEvLoad(GameTestHelper helper) {
        var circuit = buildNativeEvCircuit(helper);
        var creosote = MIFluids.CREOSOTE.asFluid();
        var left = circuit.left();
        var right = circuit.right();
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
                    assertColdEvCircuit(helper, circuit);
                    helper.assertTrue(leftMetrics.energy == 0 && rightMetrics.energy == 0,
                            "Dry EV circuit should not have paid any work");
                    fill(helper, circuit.fuel(), creosote, suppliedMb);
                })
                .thenWaitUntil(() -> helper.assertTrue(left.complete() && right.complete(),
                        "Two EV distillation loads did not complete from the same native generator; EU paid left/right "
                                + leftMetrics.energy + "/" + rightMetrics.energy + ", output hatch " + circuit.out().getEu()))
                .thenIdle(1)
                .thenExecute(() -> {
                    long remainingFuel = fluidCount(circuit.fuel(), creosote);
                    long remainingHatchEu = circuit.storedEu();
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

    private static void verifyRefinery(GameTestHelper helper) {
        var circuit = buildNativeEvCircuit(helper);
        // Six LV branches above the EV multiblocks and clear of their casings.
        var lightReactor = installLv(helper, new BlockPos(1, 9, 3), "chemical_reactor");
        var heavyReactor = installLv(helper, new BlockPos(3, 9, 3), "chemical_reactor");
        var mixer = installLv(helper, new BlockPos(14, 9, 3), "electric_mixer");
        var leach = installLv(helper, new BlockPos(1, 9, 10), "chemical_reactor");
        var centrifuge = installLv(helper, new BlockPos(3, 9, 10), "centrifuge");
        var electrolyzer = installLv(helper, new BlockPos(14, 9, 10), "electrolyzer");
        var lv = List.of(lightReactor, heavyReactor, mixer, leach, centrifuge, electrolyzer);

        var light = MIFluids.LIGHT_FUEL.asFluid();
        var heavy = MIFluids.HEAVY_FUEL.asFluid();
        var acid = MIFluids.SULFURIC_ACID.asFluid();
        var hydrogen = MIFluids.HYDROGEN.asFluid();
        var diesel = MIFluids.DIESEL.asFluid();
        var solution = MIFluids.PLATINUM_SULFURIC_SOLUTION.asFluid();
        var purified = MIFluids.PURIFIED_PLATINUM_SULFURIC_SOLUTION.asFluid();
        fill(helper, lightReactor.inventory(), MIFluids.SULFURIC_LIGHT_FUEL.asFluid(), 12_000);
        fill(helper, heavyReactor.inventory(), MIFluids.SULFURIC_HEAVY_FUEL.asFluid(), 12_000);
        fill(helper, lightReactor.inventory(), hydrogen, 2_000);
        fill(helper, heavyReactor.inventory(), hydrogen, 2_000);
        fill(helper, leach.inventory(), acid, 9_000);
        addRawPlatinum(helper, leach.inventory());

        var leftMetrics = new PowerMetrics();
        var rightMetrics = new PowerMetrics();
        helper.onEachTick(() -> {
            if (helper.getTick() >= 400 && helper.getTick() % 400 == 0) lv.forEach(LvMachine::refill);
            leftMetrics.sample(circuit.left().tower().getProcessingEngine().getLastTickTotalPower());
            rightMetrics.sample(circuit.right().tower().getProcessingEngine().getLastTickTotalPower());
        });
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    assertColdEvCircuit(helper, circuit);
                    helper.assertTrue(lv.stream().allMatch(rig -> rig.machine().getEnergyComponent().getEu() == 0),
                            "Dry refinery turbines must not power the LV machines");
                    lv.forEach(LvMachine::refill);
                })
                .thenWaitUntil(() -> helper.assertTrue(fluidCount(lightReactor.inventory(), light) == 12_000
                                && fluidCount(heavyReactor.inventory(), heavy) == 12_000
                                && fluidCount(lightReactor.inventory(), acid) == 2_000
                                && fluidCount(heavyReactor.inventory(), acid) == 2_000,
                        "Both native desulfurization batches must yield 12 buckets of fuel and two buckets of acid each"))
                .thenExecute(() -> {
                    transfer(helper, lightReactor.inventory(), mixer.inventory(), light, 5_000);
                    transfer(helper, heavyReactor.inventory(), mixer.inventory(), heavy, 1_000);
                    helper.assertTrue(fluidCount(lightReactor.inventory(), light) == 7_000
                                    && fluidCount(heavyReactor.inventory(), heavy) == 11_000,
                            "First diesel mix did not leave the expected fraction inventory");
                })
                .thenWaitUntil(() -> helper.assertTrue(fluidCount(mixer.inventory(), diesel) == 6_000,
                        "Native mixer must make six buckets of diesel from the actual clean fractions"))
                .thenExecute(() -> {
                    assertColdEvCircuit(helper, circuit);
                    transfer(helper, mixer.inventory(), circuit.fuel(), diesel, 308);
                    helper.assertTrue(fluidCount(mixer.inventory(), diesel) == 5_692,
                            "Unexpected diesel remainder after feeding both EV loads");
                })
                .thenWaitUntil(() -> helper.assertTrue(circuit.left().complete() && circuit.right().complete(),
                        "Diesel did not complete loads, paid " + leftMetrics.energy + "/" + rightMetrics.energy
                                + ", remaining " + fluidCount(circuit.fuel(), diesel) + " mB, " + circuit.storedEu() + " EU; products "
                                + circuit.left().photoresist() + "/" + circuit.right().photoresist()))
                .thenIdle(1)
                .thenExecute(() -> {
                    long paid = leftMetrics.energy + rightMetrics.energy;
                    helper.assertTrue(leftMetrics.paidTicks == 240 && rightMetrics.paidTicks == 240
                                    && paid == 245_760 && circuit.storedEu() == 640 && fluidCount(circuit.fuel(), diesel) == 0,
                            "308 mB diesel must yield 245,760 paid EU and 640 stored EU");
                    MIB.LOGGER.info("Refinery: first 6000 mB diesel from clean fractions, 308 mB drew 245760 EU + 640 stored at t{}",
                            helper.getTick());
                })
                .thenWaitUntil(() -> helper.assertTrue(fluidCount(leach.inventory(), solution) == 9_000,
                        "First raw platinum and its starting acid did not form leach solution"))
                .thenExecute(() -> transfer(helper, leach.inventory(), centrifuge.inventory(), solution, 9_000))
                .thenWaitUntil(() -> helper.assertTrue(fluidCount(centrifuge.inventory(), purified) == 9_000,
                        "First leach solution was not purified"))
                .thenExecute(() -> transfer(helper, centrifuge.inventory(), electrolyzer.inventory(), purified, 9_000))
                .thenWaitUntil(() -> helper.assertTrue(fluidCount(electrolyzer.inventory(), acid) == 8_100,
                        "Platinum electrolysis did not return its measured acid"))
                .thenExecute(() -> {
                    transfer(helper, electrolyzer.inventory(), leach.inventory(), acid, 8_100);
                    addRawPlatinum(helper, leach.inventory());
                })
                .thenExecuteAfter(250, () -> {
                    helper.assertTrue(leach.machine().getEnergyComponent().getEu() > 0
                                    && fluidCount(leach.inventory(), acid) == 8_100
                                    && fluidCount(leach.inventory(), solution) == 0,
                            "A powered second platinum leach must wait for makeup acid");
                    transfer(helper, lightReactor.inventory(), leach.inventory(), acid, 900);
                    helper.assertTrue(fluidCount(lightReactor.inventory(), acid) + fluidCount(heavyReactor.inventory(), acid) == 3_100,
                            "Second leach must leave the other 3,100 mB refinery acid untouched");
                })
                .thenWaitUntil(() -> helper.assertTrue(fluidCount(leach.inventory(), solution) == 9_000,
                        "Recovered platinum acid plus native refinery acid did not leach the second raw platinum"))
                .thenExecute(() -> MIB.LOGGER.info("Refinery: 900 mB coproduct acid topped up 8100 recycled to leach second platinum at t{}",
                        helper.getTick()))
                .thenSucceed();
    }

    private static LvMachine installLv(GameTestHelper helper, BlockPos machine, String id) {
        BlockPos turbine = machine.south(2);
        helper.setBlock(machine, Block.byItem(miItem(id)));
        helper.setBlock(turbine, Block.byItem(miItem("lv_steam_turbine")));
        usePipeItem(helper, turbine, Direction.NORTH, miItem("tin_cable").getDefaultInstance());
        return new LvMachine(helper.getBlockEntity(machine), helper.getBlockEntity(turbine));
    }

    private static void addRawPlatinum(GameTestHelper helper, MIInventory inventory) {
        helper.assertTrue(inventory.itemStorage.itemHandler.insertItem(0, miItem("raw_platinum").getDefaultInstance(), false).isEmpty(),
                "Leach input must accept one raw platinum");
    }

    private static long fluidCount(MIInventory inventory, Fluid fluid) {
        return inventory.getFluidStacks().stream().filter(stack -> stack.getResource().isOf(fluid))
                .mapToLong(stack -> stack.getAmount()).sum();
    }

    private static void fill(GameTestHelper helper, MIInventory inventory, Fluid fluid, int amount) {
        helper.assertTrue(inventory.fluidStorage.fluidHandler.fill(new FluidStack(fluid, amount), FluidAction.EXECUTE) == amount,
                "Fluid input rejected " + amount + " mB of " + fluid);
    }

    private static void transfer(GameTestHelper helper, MIInventory from, MIInventory to, Fluid fluid, int amount) {
        var extracted = from.fluidStorage.fluidHandler.drain(new FluidStack(fluid, amount), FluidAction.EXECUTE);
        helper.assertTrue(extracted.getAmount() == amount, "Source did not produce " + amount + " mB of " + fluid);
        fill(helper, to, fluid, extracted.getAmount());
    }

    private static void assertColdEvCircuit(GameTestHelper helper, NativeEvCircuit circuit) {
        helper.assertTrue(circuit.left().tower().isShapeValid() && circuit.right().tower().isShapeValid(),
                "Both EV towers must stay formed while their fuel circuit is dry");
        helper.assertTrue(circuit.storedEu() == 0
                        && circuit.left().photoresist() == 0 && circuit.right().photoresist() == 0
                        && circuit.left().precursor() == 0 && circuit.right().precursor() == 0,
                "Dry EV generator circuit should have no EU or products");
    }

    private record LvMachine(ElectricCraftingMachineBlockEntity machine, GeneratorMachineBlockEntity turbine) {
        MIInventory inventory() {
            return machine.getInventory();
        }

        void refill() {
            turbine.getInventory().fluidStorage.fluidHandler
                    .fill(new FluidStack(MIFluids.STEAM.asFluid(), 32_000), FluidAction.EXECUTE);
        }
    }

    record NativeEvGenerator(MIInventory fuel, EnergyComponent out, BlockPos outputPos) {}

    private record NativeEvCircuit(MIInventory fuel, EnergyComponent out, EvLoad left, EvLoad right) {
        long storedEu() {
            return out.getEu() + left.hatch().getEnergyComponent().getEu() + right.hatch().getEnergyComponent().getEu();
        }
    }

    static void faceOutputHatchSouth(GameTestHelper helper, BlockPos pos) {
        faceOutputHatchSouth(helper, pos, CableTier.EV);
    }

    static void faceOutputHatchSouth(GameTestHelper helper, BlockPos pos, CableTier tier) {
        faceEnergyOutput(helper, pos, Direction.SOUTH, tier);
    }

    static void faceEnergyOutput(GameTestHelper helper, BlockPos pos, Direction side, CableTier tier) {
        var level = helper.getLevel();
        var abs = helper.absolutePos(pos);
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = player.getItemInHand(InteractionHand.MAIN_HAND);
        boolean previousShift = player.isShiftKeyDown();
        try {
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, miItem("wrench").getDefaultInstance());
            var hit = new BlockHitResult(Vec3.atCenterOf(abs).add(side.getStepX() * 0.5, side.getStepY() * 0.5, side.getStepZ() * 0.5), side, abs, false);
            var click = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, abs, hit);
            NeoForge.EVENT_BUS.post(click);
            var exposed = level.getCapability(EnergyApi.SIDED, abs, side);
            helper.assertTrue(click.isCanceled() && exposed != null && exposed.canConnect(tier)
                            && !exposed.canConnect(CableTier.HV),
                    "Sneak-wrench must expose the rear output at its own voltage");
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            player.setShiftKeyDown(previousShift);
        }
    }

    private static EvLoad buildEvLoad(GameTestHelper helper, BlockPos origin) {
        return buildEvLoad(helper, origin, false);
    }

    static EvLoad buildEvLoad(GameTestHelper helper, BlockPos origin, boolean powerAtFront) {
        var id = MIBMachines.LARGE_DISTILLATION_TOWER.block().getId();
        var variant = UnifiedStructureRegistry.get(id).getVariant("v2_h7");
        var tower = MIBOverhaulPhase3GameTests.buildVariantInWorld(helper, origin, id, variant,
                TechTier.EV, TechTier.EV, null, null);
        BlockPos in = at(origin, -1, -1, 0);
        BlockPos out1 = at(origin, 1, -1, 0);
        BlockPos out2 = at(origin, 1, -1, 4);
        BlockPos power = at(origin, 0, -1, powerAtFront ? 0 : 4);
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

    record EvLoad(BeyondMultiblockBlockEntity tower,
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

    static void usePipeItem(GameTestHelper helper, BlockPos source, Direction face, ItemStack stack) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = player.getItemInHand(InteractionHand.MAIN_HAND);
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack.copyWithCount(1));
            BlockPos pos = helper.absolutePos(source);
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
            var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(player.getMainHandItem().useOn(context).consumesAction(),
                    "Pipe or cable did not place/connect: " + stack + " from " + source + " toward " + face);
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
