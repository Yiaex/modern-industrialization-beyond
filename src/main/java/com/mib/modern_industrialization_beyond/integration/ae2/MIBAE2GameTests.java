package com.mib.modern_industrialization_beyond.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.crafting.pattern.AEProcessingPattern;
import appeng.crafting.inv.ListCraftingInventory;
import appeng.helpers.patternprovider.PatternContainer;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.init.MIMachineRecipeTypes;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.util.Simulation;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.integration.PatternRefundSavedData;
import com.mib.modern_industrialization_beyond.integration.PatternReturnAddress;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.machines.LargeAssemblerBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.processing.BatchState;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool;
import com.mib.modern_industrialization_beyond.scheduler.ThreadScheduler;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import org.jetbrains.annotations.Nullable;

/**
 * Isolated AE2 GameTests registered exclusively via RegisterGameTestsEvent inside MIBAE2Bootstrap
 * (never annotated with @GameTestHolder so NeoForge annotation scanning does not class-load appeng.* when AE2 is absent).
 */
public final class MIBAE2GameTests {
    private MIBAE2GameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateAe2Tests() {
        return List.of(
                test("ae2_provider_priority_visibility_and_return_gate", MIBAE2GameTests::providerSettings),
                test("ae2_cpu_dispatches_to_ranked_hatches", MIBAE2GameTests::rankedCpuDispatch),
                test("ae2_bulk_order_respects_cpu_escrow_and_queue", MIBAE2GameTests::verifyBulkCpuOrder),
                test("ae2_bulk_short_inputs_power_and_rollback", MIBAE2GameTests::verifyBulkLimits),
                test("phase4_ae2_reencoded_pattern_shares_memory", MIBAE2GameTests::verifyReencodedPatternSharesMemory),
                test("phase4_ae2_duplicate_patterns_single_thread", MIBAE2GameTests::verifyDuplicatePatternsSingleThread),
                test("phase4_ae2_cancel_no_duplication_or_loss", MIBAE2GameTests::verifyCancelNoDuplicationOrLoss),
                test("ae2_queued_recipe_epoch_survives_reload", MIBAE2GameTests::verifyQueuedRecipeEpoch),
                test("ae2_legacy_queued_escrow_is_refundable", MIBAE2GameTests::verifyLegacyQueuedEscrow),
                test("ae2_refund_stays_on_original_network", MIBAE2GameTests::verifyRewiredRefund),
                test("ae2_durable_refund_rejects_wrong_hatch", MIBAE2GameTests::verifyRefundEscrowOwnership),
                test("ae2_stock_maintain_aggregate_shortage", MIBAE2GameTests::verifyStockAggregateShortage),
                test("ae2_stock_maintain_compensates_short_modulate", MIBAE2GameTests::verifyStockCompensation),
                test("ae2_removed_hatch_fluid_recovery", MIBAE2GameTests::verifyRemovedHatchFluidRecovery),
                test("phase4_ae2_disconnect_reconnect_returns_outputs", MIBAE2GameTests::verifyDisconnectReconnectReturnsOutputs),
                test("phase4_ae2_terminal_group_and_probabilistic_guard", MIBAE2GameTests::verifyTerminalGroupAndProbabilisticGuard),
                test("overhaul_p4_ae2_wireless_terminal_link_and_extract", MIBAE2GameTests::verifyWirelessEngineeringTerminal),
                test("overhaul_p7_ae2_smart_stock_maintain_and_preemption", MIBAE2GameTests::verifySmartStockMaintainAndPreemption),
                test("overhaul_022_ae2_pattern_hatch_menu_slot_ops_and_snapshot", MIBAE2GameTests::verifyPatternHatchMenuAndSlotOps),
                test("overhaul_022_ae2_multi_recipe_multi_thread_and_nbt_reload", MIBAE2GameTests::verifyMultiRecipeMultiThreadAndNbtReload));
    }

    private static TestFunction test(String name, Consumer<GameTestHelper> body) {
        return new TestFunction(
                "defaultBatch",
                MIB.ID + "." + name,
                MIB.id("empty").toString(),
                Rotation.NONE,
                200,
                0,
                true,
                false,
                1,
                1,
                false,
                body);
    }

    private static void providerSettings(GameTestHelper h) {
        var recipe = findDeterministicItemAssemblerRecipe(h);
        var block = MIBAE2Hatches.IV_ME_PATTERN_HATCH.block().get();
        var rig = buildAe2AssemblerRig(h, TechTier.IV, TechTier.IV, null, block, block);
        if (recipe == null || rig == null) return;
        var a = rig.primaryHatch;
        var b = rig.secondaryHatch;
        var pattern = encodeProcessingPattern(recipe.value(), 1);
        var details = PatternDetailsHelper.decodePattern(pattern, h.getLevel());
        var registries = h.getLevel().registryAccess();
        h.runAfterDelay(5, () -> {
            var left = a.getMainNode().getNode();
            var right = b.getMainNode().getNode();
            if (left.getGrid() != right.getGrid()) appeng.api.networking.GridHelper.createConnection(left, right);
            a.getPatternInventory().setItemDirect(0, pattern.copy());
            b.getPatternInventory().setItemDirect(0, pattern.copy());
        });
        h.runAfterDelay(28, () -> {
            h.assertTrue(a.getGrid() == b.getGrid() && a.isNetworkOnline() && b.isNetworkOnline(), "Both hatches share a live ME grid");
            h.assertTrue(a.isVisibleInTerminal() && !a.waitsForReturn() && a.getPatternPriority() == 0, "Legacy defaults");
            var service = (appeng.me.service.CraftingService) a.getGrid().getCraftingService();
            a.setPatternPriority(-10);
            b.setPatternPriority(5);
            h.assertTrue(service.getProviders(details).iterator().next() == b, "Prefer higher priority for identical patterns");
            a.setPatternPriority(20);
            a.setTerminalVisible(false);
            a.setWaitForReturn(true);
            var ranked = service.getProviders(details).iterator();
            h.assertTrue(ranked.next() == a && ranked.next() == b, "Re-rank immediately and retain fallback provider");
            h.assertTrue(!a.isVisibleInTerminal() && service.getCraftingFor(details.getPrimaryOutput().what()).contains(details),
                    "Hiding an active hatch preserves its crafting service");
            rig.controller.getUserConfig().setMaxParallelLimit(1);
            rig.controller.getUserConfig().setPowerCapEuPerTick(32);
            h.assertTrue(a.pushPattern(details, buildKeyCounterInputs(recipe.value(), 1)), "Accept first dispatch");
            h.assertTrue(a.isBusy() && !b.isBusy() && !a.pushPattern(details, buildKeyCounterInputs(recipe.value(), 1)),
                    "Queued work blocks only its own hatch");
            refillEnergy(rig.energyInput);
            rig.controller.tick();
            h.assertTrue(rig.controller.getThreadScheduler().getActiveBatchCount() == 1 && a.isBusy(), "Block during processing");
            DriveBlockEntity drive = h.getBlockEntity(rig.driveRel);
            var cell = drive.getInternalInventory().getStackInSlot(0).copy();
            drive.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
            rig.controller.getUserConfig().setPowerCapEuPerTick(0);
            if (!runUntilIdle(h, rig, 400)) return;
            h.assertTrue(!a.getReturnBuffer().isEmpty() && a.isBusy() && !b.isBusy(), "Remain locked while ME storage cannot accept output");
            var snapshot = PatternHatchSnapshot.capture(a);
            h.assertTrue(snapshot.waitingForReturn() && snapshot.priority() == 20 && !snapshot.terminalVisible(), "Snapshot represents the actual gate");
            var saved = a.saveWithoutMetadata(registries);
            var restored = (MEPatternHatchBlockEntity) a.getType().create(a.getBlockPos(), a.getBlockState());
            restored.loadWithComponents(saved, registries);
            h.assertTrue(restored.waitsForReturn() && restored.isWaitingForReturn() && !restored.isVisibleInTerminal()
                    && restored.getPatternPriority() == 20, "Save/reload preserves settings and undelivered products");
            saved.remove("mib_wait_for_return");
            saved.remove("mib_terminal_visible");
            saved.remove("mib_pattern_priority");
            restored.loadWithComponents(saved, registries);
            h.assertTrue(!restored.waitsForReturn() && restored.isVisibleInTerminal() && restored.getPatternPriority() == 0,
                    "Older hatch data uses continuous dispatch and terminal visibility");
            drive.getInternalInventory().setItemDirect(0, cell);
            a.forceRefreshAndFlush();
            h.assertTrue(!a.isBusy() && a.pushPattern(details, buildKeyCounterInputs(recipe.value(), 1)), "Reopen after confirmed delivery");
            rig.controller.cancelQueuedRecipe(recipe.id());
            a.forceRefreshAndFlush();
            h.assertTrue(!a.isBusy(), "Cancellation and return of escrow unlock the next dispatch");
            h.succeed();
        });
    }

    private static void rankedCpuDispatch(GameTestHelper h) {
        var recipe = findDeterministicItemAssemblerRecipe(h);
        var block = MIBAE2Hatches.IV_ME_PATTERN_HATCH.block().get();
        var rig = buildAe2AssemblerRig(h, TechTier.IV, TechTier.IV, null, block, block);
        if (recipe == null || rig == null) return;
        var high = rig.secondaryHatch;
        var low = rig.primaryHatch;
        var pattern = encodeProcessingPattern(recipe.value(), 1);
        var output = PatternDetailsHelper.decodePattern(pattern, h.getLevel()).getPrimaryOutput();
        rig.controller.getUserConfig().setEnabled(false);
        h.setBlock(rig.driveRel.east(), AEBlocks.CRAFTING_STORAGE_64K.block());
        h.runAfterDelay(5, () -> {
            var left = low.getMainNode().getNode();
            var right = high.getMainNode().getNode();
            if (left.getGrid() != right.getGrid()) appeng.api.networking.GridHelper.createConnection(left, right);
            low.getPatternInventory().setItemDirect(0, pattern.copy());
            high.getPatternInventory().setItemDirect(0, pattern.copy());
            high.setPatternPriority(15);
            high.setWaitForReturn(true);
            high.setTerminalVisible(false);
        });
        h.runAfterDelay(28, () -> {
            var grid = low.getGrid();
            var source = IActionSource.ofMachine(low);
            var storage = grid.getStorageService().getInventory();
            for (var input : buildKeyCounterInputs(recipe.value(), 2)) {
                for (var item : input) h.assertTrue(storage.insert(item.getKey(), item.getLongValue(), Actionable.MODULATE, source)
                        == item.getLongValue(), "Reserve enough ingredients for two orders");
            }
            var service = grid.getCraftingService();
            var cpu = service.getCpus().iterator().next();
            var sequence = h.startSequence();
            for (var expected : List.of(high, low)) {
                var plan = new java.util.concurrent.atomic.AtomicReference<Future<ICraftingPlan>>();
                sequence.thenExecute(() -> plan.set(service.beginCraftingCalculation(h.getLevel(), () -> source,
                                output.what(), output.amount(), CalculationStrategy.REPORT_MISSING_ITEMS)))
                        .thenWaitUntil(() -> h.assertTrue(plan.get().isDone() && !cpu.isBusy(), "Wait for idle CPU and real plan"))
                        .thenExecute(() -> h.assertTrue(service.submitJob(plan.get().resultNow(), null, cpu, false, source).successful(),
                                "Submit real crafting order"))
                        .thenWaitUntil(() -> h.assertTrue(rig.controller.getThreadScheduler().getQueuedRecipes().stream().anyMatch(
                                q -> q.getReturnAddress().hatchId().equals(expected.returnIdentity()) && q.getPendingOperations() == 1),
                                "CPU chooses the highest available hatch, then falls back while it is waiting"))
                        .thenExecute(cpu::cancelJob);
            }
            sequence.thenExecute(() -> h.assertTrue(rig.controller.getThreadScheduler().getTotalQueuedOperations() == 2,
                    "Two orders consume exactly two recipe inputs")).thenSucceed();
        });
    }

