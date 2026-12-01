package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.machines.blockentities.GeneratorMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.material.MIBMaterials;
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

/** First HV Steam Turbine powers a >128 EU/t industrial recipe on actual MI wire. */
@GameTestHolder(MIB.ID)
public final class MIBHvPowerGameTests {
    private MIBHvPowerGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateFirstHvPower() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".voltage_bootstrap_hv_deuterium",
                MIB.id("empty_large").toString(), Rotation.NONE, 450, 0, true, false, 1, 1, false,
                MIBHvPowerGameTests::verifyHvDeuterium));
    }

    private static void verifyHvDeuterium(GameTestHelper helper) {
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
        var heavyWater = new FluidStack(MIFluids.HEAVY_WATER.asFluid(), 1000);
        var deuterium = new FluidStack(MIFluids.DEUTERIUM.asFluid(), 1001);
        helper.assertTrue(inputHatch.getInventory().fluidStorage.fluidHandler.fill(heavyWater, FluidAction.EXECUTE) == 1000,
                "Electrolyzer's input hatch did not accept heavy water");
        var enrichment = MIB.id("electrolyzer/industrial_deuterium_enrichment");
        var loaded = level.getRecipeManager().byKey(enrichment).orElseThrow().value();
        helper.assertTrue(loaded instanceof MachineRecipe recipe && recipe.eu == 256 && recipe.duration == 160,
                "Expected the actual 256 EU/t, 160-tick heavy-water enrichment recipe");
        machine.getUserConfig().setLockedRecipeId(enrichment);
        machine.getUserConfig().setMaxParallelLimit(1);
        var outputs = outputHatch.getInventory().fluidStorage.fluidHandler;

        helper.startSequence()
                .thenExecuteAfter(12, () -> {
                    helper.assertTrue(hvHatch.getEnergyComponent().getEu() == 0
                                    && outputs.drain(deuterium, FluidAction.SIMULATE).isEmpty(),
                            "HV load received power or produced deuterium without steam");
                    var steam = new FluidStack(MIFluids.STEAM.asFluid(), 48_000);
                    helper.assertTrue(generator.getInventory().fluidStorage.fluidHandler.fill(steam, FluidAction.EXECUTE) == 48_000,
                            "HV turbine did not accept the steam fixture");
                })
                .thenWaitUntil(() -> helper.assertTrue(outputs.drain(deuterium, FluidAction.SIMULATE).getAmount() == 1000,
                        "Aluminum cable and HV steam turbine did not run the 256 EU/t deuterium recipe"))
                .thenExecute(() -> MIB.LOGGER.info("First HV power: ran 256 EU/t deuterium enrichment by GameTest tick {}",
                        helper.getTick()))
                .thenSucceed();
    }

    private static BlockPos at(BlockPos origin, BlockPos offset) {
        return StructureVariant.toWorldPos(origin, Direction.NORTH, offset);
    }

    private static void placeCable(GameTestHelper helper, BlockPos source, Direction face, ItemStack cable) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = player.getItemInHand(InteractionHand.MAIN_HAND);
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, cable.copyWithCount(1));
            BlockPos pos = helper.absolutePos(source);
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
            var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(player.getMainHandItem().useOn(context).consumesAction(),
                    "Aluminum cable item did not place");
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
        }
        helper.assertTrue(level.getBlockState(helper.absolutePos(source.relative(face)))
                        .is(BuiltInRegistries.BLOCK.get(MI.id("pipe"))),
                "Native aluminum cable block missing between HV turbine and load");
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
