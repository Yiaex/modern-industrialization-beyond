package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.machines.blockentities.ElectricCraftingMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.components.CasingComponent;
import aztech.modern_industrialization.machines.components.CrafterComponent;
import aztech.modern_industrialization.machines.components.UpgradeComponent;
import aztech.modern_industrialization.machines.init.MIMachineRecipeTypes;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import aztech.modern_industrialization.util.Simulation;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.energy.MIBEnergyHatches;
import com.mib.modern_industrialization_beyond.material.MIBMaterials;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.recipe.condition.MinTierProcessCondition;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import com.mib.modern_industrialization_beyond.smallmachine.MIBSmallMachines;
import com.mib.modern_industrialization_beyond.smallmachine.SmallElectricMineralMachineBlockEntity;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMachineType;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMachineUpgradeType;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(MIB.ID)
public final class MIBOverclockGameTests {
    private static final long QUANTUM_EU = 2_048_000_000L;

    private MIBOverclockGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> tests() {
        return List.of(test("native_one_tick_and_partial_restart", MIBOverclockGameTests::nativeMacerator),
                test("native_quantum_stacks_and_paid_work", MIBOverclockGameTests::nativeQuantumStacks),
                test("large_quantum_stack_and_st_power", MIBOverclockGameTests::largeQuantumStack),
                test("quantum_stack_with_energy_specialization", MIBOverclockGameTests::quantumSpecialization),
                test("small_machine_fluid_and_per_craft_callbacks", MIBOverclockGameTests::smallWasher),
                test("large_physical_fraction_and_limits", h -> largeAssembler(h, false)),
                test("large_queued_fraction_and_limits", h -> largeAssembler(h, true)),
                test("upgrade_data_and_stage_recipes", MIBOverclockGameTests::upgradeRecipes),
                new TestFunction("defaultBatch", MIB.ID + ".overclock_craft_all_stages", MIB.id("empty_fusion_plant").toString(),
                        Rotation.NONE, 200, 0, true, false, 1, 1, false, MIBOverclockGameTests::craftUpgradeChain));
    }

    private static TestFunction test(String name, Consumer<GameTestHelper> body) {
        return new TestFunction("defaultBatch", MIB.ID + ".overclock_" + name, MIB.id("empty").toString(),
                Rotation.NONE, 200, 0, true, false, 1, 1, false, body);
    }