    private static void verifyBulkCpuOrder(GameTestHelper h) {
        var recipe = findDeterministicItemAssemblerRecipe(h);
        var rig = buildAe2AssemblerRig(h, TechTier.MV, TechTier.MV, null, MIBAE2Hatches.MV_ME_PATTERN_HATCH.block().get(), null);
        if (recipe == null || rig == null) return;
        var hatch = rig.primaryHatch;
        rig.controller.getUserConfig().setMaxParallelLimit(1);
        rig.controller.getUserConfig().setEnabled(false);
        h.setBlock(rig.driveRel.east(), AEBlocks.CRAFTING_STORAGE_64K.block());
        var pattern = encodeProcessingPattern(recipe.value(), 1);
        hatch.getPatternInventory().setItemDirect(0, pattern);
        var details = PatternDetailsHelper.decodePattern(pattern, h.getLevel());
        var output = details.getPrimaryOutput();
        var source = IActionSource.ofMachine(hatch);
        var stock = new KeyCounter();
        for (var slot : buildKeyCounterInputs(recipe.value(), 40)) stock.addAll(slot);
        h.runAfterDelay(25, () -> {
            var grid = hatch.getGrid();
            var storage = grid.getStorageService().getInventory();
            for (var in : stock) h.assertTrue(storage.insert(in.getKey(), in.getLongValue(), Actionable.MODULATE, source)
                    == in.getLongValue(), "Seed real ME drive");
            var service = grid.getCraftingService();
            Future<ICraftingPlan> plan = service.beginCraftingCalculation(h.getLevel(), () -> source, output.what(),
                    output.amount() * 37, CalculationStrategy.REPORT_MISSING_ITEMS);
            h.startSequence().thenWaitUntil(() -> h.assertTrue(plan.isDone(), "Wait for CPU plan"))
                    .thenExecute(() -> {
                        ICraftingPlan ready = plan.resultNow();
                        h.assertTrue(!ready.simulation() && ready.patternTimes().get(details) == 37L, "37 ordinary patterns");
                        h.assertTrue(service.submitJob(ready, null, service.getCpus().iterator().next(), false, source)
                                .successful(), "Submit real AE2 order");
                    }).thenExecuteAfter(5, () -> {
                        h.assertTrue(hatch.isBusy() && rig.controller.getThreadScheduler().getTotalQueuedOperations() == 32,
                                "First CPU dispatch fills the MV queue and stops at 32");
                        service.getCpus().iterator().next().cancelJob();
                        rig.controller.cancelQueuedRecipe(recipe.id());
                    }).thenWaitUntil(() -> {
                        for (var in : stock) h.assertTrue(storage.getAvailableStacks().get(in.getKey()) == in.getLongValue(),
                                "Both the five CPU reservations and the 32 hatch reservations return exactly once");
                    }).thenSucceed();
        });
    }

    private static void verifyBulkLimits(GameTestHelper h) {
        var recipe = findDeterministicItemAssemblerRecipe(h);
        var rig = buildAe2AssemblerRig(h, TechTier.MV, TechTier.MV, null, MIBAE2Hatches.MV_ME_PATTERN_HATCH.block().get(), null);
        if (recipe == null || rig == null) return;
        var hatch = rig.primaryHatch;
        rig.controller.getUserConfig().setEnabled(false);
        var pattern = encodeProcessingPattern(recipe.value(), 2);
        hatch.getPatternInventory().setItemDirect(0, pattern);
        var details = PatternDetailsHelper.decodePattern(pattern, h.getLevel());
        var first = buildKeyCounterInputs(recipe.value(), 2);
        var perCopy = new KeyCounter();
        for (var slot : first) perCopy.addAll(slot);
        var returns = new KeyCounter();
        for (var output : details.getOutputs()) returns.add(output.what(), output.amount());
        h.runAfterDelay(8, () -> {
            var inventory = new ListCraftingInventory(key -> {});
            for (var item : perCopy) inventory.insert(item.getKey(), 4 * item.getLongValue(), Actionable.MODULATE);
            var containers = new KeyCounter();
            containers.add(AEItemKey.of(Items.BUCKET), 1);
            h.assertTrue(CpuPatternBatch.tryDispatch(hatch, details, first, 50, inventory, returns, containers,
                    (amount, mode, mult) -> amount, 10, inputs -> true) == 0, "Containers use single-dispatch semantics");
            containers.clear();
            int refused = CpuPatternBatch.tryDispatch(hatch, details, first, 50, inventory, returns, containers,
                    (amount, mode, mult) -> amount, 10, inputs -> false);
            h.assertTrue(refused == 0, "Declined provider releases every extra input");
            for (var item : perCopy) h.assertTrue(inventory.list.get(item.getKey()) == 4 * item.getLongValue(), "Full rollback");

            var shortRead = new ListCraftingInventory(key -> {}) {
                @Override public long extract(AEKey key, long amount, Actionable mode) {
                    return super.extract(key, mode == Actionable.MODULATE ? amount - 1 : amount, mode);
                }
            };
            shortRead.list.addAll(inventory.list);
            h.assertTrue(CpuPatternBatch.tryDispatch(hatch, details, first, 50, shortRead, returns, containers,
                    (amount, mode, mult) -> amount, 10, inputs -> { throw new AssertionError("Short CPU withdrawal"); }) == 0,
                    "Partial withdrawal must stop before provider admission");
            for (var item : perCopy) h.assertTrue(shortRead.list.get(item.getKey()) == inventory.list.get(item.getKey()),
                    "Partial actual withdrawal is restored");

            int accepted = CpuPatternBatch.tryDispatch(hatch, details, first, 50, inventory, returns, containers,
                    (amount, mode, mult) -> Math.min(35, amount), 10, inputs -> hatch.pushPattern(details, inputs));
            h.assertTrue(accepted == 3 && rig.controller.getThreadScheduler().getTotalQueuedOperations() == 6,
                    "Three paid pushes of a 2x pattern schedule six operations");
            for (var item : perCopy) h.assertTrue(inventory.list.get(item.getKey()) == 2 * item.getLongValue(),
                    "Debit only the two copies beyond the first");
            for (var out : details.getOutputs()) h.assertTrue(returns.get(out.what()) == out.amount() * 3, "Scale CPU outputs");
            returns.clear();
            for (var out : details.getOutputs()) returns.add(out.what(), out.amount());
            accepted = CpuPatternBatch.tryDispatch(hatch, details, first, 50, inventory, returns, containers,
                    (amount, mode, mult) -> amount, 10, inputs -> hatch.pushPattern(details, inputs));
            h.assertTrue(accepted == 3 && rig.controller.getThreadScheduler().getTotalQueuedOperations() == 12,
                    "Job-local stock limits the second push despite unlimited network power");
            for (var item : perCopy) h.assertTrue(inventory.list.get(item.getKey()) == 0, "Escrow is exhausted");
            h.succeed();
        });
    }

    private static void verifyReencodedPatternSharesMemory(GameTestHelper helper) {
        RecipeHolder<MachineRecipe> recipe = findDeterministicItemAssemblerRecipe(helper);
        if (recipe == null) {
            return;
        }
        Ae2Rig rig = buildAe2AssemblerRig(helper, TechTier.IV, TechTier.IV, TechTier.IV, MIBAE2Hatches.IV_ME_PATTERN_HATCH.block().get(), null);
        if (rig == null) {
            return;
        }

        helper.runAfterDelay(5, () -> {
            if (!rig.primaryHatch.isNetworkOnline()) {
                helper.fail("AE2 ME Pattern Hatch did not come online after grid boot");
                return;
            }

            ItemStack pat1Stack = encodeProcessingPattern(recipe.value(), 1);
            rig.primaryHatch.getPatternInventory().setItemDirect(0, pat1Stack);
            IPatternDetails pat1 = PatternDetailsHelper.decodePattern(pat1Stack, helper.getLevel());
            if (pat1 == null) {
                helper.fail("Failed to decode Pattern 1");
                return;
            }

            long fp = RecipeLookupCache.getFingerprint(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, recipe);
            for (int i = 0; i < 3; i++) {
                if (!rig.primaryHatch.pushPattern(pat1, buildKeyCounterInputs(recipe.value(), 1))) {
                    helper.fail("Failed to push Pattern 1 on iteration " + i);
                    return;
                }
                if (!runUntilIdle(helper, rig, 500)) {
                    return;
                }
            }
            int effAfterPat1 = rig.controller.getMemoryDatabase().getRawEfficiencyTicks(recipe.id(), fp);
            if (effAfterPat1 != 3 || rig.controller.getMemoryDatabase().size() != 1) {
                helper.fail("Expected eff=3 and size=1 after Pattern 1, got eff=" + effAfterPat1
                        + ", size=" + rig.controller.getMemoryDatabase().size());
                return;
            }

            rig.primaryHatch.getPatternInventory().setItemDirect(0, ItemStack.EMPTY);
            ItemStack pat2Stack = encodeProcessingPattern(recipe.value(), 2);
            pat2Stack.set(DataComponents.CUSTOM_NAME, Component.literal("Re-Encoded Pattern v2"));
            rig.primaryHatch.getPatternInventory().setItemDirect(7, pat2Stack);
            IPatternDetails pat2 = PatternDetailsHelper.decodePattern(pat2Stack, helper.getLevel());
            if (pat2 == null) {
                helper.fail("Failed to decode Pattern 2");
                return;
            }

            if (!rig.primaryHatch.pushPattern(pat2, buildKeyCounterInputs(recipe.value(), 2))) {
                helper.fail("Failed to push re-encoded Pattern 2");
                return;
            }
            if (!runUntilIdle(helper, rig, 500)) {
                return;
            }

            int effAfterPat2 = rig.controller.getMemoryDatabase().getRawEfficiencyTicks(recipe.id(), fp);
            if (rig.controller.getMemoryDatabase().size() != 1) {
                helper.fail("Re-encoded AE2 pattern MUST NOT create a new memory entry! size="
                        + rig.controller.getMemoryDatabase().size());
                return;
            }
            if (effAfterPat2 != 4) {
                helper.fail("Re-encoded AE2 pattern MUST continue from eff=3 -> 4, got " + effAfterPat2);
                return;
            }

            AEItemKey outKey = AEItemKey.of(recipe.value().itemOutputs.getFirst().variant().toStack(1));
            long expectedStored = recipe.value().itemOutputs.getFirst().amount() * 5L;
            long actualStored = getStoredInGrid(rig.primaryHatch, outKey);
            if (actualStored != expectedStored) {
                helper.fail("Expected " + expectedStored + " crafted items in AE2 ME Storage, got " + actualStored);
                return;
            }
            helper.succeed();
        });
    }

