package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
import aztech.modern_industrialization.machines.blockentities.multiblocks.SteamBoilerMultiblockBlockEntity;
import aztech.modern_industrialization.machines.components.SteamHeaterComponent;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.config.MIServerConfig;
import aztech.modern_industrialization.pipes.api.PipeNetworkType;
import aztech.modern_industrialization.pipes.impl.PipeBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.material.MIBMaterials;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.processing.BatchState;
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
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** First HV Steam Turbine powers a >128 EU/t industrial recipe on actual MI wire. */
@GameTestHolder(MIB.ID)
public final class MIBHvPowerGameTests {
    private MIBHvPowerGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateFirstHvPower() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_hv_deuterium",
                MIB.id("empty_large").toString(), Rotation.NONE, 450, 0, true, false, 1, 1, false,
                MIBHvPowerGameTests::verifyHvDeuterium),
                new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_hv_coal_boiler_load",
                        MIB.id("empty_large").toString(), Rotation.NONE, 950, 0, true, false, 1, 1, false,
                        MIBHvPowerGameTests::verifyCoalBoilerLoad));
    }

    private static HvRig setupHvRig(GameTestHelper helper) {
        Item rubber = miItem("rubber_sheet");
        Item wire = miItem("aluminum_wire");
        var cables = craft(helper, MI.id("materials/aluminum/craft/cable"), miItem("aluminum_cable"),
                rubber, rubber, rubber, wire, wire, wire, rubber, rubber, rubber);
        helper.assertTrue(cables.getCount() == 3, "Expected three aluminum cables per craft");
        Item cable = cables.getItem();

        Item servo = MIBMaterials.PRECISION_SERVO_ASSEMBLY.get();
        Item billet = MIBMaterials.HIGH_DENSITY_ALLOY_BILLET.get();
        Item digital = miItem("digital_circuit");
        Item battery = miItem("sodium_battery");
        var hull = craft(helper, MI.id("electric_age/hull/turbo_machine_hull_asbl"), miItem("turbo_machine_hull"),
                servo, digital, servo, battery, miItem("turbo_machine_casing"), battery, billet, cable, cable);
        Item pipe = miItem("fluid_pipe");
        Item rotor = miItem("stainless_steel_rotor");
        Item motor = miItem("advanced_motor");
        var turbineItem = craft(helper, MI.id("electric_age/machine/hv_steam_turbine_asbl"), miItem("hv_steam_turbine"),
                pipe, digital, pipe, rotor, hull.getItem(), rotor, motor, cable, motor);
        // Three cables cover the hull and turbine recipes. A second batch supplies a cable to lay.
        var powerCable = craft(helper, MI.id("materials/aluminum/craft/cable"), miItem("aluminum_cable"),
                rubber, rubber, rubber, wire, wire, wire, rubber, rubber, rubber);

        BlockPos origin = new BlockPos(8, 3, 3);
        var id = MIBMachines.LARGE_INDUSTRIAL_ELECTROLYZER.block().getId();
        var variant = UnifiedStructureRegistry.get(id).defaultVariant();
        var machine = MIBOverhaulPhase3GameTests.buildVariantInWorld(
                helper, origin, id, variant, TechTier.HV, TechTier.HV, null, null);
        BlockPos input = at(origin, new BlockPos(-1, -1, 0));
        BlockPos output = at(origin, new BlockPos(1, -1, 0));
        BlockPos power = at(origin, new BlockPos(0, -1, 4));
        helper.setBlock(input, MultiblockHatches.TURBO_FLUID.input().asBlock());
        helper.setBlock(output, MultiblockHatches.TURBO_FLUID.output().asBlock());
        helper.setBlock(power, MultiblockHatches.HV_ENERGY.input().asBlock());
        machine.unlink();
        machine.tick();
        helper.assertTrue(machine.isShapeValid() && machine.getStructureCapabilities().getPropertyLevel("electrode_tier") >= 1,
                "HV electrolyzer did not form with the required electrode tier");

        BlockPos generatorPos = power.south(2);
        helper.setBlock(generatorPos, Block.byItem(turbineItem.getItem()));
        var generator = (GeneratorMachineBlockEntity) helper.getBlockEntity(generatorPos);
        Direction side = generator.orientation.outputDirection;
        helper.assertTrue(generatorPos.relative(side, 2).equals(power), "HV turbine output does not face the HV hatch");
        placeCable(helper, generatorPos, side, powerCable);

        var level = helper.getLevel();
        var endpoint = level.getCapability(EnergyApi.SIDED, helper.absolutePos(power), Direction.SOUTH);
        helper.assertTrue(endpoint != null && endpoint.canConnect(CableTier.HV) && !endpoint.canConnect(CableTier.MV),
                "The native HV input hatch did not discriminate HV and MV");
        var hvHatch = (EnergyHatch) helper.getBlockEntity(power);
        var inputHatch = (FluidHatch) helper.getBlockEntity(input);
        var outputHatch = (FluidHatch) helper.getBlockEntity(output);
        var enrichment = MIB.id("electrolyzer/industrial_deuterium_enrichment");
        var loaded = level.getRecipeManager().byKey(enrichment).orElseThrow().value();
        helper.assertTrue(loaded instanceof MachineRecipe recipe && recipe.eu == 256 && recipe.duration == 160,
                "Expected the actual 256 EU/t, 160-tick heavy-water enrichment recipe");
        machine.getUserConfig().setLockedRecipeId(enrichment);
        machine.getUserConfig().setMaxParallelLimit(1);
        return new HvRig(machine, generator, generatorPos, hvHatch, inputHatch, outputHatch);
    }

    private static void verifyHvDeuterium(GameTestHelper helper) {
        var rig = setupHvRig(helper);
        var deuterium = new FluidStack(MIFluids.DEUTERIUM.asFluid(), 1001);
        var outputs = rig.output().getInventory().fluidStorage.fluidHandler;
        fillHeavyWater(helper, rig, 1000);

        helper.startSequence()
                .thenExecuteAfter(12, () -> {
                    helper.assertTrue(rig.power().getEnergyComponent().getEu() == 0
                                    && outputs.drain(deuterium, FluidAction.SIMULATE).isEmpty(),
                            "HV load received power or produced deuterium without steam");
                    var steam = new FluidStack(MIFluids.STEAM.asFluid(), 48_000);
                    helper.assertTrue(rig.turbine().getInventory().fluidStorage.fluidHandler.fill(steam, FluidAction.EXECUTE) == 48_000,
                            "HV turbine did not accept the steam fixture");
                })
                .thenWaitUntil(() -> helper.assertTrue(outputs.drain(deuterium, FluidAction.SIMULATE).getAmount() == 1000,
                        "Aluminum cable and HV steam turbine did not run the 256 EU/t deuterium recipe"))
                .thenExecute(() -> MIB.LOGGER.info("First HV power: ran 256 EU/t deuterium enrichment by GameTest tick {}",
                        helper.getTick()))
                .thenSucceed();
    }

    private static void verifyCoalBoilerLoad(GameTestHelper helper) {
        var rig = setupHvRig(helper);
        var boiler = setupBoiler(helper, rig.turbinePos());
        var steam = MIFluids.STEAM.asFluid();
        var output = rig.output().getInventory().fluidStorage.fluidHandler;
        var deuterium = new FluidStack(MIFluids.DEUTERIUM.asFluid(), 2001);
        var engine = rig.machine().getProcessingEngine();
        rig.machine().getUserConfig().setPowerCapEuPerTick(256);
        var heater = boiler.controller().components.getOrThrow(SteamHeaterComponent.class);
        helper.assertTrue(heater.getTemperature() == 0, "Boiler was not cold before adding fuel");
        helper.assertTrue(boiler.water().getInventory().fluidStorage.fluidHandler
                        .fill(new FluidStack(Fluids.WATER, 32_000), FluidAction.EXECUTE) == 32_000,
                "Boiler water hatch did not accept the 32-bucket fixture");

        // Samples every real server tick. Count all paid work, monitor zero-power pauses between
        // first and last work, and check for partial-power ticks (these do not always set a pause flag).
        var metrics = new LoadMetrics();
        helper.onEachTick(() -> {
            if (!metrics.measuring) return;
            long power = engine.getLastTickTotalPower();
            if (power > 0) {
                if (metrics.firstPowerTick == 0) metrics.firstPowerTick = helper.getTick();
                metrics.workTicks++;
                metrics.energy += power;
                metrics.minimumPower = Math.min(metrics.minimumPower, power);
                metrics.maximumPower = Math.max(metrics.maximumPower, power);
            }
            if (metrics.firstPowerTick > 0 && engine.getCurrentState() == BatchState.PAUSED_NO_POWER) {
                metrics.zeroPowerPauses++;
            }
        });
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(heater.getTemperature() == 0 && amount(boiler.steam(), steam) == 0
                                    && amount(rig.turbine(), steam) == 0 && rig.power().getEnergyComponent().getEu() == 0,
                            "Water-only boiler/turbine should stay cold and never power the HV hatch");
                    helper.assertTrue(boiler.fuel().getInventory().itemStorage.itemHandler
                                    .insertItem(0, new ItemStack(Items.COAL, 12), false).isEmpty(),
                            "Boiler fuel hatch did not accept 12 coal");
                    metrics.fuelTick = helper.getTick();
                })
                .thenWaitUntil(() -> helper.assertTrue(heater.getTemperature() >= 900 && rig.power().getEnergyComponent().getEu() > 0,
                        "Cold coal boiler has not warmed the connected HV grid"))
                .thenExecute(() -> {
                    metrics.warmedTick = helper.getTick();
                    metrics.batchStartWater = amount(boiler.water(), Fluids.WATER);
                    metrics.measuring = true;
                    fillHeavyWater(helper, rig, 2000);
                })
                .thenWaitUntil(() -> helper.assertTrue(output.drain(deuterium, FluidAction.SIMULATE).getAmount() >= 1000,
                        "Coal-and-water steam did not complete the first HV deuterium batch"))
                .thenExecute(() -> metrics.firstOutputTick = helper.getTick())
                .thenWaitUntil(() -> helper.assertTrue(output.drain(deuterium, FluidAction.SIMULATE).getAmount() == 2000,
                        "Coal-and-water steam did not complete the second HV deuterium batch"))
                .thenExecute(() -> metrics.secondOutputTick = helper.getTick())
                .thenIdle(1)
                .thenExecute(() -> {
                    metrics.measuring = false;
                    long waterLeft = amount(boiler.water(), Fluids.WATER);
                    long waterWhileUnderLoad = metrics.batchStartWater - waterLeft;
                    int ratio = MIServerConfig.INSTANCE.steamPerWater.getAsInt();
                    // Discount up to one input unit's unconverted fraction in the heater buffer.
                    long steamWhileUnderLoad = waterWhileUnderLoad * ratio - (ratio - 1L);
                    long drawnCoal = 12 - boiler.fuel().getInventory().itemStorage.itemHandler.getStackInSlot(0).getCount();
                    MIB.LOGGER.info("HV coal boiler load: fuel t{}, warmed t{}, first paid work t{}, outputs t{}/t{}; "
                                    + "{} paid ticks, {} EU total ({}–{} EU/t), {} no-power pauses, {} mB water under load "
                                    + "({} mB from cold start), at least {} mB newly made steam under load, {} coal drawn",
                            metrics.fuelTick, metrics.warmedTick, metrics.firstPowerTick, metrics.firstOutputTick,
                            metrics.secondOutputTick, metrics.workTicks, metrics.energy, metrics.minimumPower,
                            metrics.maximumPower, metrics.zeroPowerPauses, waterWhileUnderLoad, 32_000 - waterLeft,
                            steamWhileUnderLoad, drawnCoal);
                    helper.assertTrue(metrics.workTicks == 320 && metrics.energy == 81_920
                                    && metrics.minimumPower == 256 && metrics.maximumPower == 256
                                    && metrics.zeroPowerPauses == 0,
                            "Expected 320 fully powered ticks for two consecutive 256 EU/t recipes");
                    helper.assertTrue(steamWhileUnderLoad >= metrics.energy && drawnCoal > 0 && waterLeft > 0,
                            "New steam under load must cover the measured EU, not just spend the preheated buffers");
                })
                .thenSucceed();
    }

    private static BoilerRig setupBoiler(GameTestHelper helper, BlockPos turbinePos) {
        BlockPos outlet = turbinePos.south(2);
        BlockPos origin = outlet.above(2);
        var registry = BuiltInRegistries.BLOCK;
        helper.setBlock(origin, registry.get(MI.id("advanced_large_steam_boiler")));
        var boiler = (SteamBoilerMultiblockBlockEntity) helper.getBlockEntity(origin);
        helper.assertTrue(!boiler.highPressure, "Expected ordinary low-pressure steam boiler");
        Block heatproof = registry.get(MI.id("heatproof_machine_casing"));
        Block plated = registry.get(MI.id("bronze_plated_bricks"));
        Block casingPipe = registry.get(MI.id("bronze_machine_casing_pipe"));
        for (int y = -2; y <= 2; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = 0; z <= 2; z++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    boolean centerRiser = x == 0 && z == 1 && y > -2 && y < 2;
                    helper.setBlock(at(origin, new BlockPos(x, y, z)), y == -2 ? heatproof : centerRiser ? casingPipe : plated);
                }
            }
        }
        var water = at(origin, new BlockPos(-1, -2, 0));
        var fuel = at(origin, new BlockPos(1, -2, 0));
        helper.assertTrue(at(origin, new BlockPos(0, -2, 0)).equals(outlet), "Steam outlet position mismatch");
        helper.setBlock(outlet, MultiblockHatches.ADVANCED_FLUID.output().asBlock());
        helper.setBlock(water, MultiblockHatches.ADVANCED_FLUID.input().asBlock());
        helper.setBlock(fuel, MultiblockHatches.ADVANCED_ITEM.input().asBlock());
        boiler.tick();
        helper.assertTrue(boiler.isShapeValid(), "Native Advanced Large Steam Boiler did not form");

        var pipeItem = new ItemStack(miItem("fluid_pipe"));
        usePipeItem(helper, outlet, Direction.NORTH, pipeItem);
        usePipeItem(helper, outlet, Direction.NORTH, pipeItem);
        usePipeItem(helper, turbinePos, Direction.SOUTH, pipeItem);
        var fluidPipe = (PipeBlockEntity) helper.getBlockEntity(outlet.north());
        var networkType = PipeNetworkType.get(MI.id("fluid_pipe"));
        fluidPipe.removeConnection(networkType, Direction.SOUTH);
        fluidPipe.removeConnection(networkType, Direction.SOUTH);
        return new BoilerRig(boiler, helper.getBlockEntity(water), helper.getBlockEntity(outlet), helper.getBlockEntity(fuel));
    }

    private static long amount(aztech.modern_industrialization.machines.MachineBlockEntity machine,
                               net.minecraft.world.level.material.Fluid fluid) {
        return machine.getInventory().getFluidStacks().stream().filter(slot -> slot.getResource().isOf(fluid))
                .mapToLong(slot -> slot.getAmount()).sum();
    }

    private static void fillHeavyWater(GameTestHelper helper, HvRig rig, int amount) {
        var heavyWater = new FluidStack(MIFluids.HEAVY_WATER.asFluid(), amount);
        helper.assertTrue(rig.input().getInventory().fluidStorage.fluidHandler.fill(heavyWater, FluidAction.EXECUTE) == amount,
                "Electrolyzer's input hatch did not accept heavy water");
    }

    private record HvRig(BeyondMultiblockBlockEntity machine, GeneratorMachineBlockEntity turbine,
                          BlockPos turbinePos, EnergyHatch power, FluidHatch input, FluidHatch output) {}

    private record BoilerRig(SteamBoilerMultiblockBlockEntity controller, FluidHatch water, FluidHatch steam,
                              ItemHatch fuel) {}

    private static final class LoadMetrics {
        private boolean measuring;
        private long fuelTick;
        private long warmedTick;
        private long firstPowerTick;
        private long firstOutputTick;
        private long secondOutputTick;
        private long batchStartWater;
        private long workTicks;
        private long energy;
        private long minimumPower = Long.MAX_VALUE;
        private long maximumPower;
        private long zeroPowerPauses;
    }

    private static BlockPos at(BlockPos origin, BlockPos offset) {
        return StructureVariant.toWorldPos(origin, Direction.NORTH, offset);
    }

    private static void placeCable(GameTestHelper helper, BlockPos source, Direction face, ItemStack cable) {
        usePipeItem(helper, source, face, cable);
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(source.relative(face)))
                        .is(BuiltInRegistries.BLOCK.get(MI.id("pipe"))),
                "Native aluminum cable block missing between HV turbine and load");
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
