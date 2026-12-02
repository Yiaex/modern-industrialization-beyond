package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.api.energy.MIEnergyStorage;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.models.MachineCasings;
import aztech.modern_industrialization.machines.multiblocks.HatchTypes;
import aztech.modern_industrialization.util.Simulation;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.energy.PowerIntake;
import com.mib.modern_industrialization_beyond.energy.PowerIntakeBlockEntity;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(MIB.ID)
public final class PowerIntakeGameTests {
    private PowerIntakeGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> tests() {
        return List.of(test("all_tiers_and_crafting", PowerIntakeGameTests::craftTiers),
                test("shared_allowance_and_reload", PowerIntakeGameTests::sharedAllowance),
                test("directional_endpoints", PowerIntakeGameTests::directionalEndpoints),
                test("aim_all_six_faces", PowerIntakeGameTests::aim),
                test("directional_range_and_obstructions", PowerIntakeGameTests::range),
                test("separate_lv_circuits", h -> wiredCircuits(h, TechTier.LV, 2, MI.id("tin_cable"))),
                test("st_cable_throughput", h -> wiredCircuits(h, TechTier.ST, 1, MIB.id("spacetime_cable"))));
    }

    private static TestFunction test(String name, Consumer<GameTestHelper> action) {
        return new TestFunction("defaultBatch", MIB.ID + ".power_intake_" + name, MIB.id("empty_industrial_line").toString(),
                Rotation.NONE, 80, 0, true, false, 1, 1, false, action);
    }

    private static PowerIntakeBlockEntity place(GameTestHelper h, BlockPos pos, TechTier tier, PowerIntake kind) {
        h.setBlock(pos, BuiltInRegistries.BLOCK.get(MIB.id(kind.id(tier))));
        return h.getBlockEntity(pos);
    }

    private static MIEnergyStorage port(GameTestHelper h, BlockPos pos, Direction face) {
        return h.getLevel().getCapability(EnergyApi.SIDED, h.absolutePos(pos), face);
    }

    private static void craftTiers(GameTestHelper h) {
        var level = h.getLevel();
        var p = new BlockPos(2, 2, 2);
        for (var tier : TechTier.values()) {
            var stock = switch (tier) {
                case LV, MV, HV, EV -> MI.id(tier.idName() + "_energy_input_hatch");
                case QT -> MI.id("superconductor_energy_input_hatch");
                default -> MIB.id(tier.idName() + "_energy_input_hatch");
            };
            var predecessor = BuiltInRegistries.ITEM.get(stock).getDefaultInstance();
            for (var kind : PowerIntake.values()) {
                var recipeId = MIB.id("crafting/" + kind.id(tier));
                var recipe = (ShapedRecipe) level.getRecipeManager().byKey(recipeId).orElseThrow().value();
                var cells = new ArrayList<ItemStack>();
                for (var ingredient : recipe.getIngredients()) cells.add(ingredient.getItems()[0].copy());
                h.assertTrue(recipe.getWidth() == 3 && recipe.getHeight() == 3 && cells.get(4).is(predecessor.getItem()),
                        "Expected the preceding hatch at the center of " + recipeId);
                cells.set(4, predecessor);
                var input = CraftingInput.of(3, 3, cells);
                predecessor = recipe.assemble(input, level.registryAccess());
                var block = BuiltInRegistries.BLOCK.get(MIB.id(kind.id(tier)));
                h.assertTrue(recipe.matches(input, level) && predecessor.is(block.asItem()) && predecessor.getCount() == 1,
                        "Craft one usable hatch: " + recipeId);
                h.setBlock(p, Block.byItem(predecessor.getItem()));
                PowerIntakeBlockEntity hatch = h.getBlockEntity(p);
                var inlet = port(h, p, Direction.UP);
                var cable = MIBCableTiers.of(tier);
                h.assertTrue(hatch.getHatchType() == HatchTypes.ENERGY_INPUT && hatch.getCableTier() == cable
                        && inlet.canReceive() && !inlet.canExtract() && inlet.canConnect(cable) && inlet.canConnect(CableTier.LV)
                        && inlet.getCapacity() == kind.capacity(tier) && inlet.getCapacity() > 600 * cable.getEu()
                        && inlet.receive(Long.MAX_VALUE, true) == kind.rate(tier) && inlet.getAmount() == 0,
                        "Tier, capacity, intake rate or simulation mismatch: " + recipeId);
                if (tier != TechTier.ST) h.assertTrue(!inlet.canConnect(MIBCableTiers.ST), "Reject overvoltage: " + recipeId);
            }
        }
        h.succeed();
    }