    private static void verifyDuplicatePatternsSingleThread(GameTestHelper helper) {
        RecipeHolder<MachineRecipe> recipe = findDeterministicItemAssemblerRecipe(helper);
        if (recipe == null) {
            return;
        }
        Ae2Rig rig = buildAe2AssemblerRig(
                helper,
                TechTier.LUV,
                TechTier.LUV,
                TechTier.LUV,
                MIBAE2Hatches.MV_ME_PATTERN_HATCH.block().get(),
                MIBAE2Hatches.IV_ME_PATTERN_HATCH.block().get());
        if (rig == null || rig.secondaryHatch == null) {
            return;
        }

        // The second hatch owns a separately powered grid, on the other side of the machine.
        BlockPos secondaryDrivePos = helper.relativePos(rig.secondaryHatch.getBlockPos()).west();
        helper.setBlock(secondaryDrivePos, AEBlocks.DRIVE.block());
        DriveBlockEntity secondaryDrive = helper.getBlockEntity(secondaryDrivePos);
        secondaryDrive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
        helper.setBlock(secondaryDrivePos.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        appeng.blockentity.networking.CreativeEnergyCellBlockEntity secondaryPower =
                helper.getBlockEntity(secondaryDrivePos.above());

        // Install explicit managed-node links for the isolated test fixture; ordinary
        // in-world adjacency can be absent on the boundary of a loaded test chunk.
        helper.runAfterDelay(5, () -> {
            var hatch = rig.secondaryHatch.getMainNode().getNode();
            var drive = secondaryDrive.getMainNode().getNode();
            var power = secondaryPower.getMainNode().getNode();
            if (hatch == null || drive == null || power == null) {
                helper.fail("Secondary AE2 fixture nodes did not initialize");
                return;
            }
            if (hatch.getGrid() != drive.getGrid()) appeng.api.networking.GridHelper.createConnection(hatch, drive);
            if (hatch.getGrid() != power.getGrid()) appeng.api.networking.GridHelper.createConnection(hatch, power);
        });
        helper.runAfterDelay(12, () -> {
            if (!rig.primaryHatch.isNetworkOnline() || !rig.secondaryHatch.isNetworkOnline()
                    || rig.primaryHatch.getGrid() == rig.secondaryHatch.getGrid()) {
                helper.fail("Expected two separately powered AE2 grids");
                return;
            }
            ItemStack p1 = encodeProcessingPattern(recipe.value(), 1);
            ItemStack p2 = encodeProcessingPattern(recipe.value(), 2);
            ItemStack p3 = encodeProcessingPattern(recipe.value(), 4);
            rig.primaryHatch.getPatternInventory().setItemDirect(0, p1);
            rig.primaryHatch.getPatternInventory().setItemDirect(1, p2);
            rig.secondaryHatch.getPatternInventory().setItemDirect(0, p3);

            rig.controller.getUserConfig().setPowerCapEuPerTick(64L);
            if (!rig.primaryHatch.pushPattern(PatternDetailsHelper.decodePattern(p1, helper.getLevel()), buildKeyCounterInputs(recipe.value(), 1))
                    || !rig.primaryHatch.pushPattern(PatternDetailsHelper.decodePattern(p2, helper.getLevel()), buildKeyCounterInputs(recipe.value(), 2))
                    || !rig.secondaryHatch.pushPattern(PatternDetailsHelper.decodePattern(p3, helper.getLevel()), buildKeyCounterInputs(recipe.value(), 4))) {
                helper.fail("Failed to push duplicate same-recipe patterns across two hatches");
                return;
            }

            ThreadScheduler scheduler = rig.controller.getThreadScheduler();
            if (scheduler.getQueuedRecipeCount() != 2) {
                helper.fail("Expected one queue per origin, got " + scheduler.getQueuedRecipeCount());
                return;
            }

            refillEnergy(rig.energyInput);
            rig.controller.tick();

            if (scheduler.getActiveBatchCount() != 1) {
                helper.fail("Duplicate same-recipe patterns MUST NOT occupy > 1 logical thread, active="
                        + scheduler.getActiveBatchCount());
                return;
            }
            if (!scheduler.getSlot(1).isIdle() || !scheduler.getSlot(2).isIdle() || !scheduler.getSlot(3).isIdle()) {
                helper.fail("Remaining 3 LuV threads must stay IDLE when all patterns map to 1 recipe");
                return;
            }
            rig.controller.getUserConfig().setPowerCapEuPerTick(0L);
            if (!runUntilIdle(helper, rig, 500)) return;
            var result = recipe.value().itemOutputs.getFirst();
            AEItemKey output = AEItemKey.of(result.variant().toStack(1));
            long primary = getStoredInGrid(rig.primaryHatch, output);
            long secondary = getStoredInGrid(rig.secondaryHatch, output);
            if (primary != 3L * result.amount() || secondary != 4L * result.amount()) {
                helper.fail("Products did not return to their originating ME grids: actual=" + primary + "," + secondary
                        + " expected=" + 3L * result.amount() + "," + 4L * result.amount()
                        + " connected=" + rig.primaryHatch.isNetworkOnline() + "," + rig.secondaryHatch.isNetworkOnline()
                        + " recipe=" + recipe.id());
                return;
            }
            helper.succeed();
        });
    }

    private static void verifyQueuedRecipeEpoch(GameTestHelper helper) {
        var original = findDeterministicItemAssemblerRecipe(helper);
        if (original == null) return;
        var rig = buildAe2AssemblerRig(helper, TechTier.IV, TechTier.IV, TechTier.IV,
                MIBAE2Hatches.IV_ME_PATTERN_HATCH.block().get(), null);
        if (rig == null) return;
        helper.runAfterDelay(6, () -> {
            var level = helper.getLevel();
            var hatch = rig.primaryHatch;
            var scheduler = rig.controller.getThreadScheduler();
            var manager = level.getRecipeManager();
            var recipes = List.copyOf(manager.getRecipes());
            var oldStack = encodeProcessingPattern(original.value(), 1);
            hatch.getPatternInventory().setItemDirect(0, oldStack);
            var oldPattern = PatternDetailsHelper.decodePattern(oldStack, level);
            helper.assertTrue(oldPattern != null && hatch.isNetworkOnline(), "Original pattern hatch is not ready");
            helper.assertTrue(hatch.pushPattern(oldPattern, buildKeyCounterInputs(original.value(), 1)),
                    "Initial recipe was not admitted");
            helper.assertTrue(scheduler.getActiveBatchCount() == 0 && scheduler.getQueuedRecipeCount() == 1,
                    "Initial input needs to be escrowed but not dispatched");

            var changed = com.mib.modern_industrialization_beyond.processing.BatchRecipeSnapshot
                    .capture(original.value(), level.registryAccess()).recipe();
            var newOutput = aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant
                    .of(net.minecraft.world.item.Items.DRAGON_EGG);
            changed.itemOutputs = List.of(new MachineRecipe.ItemOutput(newOutput, 2, 1));
            var replacement = new ArrayList<RecipeHolder<?>>();
            for (var r : recipes) replacement.add(r.id().equals(original.id()) ? new RecipeHolder<>(original.id(), changed) : r);
            try {
                manager.replaceRecipes(replacement);
                RecipeLookupCache.invalidateAll();
                helper.assertTrue(!hatch.pushPattern(oldPattern, buildKeyCounterInputs(original.value(), 1)),
                        "Stale encoded pattern was accepted after its output changed");
                var newStack = encodeProcessingPattern(changed, 1);
                hatch.getPatternInventory().setItemDirect(1, newStack);
                var newPattern = PatternDetailsHelper.decodePattern(newStack, level);
                helper.assertTrue(newPattern != null && hatch.pushPattern(newPattern, buildKeyCounterInputs(changed, 1)),
                        "New recipe version was not admitted");
                helper.assertTrue(scheduler.getQueuedRecipeCount() == 2, "Different versions merged before save");

                // No live definition can help either queue after a scheduler save/load.
                manager.replaceRecipes(recipes.stream().filter(r -> !r.id().equals(original.id())).toList());
                RecipeLookupCache.invalidateAll();
                scheduler.loadNbt(scheduler.toNbt(level.registryAccess()), level.registryAccess());
                helper.assertTrue(scheduler.getQueuedRecipeCount() == 2, "Versioned queues merged after save/load");
                var memory = rig.controller.getMemoryDatabase();
                long changedFingerprint = com.mib.modern_industrialization_beyond.recipe.RecipeFingerprint.compute(changed);
                memory.recordBatchCompletion(original.id(), changedFingerprint, 1, 20, level.getGameTime());
                if (!runUntilIdle(helper, rig, 600)) return;
                helper.assertTrue(memory.getRawEfficiencyTicks(original.id(), changedFingerprint) == 1,
                        "Historical orders replaced the current recipe process memory");
                for (var output : original.value().itemOutputs) {
                    helper.assertTrue(getStoredInGrid(hatch, AEItemKey.of(output.variant().toStack(1))) == output.amount(),
                            "Original output was lost or replaced across reload");
                }
                helper.assertTrue(getStoredInGrid(hatch, AEItemKey.of(newOutput.toStack(1))) == 2,
                        "Replacement order did not use its own output exactly once");
            } finally {
                manager.replaceRecipes(recipes);
                RecipeLookupCache.invalidateAll();
            }
            helper.succeed();
        });
    }

    private static void verifyLegacyQueuedEscrow(GameTestHelper helper) {
        var original = findDeterministicItemAssemblerRecipe(helper);
        if (original == null) return;
        var rig = buildAe2AssemblerRig(helper, TechTier.IV, TechTier.IV, TechTier.IV,
                MIBAE2Hatches.IV_ME_PATTERN_HATCH.block().get(), null);
        if (rig == null) return;
        helper.runAfterDelay(6, () -> {
            var level = helper.getLevel();
            var hatch = rig.primaryHatch;
            var scheduler = rig.controller.getThreadScheduler();
            var stack = encodeProcessingPattern(original.value(), 1);
            hatch.getPatternInventory().setItemDirect(0, stack);
            var pattern = PatternDetailsHelper.decodePattern(stack, level);
            var materials = buildKeyCounterInputs(original.value(), 1);
            helper.assertTrue(hatch.isNetworkOnline() && pattern != null && hatch.pushPattern(pattern, materials),
                    "Fixture pattern was not admitted");
            var saved = scheduler.toNbt(level.registryAccess());
            saved.getList("queues", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).remove("admittedRecipe");
            scheduler.loadNbt(saved, level.registryAccess());
            for (int i = 0; i < 40; i++) {
                refillEnergy(rig.energyInput);
                rig.controller.tick();
            }
            helper.assertTrue(scheduler.getQueuedRecipeCount() == 1 && scheduler.getActiveBatchCount() == 0,
                    "Legacy queue must not guess a recipe version");
            helper.assertTrue(hatch.pushPattern(pattern, buildKeyCounterInputs(original.value(), 1))
                            && scheduler.getQueuedRecipeCount() == 2,
                    "Fresh queue should coexist with unversioned escrow");
            var pos = rig.controller.getBlockPos();
            String command = "mib_refund_legacy_queue " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
            var source = level.getServer().createCommandSourceStack().withLevel(level);
            var dispatcher = level.getServer().getCommands().getDispatcher();
            try {
                helper.assertTrue(!dispatcher.getRoot().getChild("mib_refund_legacy_queue").canUse(source.withPermission(0)),
                        "Refund command must require operator permission");
                helper.assertTrue(dispatcher.execute(command, source) == 1, "Legacy escrow was not refunded by command");
                helper.assertTrue(dispatcher.execute(command, source) == 0, "Repeating refund command returned the same order");
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
                throw new AssertionError("Legacy refund command failed", ex);
            }
            var expected = new KeyCounter();
            for (var counter : materials) {
                for (var entry : counter) expected.add(entry.getKey(), entry.getLongValue());
            }
            var stored = hatch.getGrid().getStorageService().getInventory().getAvailableStacks();
            for (var entry : expected) {
                helper.assertTrue(stored.get(entry.getKey()) == entry.getLongValue(),
                        "Legacy input was not returned exactly once: " + entry.getKey());
            }
            helper.assertTrue(scheduler.getQueuedRecipeCount() == 1, "Legacy refund should keep the fresh queue only");
            if (!runUntilIdle(helper, rig, 600)) return;
            var output = original.value().itemOutputs.getFirst();
            helper.assertTrue(getStoredInGrid(hatch, AEItemKey.of(output.variant().toStack(1))) == output.amount(),
                    "Newly accepted order did not complete once after legacy refund");
            helper.succeed();
        });
    }

    private static void verifyRefundEscrowOwnership(GameTestHelper helper) {
        var rig = buildAe2AssemblerRig(helper, TechTier.MV, TechTier.MV, null,
                MIBAE2Hatches.MV_ME_PATTERN_HATCH.block().get(), null);
        if (rig == null) return;
        DriveBlockEntity drive = helper.getBlockEntity(rig.driveRel);
        drive.getInternalInventory().setItemDirect(1, AEItems.FLUID_CELL_64K.stack());
        helper.runAfterDelay(5, () -> {
            var level = helper.getLevel();
            var hatch = rig.primaryHatch;
            var origin = new com.mib.modern_industrialization_beyond.integration.PatternReturnAddress(
                    hatch.getBlockPos(), hatch.returnIdentity());
            var replaced = new com.mib.modern_industrialization_beyond.integration.PatternReturnAddress(
                    hatch.getBlockPos(), java.util.UUID.randomUUID());
            var refunds = new com.mib.modern_industrialization_beyond.integration.PatternRefundSavedData();
            var declined = new com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool();
            declined.depositFluid(aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant
                    .of(net.minecraft.world.level.material.Fluids.WATER), 4_000);
            refunds.deposit(replaced, declined);
            refunds.refundIfAvailable(level, replaced);
            var pending = new com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool();
            pending.depositFluid(aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant
                    .of(net.minecraft.world.level.material.Fluids.WATER), 6_000);
            pending.depositItem(aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant
                    .of(new ItemStack(net.minecraft.world.item.Items.REDSTONE)), 13);
            refunds.deposit(origin, pending);
            var serialized = refunds.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
            var reloaded = com.mib.modern_industrialization_beyond.integration.PatternRefundSavedData
                    .load(serialized, level.registryAccess());
            reloaded.refundIfAvailable(level, origin);
            reloaded.refundIfAvailable(level, replaced);
            if (hatch.getGrid() == null) {
                helper.fail("Expected an online original AE2 grid");
                return;
            }
            var storage = hatch.getGrid().getStorageService().getInventory().getAvailableStacks();
            if (storage.get(AEItemKey.of(new ItemStack(net.minecraft.world.item.Items.REDSTONE))) != 13
                    || storage.get(AEFluidKey.of(net.minecraft.world.level.material.Fluids.WATER)) != 6_000
                    || reloaded.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess())
                            .getList("refunds", net.minecraft.nbt.Tag.TAG_COMPOUND).size() != 1) {
                helper.fail("Restored refund did not preserve exact items/fluid or was delivered to the wrong hatch");
                return;
            }
            helper.succeed();
        });
    }