    private static void use(GameTestHelper h, BlockPos rel, Player player) {
        var p = h.absolutePos(rel);
        h.getLevel().getBlockState(p).useItemOn(player.getMainHandItem(), h.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(p), Direction.NORTH, p, false));
    }

    private static void feed(GameTestHelper h, ElectricCraftingMachineBlockEntity machine, Item item, int n) {
        var items = machine.getInventory().itemStorage.itemHandler;
        h.assertTrue(items.insertItem(0, new ItemStack(item, n), false).isEmpty(), "Machine accepts real input");
    }

    private static long savedWork(GameTestHelper h, CrafterComponent crafter) {
        var tag = new CompoundTag();
        crafter.writeNbt(tag, h.getLevel().registryAccess());
        return tag.getLong("usedEnergy");
    }

    private static void nativeMacerator(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        var block = BuiltInRegistries.BLOCK.get(MI.id("electric_macerator"));
        h.setBlock(pos, block);
        ElectricCraftingMachineBlockEntity m = h.getBlockEntity(pos);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(MI.id("highly_advanced_upgrade"))));
        use(h, pos, player);
        h.assertTrue(player.getMainHandItem().isEmpty() && m.getMaxRecipeEu() == 544, "Native upgrade slot grants +512 EU/t");
        m.getEnergyComponent().insertEu(3_200, Simulation.ACT);
        feed(h, m, Items.COAL, 1);
        var crafter = m.getCrafterComponent();
        var output = crafter.getInventory().getItemOutputs().getFirst();
        m.tick();
        h.assertTrue(output.getAmount() == 0 && savedWork(h, crafter) == 8, "A cold native crafter still warms up normally");
        for (int i = 1; i < 25; i++) m.tick();
        h.assertTrue(output.getAmount() == 1, "One native coal recipe costs 200 EU");
        output.empty();
        crafter.increaseEfficiencyTicks(600);
        feed(h, m, Items.COAL, 16);
        long energy = m.getEnergyComponent().getEu();
        m.tick();
        h.assertTrue(output.getAmount() == 2 && savedWork(h, crafter) == 144
                        && energy - m.getEnergyComponent().getEu() == 544
                        && crafter.getInventory().getItemInputs().getFirst().getAmount() == 13,
                "544 EU must settle two coal and reserve a third with 144 EU paid");
        var saved = m.saveWithoutMetadata(h.getLevel().registryAccess());
        h.setBlock(pos, Blocks.AIR);
        h.setBlock(pos, block);
        m = h.getBlockEntity(pos);
        m.loadWithComponents(saved, h.getLevel().registryAccess());
        crafter = m.getCrafterComponent();
        output = crafter.getInventory().getItemOutputs().getFirst();
        h.assertTrue(savedWork(h, crafter) == 144 && m.getMaxRecipeEu() == 544, "Restore paid fraction and module");
        m.tick();
        h.assertTrue(output.getAmount() == 5 && savedWork(h, crafter) == 88, "Two ticks settle five and pay 88 EU on the sixth");
        // Leave a single delivery slot; no energy or coal for a seventh operation may be taken.
        var outputs = crafter.getInventory().getItemOutputs();
        for (int i = 1; i < outputs.size(); i++) {
            outputs.get(i).setKey(ItemVariant.of(Items.COBBLESTONE));
            outputs.get(i).setAmount(64);
        }
        output.setAmount(63);
        energy = m.getEnergyComponent().getEu();
        long input = crafter.getInventory().getItemInputs().getFirst().getAmount();
        m.tick();
        h.assertTrue(output.getAmount() == 64 && energy - m.getEnergyComponent().getEu() == 112
                        && crafter.getInventory().getItemInputs().getFirst().getAmount() == input,
                "Full outputs must stop after the last 112 EU; drawn=" + (energy - m.getEnergyComponent().getEu())
                        + ", slot=" + output.getAmount() + ", remaining inputs=" + crafter.getInventory().getItemInputs().getFirst().getAmount());
        output.empty();
        m.components.getOrThrow(UpgradeComponent.class).setStackServer(m, MIBMaterials.IV_OVERCLOCK_UPGRADE.toStack());
        m.components.getOrThrow(CasingComponent.class).setCasingServer(m,
                new ItemStack(BuiltInRegistries.ITEM.get(MIB.id("iv_machine_hull"))));
        feed(h, m, Items.COAL, 32);
        m.getEnergyComponent().insertEu(20_000, Simulation.ACT);
        crafter.increaseEfficiencyTicks(600);
        energy = m.getEnergyComponent().getEu();
        m.tick();
        h.assertTrue(output.getAmount() == 20 && savedWork(h, crafter) == 128
                        && energy - m.getEnergyComponent().getEu() == 4_128, "Native deterministic bulk path settles twenty copies");
        var longWork = new CompoundTag();
        var registries = h.getLevel().registryAccess();
        crafter.writeNbt(longWork, registries);
        longWork.putLong("usedEnergy", 3_000_000_000L);
        longWork.putLong("recipeEnergy", 4_000_000_000L);
        longWork.putLong("recipeMaxEu", 3_500_000_000L);
        crafter.readNbt(longWork, registries, false);
        var restored = new CompoundTag();
        crafter.writeNbt(restored, registries);
        h.assertTrue(restored.getLong("usedEnergy") == 3_000_000_000L && restored.getLong("recipeEnergy") == 4_000_000_000L
                        && restored.getLong("recipeMaxEu") == 3_500_000_000L, "Native paid work survives a long-valued NBT round trip");
        h.succeed();
    }

    private static void nativeQuantumStacks(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        var block = BuiltInRegistries.BLOCK.get(MI.id("assembler"));
        var quantum = BuiltInRegistries.ITEM.get(MI.id("quantum_upgrade"));
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var registries = h.getLevel().registryAccess();
        var recipe = RecipeLookupCache.getById(h.getLevel(), MIMachineRecipeTypes.ASSEMBLER, MI.id("electric_age/upgrades/quantum")).value();
        h.assertTrue(quantum.getDefaultMaxStackSize() == 64, "Native quantum item stacks to 64");

        for (int modules = 1; modules <= 2; modules++) {
            h.setBlock(pos, Blocks.AIR);
            h.setBlock(pos, block);
            ElectricCraftingMachineBlockEntity m = h.getBlockEntity(pos);
            m.components.getOrThrow(CasingComponent.class).setCasingServer(m,
                    BuiltInRegistries.ITEM.get(MIB.id("st_machine_hull")).getDefaultInstance());
            var upgrades = m.components.getOrThrow(UpgradeComponent.class);
            // Older saves stored an ordinary singleton without a max-stack-size component patch.
            var oldItem = new CompoundTag();
            oldItem.putString("id", MI.id("quantum_upgrade").toString());
            oldItem.putInt("count", 1);
            var oldSlot = new CompoundTag();
            oldSlot.put("upgradesItemStack", oldItem);
            upgrades.readNbt(oldSlot, registries, false);
            if (modules == 2) {
                player.setItemInHand(InteractionHand.MAIN_HAND, quantum.getDefaultInstance());
                use(h, pos, player);
                h.assertTrue(player.getMainHandItem().isEmpty(), "Legacy singleton accepts a second module");
            }
            long ceiling = modules * QUANTUM_EU + 32;
            h.assertTrue(m.getMaxRecipeEu() == ceiling, "Native power ceiling includes every installed quantum upgrade");
            int slot = 0;
            for (var in : recipe.itemInputs) {
                var stack = in.ingredient().getItems()[0].copyWithCount(in.amount() * 8);
                h.assertTrue(m.getInventory().itemStorage.itemHandler.insertItem(slot++, stack, false).isEmpty(), "Load eight quantum recipes");
            }
            var liquid = recipe.fluidInputs.getFirst();
            var fluid = liquid.fluid().getStacks()[0].copyWithAmount(Math.toIntExact(liquid.amount() * 8));
            h.assertTrue(m.getInventory().fluidStorage.fluidHandler.fill(fluid, IFluidHandler.FluidAction.EXECUTE) == fluid.getAmount(),
                    "Load the eight portions of UU matter");
            var energy = m.getEnergyComponent();
            long total = 8 * recipe.getTotalEu();
            h.assertTrue(energy.insertEu(total, Simulation.ACT) == total, "ST hull buffers the full test load");
            m.tick();
            var crafter = m.getCrafterComponent();
            long warmup = total - energy.getEu();
            h.assertTrue(warmup == recipe.eu, "Cold start pays the native base cost");
            crafter.increaseEfficiencyTicks(600);
            m.tick();
            long spent = warmup + ceiling;
            var output = crafter.getInventory().getItemOutputs().getFirst();
            h.assertTrue(total - energy.getEu() == spent && output.getResource().isOf(quantum)
                            && output.getAmount() == spent / recipe.getTotalEu() && output.getAmount() == 4 * modules - 1
                            && savedWork(h, crafter) == spent % recipe.getTotalEu(),
                    "One / two quantum upgrades finish three / seven real recipes and retain the exact paid remainder");
            if (modules == 2) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(quantum, 63));
                use(h, pos, player);
                h.assertTrue(upgrades.getDrop().getCount() == 64 && player.getMainHandItem().getCount() == 1,
                        "Only 62 additional modules fit in the slot");
                var saved = m.saveWithoutMetadata(registries);
                h.setBlock(pos, Blocks.AIR);
                h.setBlock(pos, block);
                ElectricCraftingMachineBlockEntity restored = h.getBlockEntity(pos);
                restored.loadWithComponents(saved, registries);
                h.assertTrue(restored.getMaxRecipeEu() == 64 * QUANTUM_EU + 32
                                && savedWork(h, restored.getCrafterComponent()) == spent % recipe.getTotalEu(),
                        "A full stack and the partly paid quantum recipe survive reload");
            }
        }
        h.succeed();
    }

    private static void largeQuantumStack(GameTestHelper h) {
        var pos = new BlockPos(3, 3, 2);
        var rig = MIBGameTests.buildLargeAssembler(h, pos, TechTier.ST, TechTier.LV);
        var ctrl = rig.controller();
        var hatchPos = pos.offset(0, -1, 1);
        h.setBlock(hatchPos, MIBEnergyHatches.ST_ENERGY.input().block().get());
        MIBEndgameGameTests.reform(h, ctrl, TechTier.ST);
        var energy = ((EnergyHatch) h.getBlockEntity(hatchPos)).getEnergyComponent();
        var quantum = BuiltInRegistries.ITEM.get(MI.id("quantum_upgrade"));
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(quantum, 63));
        use(h, pos, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(quantum, 2));
        use(h, pos, player);
        h.assertTrue(ctrl.getOverclockBonusEu() == 64 * QUANTUM_EU && player.getMainHandItem().getCount() == 1,
                "MIB controller installs a full stack and leaves the 65th item");
        var id = MI.id("electric_age/upgrades/quantum");
        var recipe = RecipeLookupCache.getById(h.getLevel(), MIMachineRecipeTypes.ASSEMBLER, id).value();
        ctrl.getUserConfig().setLockedRecipeId(id);
        MIBGameTests.loadRecipeInputs(rig.itemInput(), recipe, 8);
        var liquid = recipe.fluidInputs.getFirst();
        MIBZpmPlasmaGameTests.fill(h, rig.fluidInput().getInventory().fluidStorage.fluidHandler,
                liquid.fluid().getStacks()[0].copyWithAmount(Math.toIntExact(liquid.amount() * 8)));
        long supply = energy.insertEu(8 * recipe.getTotalEu(), Simulation.ACT);
        ctrl.tick();
        var engine = ctrl.getProcessingEngine();
        long cap = ctrl.getStructureCapabilities().structureMaxEuPerTick();
        var output = rig.itemOutput().getInventory().itemStorage.itemHandler.getStackInSlot(0);
        h.assertTrue(supply > cap && supply - energy.getEu() == cap && engine.getLastTickTotalPower() == cap
                        && output.is(quantum) && output.getCount() == cap / recipe.getTotalEu()
                        && engine.getActiveBatch() != null && engine.getActiveBatch().getUsedEnergy() == cap % recipe.getTotalEu(),
                "ST casing and LV core limit actual paid work to the structure's two lanes");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        use(h, pos, player);
        h.assertTrue(player.getMainHandItem().is(quantum) && player.getMainHandItem().getCount() == 64
                        && ctrl.getOverclockBonusEu() == 0, "Return the whole stack once");
        h.succeed();
    }

    private static void quantumSpecialization(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, MIBSmallMachines.blockOf(SmallMachineType.ORE_WASHER).get());
        SmallElectricMineralMachineBlockEntity machine = h.getBlockEntity(pos);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var quantum = BuiltInRegistries.ITEM.get(MI.id("quantum_upgrade"));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(quantum, 64));
        use(h, pos, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, MIBSmallMachines.upgradeOf(SmallMachineUpgradeType.ENERGY_MODULE).toStack());
        use(h, pos, player);
        machine.components.getOrThrow(CasingComponent.class).setCasingServer(machine,
                BuiltInRegistries.ITEM.get(MIB.id("st_machine_hull")).getDefaultInstance());
        h.assertTrue(machine.getMaxRecipeEu() == 2 * (64 * QUANTUM_EU + SmallMachineType.ORE_WASHER.baseMaxRecipeEu()),
                "Power specialization doubles the entire 64-bit quantum rating");
        var energy = machine.getEnergyComponent();
        energy.insertEu(7_000_000_000L, Simulation.ACT);
        h.assertTrue(machine.consumeEu(6_000_000_000L, Simulation.SIMULATE) == 6_000_000_000L && energy.getEu() == 7_000_000_000L,
                "Simulation previews the full discounted demand without withdrawing EU");
        h.assertTrue(machine.consumeEu(6_000_000_000L, Simulation.ACT) == 6_000_000_000L && energy.getEu() == 2_800_000_000L,
                "Six billion units of work draw exactly 4.2 billion EU at 70 percent");
        h.assertTrue(machine.consumeEu(6_000_000_000L, Simulation.ACT) == 4_000_000_000L && energy.getEu() == 0,
                "A short supply grants only its four billion units of paid work");
        h.succeed();
    }

    private static void smallWasher(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, MIBSmallMachines.blockOf(SmallMachineType.ORE_WASHER).get());
        SmallElectricMineralMachineBlockEntity m = h.getBlockEntity(pos);
        m.components.getOrThrow(UpgradeComponent.class).setStackServer(m, MIBMaterials.LUV_OVERCLOCK_UPGRADE.toStack());
        m.components.getOrThrow(CasingComponent.class).setCasingServer(m,
                new ItemStack(BuiltInRegistries.ITEM.get(MIB.id("luv_machine_hull"))));
        var raw = BuiltInRegistries.ITEM.get(MI.id("raw_nickel"));
        feed(h, m, raw, 8);
        m.getInventory().fluidStorage.fluidHandler.fill(new FluidStack(Fluids.WATER, 4_000), IFluidHandler.FluidAction.EXECUTE);
        long cost = 6_720;
        m.getEnergyComponent().insertEu(4 * cost, Simulation.ACT);
        m.tick();
        m.getCrafterComponent().increaseEfficiencyTicks(600);
        m.tick();
        h.assertTrue(m.getCompletedCycles() == 4 && m.getCrafterComponent().getInventory().getItemOutputs().getFirst().getAmount() == 12
                        && m.getCrafterComponent().getInventory().getFluidInputs().getFirst().getAmount() == 0
                        && m.getCrafterComponent().getInventory().getFluidOutputs().getFirst().getAmount() == 4_000
                        && m.getEnergyComponent().getEu() == 0,
                "Four real washer operations, four craft callbacks, four buckets of wastewater, all EU paid");
        h.succeed();
    }

    private static void largeAssembler(GameTestHelper h, boolean queued) {
        var pos = new BlockPos(3, 3, 2);
        var rig = MIBGameTests.buildLargeAssembler(h, pos, TechTier.IV, TechTier.LV);
        var c = rig.controller();
        var tank = BuiltInRegistries.ITEM.get(MI.id("bronze_tank"));
        var holder = RecipeLookupCache.getAll(h.getLevel(), MIMachineRecipeTypes.ASSEMBLER).stream().filter(r ->
                r.value().itemOutputs.size() == 1 && r.value().itemOutputs.getFirst().variant().getItem() == tank).findFirst().orElseThrow();
        long cost = holder.value().getTotalEu();
        long budget = 2 * cost + cost / 2;
        c.getUserConfig().setLockedRecipeId(holder.id());
        c.getUserConfig().setPowerCapEuPerTick(budget);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, MIBMaterials.IV_OVERCLOCK_UPGRADE.toStack());
        use(h, pos, player);
        h.assertTrue(player.getMainHandItem().isEmpty(), "Controller takes the survival upgrade");
        var power = rig.energyInput().getEnergyComponent();
        power.insertEu(20 * cost, Simulation.ACT);
        if (queued) {
            c.getThreadScheduler().enqueueTask(holder.id(), 5, MIBGameTests.buildIsolatedPoolForRecipe(holder.value(), 5));
        } else {
            MIBGameTests.loadRecipeInputs(rig.itemInput(), holder.value(), 9);
        }
        long initial = power.getEu();
        c.tick();
        var engine = c.getProcessingEngine();
        h.assertTrue(rig.itemOutput().getInventory().itemStorage.itemHandler.getStackInSlot(0).getCount() == 2
                        && engine.getActiveBatch() != null && engine.getActiveBatch().getUsedEnergy() == cost / 2
                        && initial - power.getEu() == budget && engine.getLastTickTotalPower() == budget,
                "Two hardware lanes and a half-paid third copy share one power cap, cost=" + cost);
        var saved = engine.toNbt(h.getLevel().registryAccess());
        engine.loadNbt(saved, h.getLevel().registryAccess());
        c.tick();
        h.assertTrue(rig.itemOutput().getInventory().itemStorage.itemHandler.getStackInSlot(0).getCount() == 5
                        && initial - power.getEu() == 5 * cost && engine.getActiveBatch() == null
                        && c.getMemoryDatabase().getEntry(holder.id()).orElseThrow().totalOperationsCompleted() == 5,
                "Reloading the fractional job yields five paid tanks across two ticks");
        if (queued) {
            c.tick();
            h.assertTrue(engine.getLastTickTotalPower() == 0 && c.getThreadScheduler().getTotalQueuedOperations() == 0,
                    "A five-operation queued order cannot schedule a sixth");
        } else {
            c.getUserConfig().setMaxParallelLimit(1);
            c.tick();
            h.assertTrue(engine.getLastTickTotalPower() == cost
                            && rig.itemOutput().getInventory().itemStorage.itemHandler.getStackInSlot(0).getCount() == 6,
                    "The manual operation limit takes priority");
            c.getUserConfig().setMaxParallelLimit(0);
            c.getUserConfig().setPowerCapEuPerTick(cost + cost / 2);
            c.tick();
            h.assertTrue(engine.getActiveBatch() != null, "The next batch has unfinished paid work");
            c.getUserConfig().setLockedRecipeId(MIB.id("test/another_recipe"));
            c.tick();
            h.assertTrue(rig.itemOutput().getInventory().itemStorage.itemHandler.getStackInSlot(0).getCount() == 8
                            && engine.getActiveBatch() == null && initial - power.getEu() == 8 * cost,
                    "A changed recipe lock lets already-reserved tanks finish and prevents a ninth start");
        }
        player.setShiftKeyDown(true);
        use(h, pos, player);
        h.assertTrue(player.getMainHandItem().is(MIBMaterials.IV_OVERCLOCK_UPGRADE.get())
                        && c.components.getOrThrow(UpgradeComponent.class).getDrop().isEmpty(),
                "Sneak-use returns the installed upgrade once");
        h.succeed();
    }

    private static void craftUpgradeChain(GameTestHelper h) {
        String[] controller = {"precision_manufacturing_center", "nano_manufacturing_center", "plasma_processing_center", "large_industrial_assembler"};
        ResourceLocation[] recipes = {MIB.id("precision_manufacturing/iv_overclock_upgrade"),
                MIB.id("nano_manufacturing/luv_overclock_upgrade"), MIB.id("plasma_processing/zpm_overclock_upgrade"),
                MI.id("electric_age/upgrades/quantum")};
        var previous = new ItemStack(BuiltInRegistries.ITEM.get(MI.id("highly_advanced_upgrade")), 8);
        for (int i = 0; i < controller.length; i++) {
            var id = MIB.id(controller[i]);
            var pos = new BlockPos(8 + 15 * i, 5, 7);
            var shape = UnifiedStructureRegistry.get(id).defaultVariant();
            var tier = TechTier.values()[TechTier.IV.ordinal() + i];
            var machine = MIBOverhaulPhase3GameTests.buildVariantInWorld(h, pos, id, shape, tier, TechTier.values()[tier.ordinal()-1],
                    null, tier == TechTier.ZPM ? ModuleBlocks.SUPERALLOY_COIL.get() : null);
            var ports = shape.cells().values().stream().filter(c -> c.role() == StructureSlotRole.CASING && c.allowsHatch())
                    .map(c -> StructureVariant.toWorldPos(pos, Direction.NORTH, c.relativePos())).limit(4).toList();
            h.setBlock(ports.get(0), MultiblockHatches.SUPERCONDUCTOR_ENERGY.input().asBlock());
            var energy = ((EnergyHatch) h.getBlockEntity(ports.get(0))).getEnergyComponent();
            var input = MIBZpmPlasmaGameTests.item(h, ports.get(1), true);
            var output = MIBZpmPlasmaGameTests.item(h, ports.get(2), false);
            var fluid = MIBZpmPlasmaGameTests.fluid(h, ports.get(3), true);
            MIBEndgameGameTests.reform(h, machine, tier);
            var recipe = RecipeLookupCache.getById(h.getLevel(), machine.getSupportedRecipeTypes(), recipes[i]).value();
            int copies = i == 3 ? 1 : 2;
            MIBZpmPlasmaGameTests.configure(machine, recipes[i], recipe.eu);
            int slot = 0;
            for (var ingredient : recipe.itemInputs) {
                var stack = ingredient.matches(previous) ? previous.split(ingredient.amount() * copies)
                        : ingredient.ingredient().getItems()[0].copyWithCount(ingredient.amount() * copies);
                h.assertTrue(stack.getCount() == ingredient.amount() * copies && input.insertItem(slot++, stack, false).isEmpty(),
                        "Load manufactured upgrade and stage components for " + id);
            }
            h.assertTrue(previous.isEmpty(), "All eight upgrades from preceding stage must be used");
            for (var ingredient : recipe.fluidInputs) {
                MIBZpmPlasmaGameTests.fill(h, fluid, ingredient.fluid().getStacks()[0].copyWithAmount(Math.toIntExact(ingredient.amount() * copies)));
            }
            long paid = 0;
            int required = recipe.itemOutputs.getFirst().amount() * copies;
            for (int t = 0; t <= recipe.duration * copies && output.getStackInSlot(0).getCount() < required; t++) {
                energy.insertEu(recipe.eu, Simulation.ACT);
                machine.tick();
                paid += machine.getProcessingEngine().getLastTickTotalPower();
            }
            previous = output.extractItem(0, required, false);
            h.assertTrue(previous.getCount() == required && previous.is(recipe.itemOutputs.getFirst().variant().getItem())
                            && paid == recipe.getTotalEu() * copies,
                    "Produce all stage upgrades in " + id + " with exactly " + recipe.getTotalEu() * copies + " EU, paid " + paid
                            + ", state " + machine.getProcessingEngine().getPauseReason());
        }
        h.assertTrue(previous.is(BuiltInRegistries.ITEM.get(MI.id("quantum_upgrade"))) && previous.getCount() == 1,
                "Deliver the final native Quantum Upgrade");
        h.succeed();
    }

    private static void upgradeRecipes(GameTestHelper h) {
        String[] names = {"modern_industrialization:basic_upgrade", "modern_industrialization:advanced_upgrade",
                "modern_industrialization:turbo_upgrade", "modern_industrialization:highly_advanced_upgrade",
                MIB.id("iv_overclock_upgrade").toString(), MIB.id("luv_overclock_upgrade").toString(),
                MIB.id("zpm_overclock_upgrade").toString(), "modern_industrialization:quantum_upgrade"};
        int[] rated = {2, 16, 64, 512, 4096, 32768, 262144, 2_048_000_000};
        String[] ids = {"precision_manufacturing/iv_overclock_upgrade", "nano_manufacturing/luv_overclock_upgrade",
                "plasma_processing/zpm_overclock_upgrade", "electric_age/upgrades/quantum"};
        for (int i = 0; i < names.length; i++) {
            Item upgrade = BuiltInRegistries.ITEM.get(ResourceLocation.parse(names[i]));
            h.assertTrue(UpgradeComponent.getExtraEu(upgrade) == rated[i], "Native data map rating: " + names[i]);
            if (i < 4) continue;
            var id = i == 7 ? MI.id(ids[3]) : MIB.id(ids[i - 4]);
            var holder = h.getLevel().getRecipeManager().byKey(id).orElseThrow();
            var recipe = (MachineRecipe) holder.value();
            var previous = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(names[i - 1])));
            var required = TechTier.values()[i];
            h.assertTrue(recipe.itemInputs.stream().anyMatch(in -> in.matches(previous))
                    && recipe.itemOutputs.getFirst().variant().getItem() == upgrade
                    && recipe.conditions.stream().anyMatch(condition -> condition instanceof MinTierProcessCondition gate
                            && gate.minTier() == required), "Recipe output, previous upgrade and stage: " + id);
        }
        h.succeed();
    }
}
