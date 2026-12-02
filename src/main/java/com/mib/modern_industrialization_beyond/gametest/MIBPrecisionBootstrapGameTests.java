package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(MIB.ID)
public final class MIBPrecisionBootstrapGameTests {
    private MIBPrecisionBootstrapGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> tests() {
        return List.of(new TestFunction("defaultBatch", MIB.ID + ".ev_assembly_to_luv_controller",
                MIB.id("empty_fusion_plant").toString(), Rotation.NONE, 35_000, 0, true, false, 1, 1, false,
                MIBPrecisionBootstrapGameTests::verify));
    }

    private record Station(BeyondMultiblockBlockEntity machine, IItemHandler input, IItemHandler output, IFluidHandler fluid) {}

    private static Station commission(GameTestHelper h, BlockPos pos, boolean cleanroom, Map<Item, Integer> stock) {
        var id = (cleanroom ? MIBMachines.PRECISION_MANUFACTURING_CENTER : MIBMachines.INDUSTRIAL_ASSEMBLY_LINE).block().getId();
        var shape = UnifiedStructureRegistry.get(id).defaultVariant();
        var tier = cleanroom ? TechTier.IV : TechTier.EV;
        var core = cleanroom ? TechTier.EV : TechTier.HV;
        var machine = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, pos, id, shape, tier, core, null, null);
        if (cleanroom) {
            var controller = take(h, stock, BuiltInRegistries.ITEM.get(id), 1);
            h.setBlock(pos, Block.byItem(controller.getItem()));
            machine = h.getBlockEntity(pos);
            machine.orientation.facingDirection = Direction.NORTH;
            int filters = 0;
            for (var cell : shape.cells().values()) {
                if (cell.role() != StructureSlotRole.SPECIAL_MODULE) continue;
                var filter = take(h, stock, item("cleanroom_filter_module"), 1);
                h.setBlock(StructureVariant.toWorldPos(pos, Direction.NORTH, cell.relativePos()), Block.byItem(filter.getItem()));
                filters++;
            }
            h.assertTrue(filters == 16, "Install exactly sixteen EV-produced cleanroom filters");
        }
        var power = pos.below();
        MIBZpmPlasmaGameTests.energy(h, power);
        var input = MIBZpmPlasmaGameTests.item(h, power.west(), true);
        var output = MIBZpmPlasmaGameTests.item(h, power.east(), false);
        var fluid = MIBZpmPlasmaGameTests.fluid(h, power.east(2), true);
        var generator = MIBEvPowerGameTests.buildNativeEvGenerator(h, pos.north(5).below());
        var cable = new ItemStack(BuiltInRegistries.ITEM.get(MI.id("annealed_copper_cable")));
        MIBEvPowerGameTests.usePipeItem(h, generator.outputPos(), Direction.SOUTH, cable);
        h.assertTrue(generator.outputPos().south(2).equals(power), "Real EV generator feeds the inlet");
        MIBEndgameGameTests.reform(h, machine, tier);
        MIBZpmPlasmaGameTests.fill(h, generator.fuel().fluidStorage.fluidHandler, new FluidStack(MIFluids.DIESEL.asFluid(), 32_000));
        return new Station(machine, input, output, fluid);
    }

    private static void verify(GameTestHelper h) {
        var stock = new HashMap<Item, Integer>();
        stock.put(BuiltInRegistries.ITEM.get(MI.id("highly_advanced_machine_hull")), 22);
        stock.put(BuiltInRegistries.ITEM.get(MI.id("processing_unit")), 80);
        stock.put(BuiltInRegistries.ITEM.get(MI.id("tungsten_plate")), 88);
        stock.put(BuiltInRegistries.ITEM.get(MI.id("titanium_plate")), 72);
        stock.put(BuiltInRegistries.ITEM.get(MI.id("air_intake")), 72);
        stock.put(BuiltInRegistries.ITEM.get(MI.id("silicon_ingot")), 24);
        stock.put(item("ev_parallel_core"), 2);
        stock.put(item("superalloy_coil"), 1);
        var station = new Station[]{commission(h, new BlockPos(8, 3, 7), false, stock)};
        var sequence = h.startSequence();
        stage(h, sequence, station, stock, "industrial_assembly_line/iv_machine_hull", 22);
        stage(h, sequence, station, stock, "industrial_assembly_line/cleanroom_filter_module", 18);
        stage(h, sequence, station, stock, "industrial_assembly_line/precision_manufacturing_center", 1);
        sequence.thenExecute(() -> station[0] = commission(h, new BlockPos(23, 3, 7), true, stock));
        stage(h, sequence, station, stock, "precision_manufacturing/high_purity_silicon_ingot", 12);
        stage(h, sequence, station, stock, "precision_manufacturing/monocrystalline_silicon_wafer", 6);
        stage(h, sequence, station, stock, "precision_manufacturing/photolithography_microprocessor", 12);
        stage(h, sequence, station, stock, "precision_manufacturing/iv_parallel_core", 1);
        stage(h, sequence, station, stock, "precision_manufacturing/iv_multicore_processor", 1);
        stage(h, sequence, station, stock, "precision_manufacturing/luv_machine_hull", 1);
        stage(h, sequence, station, stock, "precision_manufacturing/nano_manufacturing_center", 1);
        sequence.thenExecute(() -> {
            h.assertTrue(stock.getOrDefault(item("nano_manufacturing_center"), 0) == 1
                            && stock.getOrDefault(item("cleanroom_filter_module"), 0) == 0
                            && stock.getOrDefault(item("photolithography_microprocessor"), 0) == 0,
                    "All filters and chips must be allocated to the installed cleanroom and first LuV controller");
        }).thenSucceed();
    }

    private static Item item(String name) {
        return BuiltInRegistries.ITEM.get(MIB.id(name));
    }

    private static ItemStack take(GameTestHelper h, Map<Item, Integer> stock, Item item, int count) {
        int available = stock.getOrDefault(item, 0);
        h.assertTrue(count <= available, "Missing " + count + " of " + item + " in the preceding production stages");
        stock.put(item, available - count);
        return new ItemStack(item, count);
    }

    private static void stage(GameTestHelper h, GameTestSequence seq, Station[] current, Map<Item, Integer> stock, String path, int runs) {
        // Feed in small inventory lots. Each non-stackable air intake occupies its own slot.
        for (int remaining = runs; remaining > 0; remaining -= 2) {
            lot(h, seq, current, stock, MIB.id(path), Math.min(remaining, 2));
        }
    }

    private static void lot(GameTestHelper h, GameTestSequence seq, Station[] current, Map<Item, Integer> stock,
            ResourceLocation id, int runs) {
        var recipe = (MachineRecipe) h.getLevel().getRecipeManager().byKey(id).orElseThrow().value();
        var output = recipe.itemOutputs.getFirst();
        int total = output.amount() * runs;
        seq.thenExecute(() -> {
            var station = current[0];
            MIBZpmPlasmaGameTests.configure(station.machine, id, 4_096);
            for (var ingredient : recipe.itemInputs) {
                var in = ingredient.ingredient().getItems()[0].getItem();
                int remaining = runs * ingredient.amount();
                for (int slot = 0; remaining > 0 && slot < station.input.getSlots(); slot++) {
                    var sample = new ItemStack(in, Math.min(remaining, in.getDefaultMaxStackSize()));
                    int accepted = sample.getCount() - station.input.insertItem(slot, sample, true).getCount();
                    if (accepted == 0) continue;
                    h.assertTrue(station.input.insertItem(slot, take(h, stock, in, accepted), false).isEmpty(), "Load " + id);
                    remaining -= accepted;
                }
                h.assertTrue(remaining == 0, "Input hatch cannot fit " + remaining + " of " + in + " for " + id);
            }
            for (var ingredient : recipe.fluidInputs) {
                MIBZpmPlasmaGameTests.fill(h, station.fluid, ingredient.fluid().getStacks()[0].copyWithAmount(Math.toIntExact(ingredient.amount() * runs)));
            }
        }).thenWaitUntil(() -> {
            var stack = current[0].output.getStackInSlot(0);
            h.assertTrue(stack.is(output.variant().getItem()) && stack.getCount() == total,
                    "Await " + total + " from " + id + ", found " + stack + ", " + current[0].machine.getProcessingEngine().getPauseReason());
        }).thenExecute(() -> {
            var result = current[0].output.extractItem(0, total, false);
            h.assertTrue(result.getCount() == total, "Extract the completed stage " + id);
            stock.merge(result.getItem(), total, Integer::sum);
        });
    }
}