    private static void verifyStockAggregateShortage(GameTestHelper helper) {
        var recipe = findDeterministicItemAssemblerRecipe(helper);
        if (recipe == null) return;
        var rig = buildAe2AssemblerRig(helper, TechTier.IV, TechTier.IV, TechTier.IV,
                MIBAE2Hatches.IV_ME_PATTERN_HATCH.block().get(), null);
        if (rig == null) return;
        DriveBlockEntity drive = helper.getBlockEntity(rig.driveRel);
        drive.getInternalInventory().setItemDirect(1, AEItems.FLUID_CELL_64K.stack());
        helper.runAfterDelay(6, () -> {
            var level = helper.getLevel();
            var hatch = rig.primaryHatch;
            helper.assertTrue(hatch.isNetworkOnline(), "ME network must be online");
            var storage = hatch.getGrid().getStorageService().getInventory();
            var source = IActionSource.ofMachine(hatch);
            var water = AEFluidKey.of(Fluids.WATER);
            helper.assertTrue(storage.insert(water, 1_500, Actionable.MODULATE, source) == 1_500, "Seed 1,500 mB");
            var changed = com.mib.modern_industrialization_beyond.processing.BatchRecipeSnapshot
                    .capture(recipe.value(), level.registryAccess()).recipe();
            changed.itemInputs = List.of();
            var input = new MachineRecipe.FluidInput(FluidIngredient.of(Fluids.WATER), 1_000, 1);
            changed.fluidInputs = List.of(input, input);
            var id = MIB.id("test_stock_duplicate_fluid");
            var original = List.copyOf(level.getRecipeManager().getRecipes());
            var withTestRecipe = new ArrayList<RecipeHolder<?>>(original);
            withTestRecipe.add(new RecipeHolder<>(id, changed));
            var target = AEItemKey.of(changed.itemOutputs.getFirst().variant().toStack(1));
            try {
                level.getRecipeManager().replaceRecipes(withTestRecipe);
                RecipeLookupCache.invalidateAll();
                var maintenance = hatch.getStockMaintain();
                maintenance.setRule(new StockMaintainController.MaintainRule(target, id, 1, 1, 1, 1, 0, true));
                helper.assertTrue(maintenance.pollAndSchedule(level, rig.controller, hatch.getGrid(), source,
                        hatch.getBlockPos()) == 0 && rig.controller.getThreadScheduler().getQueuedRecipeCount() == 0,
                        "Two 1,000 mB entries must not schedule from 1,500 mB");
                helper.assertTrue(storage.getAvailableStacks().get(water) == 1_500 && hatch.getReturnBuffer().isEmpty(),
                        "Preflight must leave all 1,500 mB untouched");
                helper.assertTrue(storage.insert(water, 500, Actionable.MODULATE, source) == 500,
                        "Complete the exact aggregate demand");
                helper.assertTrue(maintenance.pollAndSchedule(level, rig.controller, hatch.getGrid(), source,
                        hatch.getBlockPos()) == 1 && storage.getAvailableStacks().get(water) == 0,
                        "2,000 mB must schedule exactly one order and withdraw exactly 2,000 mB");
            } finally {
                hatch.getStockMaintain().removeRule(target);
                rig.controller.cancelQueuedRecipe(id);
                level.getRecipeManager().replaceRecipes(original);
                RecipeLookupCache.invalidateAll();
            }
            helper.succeed();
        });
    }