    private static void sharedAllowance(GameTestHelper h) {
        var p = new BlockPos(3, 2, 3);
        var hatch = place(h, p, TechTier.ST, PowerIntake.BUSBAR);
        long rate = 4_194_304_000_000L;
        h.assertTrue(port(h, p, Direction.NORTH).receive(rate / 4, false) == rate / 4
                && port(h, p, Direction.DOWN).receive(Long.MAX_VALUE, true) == 3 * rate / 4
                && port(h, p, Direction.UP).receive(Long.MAX_VALUE, false) == 3 * rate / 4,
                "Separate real faces must share one ST rate");
        var registry = h.getLevel().registryAccess();
        var saved = hatch.saveWithoutMetadata(registry);
        h.setBlock(p, Blocks.AIR);
        var restored = place(h, p, TechTier.ST, PowerIntake.BUSBAR);
        restored.loadWithComponents(saved, registry);
        var inlet = port(h, p, Direction.WEST);
        h.assertTrue(inlet.getAmount() == rate && inlet.receive(1, false) == 0 && inlet.extract(rate, false) == 0,
                "Reload during the same tick must preserve stored EU and the spent allowance");
        h.runAfterDelay(1, () -> {
            h.assertTrue(inlet.receive(Long.MAX_VALUE, false) == rate, "New server tick must reopen the inlet");
            var cell = restored.getEnergyComponent();
            cell.insertEu(cell.getRemainingCapacity() - 1, Simulation.ACT);
            h.runAfterDelay(1, () -> {
                h.assertTrue(inlet.receive(rate, true) == 1 && inlet.receive(rate, false) == 1 && inlet.receive(1, false) == 0,
                        "Apply remaining room before debiting energy");
                h.succeed();
            });
        });
    }

    private static void directionalEndpoints(GameTestHelper h) {
        var p = new BlockPos(3, 2, 3);
        var sourcePos = p.east(3);
        var sink = place(h, p, TechTier.ST, PowerIntake.COUPLER);
        sink.orientation.outputDirection = Direction.EAST;
        var peer = place(h, sourcePos, TechTier.ST, PowerIntake.COUPLER);
        long rate = 134_217_728_000_000L;
        var feeder = port(h, sourcePos, Direction.UP);
        h.assertTrue(feeder.receive(rate, false) == rate && port(h, p, Direction.EAST) == null,
                "Wire the feeder through a non-aperture face");
        peer.orientation.outputDirection = Direction.WEST;
        sink.tick();
        h.assertTrue(feeder.getAmount() == rate, "Two standalone couplers cannot drain each other");
        sink.link(MachineCasings.STEEL);
        peer.link(MachineCasings.STEEL);
        sink.tick();
        h.assertTrue(feeder.getAmount() == rate, "A machine's installed input is never a feeder");
        peer.unlink();
        peer.orientation.outputDirection = Direction.UP;
        sink.tick();
        h.assertTrue(feeder.getAmount() == rate, "Both apertures must face one another");
        peer.orientation.outputDirection = Direction.WEST;
        var inlet = port(h, p, Direction.NORTH);
        h.assertTrue(inlet.receive(17, false) == 17, "Share the allowance with the wired faces");
        sink.tick();
        sink.tick();
        h.assertTrue(feeder.getAmount() == 17 && inlet.getAmount() == rate, "Repeated scans conserve every EU and share the wire budget");
        h.runAfterDelay(1, () -> {
            sink.tick();
            h.assertTrue(feeder.getAmount() == 0 && inlet.getAmount() == rate + 17, "Partial supply transfers exactly the remainder");
            var cell = sink.getEnergyComponent();
            cell.insertEu(cell.getRemainingCapacity() - 9, Simulation.ACT);
            h.assertTrue(feeder.receive(23, false) == 23, "Refill the finite source");
            sink.tick();
            sink.tick();
            h.assertTrue(inlet.getAmount() == inlet.getCapacity() && feeder.getAmount() == 14,
                    "A full receiver leaves the undelivered EU at the source");
            h.succeed();
        });
    }

