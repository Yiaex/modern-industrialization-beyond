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
    private static final BlockPos QUANTUM_CONTROLLER = new BlockPos(3, 3, 2);
    private static final ResourceLocation QUANTUM_RECIPE = MI.id("electric_age/upgrades/quantum");

    private MIBOverclockGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> tests() {
        return List.of(test("native_controller_menu_upgrades", MIBOverclockGameTests::controllerUpgradeSlot),
                test("native_one_tick_and_partial_restart", MIBOverclockGameTests::nativeMacerator),
                test("native_quantum_stacks_and_paid_work", MIBOverclockGameTests::nativeQuantumStacks),
                test("large_quantum_single_and_st_power", h -> largeQuantumStack(h, 1, 7)),
                test("large_quantum_63_and_st_power", h -> largeQuantumStack(h, 63, 492)),
                test("large_quantum_stack_and_st_power", h -> largeQuantumStack(h, 64, 500)),
                test("large_quantum_physical_limits", MIBOverclockGameTests::physicalQuantumLimits),
                test("large_quantum_below_one_tick", MIBOverclockGameTests::quantumBelowOneTick),
                test("large_two_recipes_share_overclock_power", MIBOverclockGameTests::sharedOverclockPower),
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

    private static MIBGameTests.AssemblerRig quantumAssembler(GameTestHelper h, TechTier casing, int modules, Player player) {
        var rig = MIBGameTests.buildLargeAssembler(h, QUANTUM_CONTROLLER, casing, TechTier.LV);
        h.setBlock(QUANTUM_CONTROLLER.offset(0, -1, 1), MIBEnergyHatches.ST_ENERGY.input().block().get());
        MIBEndgameGameTests.reform(h, rig.controller(), casing);
        var quantum = BuiltInRegistries.ITEM.get(MI.id("quantum_upgrade"));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(quantum, modules));
        use(h, QUANTUM_CONTROLLER, player);
        h.assertTrue(player.getMainHandItem().isEmpty() && rig.controller().getOverclockBonusEu() == modules * QUANTUM_EU,
                "Install the rated upgrades in the formed controller");
        rig.controller().getUserConfig().setLockedRecipeId(QUANTUM_RECIPE);
        return rig;
    }

    private static void controllerUpgradeSlot(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var ctrl = quantumAssembler(h, TechTier.ST, 64, player).controller();
        var registries = h.getLevel().registryAccess();
        var stored = ctrl.saveWithoutMetadata(registries);
        ctrl.loadWithComponents(stored, registries);
        var menu = ctrl.createMenu(2, player.getInventory(), player);
        var quantum = BuiltInRegistries.ITEM.get(MI.id("quantum_upgrade"));
        var upgrade = menu.slots.stream().filter(s -> s.getItem().is(quantum)).findFirst().orElseThrow();
        h.assertTrue(menu instanceof aztech.modern_industrialization.machines.gui.MachineMenuServer
                && upgrade.isActive() && upgrade.getItem().getCount() == 64
                && !upgrade.mayPlace(Items.DIRT.getDefaultInstance()), "Native menu shows the restored stack and filters upgrades");
        menu.quickMoveStack(player, upgrade.index);
        h.assertTrue(upgrade.getItem().isEmpty() && ctrl.getOverclockBonusEu() == 0, "Shift-click removes the installed upgrades");
        var from = menu.slots.stream().filter(s -> s.container == player.getInventory() && s.getItem().is(quantum))
                .findFirst().orElseThrow();
        h.assertTrue(from.getItem().getCount() == 64, "Return all modules to the player");
        menu.quickMoveStack(player, from.index);
        h.assertTrue(from.getItem().isEmpty() && upgrade.getItem().getCount() == 64 && ctrl.getOverclockBonusEu() == 64 * QUANTUM_EU,
                "Shift-click reinstalls exactly the original stack and restores its power");
        h.succeed();
    }

    private static void largeQuantumStack(GameTestHelper h, int modules, int completed) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var rig = quantumAssembler(h, TechTier.ST, modules, player);
        var ctrl = rig.controller();
        var energy = ctrl.getEnergyComponents().getFirst();
        var quantum = BuiltInRegistries.ITEM.get(MI.id("quantum_upgrade"));
        if (modules == 64) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(quantum));
            use(h, QUANTUM_CONTROLLER, player);
            h.assertTrue(player.getMainHandItem().getCount() == 1 && ctrl.getOverclockBonusEu() == 64 * QUANTUM_EU,
                    "The 65th upgrade stays in the player's hand");
        }
        var recipe = RecipeLookupCache.getById(h.getLevel(), MIMachineRecipeTypes.ASSEMBLER, QUANTUM_RECIPE).value();
        int order = 502;
        var queue = ctrl.getThreadScheduler().enqueueTask(QUANTUM_RECIPE, order, MIBGameTests.buildIsolatedPoolForRecipe(recipe, order));
        long cost = recipe.getTotalEu();
        long supply = energy.insertEu(order * cost + 99, Simulation.ACT);
        ctrl.tick();
        var engine = ctrl.getProcessingEngine();
        long spent = 2 * (recipe.eu + modules * QUANTUM_EU);
        int unstarted = order - completed - 1;
        h.assertTrue(spent > ctrl.getStructureCapabilities().structureMaxEuPerTick() && supply - energy.getEu() == spent
                        && engine.getLastTickTotalPower() == spent && ctrl.getThreadScheduler().getSlot(0).getLastTickPower() == spent
                        && engine.getLastTickCompletedOperations() == completed
                        && MIBGameTests.countItemInHatch(rig.itemOutput(), ItemVariant.of(quantum)) == completed
                        && engine.getActiveBatch() != null && engine.getActiveBatch().getBatchParallel() == 1
                        && engine.getActiveBatch().getUsedEnergy() == spent - cost * completed,
                "Cold ST assembler with " + modules + " modules must deliver " + completed + " and pay the exact fractional next copy");
        var remaining = MIBGameTests.buildIsolatedPoolForRecipe(recipe, unstarted);
        h.assertTrue(queue.getPendingOperations() == unstarted && queue.getIsolatedInputs().getItems().equals(remaining.getItems())
                        && queue.getIsolatedInputs().getFluids().equals(remaining.getFluids()),
                "Every started operation reserves exactly its own items and fluid");
        MIB.LOGGER.info("ST assembler with {} Quantum Upgrades: {} outputs, {} EU drawn, {} EU toward the next operation",
                modules, engine.getLastTickCompletedOperations(), engine.getLastTickTotalPower(), engine.getActiveBatch().getUsedEnergy());
        for (int i = 0; i < 80 && (engine.getActiveBatch() != null || queue.getPendingOperations() > 0); i++) ctrl.tick();
        h.assertTrue(engine.getActiveBatch() == null && queue.getIsolatedInputs().isEmpty() && energy.getEu() == 99
                        && MIBGameTests.countItemInHatch(rig.itemOutput(), ItemVariant.of(quantum)) == order,
                "The finished order consumes exactly 502 sets of materials and 502 recipe energy costs");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        use(h, QUANTUM_CONTROLLER, player);
        h.assertTrue(player.getMainHandItem().is(quantum) && player.getMainHandItem().getCount() == modules
                        && ctrl.getOverclockBonusEu() == 0, "Return every installed upgrade once");
        h.succeed();
    }

    private static MachineRecipe loadQuantumInputs(GameTestHelper h, MIBGameTests.AssemblerRig rig, int copies) {
        var recipe = RecipeLookupCache.getById(h.getLevel(), MIMachineRecipeTypes.ASSEMBLER, QUANTUM_RECIPE).value();
        MIBGameTests.loadRecipeInputs(rig.itemInput(), recipe, copies);
        var fluid = recipe.fluidInputs.getFirst();
        MIBZpmPlasmaGameTests.fill(h, rig.fluidInput().getInventory().fluidStorage.fluidHandler,
                fluid.fluid().getStacks()[0].copyWithAmount(Math.toIntExact(fluid.amount() * copies)));
        return recipe;
    }

    private static void assertQuantumInputs(GameTestHelper h, MIBGameTests.AssemblerRig rig, MachineRecipe recipe, int copies) {
        for (var input : recipe.itemInputs) {
            var variant = ItemVariant.of(input.ingredient().getItems()[0]);
            h.assertTrue(MIBGameTests.countItemInHatch(rig.itemInput(), variant) == (long) copies * input.amount(),
                    "Incorrect remaining " + variant + " for " + copies + " unstarted operations");
        }
        h.assertTrue(rig.fluidInput().getInventory().getFluidStacks().getFirst().getAmount() == copies * recipe.fluidInputs.getFirst().amount(),
                "UU consumption matches the number of started operations");
    }

    private static void physicalQuantumLimits(GameTestHelper h) {
        var rig = quantumAssembler(h, TechTier.ST, 64, h.makeMockPlayer(GameType.SURVIVAL));
        var ctrl = rig.controller();
        var engine = ctrl.getProcessingEngine();
        var energy = ctrl.getEnergyComponents().getFirst();
        var recipe = loadQuantumInputs(h, rig, 32);
        long cost = recipe.getTotalEu();
        long supply = energy.insertEu(36 * cost, Simulation.ACT);
        var slots = rig.itemOutput().getInventory().getItemStacks();
        for (var slot : slots) {
            slot.setKey(ItemVariant.of(Items.COBBLESTONE));
            slot.setAmount(64);
        }
        slots.getFirst().setKey(recipe.itemOutputs.getFirst().variant());
        slots.getFirst().setAmount(61);
        ctrl.tick();
        ctrl.tick();
        h.assertTrue(slots.getFirst().getAmount() == 64 && engine.getActiveBatch() == null && engine.getLastTickTotalPower() == 0
                        && supply - energy.getEu() == 3 * cost, "Three free output spaces admit exactly three paid jobs");
        assertQuantumInputs(h, rig, recipe, 29);
        for (var slot : slots) slot.empty();
        long limit = 10 * cost + cost / 2;
        ctrl.getUserConfig().setPowerCapEuPerTick(limit);
        ctrl.tick();
        h.assertTrue(engine.getLastTickTotalPower() == limit && engine.getLastTickCompletedOperations() == 10
                        && engine.getActiveBatch() != null && engine.getActiveBatch().getUsedEnergy() == cost / 2,
                "A manual EU/t limit above hardware rating funds ten recipes and half of the next one");
        assertQuantumInputs(h, rig, recipe, 18);
        engine.loadNbt(engine.toNbt(h.getLevel().registryAccess()), h.getLevel().registryAccess());
        ctrl.getUserConfig().setPowerCapEuPerTick(0);
        energy.consumeEu(energy.getEu() - cost / 2, Simulation.ACT);
        ctrl.tick();
        h.assertTrue(energy.getEu() == 0 && engine.getLastTickCompletedOperations() == 1 && engine.getActiveBatch() == null,
                "After reload, the last half-recipe of stored EU finishes exactly the reserved job");
        ctrl.tick();
        assertQuantumInputs(h, rig, recipe, 18);
        long refill = energy.insertEu(20 * cost, Simulation.ACT);
        ctrl.tick();
        h.assertTrue(engine.getLastTickCompletedOperations() == 18 && engine.getLastTickTotalPower() == 18 * cost
                        && refill - energy.getEu() == 18 * cost && engine.getActiveBatch() == null
                        && MIBGameTests.countItemInHatch(rig.itemOutput(), recipe.itemOutputs.getFirst().variant()) == 29,
                "Physical stock limits the final tick to the remaining eighteen copies");
        assertQuantumInputs(h, rig, recipe, 0);
        h.succeed();
    }

    private static void quantumBelowOneTick(GameTestHelper h) {
        var rig = quantumAssembler(h, TechTier.QT, 64, h.makeMockPlayer(GameType.SURVIVAL));
        var ctrl = rig.controller();
        var recipe = loadQuantumInputs(h, rig, 4);
        var energy = ctrl.getEnergyComponents().getFirst();
        long supply = energy.insertEu(4 * recipe.getTotalEu(), Simulation.ACT);
        long cap = ctrl.getStructureCapabilities().structureMaxEuPerTick();
        ctrl.tick();
        var engine = ctrl.getProcessingEngine();
        h.assertTrue(engine.getLastTickTotalPower() == cap && engine.getLastTickCompletedOperations() == 0,
                "A QT casing cannot run this recipe in one tick even with 64 upgrades and an ST hatch");
        for (int i = 0; i < 4; i++) ctrl.tick();
        h.assertTrue(engine.getLastTickCompletedOperations() == 2 && engine.getActiveBatch() == null
                        && supply - energy.getEu() == 2 * recipe.getTotalEu()
                        && MIBGameTests.countItemInHatch(rig.itemOutput(), recipe.itemOutputs.getFirst().variant()) == 2,
                "Finishing a multi-tick batch with spare EU cannot open the one-tick overflow path");
        assertQuantumInputs(h, rig, recipe, 2);
        h.succeed();
    }

    private static void sharedOverclockPower(GameTestHelper h) {
        var rig = MIBGameTests.buildLargeAssembler(h, QUANTUM_CONTROLLER, TechTier.IV, TechTier.LV, TechTier.IV);
        var ctrl = rig.controller();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MIBMaterials.IV_OVERCLOCK_UPGRADE.get(), 64));
        use(h, QUANTUM_CONTROLLER, player);
        var recipes = List.of(MI.id("electric_age/upgrades/turbo"), MI.id("electric_age/upgrades/highly_advanced")).stream()
                .map(id -> RecipeLookupCache.getById(h.getLevel(), MIMachineRecipeTypes.ASSEMBLER, id)).toList();
        for (var holder : recipes) {
            ctrl.getThreadScheduler().enqueueTask(holder.id(), 64, MIBGameTests.buildIsolatedPoolForRecipe(holder.value(), 64));
        }
        long limit = 300_001;
        ctrl.getUserConfig().setPowerCapEuPerTick(limit);
        var energy = rig.energyInput().getEnergyComponent();
        long supply = energy.insertEu(2 * limit, Simulation.ACT);
        ctrl.tick();
        long accounted = 0;
        for (var holder : recipes) {
            var recipe = holder.value();
            long completed = ctrl.getMemoryDatabase().getEntry(holder.id()).orElseThrow().totalOperationsCompleted();
            var output = recipe.itemOutputs.getFirst();
            h.assertTrue(completed > 2 && MIBGameTests.countItemInHatch(rig.itemOutput(), output.variant()) == completed * output.amount(),
                    "Each thread delivers paid copies of its own order");
            accounted += completed * recipe.getTotalEu();
        }
        for (var slot : ctrl.getThreadScheduler().getSlots()) {
            if (slot.getActiveBatch() != null) accounted += slot.getActiveBatch().getUsedEnergy();
        }
        h.assertTrue(limit > ctrl.getStructureCapabilities().structureMaxEuPerTick() && accounted == limit
                        && supply - energy.getEu() == limit && ctrl.getProcessingEngine().getLastTickTotalPower() == limit,
                "Two threads share one above-base EU/t budget, including both fractional operations");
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