    private static void verifyStockCompensation(GameTestHelper helper) {
        var rig = buildAe2AssemblerRig(helper, TechTier.MV, TechTier.MV, null,
                MIBAE2Hatches.MV_ME_PATTERN_HATCH.block().get(), null);
        if (rig == null) return;
        var level = helper.getLevel();
        var hatch = rig.primaryHatch;
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(hatch.isNetworkOnline(), "ME network must be online");
            var stack = new ItemStack(Items.DIAMOND);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("Escrow exact variant"));
            var named = AEItemKey.of(stack);
            var water = AEFluidKey.of(Fluids.WATER);
            var storage = hatch.getGrid().getStorageService().getInventory();
            var source = IActionSource.ofMachine(hatch);
            long capacity = storage.insert(named, 1_000_000_000, Actionable.MODULATE, source);
            helper.assertTrue(capacity > 13 && storage.extract(named, 4, Actionable.MODULATE, source) == 4,
                    "Only four named items can be reinserted");
            var demand = new LinkedHashMap<AEKey, Long>();
            demand.put(named, 13L);
            demand.put(water, 2_000L);
            var shortStorage = new MEStorage() {
                @Override
                public Component getDescription() {
                    return Component.literal("Controlled short withdrawal");
                }

                @Override
                public long extract(AEKey key, long amount, Actionable mode, IActionSource source) {
                    return key.equals(water) && mode == Actionable.MODULATE ? 1_500 : amount;
                }
            };
            helper.assertTrue(StockMaintainController.withdraw(shortStorage, source, demand,
                    hatch::refundUnconsumedInputs) == null, "A short MODULATE must abandon the batch");
            helper.assertTrue(getStoredInGrid(hatch, named) == capacity
                    && getStoredInGrid(hatch, AEItemKey.of(new ItemStack(Items.DIAMOND))) == 0,
                    "Named items must be compensated without changing components");
            var roundTrip = new PendingMEReturnBuffer();
            roundTrip.loadNbt(hatch.getReturnBuffer().toNbt(level.registryAccess()), level.registryAccess());
            helper.assertTrue(roundTrip.getEntries().getOrDefault(named, 0L) == 9
                    && roundTrip.getEntries().getOrDefault(water, 0L) == 1_500,
                    "Nine rejected named items and 1,500 mB must survive buffer save/load");
            helper.succeed();
        });
    }

    private static void verifyRewiredRefund(GameTestHelper h) {
        var hp = new BlockPos(2, 3, 2);
        var ap = new BlockPos(5, 3, 2);
        var bp = new BlockPos(9, 3, 2);
        h.setBlock(hp, MIBAE2Hatches.MV_ME_PATTERN_HATCH.block().get());
        MEPatternHatchBlockEntity hatch = h.getBlockEntity(hp);
        for (var p : List.of(ap, bp)) {
            h.setBlock(p, AEBlocks.DRIVE.block());
            DriveBlockEntity drive = h.getBlockEntity(p);
            drive.getInternalInventory().setItemDirect(0, AEItems.FLUID_CELL_64K.stack());
            h.setBlock(p.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        }
        DriveBlockEntity a = h.getBlockEntity(ap);
        DriveBlockEntity b = h.getBlockEntity(bp);
        var water = AEFluidKey.of(Fluids.WATER);
        var source = IActionSource.ofMachine(hatch);
        var link = new appeng.api.networking.IGridConnection[1];
        long[] initial = {0};
        h.startSequence().thenExecuteAfter(8, () -> {
                    link[0] = appeng.api.networking.GridHelper.createConnection(hatch.getMainNode().getNode(), a.getMainNode().getNode());
                }).thenWaitUntil(() -> h.assertTrue(hatch.isNetworkOnline(), "Boot original ME network"))
                .thenExecute(() -> {
                    var storage = a.getMainNode().getGrid().getStorageService().getInventory();
                    initial[0] = storage.insert(water, Long.MAX_VALUE / 2, Actionable.MODULATE, source);
                    h.assertTrue(initial[0] >= 6_000, "Fill original disk");
                    var pool = new IsolatedInputPool();
                    pool.depositFluid(FluidVariant.of(Fluids.WATER), 6_000);
                    hatch.refundUnconsumedInputs(pool);
                    h.assertTrue(hatch.getPendingReturnFluidMb() == 6_000, "Source drive full");
                    var id = hatch.returnIdentity();
                    var saved = hatch.saveWithoutMetadata(h.getLevel().registryAccess());
                    h.assertTrue(saved.toString().contains("mib_ae2_refund_grid") && hatch.returnIdentity().equals(id),
                            "Network anchor and hatch identity are saved");
                    link[0].destroy();
                    link[0] = appeng.api.networking.GridHelper.createConnection(hatch.getMainNode().getNode(), b.getMainNode().getNode());
                }).thenExecuteAfter(45, () -> {
                    h.assertTrue(hatch.getGrid() == b.getMainNode().getGrid() && hatch.getMainNode().isActive()
                                    && !hatch.isNetworkOnline() && hatch.getPendingReturnFluidMb() == 6_000
                                    && b.getMainNode().getGrid().getStorageService().getInventory().getAvailableStacks().get(water) == 0,
                            "Powered replacement network must not receive the original network's fluid");
                    link[0].destroy();
                    link[0] = appeng.api.networking.GridHelper.createConnection(hatch.getMainNode().getNode(), a.getMainNode().getNode());
                    h.assertTrue(a.getMainNode().getGrid().getStorageService().getInventory().extract(water, 6_000,
                            Actionable.MODULATE, source) == 6_000, "Make room in original drive");
                }).thenWaitUntil(() -> h.assertTrue(hatch.isNetworkOnline() && hatch.getPendingReturnFluidMb() == 0
                                && a.getMainNode().getGrid().getStorageService().getInventory().getAvailableStacks().get(water) == initial[0],
                        "Original network receives its 6,000 mB exactly once")).thenSucceed();
    }

    private static void verifyRemovedHatchFluidRecovery(GameTestHelper helper) {
        var hatchBlock = MIBAE2Hatches.MV_ME_PATTERN_HATCH.block().get();
        var rig = buildAe2AssemblerRig(helper, TechTier.MV, TechTier.MV, null, hatchBlock, null);
        if (rig == null) return;
        DriveBlockEntity drive = helper.getBlockEntity(rig.driveRel);
        drive.getInternalInventory().setItemDirect(1, AEItems.FLUID_CELL_64K.stack());
        helper.runAfterDelay(6, () -> {
            var level = helper.getLevel();
            var hatch = rig.primaryHatch;
            var pos = hatch.getBlockPos();
            var address = new PatternReturnAddress(pos, hatch.returnIdentity());
            var escrow = PatternRefundSavedData.get(level);
            helper.assertTrue(hatch.isNetworkOnline(), "Original ME hatch must be online");
            var storage = hatch.getGrid().getStorageService().getInventory();
            var source = IActionSource.ofMachine(hatch);
            var water = AEFluidKey.of(Fluids.WATER);
            long capacity = storage.insert(water, 1_000_000_000, Actionable.MODULATE, source);
            helper.assertTrue(capacity > 6_000 && storage.insert(water, 1, Actionable.SIMULATE, source) == 0,
                    "Fill a physical ME fluid cell to capacity");
            helper.assertTrue(storage.extract(water, 2_000, Actionable.MODULATE, source) == 2_000,
                    "Make space for exactly 2,000 mB");
            var input = new IsolatedInputPool();
            input.depositFluid(FluidVariant.of(Fluids.WATER), 6_000);
            var order = MIB.id("test_cancel_with_fluid_remainder");
            rig.controller.getThreadScheduler().enqueueTask(order, 1, input, address);
            helper.assertTrue(rig.controller.cancelQueuedRecipe(order), "Cancel a queued controller order normally");
            helper.assertTrue(storage.getAvailableStacks().get(water) == capacity
                    && hatch.getPendingReturnFluidMb() == 4_000, "Accept 2,000 mB; leave 4,000 buffered");
            helper.assertTrue(!escrow.recoverStranded(level, address, pos), "Cannot redirect a living hatch");
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            var restored = PatternRefundSavedData.load(escrow.save(new CompoundTag(), level.registryAccess()),
                    level.registryAccess());
            helper.assertTrue(restored.strandedHatches(level, pos).equals(List.of(address.hatchId())),
                    "Normal block removal must persist the old UUID and remainder");
            level.getDataStorage().set(PatternRefundSavedData.SAVE_ID, restored);
            level.setBlockAndUpdate(pos, hatchBlock.defaultBlockState());
            helper.runAfterDelay(6, () -> {
                var replacement = (MEPatternHatchBlockEntity) level.getBlockEntity(pos);
                helper.assertTrue(replacement != null && replacement.isNetworkOnline()
                        && !replacement.returnIdentity().equals(address.hatchId()), "Same-position replacement must have a new UUID");
                var newStorage = replacement.getGrid().getStorageService().getInventory();
                var newSource = IActionSource.ofMachine(replacement);
                helper.assertTrue(newStorage.extract(water, 4_000, Actionable.MODULATE, newSource) == 4_000,
                        "Make room for the remainder");
                restored.refundIfAvailable(level, address);
                helper.assertTrue(newStorage.getAvailableStacks().get(water) == capacity - 4_000
                        && replacement.getPendingReturnFluidMb() == 0, "Replacement cannot automatically claim an old refund");
                var dispatcher = level.getServer().getCommands().getDispatcher();
                var commandSource = level.getServer().createCommandSourceStack().withLevel(level).withPermission(4);
                String from = pos.getX() + " " + pos.getY() + " " + pos.getZ();
                String claim = "mib_recover_pattern_refund " + from + " " + address.hatchId() + " " + from;
                try {
                    helper.assertTrue(dispatcher.execute("mib_recover_pattern_refund " + from, commandSource) == 1,
                            "Operator can discover the stranded refund");
                    helper.assertTrue(dispatcher.execute(claim, commandSource) == 1
                            && dispatcher.execute(claim, commandSource) == 0, "Explicit recovery must only succeed once");
                } catch (com.mojang.brigadier.exceptions.CommandSyntaxException error) {
                    throw new AssertionError(error);
                }
                helper.assertTrue(newStorage.getAvailableStacks().get(water) == capacity
                        && replacement.getPendingReturnFluidMb() == 0, "Exactly 4,000 mB recovered");
                helper.succeed();
            });
        });
    }

    private static void verifyCancelNoDuplicationOrLoss(GameTestHelper helper) {
        RecipeHolder<MachineRecipe> recipe = findDeterministicItemAssemblerRecipe(helper);
        if (recipe == null) {
            return;
        }
        Ae2Rig rig = buildAe2AssemblerRig(helper, TechTier.MV, TechTier.MV, null, MIBAE2Hatches.MV_ME_PATTERN_HATCH.block().get(), null);
        if (rig == null) {
            return;
        }
        rig.controller.getUserConfig().setMaxParallelLimit(1);
        rig.controller.getUserConfig().setPowerCapEuPerTick(16L);

        helper.runAfterDelay(5, () -> {
            ItemStack patStack = encodeProcessingPattern(recipe.value(), 1);
            rig.primaryHatch.getPatternInventory().setItemDirect(0, patStack);
            IPatternDetails pat = PatternDetailsHelper.decodePattern(patStack, helper.getLevel());

            rig.primaryHatch.pushPattern(pat, buildKeyCounterInputs(recipe.value(), 1));
            rig.primaryHatch.pushPattern(pat, buildKeyCounterInputs(recipe.value(), 1));

            refillEnergy(rig.energyInput);
            rig.controller.tick();

            if (!rig.controller.cancelQueuedRecipe(recipe.id())) {
                helper.fail("Expected queued task #2 to be cancellable");
                return;
            }
            rig.primaryHatch.tick();

            var firstInput = recipe.value().itemInputs.getFirst();
            AEItemKey inKey = AEItemKey.of(firstInput.ingredient().getItems()[0]);
            long refundedIn = getStoredInGrid(rig.primaryHatch, inKey);
            if (refundedIn != firstInput.amount()) {
                helper.fail("Expected exact 1x refunded input (" + firstInput.amount() + ") after queue cancel, got " + refundedIn);
                return;
            }

            rig.controller.getUserConfig().setPowerCapEuPerTick(0L);
            if (!runUntilIdle(helper, rig, 500)) {
                return;
            }
            AEItemKey outKey = AEItemKey.of(recipe.value().itemOutputs.getFirst().variant().toStack(1));
            long expectedOut = recipe.value().itemOutputs.getFirst().amount();
            long storedOut = getStoredInGrid(rig.primaryHatch, outKey);
            if (storedOut != expectedOut) {
                helper.fail("Expected exact 1x output (" + expectedOut + ") from in-flight batch after cancel, got " + storedOut);
                return;
            }
            if (getStoredInGrid(rig.primaryHatch, inKey) != firstInput.amount()) {
                helper.fail("Refunded input duplicated!");
                return;
            }
            helper.succeed();
        });
    }

    private static void verifyDisconnectReconnectReturnsOutputs(GameTestHelper helper) {
        RecipeHolder<MachineRecipe> recipe = findDeterministicItemAssemblerRecipe(helper);
        if (recipe == null) {
            return;
        }
        Ae2Rig rig = buildAe2AssemblerRig(helper, TechTier.MV, TechTier.MV, null, MIBAE2Hatches.MV_ME_PATTERN_HATCH.block().get(), null);
        if (rig == null) {
            return;
        }
        rig.controller.getUserConfig().setMaxParallelLimit(1);
        rig.controller.getUserConfig().setPowerCapEuPerTick(16L);

        helper.runAtTickTime(5, () -> {
            if (!rig.primaryHatch.isNetworkOnline()) {
                helper.fail("Expected ME network online before disconnect");
                return;
            }
            ItemStack patStack = encodeProcessingPattern(recipe.value(), 1);
            rig.primaryHatch.getPatternInventory().setItemDirect(0, patStack);
            IPatternDetails pat = PatternDetailsHelper.decodePattern(patStack, helper.getLevel());

            if (!rig.primaryHatch.pushPattern(pat, buildKeyCounterInputs(recipe.value(), 1))) {
                helper.fail("Failed to push pattern");
                return;
            }
            refillEnergy(rig.energyInput);
            rig.controller.tick();

            helper.setBlock(rig.energyCellRel, Blocks.AIR);
            helper.setBlock(rig.driveRel, Blocks.AIR);
        });

        helper.runAtTickTime(10, () -> {
            rig.controller.getUserConfig().setPowerCapEuPerTick(0L);
            if (!runUntilIdle(helper, rig, 500)) {
                return;
            }
            long expectedOut = recipe.value().itemOutputs.getFirst().amount();
            if (rig.primaryHatch.getPendingReturnItemCount() != expectedOut) {
                helper.fail("Outputs must wait safely in PendingMEReturnBuffer while disconnected: expected "
                        + expectedOut + ", buffered=" + rig.primaryHatch.getPendingReturnItemCount());
                return;
            }

            helper.setBlock(rig.driveRel, AEBlocks.DRIVE.block());
            DriveBlockEntity restoredDrive = helper.getBlockEntity(rig.driveRel);
            restoredDrive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
            helper.setBlock(rig.energyCellRel, AEBlocks.CREATIVE_ENERGY_CELL.block());
        });

        helper.runAtTickTime(55, () -> {
            long expectedOut = recipe.value().itemOutputs.getFirst().amount();
            if (!rig.primaryHatch.getReturnBuffer().isEmpty()) {
                IGrid g = rig.primaryHatch.getGrid();
                int gridSize = g != null ? g.size() : -1;
                DriveBlockEntity d = helper.getBlockEntity(rig.driveRel);
                boolean driveOnline = d != null && d.isPowered();
                helper.fail("PendingMEReturnBuffer failed to flush automatically after ME network reconnection! remaining="
                        + rig.primaryHatch.getPendingReturnItemCount()
                        + ", hatchOnline=" + rig.primaryHatch.isNetworkOnline()
                        + ", gridSize=" + gridSize
                        + ", driveOnline=" + driveOnline);
                return;
            }
            AEItemKey outKey = AEItemKey.of(recipe.value().itemOutputs.getFirst().variant().toStack(1));
            long stored = getStoredInGrid(rig.primaryHatch, outKey);
            if (stored != expectedOut) {
                helper.fail("Expected " + expectedOut + " items returned to ME Storage after reconnect, got " + stored);
                return;
            }
            helper.succeed();
        });
    }

    private static void verifyTerminalGroupAndProbabilisticGuard(GameTestHelper helper) {
        Ae2Rig rig = buildAe2AssemblerRig(helper, TechTier.MV, TechTier.MV, null, MIBAE2Hatches.MV_ME_PATTERN_HATCH.block().get(), null);
        if (rig == null) {
            return;
        }

        helper.runAfterDelay(5, () -> {
            IGrid grid = rig.primaryHatch.getGrid();
            if (grid == null) {
                helper.fail("Expected ME Pattern Hatch to be connected to an AE2 Grid");
                return;
            }
            boolean discovered = false;
            for (Class<?> machineClass : grid.getMachineClasses()) {
                if (PatternContainer.class.isAssignableFrom(machineClass)) {
                    for (Object pc : grid.getMachines(machineClass)) {
                        if (pc == rig.primaryHatch) {
                            discovered = true;
                            break;
                        }
                    }
                }
            }
            if (!discovered) {
                helper.fail("MEPatternHatchBlockEntity was not discovered via grid PatternContainer scan");
                return;
            }
            var group = rig.primaryHatch.getTerminalGroup();
            if (group == null || !group.name().equals(rig.controller.getDisplayName())) {
                helper.fail("PatternContainerGroup should display bound Large Industrial Assembler name");
                return;
            }

            RecipeHolder<MachineRecipe> probRecipe = findProbabilisticOutputAssemblerRecipe(helper);
            if (probRecipe != null) {
                List<GenericStack> ins = new ArrayList<>();
                for (var in : probRecipe.value().itemInputs) {
                    ins.add(new GenericStack(AEItemKey.of(in.ingredient().getItems()[0]), in.amount()));
                }
                List<GenericStack> outs = new ArrayList<>();
                for (var out : probRecipe.value().itemOutputs) {
                    if (out.probability() < 1.0f) {
                        outs.add(new GenericStack(AEItemKey.of(out.variant().toStack(1)), out.amount()));
                        break;
                    }
                }
                if (!ins.isEmpty() && !outs.isEmpty()) {
                    ItemStack badPattern = AEItems.PROCESSING_PATTERN.stack();
                    AEProcessingPattern.encode(badPattern, ins, outs);
                    IPatternDetails details = PatternDetailsHelper.decodePattern(badPattern, helper.getLevel());
                    var res = PatternRecipeResolver.resolve(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, details);
                    if (res.isValid()) {
                        helper.fail("Pattern promising probabilistic (<1.0f) MI output must be rejected!");
                        return;
                    }
                }
            }

            helper.succeed();
        });
    }

    private record Ae2Rig(
            LargeAssemblerBlockEntity controller,
            EnergyHatch energyInput,
            MEPatternHatchBlockEntity primaryHatch,
            @Nullable MEPatternHatchBlockEntity secondaryHatch,
            BlockPos driveRel,
            BlockPos energyCellRel) {}

    private static Ae2Rig buildAe2AssemblerRig(
            GameTestHelper helper,
            TechTier casingTier,
            TechTier coreTier,
            @Nullable TechTier procTier,
            Block primaryPatternHatchBlock,
            @Nullable Block secondaryPatternHatchBlock) {
        BlockPos ctrlRel = new BlockPos(3, 3, 2);
        Block casing = ModuleBlocks.getCasingBlock(casingTier);

        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = 0; z <= 2; z++) {
                    if (x == 0 && y == 0 && z == 1) {
                        helper.setBlock(ctrlRel.offset(-x, y, z), Blocks.AIR);
                        continue;
                    }
                    helper.setBlock(ctrlRel.offset(-x, y, z), casing);
                }
            }
        }

        helper.setBlock(ctrlRel, MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().get());
        LargeAssemblerBlockEntity controller = helper.getBlockEntity(ctrlRel);
        controller.orientation.facingDirection = Direction.NORTH;
        controller.unlink();

        helper.setBlock(ctrlRel.offset(0, 1, 1), ModuleBlocks.getParallelCore(coreTier).get());
        if (procTier != null) {
            helper.setBlock(ctrlRel.offset(0, 0, 2), ModuleBlocks.getMulticoreProcessor(procTier).get());
        }

        BlockPos energyRel = ctrlRel.offset(0, -1, 1);
        helper.setBlock(energyRel, MultiblockHatches.SUPERCONDUCTOR_ENERGY.input().asBlock());

        BlockPos primaryHatchRel = ctrlRel.offset(1, -1, 0);
        helper.setBlock(primaryHatchRel, primaryPatternHatchBlock);
        MEPatternHatchBlockEntity primaryHatch = helper.getBlockEntity(primaryHatchRel);

        MEPatternHatchBlockEntity secondaryHatch = null;
        if (secondaryPatternHatchBlock != null) {
            BlockPos secRel = ctrlRel.offset(-1, -1, 0);
            helper.setBlock(secRel, secondaryPatternHatchBlock);
            secondaryHatch = helper.getBlockEntity(secRel);
        }

        BlockPos driveRel = primaryHatchRel.offset(1, 0, 0);
        BlockPos energyCellRel = driveRel.offset(0, 1, 0);
        helper.setBlock(driveRel, AEBlocks.DRIVE.block());
        DriveBlockEntity driveBe = helper.getBlockEntity(driveRel);
        driveBe.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());
        helper.setBlock(energyCellRel, AEBlocks.CREATIVE_ENERGY_CELL.block());

        controller.tick();
        if (!controller.isShapeValid()) {
            helper.fail("AE2 Large Industrial Assembler failed to form: "
                    + controller.getStructureCapabilities().mismatchReason());
            return null;
        }
        return new Ae2Rig(controller, helper.getBlockEntity(energyRel), primaryHatch, secondaryHatch, driveRel, energyCellRel);
    }

    private static RecipeHolder<MachineRecipe> findDeterministicItemAssemblerRecipe(GameTestHelper helper) {
        Collection<RecipeHolder<MachineRecipe>> all =
                RecipeLookupCache.getAll(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER);
        for (RecipeHolder<MachineRecipe> holder : all) {
            MachineRecipe r = holder.value();
            if (r.eu > 32 || r.getTotalEu() < 160 || r.getTotalEu() > 4000) {
                continue;
            }
            if (!r.fluidInputs.isEmpty() || !r.fluidOutputs.isEmpty() || !r.conditions.isEmpty()) {
                continue;
            }
            if (r.itemInputs.isEmpty() || r.itemOutputs.isEmpty()) {
                continue;
            }
            boolean ok = true;
            for (var in : r.itemInputs) {
                if (in.probability() < 1.0f || in.ingredient().getItems().length == 0 || in.amount() > 8) {
                    ok = false;
                    break;
                }
            }
            for (var out : r.itemOutputs) {
                if (out.probability() < 1.0f || out.amount() > 8) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                return holder;
            }
        }
        helper.fail("Could not find deterministic vanilla MI assembler recipe for AE2 GameTest");
        return null;
    }

    @Nullable
    private static RecipeHolder<MachineRecipe> findProbabilisticOutputAssemblerRecipe(GameTestHelper helper) {
        for (RecipeHolder<MachineRecipe> holder : RecipeLookupCache.getAll(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER)) {
            MachineRecipe r = holder.value();
            if (!r.fluidInputs.isEmpty() || r.itemInputs.isEmpty()) {
                continue;
            }
            for (var out : r.itemOutputs) {
                if (out.probability() < 1.0f) {
                    return holder;
                }
            }
        }
        return null;
    }

    private static ItemStack encodeProcessingPattern(MachineRecipe recipe, int multiplier) {
        List<GenericStack> inputs = new ArrayList<>();
        for (var in : recipe.itemInputs) {
            AEItemKey key = AEItemKey.of(in.ingredient().getItems()[0]);
            inputs.add(new GenericStack(key, (long) in.amount() * multiplier));
        }
        for (var fin : recipe.fluidInputs) {
            AEFluidKey key = AEFluidKey.of(fin.fluid().getStacks()[0]);
            inputs.add(new GenericStack(key, fin.amount() * multiplier));
        }
        List<GenericStack> outputs = new ArrayList<>();
        for (var out : recipe.itemOutputs) {
            if (out.probability() >= 1.0f) {
                AEItemKey key = AEItemKey.of(out.variant().toStack(1));
                outputs.add(new GenericStack(key, (long) out.amount() * multiplier));
            }
        }
        ItemStack stack = AEItems.PROCESSING_PATTERN.stack();
        AEProcessingPattern.encode(stack, inputs, outputs);
        return stack;
    }

    private static KeyCounter[] buildKeyCounterInputs(MachineRecipe recipe, int multiplier) {
        List<KeyCounter> counters = new ArrayList<>();
        for (var in : recipe.itemInputs) {
            KeyCounter kc = new KeyCounter();
            kc.add(AEItemKey.of(in.ingredient().getItems()[0]), (long) in.amount() * multiplier);
            counters.add(kc);
        }
        for (var fin : recipe.fluidInputs) {
            KeyCounter kc = new KeyCounter();
            kc.add(AEFluidKey.of(fin.fluid().getStacks()[0]), fin.amount() * multiplier);
            counters.add(kc);
        }
        return counters.toArray(KeyCounter[]::new);
    }

    private static long getStoredInGrid(MEPatternHatchBlockEntity hatch, AEItemKey key) {
        IGrid grid = hatch.getGrid();
        if (grid == null) {
            return 0L;
        }
        return grid.getStorageService().getInventory().getAvailableStacks().get(key);
    }

    private static void refillEnergy(EnergyHatch hatch) {
        long rem = hatch.getEnergyComponent().getRemainingCapacity();
        if (rem > 0L) {
            hatch.getEnergyComponent().insertEu(rem, Simulation.ACT);
        }
    }

    private static boolean runUntilIdle(GameTestHelper helper, Ae2Rig rig, int maxTicks) {
        for (int t = 0; t < maxTicks; t++) {
            refillEnergy(rig.energyInput);
            rig.controller.tick();
            rig.primaryHatch.tick();
            if (rig.secondaryHatch != null) {
                rig.secondaryHatch.tick();
            }
            if (rig.controller.getProcessingEngine().getCurrentState() == BatchState.IDLE
                    && rig.controller.getThreadScheduler().getQueuedRecipeCount() == 0) {
                return true;
            }
        }
        helper.fail("AE2 machine did not finish within " + maxTicks + " ticks");
        return false;
    }

    /**
     * Verifies native AE2 GridLinkables registration, Wireless Access Point range/power enforcement,
     * and real MEStorage extraction/return by TerminalAE2Bridge.
     */
    private static void verifyWirelessEngineeringTerminal(GameTestHelper helper) {
        BlockPos cellPos = new BlockPos(2, 2, 2);
        BlockPos drivePos = new BlockPos(3, 2, 2);
        BlockPos wapPos = new BlockPos(3, 3, 2); // WAP default facing UP -> BACK connects DOWN into Drive!

        helper.setBlock(cellPos, AEBlocks.CREATIVE_ENERGY_CELL.block());
        helper.setBlock(drivePos, AEBlocks.DRIVE.block());
        helper.setBlock(wapPos, AEBlocks.WIRELESS_ACCESS_POINT.block().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.UP));

        DriveBlockEntity drive = helper.getBlockEntity(drivePos);
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_64K.stack());

        var handler = appeng.api.features.GridLinkables.get(com.mib.modern_industrialization_beyond.core.MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());
        if (handler == null) {
            helper.fail("Industrial Engineering Terminal was not registered with AE2 GridLinkables!");
            return;
        }

        ItemStack termStack = new ItemStack(com.mib.modern_industrialization_beyond.core.MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());
        net.minecraft.core.GlobalPos globalWap = net.minecraft.core.GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(wapPos));
        handler.link(termStack, globalWap);

        var engineer = net.neoforged.neoforge.common.util.FakePlayerFactory.get(
                helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "MIBAE2Engineer"));
        engineer.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        BlockPos absWap = helper.absolutePos(wapPos);
        engineer.setPos(absWap.getX() + 0.5, absWap.getY(), absWap.getZ() + 2.0);

        helper.runAfterDelay(10, () -> {
            if (!TerminalAE2Bridge.INSTANCE.isAvailable(engineer, termStack)) {
                helper.fail("TerminalAE2Bridge should be available when linked to powered in-range WAP");
                return;
            }
            // Insert 32 steel blocks into ME storage via TerminalAE2Bridge, verify count, extract 12, verify 20 remain
            ItemStack deposit = new ItemStack(net.minecraft.world.item.Items.IRON_BLOCK, 32);
            int rem = TerminalAE2Bridge.INSTANCE.insertReturn(engineer, termStack, deposit);
            if (rem != 0) {
                helper.fail("Failed to insert 32 iron blocks into ME storage (rem=" + rem + ")");
                return;
            }
            int avail = TerminalAE2Bridge.INSTANCE.countAvailable(engineer, termStack, net.minecraft.world.item.Items.IRON_BLOCK);
            if (avail != 32) {
                helper.fail("Expected 32 iron blocks in ME storage, counted " + avail);
                return;
            }
            int extracted = TerminalAE2Bridge.INSTANCE.extract(engineer, termStack, net.minecraft.world.item.Items.IRON_BLOCK, 12);
            int after = TerminalAE2Bridge.INSTANCE.countAvailable(engineer, termStack, net.minecraft.world.item.Items.IRON_BLOCK);
            if (extracted != 12 || after != 20) {
                helper.fail("ME extract mismatch: extracted=" + extracted + ", remaining=" + after);
                return;
            }

            // Range check: move player 200 blocks away -> MUST refuse access!
            engineer.setPos(absWap.getX() + 200.0, absWap.getY(), absWap.getZ() + 200.0);
            if (TerminalAE2Bridge.INSTANCE.isAvailable(engineer, termStack)) {
                helper.fail("TerminalAE2Bridge bypassed AE2 WAP wireless range limit!");
                return;
            }

            // Unlink check -> MUST refuse access!
            engineer.setPos(absWap.getX() + 0.5, absWap.getY(), absWap.getZ() + 2.0);
            handler.unlink(termStack);
            if (TerminalAE2Bridge.INSTANCE.isAvailable(engineer, termStack)) {
                helper.fail("TerminalAE2Bridge remained available after unlinking!");
                return;
            }
            helper.succeed();
        });
    }

    /**
     * Phase 7 Smart ME Stock Maintenance GameTest:
     * - Verifies low-priority stock maintain crafts target up to stopThreshold when idle.
     * - Verifies immediate preemption (yields = 0 scheduled) when a normal AE2 queued recipe exists.
     */
    private static void verifySmartStockMaintainAndPreemption(GameTestHelper helper) {
        RecipeHolder<MachineRecipe> recipe = findDeterministicItemAssemblerRecipe(helper);
        if (recipe == null) return;
        Ae2Rig rig = buildAe2AssemblerRig(helper, TechTier.IV, TechTier.IV, TechTier.IV, MIBAE2Hatches.IV_ME_PATTERN_HATCH.block().get(), null);
        if (rig == null) return;

        helper.runAfterDelay(6, () -> {
            IGrid grid = rig.primaryHatch.getGrid();
            if (grid == null || !rig.primaryHatch.isNetworkOnline()) {
                helper.fail("AE2 grid not online for stock maintain test");
                return;
            }
            // Seed ME storage with raw inputs for 4 operations
            var storage = grid.getStorageService().getInventory();
            var src = appeng.api.networking.security.IActionSource.ofMachine(rig.primaryHatch);
            for (var in : recipe.value().itemInputs) {
                storage.insert(AEItemKey.of(in.ingredient().getItems()[0]), (long) in.amount() * 4L, appeng.api.config.Actionable.MODULATE, src);
            }
            AEItemKey targetOut = AEItemKey.of(recipe.value().itemOutputs.getFirst().variant().toStack(1));
            int outPerOp = recipe.value().itemOutputs.getFirst().amount();

            StockMaintainController sm = rig.primaryHatch.getStockMaintain();
            sm.setRule(new StockMaintainController.MaintainRule(
                    targetOut, recipe.id(), outPerOp * 2L, outPerOp * 2L, outPerOp * 2L, 2, 0L, true));

            // 1. Preemption check: if a normal queued task exists, canRunLowPriorityMaintain MUST return false!
            rig.controller.getThreadScheduler().enqueueTask(MIB.id("dummy_normal_craft"), 1, new com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool());
            if (sm.canRunLowPriorityMaintain(rig.controller, grid)) {
                helper.fail("Smart Stock Maintain MUST yield when normal AE2 crafting queue is non-empty!");
                return;
            }
            rig.controller.getThreadScheduler().cancelQueuedRecipe(MIB.id("dummy_normal_craft"));

            // 2. Idle check: pollAndSchedule crafts exact 2 operations and inserts into ME storage!
            int scheduled = sm.pollAndSchedule(helper.getLevel(), rig.controller, grid, src, rig.primaryHatch.getBlockPos());
            if (scheduled != 2) {
                helper.fail("Expected Smart Stock Maintain to schedule 2 ops, got " + scheduled);
                return;
            }
            if (!runUntilIdle(helper, rig, 400)) return;
            long storedOut = getStoredInGrid(rig.primaryHatch, targetOut);
            if (storedOut < outPerOp * 2L) {
                helper.fail("Expected ME storage to hold maintained stock >= " + (outPerOp * 2L) + ", got " + storedOut);
                return;
            }
            // 3. Threshold met -> next poll MUST schedule 0 ops!
            int secondPoll = sm.pollAndSchedule(helper.getLevel(), rig.controller, grid, src, rig.primaryHatch.getBlockPos());
            if (secondPoll != 0) {
                helper.fail("Stock Maintain over-crafted after reaching stopThreshold: scheduled=" + secondPoll);
                return;
            }
            helper.succeed();
        });
    }

    /**
     * 0.2.2 P0-1: Verifies MEPatternHatchMenu interactive slots (54-slot IV hatch),
     * AE2 pattern registration upon slot insert, Enable/Disable, Move Up/Down, Stock Rule actions,
     * and full PatternHatchSnapshot capture.
     */
    private static void verifyPatternHatchMenuAndSlotOps(GameTestHelper helper) {
        RecipeHolder<MachineRecipe> recipe = findDeterministicItemAssemblerRecipe(helper);
        if (recipe == null) return;
        Ae2Rig rig = buildAe2AssemblerRig(helper, TechTier.IV, TechTier.IV, TechTier.IV, MIBAE2Hatches.IV_ME_PATTERN_HATCH.block().get(), null);
        if (rig == null) return;

        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(
                helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "MIBPatternTester"));
        BlockPos absHatch = rig.primaryHatch.getBlockPos();
        player.setPos(absHatch.getX() + 0.5, absHatch.getY(), absHatch.getZ() + 1.5);

        helper.runAfterDelay(5, () -> {
            MEPatternHatchMenu menu = new MEPatternHatchMenu(7, player.getInventory(), rig.primaryHatch);
            if (menu.getPatternSlotCount() != 54 || menu.slots.size() != 54 + 36 || menu.getTotalPages() != 3) {
                helper.fail("Unexpected IV pattern hatch menu layout: patternSlots=" + menu.getPatternSlotCount()
                        + ", totalSlots=" + menu.slots.size() + ", pages=" + menu.getTotalPages());
                return;
            }
            // Non-pattern items MUST be rejected by pattern slot filter
            if (menu.getSlot(0).mayPlace(new ItemStack(net.minecraft.world.item.Items.DIRT))) {
                helper.fail("Pattern slot MUST reject non-pattern items like Dirt!");
                return;
            }
            ItemStack patStack = encodeProcessingPattern(recipe.value(), 2);
            if (!menu.getSlot(0).mayPlace(patStack)) {
                helper.fail("Pattern slot rejected a valid encoded AE2 processing pattern!");
                return;
            }

            // Insert via real Menu Slot -> triggers onChangeInventory -> refreshPatterns
            menu.getSlot(0).set(patStack);
            if (rig.primaryHatch.getAvailablePatterns().size() != 1) {
                helper.fail("Inserting pattern into MEPatternHatchMenu slot did not register pattern with AE2! count="
                        + rig.primaryHatch.getAvailablePatterns().size());
                return;
            }

            PatternHatchSnapshot snap1 = PatternHatchSnapshot.capture(rig.primaryHatch);
            if (!snap1.bound() || !snap1.controllerShapeValid() || snap1.validPatterns() != 1 || snap1.slots().size() != 1) {
                helper.fail("PatternHatchSnapshot mismatch after insert: valid=" + snap1.validPatterns()
                        + ", slots=" + snap1.slots().size() + ", bound=" + snap1.bound());
                return;
            }
            var entry = snap1.slots().getFirst();
            if (!"VALID".equals(entry.status()) || !entry.recipeId().equals(recipe.id().toString())
                    || entry.inputsSummary().isEmpty() || entry.outputsSummary().isEmpty() || !entry.canMaintainStock()) {
                helper.fail("PatternSlotEntry inspector fields incomplete: status=" + entry.status()
                        + ", recipe=" + entry.recipeId() + ", in=" + entry.inputsSummary() + ", out=" + entry.outputsSummary());
                return;
            }

            // Toggle disable via C2S action -> hidden from AE2 & pushPattern rejected
            menu.handleAction(player, new C2SPatternHatchActionPacket(7, C2SPatternHatchActionPacket.Action.TOGGLE_ENABLE, 0, 0L, 0L, 0));
            if (!rig.primaryHatch.getAvailablePatterns().isEmpty()) {
                helper.fail("Disabling slot 0 MUST remove pattern from AE2 getAvailablePatterns()");
                return;
            }
            IPatternDetails decoded = PatternDetailsHelper.decodePattern(patStack, helper.getLevel());
            if (rig.primaryHatch.pushPattern(decoded, buildKeyCounterInputs(recipe.value(), 2))) {
                helper.fail("Disabled pattern MUST be rejected by pushPattern()");
                return;
            }

            // Re-enable + Move Down (0 -> 1)
            menu.handleAction(player, new C2SPatternHatchActionPacket(7, C2SPatternHatchActionPacket.Action.TOGGLE_ENABLE, 0, 0L, 0L, 0));
            menu.handleAction(player, new C2SPatternHatchActionPacket(7, C2SPatternHatchActionPacket.Action.MOVE_DOWN, 0, 0L, 0L, 0));
            if (!rig.primaryHatch.getPatternInventory().getStackInSlot(0).isEmpty()
                    || rig.primaryHatch.getPatternInventory().getStackInSlot(1).isEmpty()) {
                helper.fail("MOVE_DOWN failed to move pattern from slot 0 to slot 1");
                return;
            }

            // Stock rule upsert -> toggle -> remove via menu actions
            menu.handleAction(player, new C2SPatternHatchActionPacket(7, C2SPatternHatchActionPacket.Action.UPSERT_STOCK_RULE, 1, 128L, 96L, 4));
            if (rig.primaryHatch.getStockMaintain().getActiveRuleCount() != 1) {
                helper.fail("UPSERT_STOCK_RULE failed to create active stock rule");
                return;
            }
            menu.handleAction(player, new C2SPatternHatchActionPacket(7, C2SPatternHatchActionPacket.Action.TOGGLE_STOCK_RULE, 0, 0L, 0L, 0));
            if (rig.primaryHatch.getStockMaintain().getActiveRuleCount() != 0) {
                helper.fail("TOGGLE_STOCK_RULE failed to disable stock rule");
                return;
            }
            menu.handleAction(player, new C2SPatternHatchActionPacket(7, C2SPatternHatchActionPacket.Action.REMOVE_STOCK_RULE, 0, 0L, 0L, 0));
            if (!rig.primaryHatch.getStockMaintain().getRules().isEmpty()) {
                helper.fail("REMOVE_STOCK_RULE failed to remove stock rule");
                return;
            }
            helper.succeed();
        });
    }

    /**
     * 0.2.2 P0-1: Verifies simultaneous 2-recipe / 2-thread AE2 execution with strict input isolation,
     * plus NBT persistence of patterns, disabled slots, pending returns, and stock rules across reload.
     */
    private static void verifyMultiRecipeMultiThreadAndNbtReload(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> twoRecipes = findTwoDistinctAssemblerRecipes(helper);
        if (twoRecipes.size() < 2) {
            helper.fail("Could not find 2 distinct deterministic assembler recipes");
            return;
        }
        RecipeHolder<MachineRecipe> r1 = twoRecipes.get(0);
        RecipeHolder<MachineRecipe> r2 = twoRecipes.get(1);

        Ae2Rig rig = buildAe2AssemblerRig(helper, TechTier.IV, TechTier.IV, TechTier.IV, MIBAE2Hatches.IV_ME_PATTERN_HATCH.block().get(), null);
        if (rig == null) return;

        helper.runAfterDelay(5, () -> {
            ItemStack p1 = encodeProcessingPattern(r1.value(), 1);
            ItemStack p2 = encodeProcessingPattern(r2.value(), 1);
            rig.primaryHatch.getPatternInventory().setItemDirect(0, p1);
            rig.primaryHatch.getPatternInventory().setItemDirect(1, p2);
            rig.primaryHatch.refreshPatterns();

            if (rig.primaryHatch.getAvailablePatterns().size() != 2) {
                helper.fail("Expected 2 available patterns for multi-thread AE2 test, got " + rig.primaryHatch.getAvailablePatterns().size());
                return;
            }

            rig.controller.getUserConfig().setPowerCapEuPerTick(64L);
            IPatternDetails d1 = PatternDetailsHelper.decodePattern(p1, helper.getLevel());
            IPatternDetails d2 = PatternDetailsHelper.decodePattern(p2, helper.getLevel());
            if (!rig.primaryHatch.pushPattern(d1, buildKeyCounterInputs(r1.value(), 1))
                    || !rig.primaryHatch.pushPattern(d2, buildKeyCounterInputs(r2.value(), 1))) {
                helper.fail("Failed to push 2 distinct patterns simultaneously");
                return;
            }

            refillEnergy(rig.energyInput);
            rig.controller.tick();

            ThreadScheduler scheduler = rig.controller.getThreadScheduler();
            if (scheduler.getActiveBatchCount() != 2) {
                helper.fail("IV 2-thread machine MUST run 2 distinct AE2 recipes concurrently on 2 independent threads! active="
                        + scheduler.getActiveBatchCount());
                return;
            }

            // Verify snapshot exposes both live independent logical threads
            PatternHatchSnapshot midSnap = PatternHatchSnapshot.capture(rig.primaryHatch);
            if (midSnap.activeThreadCount() != 2 || midSnap.threads().size() < 2) {
                helper.fail("PatternHatchSnapshot did not capture 2 live independent threads: active="
                        + midSnap.activeThreadCount() + ", list=" + midSnap.threads().size());
                return;
            }

            rig.controller.getUserConfig().setPowerCapEuPerTick(0L);
            if (!runUntilIdle(helper, rig, 500)) return;

            AEItemKey out1 = AEItemKey.of(r1.value().itemOutputs.getFirst().variant().toStack(1));
            AEItemKey out2 = AEItemKey.of(r2.value().itemOutputs.getFirst().variant().toStack(1));
            if (getStoredInGrid(rig.primaryHatch, out1) < r1.value().itemOutputs.getFirst().amount()
                    || getStoredInGrid(rig.primaryHatch, out2) < r2.value().itemOutputs.getFirst().amount()) {
                helper.fail("Multi-thread AE2 outputs missing from ME storage!");
                return;
            }

            // Simulate chunk unload / NBT reload persistence of disabledSlots + patterns + stock rules
            rig.primaryHatch.toggleSlotEnabled(1);
            rig.primaryHatch.upsertStockRuleFromSlot(0, 64L, 48L, 2);
            net.minecraft.nbt.CompoundTag saved = rig.primaryHatch.saveWithoutMetadata(helper.getLevel().registryAccess());
            rig.primaryHatch.getPatternInventory().clear();
            rig.primaryHatch.getStockMaintain().removeRule(out1);
            rig.primaryHatch.loadWithComponents(saved, helper.getLevel().registryAccess());
            if (!rig.primaryHatch.isSlotDisabled(1) || rig.primaryHatch.getInstalledPatternCount() != 2
                    || rig.primaryHatch.getStockMaintain().getActiveRuleCount() != 1) {
                helper.fail("MEPatternHatch NBT reload lost disabledSlots/patterns/stockRules state!");
                return;
            }
            helper.succeed();
        });
    }

    private static List<RecipeHolder<MachineRecipe>> findTwoDistinctAssemblerRecipes(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> out = new ArrayList<>();
        java.util.Set<net.minecraft.world.item.Item> seenOutputs = new java.util.HashSet<>();
        for (RecipeHolder<MachineRecipe> holder : RecipeLookupCache.getAll(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER)) {
            MachineRecipe r = holder.value();
            if (r.eu > 32 || r.getTotalEu() < 160 || r.getTotalEu() > 4000) continue;
            if (!r.fluidInputs.isEmpty() || !r.fluidOutputs.isEmpty() || !r.conditions.isEmpty()) continue;
            if (r.itemInputs.isEmpty() || r.itemOutputs.isEmpty()) continue;
            boolean ok = true;
            for (var in : r.itemInputs) {
                if (in.probability() < 1.0f || in.ingredient().getItems().length == 0 || in.amount() > 8) { ok = false; break; }
            }
            for (var o : r.itemOutputs) {
                if (o.probability() < 1.0f || o.amount() > 8) { ok = false; break; }
            }
            if (!ok) continue;
            net.minecraft.world.item.Item primaryOut = r.itemOutputs.getFirst().variant().getItem();
            if (seenOutputs.add(primaryOut)) {
                out.add(holder);
                if (out.size() >= 2) break;
            }
        }
        return out;
    }
}