    private static void aim(GameTestHelper h) {
        var p = new BlockPos(4, 4, 4);
        var sink = place(h, p, TechTier.LV, PowerIntake.COUPLER);
        sink.link(MachineCasings.STEEL);
        var abs = h.absolutePos(p);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, BuiltInRegistries.ITEM.get(MI.id("wrench")).getDefaultInstance());
        player.setShiftKeyDown(true);
        for (var face : Direction.values()) {
            var hit = new BlockHitResult(Vec3.atCenterOf(abs).relative(face, 0.5), face, abs, false);
            h.assertTrue(sink.useWrench(player, InteractionHand.MAIN_HAND, hit) && sink.orientation.outputDirection == face
                    && port(h, p, face) == null && port(h, p, face.getOpposite()) != null, "Aim aperture " + face);
            var end = p.relative(face, 2);
            var source = stockOutput(h, end, TechTier.LV, face.getOpposite());
            source.getEnergyComponent().insertEu(1, Simulation.ACT);
            sink.tick();
            h.assertTrue(source.getEnergyComponent().getEu() == 0, "Draw one EU from " + face);
            h.setBlock(end, Blocks.AIR);
        }
        h.assertTrue(sink.getEnergyComponent().getEu() == 6, "All six aimed transfers must be accounted for");
        h.succeed();
    }

    private static void range(GameTestHelper h) {
        var p = new BlockPos(2, 3, 3);
        var sink = place(h, p, TechTier.LV, PowerIntake.COUPLER);
        sink.orientation.outputDirection = Direction.EAST;
        sink.link(MachineCasings.STEEL);
        var end = p.east(PowerIntake.LINK_RANGE);
        var beyond = end.east();
        var out = stockOutput(h, beyond, TechTier.LV, Direction.WEST);
        out.getEnergyComponent().insertEu(4_096, Simulation.ACT);
        sink.tick();
        h.assertTrue(sink.getEnergyComponent().getEu() == 0, "Stop at the range limit");
        h.setBlock(beyond, Blocks.AIR);
        var wrong = stockOutput(h, end, TechTier.MV, Direction.WEST);
        wrong.getEnergyComponent().insertEu(4_096, Simulation.ACT);
        sink.tick();
        h.assertTrue(wrong.getEnergyComponent().getEu() == 4_096, "Reject incompatible output voltage");
        var source = stockOutput(h, end, TechTier.LV, Direction.EAST);
        source.getEnergyComponent().insertEu(4_096, Simulation.ACT);
        sink.tick();
        h.assertTrue(source.getEnergyComponent().getEu() == 4_096, "Reject the back of an output");
        source.orientation.outputDirection = Direction.WEST;
        h.setBlock(p.east(2), Blocks.GLASS);
        sink.tick();
        h.assertTrue(source.getEnergyComponent().getEu() == 4_096, "Glass also interrupts the air gap");
        h.setBlock(p.east(2), Blocks.AIR);
        sink.tick();
        h.assertTrue(sink.getEnergyComponent().getEu() == 2_048 && source.getEnergyComponent().getEu() == 2_048,
                "One LV rated transfer from a native output 16 blocks away");
        h.succeed();
    }

    private static EnergyHatch stockOutput(GameTestHelper h, BlockPos pos, TechTier tier, Direction face) {
        var id = tier == TechTier.ST ? MIB.id("st_energy_output_hatch") : MI.id(tier.idName() + "_energy_output_hatch");
        h.setBlock(pos, BuiltInRegistries.BLOCK.get(id));
        EnergyHatch source = h.getBlockEntity(pos);
        source.orientation.outputDirection = face;
        return source;
    }

    private static void wiredCircuits(GameTestHelper h, TechTier tier, int circuits, ResourceLocation cable) {
        var p = new BlockPos(4, 3, 4);
        var bus = place(h, p, tier, PowerIntake.BUSBAR);
        long networkRate = MIBCableTiers.of(tier).getMaxTransfer();
        long seed = 40 * networkRate;
        var sources = new ArrayList<EnergyHatch>();
        for (var face : List.of(Direction.EAST, Direction.WEST).subList(0, circuits)) {
            var pos = p.relative(face, 2);
            var source = stockOutput(h, pos, tier, face.getOpposite());
            source.getEnergyComponent().insertEu(seed, Simulation.ACT);
            sources.add(source);
            var spool = BuiltInRegistries.ITEM.get(cable).getDefaultInstance();
            MIBEvPowerGameTests.usePipeItem(h, p, face, spool);
            MIBEvPowerGameTests.usePipeItem(h, pos, face.getOpposite(), spool);
        }
        h.runAfterDelay(8, () -> {
            long before = bus.getEnergyComponent().getEu();
            h.assertTrue(before > 0, "Live cable must start supplying EU");
            h.runAfterDelay(4, () -> {
                long after = bus.getEnergyComponent().getEu();
                long left = sources.stream().mapToLong(s -> s.getEnergyComponent().getEu()).sum();
                h.assertTrue(after - before == circuits * networkRate * 4 && left + after == circuits * seed,
                        "Each isolated cable network transfers its own rate, debit equals delivered EU: " + (after-before));
                MIB.LOGGER.info("MIB {} busbar: {} physical circuits delivered {} EU in four ticks", tier, circuits, after - before);
                h.succeed();
            });
        });
    }
}
