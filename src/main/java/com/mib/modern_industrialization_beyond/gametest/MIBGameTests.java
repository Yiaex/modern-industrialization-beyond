package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.inventory.ConfigurableItemStack;
import aztech.modern_industrialization.machines.blockentities.ReplicatorMachineBlockEntity;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.FluidHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
import aztech.modern_industrialization.machines.init.MIMachineRecipeTypes;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.condition.MachineProcessConditions;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import aztech.modern_industrialization.util.Simulation;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBBlocks;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import com.mib.modern_industrialization_beyond.core.MIBItems;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.machine.BeyondMachineBlock;
import com.mib.modern_industrialization_beyond.memory.EfficiencyCalculator;
import com.mib.modern_industrialization_beyond.memory.MemorySnapshotData;
import com.mib.modern_industrialization_beyond.memory.ProcessMemoryChipItem;
import com.mib.modern_industrialization_beyond.memory.RecipeMemoryEntry;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.machines.LargeAssemblerBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.processing.BatchState;
import com.mib.modern_industrialization_beyond.processing.InventoryBatchAccessor;
import com.mib.modern_industrialization_beyond.processing.PauseReason;
import com.mib.modern_industrialization_beyond.processing.ProcessingBatch;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool;
import com.mib.modern_industrialization_beyond.scheduler.LogicalThreadSlot;
import com.mib.modern_industrialization_beyond.scheduler.ThreadScheduler;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import org.jetbrains.annotations.Nullable;

@GameTestHolder(MIB.ID)
public final class MIBGameTests {
    private MIBGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateTests() {
        return List.of(
                // Phase 1 regression tests
                test("phase1_tiers_and_cable_tiers", MIBGameTests::verifyNineTiersAndCableTiers),
                test("phase1_process_condition_registered", MIBGameTests::verifyProcessConditionRegistered),
                test("phase1_mi_recipe_cache_and_fingerprint", MIBGameTests::verifyMiRecipeCacheAndFingerprint),
                // Phase 2 mandatory acceptance criteria (#1, #3, #12, #13, #16, #17, #22) + migration/lubricant
                test("phase2_memory_switch_retention", MIBGameTests::verifyMemorySwitchRetention),
                test("phase2_restart_nbt_persistence", MIBGameTests::verifyRestartNbtPersistence),
                test("phase2_parallel_no_efficiency_multiplier", MIBGameTests::verifyParallelDoesNotMultiplyEfficiency),
                test("phase2_structure_upgrade_keeps_memory", MIBGameTests::verifyStructureUpgradeKeepsMemory),
                test("stability_recipe_snapshot_survives_change_and_removal", MIBGameTests::verifyRecipeSnapshotAcrossReload),
                test("stability_legacy_batch_waits_for_original", MIBGameTests::verifyLegacyBatchAwaitsOriginal),
                test("stability_partial_output_marks_controller_dirty", MIBGameTests::verifyPartialOutputPersistence),
                test("phase2_output_blocked_no_duplication", MIBGameTests::verifyOutputBlockedNoDuplication),
                test("phase2_structure_break_safe_pause_resume", MIBGameTests::verifyStructureBreakSafePauseResume),
                test("phase2_vanilla_mi_efficiency_parity_and_lubricant", MIBGameTests::verifyVanillaMiParityAndLubricant),
                test("phase2_memory_chip_drop_clone_and_blacklist", MIBGameTests::verifyMemoryChipDropCloneAndBlacklist),
                // Phase 3 mandatory acceptance criteria (#2, #5, #6, #7, #8, #9, #11, #18, #23)
                test("phase3_cross_thread_memory_retention", MIBGameTests::verifyCrossThreadMemoryRetention),
                test("phase3_ev_forbids_multithreading", MIBGameTests::verifyEvForbidsMultithreading),
                test("phase3_iv_two_concurrent_threads", MIBGameTests::verifyIvTwoConcurrentThreads),
                test("phase3_luv_four_threads_independent_64", MIBGameTests::verifyLuvFourThreadsIndependent64),
                test("phase3_luv_single_recipe_capped_no_borrowing", MIBGameTests::verifyLuvSingleRecipeCappedNoBorrowing),
                test("phase3_same_output_different_recipes_parallel", MIBGameTests::verifySameOutputDifferentRecipesParallel),
                test("phase3_st_32x512_object_cap", MIBGameTests::verifySt32x512ObjectCap),
                test("phase3_multithread_power_cap_and_fairness", MIBGameTests::verifyMultithreadPowerCapAndFairness));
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

    // ==================== Phase 1 Tests ====================

    private static void verifyNineTiersAndCableTiers(GameTestHelper helper) {
        long prevEu = 0L;
        for (TechTier tier : TechTier.values()) {
            CableTier cable = MIBCableTiers.of(tier);
            if (cable == null) {
                helper.fail("Missing CableTier mapping for " + tier);
                return;
            }
            if (cable.getEu() <= prevEu) {
                helper.fail("CableTier EU not strictly ascending at " + tier + ": " + cable.getEu() + " <= " + prevEu);
                return;
            }
            prevEu = cable.getEu();
        }
        if (MIBCableTiers.of(TechTier.QT) != CableTier.SUPERCONDUCTOR) {
            helper.fail("QT tier must reuse MI CableTier.SUPERCONDUCTOR");
            return;
        }
        if (!BuiltInRegistries.BLOCK.containsKey(MIBBlocks.IV_MACHINE_HULL.getId())
                || !BuiltInRegistries.BLOCK.containsKey(MIBBlocks.LUV_MACHINE_HULL.getId())
                || !BuiltInRegistries.BLOCK.containsKey(MIBBlocks.ZPM_MACHINE_HULL.getId())
                || !BuiltInRegistries.BLOCK.containsKey(MIBBlocks.ST_MACHINE_HULL.getId())) {
            helper.fail("Expected all 4 MIB hull blocks to be registered");
            return;
        }
        helper.succeed();
    }

    private static void verifyProcessConditionRegistered(GameTestHelper helper) {
        if (MachineProcessConditions.getCodec(MIB.id("min_tier")) == null
                || MachineProcessConditions.getStreamCodec(MIB.id("min_tier")) == null) {
            helper.fail("MIB min_tier MachineProcessCondition was not registered");
            return;
        }
        helper.succeed();
    }

    private static void verifyMiRecipeCacheAndFingerprint(GameTestHelper helper) {
        RecipeLookupCache.invalidateAll();
        Collection<RecipeHolder<MachineRecipe>> assemblerRecipes =
                RecipeLookupCache.getAll(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER);
        if (assemblerRecipes.isEmpty()) {
            helper.fail("Expected vanilla MI assembler recipes to be loaded");
            return;
        }
        RecipeHolder<MachineRecipe> sample = assemblerRecipes.iterator().next();
        RecipeHolder<MachineRecipe> fetched = RecipeLookupCache.getById(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, sample.id());
        if (fetched == null || !fetched.id().equals(sample.id())) {
            helper.fail("RecipeLookupCache failed to resolve recipe by id: " + sample.id());
            return;
        }
        long fp1 = RecipeLookupCache.getFingerprint(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, sample);
        RecipeLookupCache.invalidateAll();
        long fp2 = RecipeLookupCache.getFingerprint(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, sample);
        if (fp1 != fp2) {
            helper.fail("RecipeFingerprint was non-deterministic across cache rebuilds for " + sample.id());
            return;
        }
        helper.succeed();
    }

    // ==================== Phase 2 Tests ====================

    /**
     * Acceptance #1: Recipe A accumulates efficiency -> switch to Recipe B -> switch back to Recipe A -> 100% retained.
     */
    private static void verifyMemorySwitchRetention(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) {
            return;
        }
        RecipeHolder<MachineRecipe> recipeA = pair.get(0);
        RecipeHolder<MachineRecipe> recipeB = pair.get(1);

        AssemblerRig rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.MV, TechTier.MV);
        if (rig == null) {
            return;
        }
        rig.controller.getUserConfig().setMaxParallelLimit(1);

        long fpA = RecipeLookupCache.getFingerprint(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, recipeA);
        long fpB = RecipeLookupCache.getFingerprint(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, recipeB);

        // Run recipe A for 6 completed batches
        for (int i = 0; i < 6; i++) {
            loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
            if (!runUntilIdle(helper, rig, 500)) {
                return;
            }
            clearItemHatch(rig.itemOutput);
        }
        int effA = rig.controller.getMemoryDatabase().getRawEfficiencyTicks(recipeA.id(), fpA);
        if (effA != 6) {
            helper.fail("Expected efficiency 6 after 6 batches of recipe A, got " + effA);
            return;
        }

        // Switch completely to recipe B for 3 batches
        clearItemHatch(rig.itemInput);
        for (int i = 0; i < 3; i++) {
            loadRecipeInputs(rig.itemInput, recipeB.value(), 1);
            if (!runUntilIdle(helper, rig, 500)) {
                return;
            }
            clearItemHatch(rig.itemOutput);
        }
        int effB = rig.controller.getMemoryDatabase().getRawEfficiencyTicks(recipeB.id(), fpB);
        if (effB != 3) {
            helper.fail("Expected efficiency 3 after 3 batches of recipe B, got " + effB);
            return;
        }

        // Switch back to recipe A: verify 100% retention on tick 1 and +1 after completion
        clearItemHatch(rig.itemInput);
        loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
        refillEnergy(rig.energyInput);
        rig.controller.tick();

        ProcessingBatch batch = rig.controller.getProcessingEngine().getActiveBatch();
        if (batch != null && batch.getLastTickEffectiveEfficiency() != effA) {
            helper.fail("Expected 100% retained efficiency " + effA + " on first tick back to recipe A, got "
                    + batch.getLastTickEffectiveEfficiency());
            return;
        }
        if (!runUntilIdle(helper, rig, 500)) {
            return;
        }
        int effAAfter = rig.controller.getMemoryDatabase().getRawEfficiencyTicks(recipeA.id(), fpA);
        if (effAAfter != effA + 1) {
            helper.fail("Expected recipe A efficiency to advance from " + effA + " to " + (effA + 1) + ", got " + effAAfter);
            return;
        }
        helper.succeed();
    }

    /**
     * Acceptance #3: Server restart (NBT save/load) restores 100% of process memory and in-progress batch state.
     */
    private static void verifyRestartNbtPersistence(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) {
            return;
        }
        RecipeHolder<MachineRecipe> recipeA = pair.get(0);
        AssemblerRig rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.MV, TechTier.MV);
        if (rig == null) {
            return;
        }
        rig.controller.getUserConfig().setMaxParallelLimit(1);

        long fpA = RecipeLookupCache.getFingerprint(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, recipeA);
        for (int i = 0; i < 4; i++) {
            loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
            if (!runUntilIdle(helper, rig, 500)) {
                return;
            }
            clearItemHatch(rig.itemOutput);
        }

        // Start one partial batch so we also verify in-progress long energy persistence
        loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
        refillEnergy(rig.energyInput);
        rig.controller.tick();
        ProcessingBatch beforeReload = rig.controller.getProcessingEngine().getActiveBatch();
        long savedUsedEu = beforeReload != null ? beforeReload.getUsedEnergy() : -1L;

        ServerLevel level = helper.getLevel();
        CompoundTag savedTag = rig.controller.saveWithoutMetadata(level.registryAccess());

        // Simulate fresh chunk/server reload into a new BE instance
        LargeAssemblerBlockEntity reloaded = new LargeAssemblerBlockEntity(
                new aztech.modern_industrialization.machines.BEP(
                        MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.blockEntityType().get(),
                        rig.controller.getBlockPos(),
                        rig.controller.getBlockState()));
        reloaded.setLevel(level);
        reloaded.loadWithComponents(savedTag, level.registryAccess());

        RecipeMemoryEntry restoredEntry = reloaded.getMemoryDatabase().getEntry(recipeA.id()).orElse(null);
        if (restoredEntry == null
                || restoredEntry.accumulatedEfficiencyTicks() != 4
                || restoredEntry.fingerprint() != fpA
                || restoredEntry.totalBatchesCompleted() != 4L) {
            helper.fail("Process memory did not restore cleanly after NBT reload: " + restoredEntry);
            return;
        }
        if (savedUsedEu > 0L) {
            ProcessingBatch restoredBatch = reloaded.getProcessingEngine().getActiveBatch();
            if (restoredBatch == null || restoredBatch.getUsedEnergy() != savedUsedEu) {
                helper.fail("In-progress batch energy lost on reload: expected " + savedUsedEu);
                return;
            }
        }
        helper.succeed();
    }

    private static void verifyRecipeSnapshotAcrossReload(GameTestHelper helper) {
        verifyReloadWithoutSubstitution(helper, false);
    }

    private static void verifyLegacyBatchAwaitsOriginal(GameTestHelper helper) {
        verifyReloadWithoutSubstitution(helper, true);
    }

    private static void verifyReloadWithoutSubstitution(GameTestHelper helper, boolean legacy) {
        var pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) return;
        var holder = pair.getFirst();
        var recipe = holder.value();
        var rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.MV, TechTier.MV);
        if (rig == null) return;
        var engine = rig.controller.getProcessingEngine();
        rig.controller.getUserConfig().setMaxParallelLimit(1);
        loadRecipeInputs(rig.itemInput, recipe, 1);
        refillEnergy(rig.energyInput);
        rig.controller.tick();
        var before = engine.getActiveBatch();
        if (before == null || !before.hasRecipeSnapshot()) {
            helper.fail("Expected committed batch with persisted recipe before reload");
            return;
        }
        long progress = before.getUsedEnergy();
        var originalOutput = recipe.itemOutputs.getFirst();
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var originalRecipes = List.copyOf(manager.getRecipes());
        ItemVariant wrong = ItemVariant.of(Items.DRAGON_EGG);
        var snapshot = com.mib.modern_industrialization_beyond.processing.BatchRecipeSnapshot.capture(recipe, level.registryAccess());
        if (snapshot == null) { helper.fail("Could not snapshot test recipe"); return; }
        var replacement = snapshot.recipe();
        replacement.itemOutputs = List.of(new MachineRecipe.ItemOutput(wrong, 1, 1));
        var modifiedRecipes = new ArrayList<RecipeHolder<?>>();
        for (var entry : originalRecipes) {
            modifiedRecipes.add(entry.id().equals(holder.id()) ? new RecipeHolder<>(holder.id(), replacement) : entry);
        }

        try {
            if (legacy) {
                CompoundTag savedBatch = before.toNbt(level.registryAccess());
                savedBatch.remove("recipeSnapshot");
                CompoundTag oldEngine = new CompoundTag();
                oldEngine.put("activeBatch", savedBatch);
                engine.loadNbt(oldEngine, level.registryAccess());
            } else {
                engine.loadNbt(engine.toNbt(level.registryAccess()), level.registryAccess());
            }
            manager.replaceRecipes(modifiedRecipes);
            RecipeLookupCache.invalidateAll();
            refillEnergy(rig.energyInput);
            rig.controller.tick();
            if (legacy && (engine.getPauseReason() != PauseReason.RECIPE_UNAVAILABLE
                    || engine.getActiveBatch() == null || engine.getActiveBatch().getUsedEnergy() != progress
                    || engine.getLastTickTotalPower() != 0)) {
                helper.fail("Legacy batch must retain its progress and wait when the recipe changed");
                return;
            }
            if (!legacy) {
                manager.replaceRecipes(originalRecipes.stream().filter(r -> !r.id().equals(holder.id())).toList());
                RecipeLookupCache.invalidateAll();
                engine.loadNbt(engine.toNbt(level.registryAccess()), level.registryAccess());
            } else {
                manager.replaceRecipes(originalRecipes);
                RecipeLookupCache.invalidateAll();
            }
            if (!runUntilIdle(helper, rig, 800)) return;
            if (countItemInHatch(rig.itemOutput, originalOutput.variant()) != originalOutput.amount()
                    || countItemInHatch(rig.itemOutput, wrong) != 0) {
                helper.fail("Active batch did not deliver exactly its original output after recipe change/reload");
                return;
            }
        } finally {
            manager.replaceRecipes(originalRecipes);
            RecipeLookupCache.invalidateAll();
        }
        helper.succeed();
    }

    private static void verifyPartialOutputPersistence(GameTestHelper helper) {
        var pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) return;
        var holder = pair.getFirst();
        var rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.MV, TechTier.MV);
        if (rig == null) return;
        var level = helper.getLevel();
        var engine = rig.controller.getProcessingEngine();
        var batch = new ProcessingBatch(holder.id(), 1, 1, 1, 2, 2);
        var first = holder.value().itemOutputs.getFirst().variant();
        batch.getPendingOutputs().addItem(first, 2);
        batch.setState(BatchState.DELIVERING);
        // Simulate an already materialized batch loaded from a previous save.
        CompoundTag saved = batch.toNbt(level.registryAccess());
        saved.putBoolean("outputsMaterialized", true);
        batch = ProcessingBatch.fromNbt(saved, level.registryAccess());
        if (batch == null || !engine.getThreadScheduler().assignBatchToSlot(0, batch)) {
            helper.fail("Could not install pending batch fixture");
            return;
        }
        var slots = rig.itemOutput.getInventory().getItemStacks();
        for (var slot : slots) {
            slot.setKey(ItemVariant.of(Items.COBBLESTONE));
            slot.setAmount(64);
        }
        var partial = slots.getFirst();
        int limit = first.getMaxStackSize();
        if (limit <= 1) { helper.fail("Expected a stackable fixture output"); return; }
        partial.setKey(first);
        partial.setAmount(limit - 1);
        int[] dirtyCalls = {0};
        engine.tick(level, rig.controller.getConditionContext(), MIMachineRecipeTypes.ASSEMBLER,
                rig.controller.getStructureCapabilities(), rig.controller.getStructureRevision(),
                rig.controller.getMultiblockInventoryComponent(), List.of(),
                rig.controller.getMemoryDatabase(), rig.controller.getUserConfig(), rig.controller.getLubricantConsumer(),
                true, () -> dirtyCalls[0]++);
        if (dirtyCalls[0] != 1 || partial.getAmount() != limit
                || batch.getPendingOutputs().getTotalItemCount() != 1) {
            helper.fail("Partial output must mark the controller dirty and leave exactly one output pending");
            return;
        }
        engine.loadNbt(engine.toNbt(level.registryAccess()), level.registryAccess());
        clearItemHatch(rig.itemOutput);
        rig.controller.tick();
        if (engine.getActiveBatch() != null || countItemInHatch(rig.itemOutput, first) != 1) {
            helper.fail("Restart after partial output must deliver just the remaining output");
            return;
        }
        helper.succeed();
    }

    /**
     * Acceptance #12: Parallel batching scales output throughput, NOT efficiency accumulation speed (+1 per batch).
     */
    private static void verifyParallelDoesNotMultiplyEfficiency(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) {
            return;
        }
        RecipeHolder<MachineRecipe> recipeA = pair.get(0);
        AssemblerRig rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.MV, TechTier.MV);
        if (rig == null) {
            return;
        }
        if (rig.controller.getStructureCapabilities().effectiveMaxParallel() != 4) {
            helper.fail("Expected MV Large Assembler effectiveMaxParallel == 4, got "
                    + rig.controller.getStructureCapabilities().effectiveMaxParallel());
            return;
        }

        // Load exact inputs for 4 parallel copies
        loadRecipeInputs(rig.itemInput, recipeA.value(), 4);
        refillEnergy(rig.energyInput);
        rig.controller.tick();

        ProcessingBatch batch = rig.controller.getProcessingEngine().getActiveBatch();
        if (batch != null && batch.getBatchParallel() != 4) {
            helper.fail("Expected batchParallel == 4, got " + batch.getBatchParallel());
            return;
        }
        if (!runUntilIdle(helper, rig, 800)) {
            return;
        }

        long fpA = RecipeLookupCache.getFingerprint(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, recipeA);
        RecipeMemoryEntry entry = rig.controller.getMemoryDatabase().getEntry(recipeA.id()).orElse(null);
        if (entry == null) {
            helper.fail("Missing memory entry after 4x parallel batch");
            return;
        }
        if (entry.accumulatedEfficiencyTicks() != 1) {
            helper.fail("Parallelism must NOT multiply efficiency growth: expected 1 tick after 4x batch, got "
                    + entry.accumulatedEfficiencyTicks());
            return;
        }
        if (entry.totalOperationsCompleted() != 4L || entry.totalBatchesCompleted() != 1L) {
            helper.fail("Expected 1 batch / 4 operations, got batches=" + entry.totalBatchesCompleted()
                    + ", ops=" + entry.totalOperationsCompleted());
            return;
        }
        long expectedPrimaryCount = recipeA.value().itemOutputs.getFirst().amount() * 4L;
        long actualOutCount = countItemInHatch(rig.itemOutput, recipeA.value().itemOutputs.getFirst().variant());
        if (actualOutCount != expectedPrimaryCount) {
            helper.fail("Expected " + expectedPrimaryCount + " output items from 4x batch, got " + actualOutCount);
            return;
        }
        if (rig.controller.getMemoryDatabase().getRawEfficiencyTicks(recipeA.id(), fpA) != 1) {
            helper.fail("Unexpected fingerprint mismatch");
            return;
        }
        helper.succeed();
    }

    /**
     * Acceptance #13: In-place structure upgrade (MV -> HV hull + parallel core) keeps 100% process memory
     * and unlocks higher parallel/power limits; mixed casing tiers are strictly rejected.
     */
    private static void verifyStructureUpgradeKeepsMemory(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) {
            return;
        }
        RecipeHolder<MachineRecipe> recipeA = pair.get(0);
        BlockPos ctrlRel = new BlockPos(3, 3, 2);
        AssemblerRig rig = buildLargeAssembler(helper, ctrlRel, TechTier.MV, TechTier.MV);
        if (rig == null) {
            return;
        }
        rig.controller.getUserConfig().setMaxParallelLimit(1);

        long fpA = RecipeLookupCache.getFingerprint(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, recipeA);
        for (int i = 0; i < 5; i++) {
            loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
            if (!runUntilIdle(helper, rig, 500)) {
                return;
            }
            clearItemHatch(rig.itemOutput);
        }
        int effBefore = rig.controller.getMemoryDatabase().getRawEfficiencyTicks(recipeA.id(), fpA);
        if (effBefore != 5) {
            helper.fail("Expected 5 efficiency ticks before upgrade, got " + effBefore);
            return;
        }

        // First verify mixed casing rejection (replace only 1 casing with HV)
        BlockPos singleCasingRel = ctrlRel.offset(1, 0, 0);
        helper.setBlock(singleCasingRel, ModuleBlocks.getCasingBlock(TechTier.HV));
        rig.controller.tick();
        if (rig.controller.isShapeValid()) {
            helper.fail("Mixed MV/HV casings must NOT form a valid structure");
            return;
        }

        // Now complete full in-place upgrade to HV casings + HV parallel core (controller never broken!)
        replaceAllCasingsAndCore(helper, ctrlRel, TechTier.HV, TechTier.HV);
        rig.controller.tick();

        if (!rig.controller.isShapeValid()) {
            helper.fail("Upgraded HV structure failed to rematch: "
                    + rig.controller.getStructureCapabilities().mismatchReason());
            return;
        }
        if (rig.controller.getStructureCapabilities().machineTier() != TechTier.HV
                || rig.controller.getStructureCapabilities().effectiveMaxParallel() != 8
                || rig.controller.getStructureCapabilities().singleRecipeMaxEu() != 1024L) {
            helper.fail("Upgraded HV capabilities mismatch: " + rig.controller.getStructureCapabilities());
            return;
        }
        int effAfterUpgrade = rig.controller.getMemoryDatabase().getRawEfficiencyTicks(recipeA.id(), fpA);
        if (effAfterUpgrade != effBefore) {
            helper.fail("Structure upgrade must keep 100% process memory: before=" + effBefore + ", after=" + effAfterUpgrade);
            return;
        }

        // Unlock parallel limit and verify 8x batch runs cleanly on upgraded HV structure
        rig.controller.getUserConfig().setMaxParallelLimit(0);
        loadRecipeInputs(rig.itemInput, recipeA.value(), 8);
        if (!runUntilIdle(helper, rig, 800)) {
            return;
        }
        long expected8x = recipeA.value().itemOutputs.getFirst().amount() * 8L;
        long actual8x = countItemInHatch(rig.itemOutput, recipeA.value().itemOutputs.getFirst().variant());
        if (actual8x != expected8x) {
            helper.fail("Expected 8x output (" + expected8x + ") after HV upgrade, got " + actual8x);
            return;
        }
        helper.succeed();
    }

    /**
     * Acceptance #16: Output blockage pauses delivery cleanly and NEVER duplicates outputs.
     */
    private static void verifyOutputBlockedNoDuplication(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) {
            return;
        }
        RecipeHolder<MachineRecipe> recipeA = pair.get(0);
        AssemblerRig rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.MV, TechTier.MV);
        if (rig == null) {
            return;
        }
        rig.controller.getUserConfig().setMaxParallelLimit(1);

        long expectedOutCount = recipeA.value().itemOutputs.getFirst().amount();
        ItemVariant expectedOutVariant = recipeA.value().itemOutputs.getFirst().variant();

        // Start 1 craft while output hatch is clear
        loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
        refillEnergy(rig.energyInput);
        rig.controller.tick();

        if (rig.controller.getProcessingEngine().getActiveBatch() == null) {
            helper.fail("Expected recipe A batch to start running (totalEu=" + recipeA.value().getTotalEu() + ")");
            return;
        }

        // Fill EVERY output hatch slot with cobblestone to simulate mid-craft output blockage
        ItemVariant blocker = ItemVariant.of(Items.COBBLESTONE);
        for (ConfigurableItemStack slot : rig.itemOutput.getInventory().getItemStacks()) {
            slot.setKey(blocker);
            slot.setAmount(64);
        }

        // Tick until batch finishes energy and enters DELIVERING
        int guard = 0;
        while (rig.controller.getProcessingEngine().getCurrentState() != BatchState.DELIVERING && guard++ < 600) {
            refillEnergy(rig.energyInput);
            rig.controller.tick();
        }
        if (rig.controller.getProcessingEngine().getCurrentState() != BatchState.DELIVERING
                || rig.controller.getProcessingEngine().getPauseReason() != PauseReason.OUTPUT_BLOCKED) {
            helper.fail("Expected DELIVERING / OUTPUT_BLOCKED, got "
                    + rig.controller.getProcessingEngine().getCurrentState()
                    + " / " + rig.controller.getProcessingEngine().getPauseReason());
            return;
        }

        long pendingTotal = rig.controller.getProcessingEngine().getActiveBatch().getPendingOutputs().getTotalItemCount();
        long expectedAllOutputs = 0L;
        for (var out : recipeA.value().itemOutputs) {
            expectedAllOutputs += out.amount();
        }
        if (pendingTotal != expectedAllOutputs) {
            helper.fail("Unexpected pending output count: expected " + expectedAllOutputs + ", got " + pendingTotal);
            return;
        }

        // Tick 50 extra ticks while blocked: outputs must NEVER duplicate and EU draw must be 0
        for (int i = 0; i < 50; i++) {
            refillEnergy(rig.energyInput);
            rig.controller.tick();
            if (rig.controller.getProcessingEngine().getLastTickTotalPower() != 0L) {
                helper.fail("Machine consumed EU while blocked in DELIVERING state");
                return;
            }
            long stillPending = rig.controller.getProcessingEngine().getActiveBatch().getPendingOutputs().getTotalItemCount();
            if (stillPending != expectedAllOutputs) {
                helper.fail("Pending outputs mutated/duplicated while blocked: " + stillPending);
                return;
            }
        }

        // Unblock output hatch and tick once -> exact single output delivered, state returns to IDLE
        clearItemHatch(rig.itemOutput);
        rig.controller.tick();
        if (rig.controller.getProcessingEngine().getCurrentState() != BatchState.IDLE) {
            helper.fail("Expected IDLE after unblocking output hatch, got "
                    + rig.controller.getProcessingEngine().getCurrentState());
            return;
        }
        long delivered = countItemInHatch(rig.itemOutput, expectedOutVariant);
        if (delivered != expectedOutCount) {
            helper.fail("Output duplication or loss detected! Expected " + expectedOutCount + ", delivered " + delivered);
            return;
        }
        helper.succeed();
    }

    /**
     * Acceptance #17: Breaking multiblock structure safely freezes active batch (PAUSED_STRUCTURE);
     * repairing resumes seamlessly with zero loss and zero duplication.
     */
    private static void verifyStructureBreakSafePauseResume(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) {
            return;
        }
        RecipeHolder<MachineRecipe> recipeA = pair.get(0);
        BlockPos ctrlRel = new BlockPos(3, 3, 2);
        AssemblerRig rig = buildLargeAssembler(helper, ctrlRel, TechTier.MV, TechTier.MV);
        if (rig == null) {
            return;
        }
        rig.controller.getUserConfig().setMaxParallelLimit(1);

        loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
        refillEnergy(rig.energyInput);
        // Run 2 ticks so batch is actively in progress
        rig.controller.tick();
        rig.controller.tick();

        ProcessingBatch batch = rig.controller.getProcessingEngine().getActiveBatch();
        if (batch == null || batch.getUsedEnergy() <= 0L || batch.getUsedEnergy() >= batch.getBatchTotalEu()) {
            helper.fail("Expected active batch mid-progress before structure break");
            return;
        }
        long frozenUsedEu = batch.getUsedEnergy();

        // Break one casing block
        BlockPos breakRel = ctrlRel.offset(-1, 0, 0);
        helper.setBlock(breakRel, Blocks.AIR);

        for (int i = 0; i < 15; i++) {
            rig.controller.tick();
        }
        if (rig.controller.isShapeValid()) {
            helper.fail("Structure should be invalid after breaking casing");
            return;
        }
        if (rig.controller.getProcessingEngine().getCurrentState() != BatchState.PAUSED_STRUCTURE
                || rig.controller.getProcessingEngine().getPauseReason() != PauseReason.STRUCTURE_INVALID) {
            helper.fail("Expected PAUSED_STRUCTURE / STRUCTURE_INVALID, got "
                    + rig.controller.getProcessingEngine().getCurrentState());
            return;
        }
        if (rig.controller.getProcessingEngine().getActiveBatch().getUsedEnergy() != frozenUsedEu) {
            helper.fail("Progress changed while paused in broken structure!");
            return;
        }

        // Restore casing block and finish craft WITHOUT adding extra inputs
        helper.setBlock(breakRel, ModuleBlocks.getCasingBlock(TechTier.MV));
        if (!runUntilIdle(helper, rig, 500)) {
            return;
        }
        long expectedOut = recipeA.value().itemOutputs.getFirst().amount();
        long actualOut = countItemInHatch(rig.itemOutput, recipeA.value().itemOutputs.getFirst().variant());
        if (actualOut != expectedOut) {
            helper.fail("Expected exact output " + expectedOut + " after structure repair resume, got " + actualOut);
            return;
        }
        helper.succeed();
    }

    /**
     * Acceptance #22 + Lubricant: Single-thread MV efficiency matches MI's exact overclock formula
     * tick-for-tick, and auto-lubricant consumes 25 mB = +1 efficiencyTick only when actively running.
     */
    private static void verifyVanillaMiParityAndLubricant(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) {
            return;
        }
        RecipeHolder<MachineRecipe> recipeA = pair.get(0);
        AssemblerRig rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.MV, TechTier.MV);
        if (rig == null) {
            return;
        }
        rig.controller.getUserConfig().setMaxParallelLimit(1);
        rig.controller.getUserConfig().setAutoLubricant(false);

        long recipeEu = recipeA.value().eu;
        long totalEu = recipeA.value().getTotalEu();
        long expectedEuTick0 = EfficiencyCalculator.computeSingleRecipeEuPerTick(recipeEu, totalEu, 8L, 128L, 0);
        int expectedTicksEff0 = (int) ((totalEu + expectedEuTick0 - 1L) / expectedEuTick0);

        loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
        int actualTicksEff0 = 0;
        while (actualTicksEff0 < 1000) {
            refillEnergy(rig.energyInput);
            rig.controller.tick();
            actualTicksEff0++;
            if (rig.controller.getProcessingEngine().getCurrentState() == BatchState.IDLE) {
                break;
            }
            long tickDraw = rig.controller.getProcessingEngine().getLastTickTotalPower();
            if (tickDraw != expectedEuTick0) {
                helper.fail("Tick " + actualTicksEff0 + " EU draw mismatch at eff=0: expected " + expectedEuTick0 + ", got " + tickDraw);
                return;
            }
        }
        if (actualTicksEff0 != expectedTicksEff0) {
            helper.fail("Vanilla MI parity tick count mismatch at eff=0: expected " + expectedTicksEff0 + ", got " + actualTicksEff0);
            return;
        }

        // Verify eff=1 tick draw matches exact MI formula: baseEu + floor(1 * totalEu / 600)
        clearItemHatch(rig.itemOutput);
        loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
        long expectedEuTick1 = EfficiencyCalculator.computeSingleRecipeEuPerTick(recipeEu, totalEu, 8L, 128L, 1);
        refillEnergy(rig.energyInput);
        rig.controller.tick();
        long actualDrawEff1 = rig.controller.getProcessingEngine().getLastTickTotalPower();
        if (actualDrawEff1 != Math.min(expectedEuTick1, totalEu)) {
            helper.fail("Vanilla MI parity EU draw mismatch at eff=1: expected " + expectedEuTick1 + ", got " + actualDrawEff1);
            return;
        }
        if (!runUntilIdle(helper, rig, 1000)) {
            return;
        }

        // Now test auto-lubricant: load 1000 mB lubricant, enable auto-lubricant, run >= 20 active ticks
        clearItemHatch(rig.itemOutput);
        rig.controller.getUserConfig().setAutoLubricant(true);
        FluidVariant lube = FluidVariant.of(MIFluids.LUBRICANT.asFluid());
        InventoryBatchAccessor.insertFluidVariant(rig.fluidInput.getInventory().getFluidStacks(), lube, 1000L);

        long fpA = RecipeLookupCache.getFingerprint(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, recipeA);
        int effBeforeLube = rig.controller.getMemoryDatabase().getRawEfficiencyTicks(recipeA.id(), fpA);
        int batchesBeforeLube = (int) rig.controller.getMemoryDatabase().getEntry(recipeA.id()).orElseThrow().totalBatchesCompleted();

        loadRecipeInputs(rig.itemInput, recipeA.value(), 2);
        for (int t = 0; t < 25; t++) {
            refillEnergy(rig.energyInput);
            rig.controller.tick();
            if (rig.controller.getProcessingEngine().getCurrentState() == BatchState.IDLE) {
                clearItemHatch(rig.itemOutput);
                loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
            }
        }
        long lubeAfterActive = rig.fluidInput.getInventory().getFluidStacks().getFirst().getAmount();
        int effAfterLube = rig.controller.getMemoryDatabase().getRawEfficiencyTicks(recipeA.id(), fpA);
        int batchesAfterLube = (int) rig.controller.getMemoryDatabase().getEntry(recipeA.id()).orElseThrow().totalBatchesCompleted();
        long lubeConsumed = 1000L - lubeAfterActive;
        if (lubeConsumed < 25L || (lubeConsumed % 25L) != 0L) {
            helper.fail("Expected lubricant consumption in 25 mB steps during active ticks, consumed=" + lubeConsumed);
            return;
        }
        int expectedLubeBoosts = (int) (lubeConsumed / 25L);
        int expectedEff = effBeforeLube + (batchesAfterLube - batchesBeforeLube) + expectedLubeBoosts;
        if (effAfterLube != expectedEff) {
            helper.fail("Expected efficiency " + expectedEff + " (with +" + expectedLubeBoosts + " lubricant), got " + effAfterLube);
            return;
        }

        // Verify ZERO lubricant consumed while idle
        if (!runUntilIdle(helper, rig, 500)) {
            return;
        }
        clearItemHatch(rig.itemInput);
        long lubeAtIdleStart = rig.fluidInput.getInventory().getFluidStacks().getFirst().getAmount();
        for (int t = 0; t < 40; t++) {
            rig.controller.tick();
        }
        long lubeAtIdleEnd = rig.fluidInput.getInventory().getFluidStacks().getFirst().getAmount();
        if (lubeAtIdleEnd != lubeAtIdleStart) {
            helper.fail("Lubricant was consumed while machine was IDLE!");
            return;
        }
        helper.succeed();
    }

    /**
     * Verifies replicator_blacklist tags, survival drop single-use DataComponent,
     * creative clone stripping, and one-way Process Memory Chip transfer.
     */
    private static void verifyMemoryChipDropCloneAndBlacklist(GameTestHelper helper) {
        ItemStack controllerItem = new ItemStack(MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().get());
        ItemStack chipItem = new ItemStack(MIBItems.PROCESS_MEMORY_CHIP.get());
        if (!controllerItem.is(ReplicatorMachineBlockEntity.BLACKLISTED)) {
            helper.fail("large_industrial_assembler must be in modern_industrialization:replicator_blacklist");
            return;
        }
        if (!chipItem.is(ReplicatorMachineBlockEntity.BLACKLISTED)) {
            helper.fail("process_memory_chip must be in modern_industrialization:replicator_blacklist");
            return;
        }

        List<RecipeHolder<MachineRecipe>> pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) {
            return;
        }
        RecipeHolder<MachineRecipe> recipeA = pair.get(0);
        long fpA = RecipeLookupCache.getFingerprint(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, recipeA);

        BlockPos ctrl1Rel = new BlockPos(3, 3, 2);
        AssemblerRig rig1 = buildLargeAssembler(helper, ctrl1Rel, TechTier.MV, TechTier.MV);
        if (rig1 == null) {
            return;
        }
        rig1.controller.getMemoryDatabase().applyLubricantBoost(recipeA.id(), fpA, 42, 600, 100L);

        // 1. Creative middle-click pick MUST strip MEMORY_SNAPSHOT
        BlockPos abs1 = helper.absolutePos(ctrl1Rel);
        BlockState state1 = helper.getLevel().getBlockState(abs1);
        BeyondMachineBlock machineBlock = (BeyondMachineBlock) state1.getBlock();
        Player mockPlayer = helper.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        ItemStack cloned = machineBlock.getCloneItemStack(
                state1,
                new BlockHitResult(Vec3.atCenterOf(abs1), Direction.NORTH, abs1, false),
                helper.getLevel(),
                abs1,
                mockPlayer);
        if (cloned.has(MIBDataComponents.MEMORY_SNAPSHOT.get())) {
            helper.fail("Creative clone pick must strip MEMORY_SNAPSHOT to prevent duplication");
            return;
        }

        // 2. Survival drop carries single-use MEMORY_SNAPSHOT
        LootParams.Builder lootBuilder = new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(abs1))
                .withParameter(LootContextParams.TOOL, new ItemStack(Items.NETHERITE_PICKAXE))
                .withOptionalParameter(LootContextParams.BLOCK_ENTITY, rig1.controller);
        List<ItemStack> drops = state1.getDrops(lootBuilder);
        ItemStack droppedController = drops.stream()
                .filter(s -> s.is(MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.item().get()))
                .findFirst()
                .orElse(ItemStack.EMPTY);
        if (droppedController.isEmpty() || !droppedController.has(MIBDataComponents.MEMORY_SNAPSHOT.get())) {
            helper.fail("Survival drop of controller must carry MEMORY_SNAPSHOT DataComponent");
            return;
        }

        // Place second controller using dropped stack -> restores memory AND consumes component from stack
        BlockPos ctrl2Rel = new BlockPos(6, 3, 2);
        helper.setBlock(ctrl2Rel, MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().get());
        LargeAssemblerBlockEntity ctrl2 = helper.getBlockEntity(ctrl2Rel);
        ctrl2.onPlaced(null, droppedController);
        if (ctrl2.getMemoryDatabase().getRawEfficiencyTicks(recipeA.id(), fpA) != 42) {
            helper.fail("Second controller did not restore memory snapshot on placement");
            return;
        }
        if (droppedController.has(MIBDataComponents.MEMORY_SNAPSHOT.get())) {
            helper.fail("MEMORY_SNAPSHOT component must be single-use and stripped from stack after placement");
            return;
        }

        // 3. One-way Process Memory Chip transfer: extract from ctrl2 (clears ctrl2) -> import into fresh ctrl3
        BlockPos ctrl3Rel = new BlockPos(6, 3, 4);
        helper.setBlock(ctrl3Rel, MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().get());
        LargeAssemblerBlockEntity ctrl3 = helper.getBlockEntity(ctrl3Rel);

        Player survivalPlayer = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        ItemStack chip = new ItemStack(MIBItems.PROCESS_MEMORY_CHIP.get());
        survivalPlayer.setItemInHand(InteractionHand.MAIN_HAND, chip);

        // Right-click ctrl2 with empty chip -> extracts & clears ctrl2
        helper.getLevel().getBlockState(helper.absolutePos(ctrl2Rel)).useItemOn(
                chip,
                helper.getLevel(),
                survivalPlayer,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(ctrl2Rel)), Direction.NORTH, helper.absolutePos(ctrl2Rel), false));
        if (!ctrl2.getMemoryDatabase().isEmpty()) {
            helper.fail("Extracting with Process Memory Chip MUST clear source controller memory");
            return;
        }
        if (!ProcessMemoryChipItem.hasMemory(chip)) {
            helper.fail("Process Memory Chip did not receive extracted snapshot");
            return;
        }

        // Right-click ctrl3 with populated chip -> imports into ctrl3 & clears chip
        helper.getLevel().getBlockState(helper.absolutePos(ctrl3Rel)).useItemOn(
                chip,
                helper.getLevel(),
                survivalPlayer,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(ctrl3Rel)), Direction.NORTH, helper.absolutePos(ctrl3Rel), false));
        if (ProcessMemoryChipItem.hasMemory(chip)) {
            helper.fail("Importing from Process Memory Chip MUST clear the chip");
            return;
        }
        if (ctrl3.getMemoryDatabase().getRawEfficiencyTicks(recipeA.id(), fpA) != 42) {
            helper.fail("Target controller did not receive transferred memory (42 ticks)");
            return;
        }
        helper.succeed();
    }

    // ==================== Phase 3 Tests ====================

    /**
     * Acceptance #2: Same recipe switching from Thread 0 to Thread 1 retains 100% process efficiency.
     */
    private static void verifyCrossThreadMemoryRetention(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) {
            return;
        }
        RecipeHolder<MachineRecipe> recipeA = pair.get(0);
        RecipeHolder<MachineRecipe> recipeB = pair.get(1);

        AssemblerRig rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.IV, TechTier.IV, TechTier.IV);
        if (rig == null) {
            return;
        }
        rig.controller.getUserConfig().setMaxParallelLimit(1);

        long fpA = RecipeLookupCache.getFingerprint(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, recipeA);

        // Run recipe A on Thread 0 for 4 batches -> efficiency == 4
        for (int i = 0; i < 4; i++) {
            loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
            refillEnergy(rig.energyInput);
            rig.controller.tick();
            Integer assignedSlot = rig.controller.getThreadScheduler().getThreadForRecipe(recipeA.id());
            if (assignedSlot != null && assignedSlot != 0) {
                helper.fail("Expected recipe A to start on thread 0 while idle, got thread " + assignedSlot);
                return;
            }
            if (!runUntilIdle(helper, rig, 500)) {
                return;
            }
            clearItemHatch(rig.itemOutput);
        }
        int effBefore = rig.controller.getMemoryDatabase().getRawEfficiencyTicks(recipeA.id(), fpA);
        if (effBefore != 4) {
            helper.fail("Expected efficiency 4 for recipe A before thread switch, got " + effBefore);
            return;
        }

        // Occupy Thread 0 with recipe B
        clearItemHatch(rig.itemInput);
        rig.controller.getUserConfig().setPowerCapEuPerTick(16L); // Keep recipe B running across tick boundary
        loadRecipeInputs(rig.itemInput, recipeB.value(), 1);
        refillEnergy(rig.energyInput);
        rig.controller.tick();
        if (!Integer.valueOf(0).equals(rig.controller.getThreadScheduler().getThreadForRecipe(recipeB.id()))) {
            helper.fail("Expected recipe B to occupy thread 0");
            return;
        }

        // Now submit recipe A while Thread 0 is busy -> MUST run on Thread 1 with 100% retained efficiency!
        rig.controller.getUserConfig().setPowerCapEuPerTick(0L);
        loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
        refillEnergy(rig.energyInput);
        rig.controller.tick();

        Integer threadForA = rig.controller.getThreadScheduler().getThreadForRecipe(recipeA.id());
        if (!Integer.valueOf(1).equals(threadForA)) {
            helper.fail("Expected recipe A to run on thread 1 while thread 0 is busy, got thread " + threadForA);
            return;
        }
        ProcessingBatch batchA = rig.controller.getThreadScheduler().getSlot(1).getActiveBatch();
        if (batchA == null || batchA.getLastTickEffectiveEfficiency() != effBefore) {
            helper.fail("Expected 100% retained efficiency (" + effBefore + ") on thread 1, got "
                    + (batchA != null ? batchA.getLastTickEffectiveEfficiency() : -1));
            return;
        }
        if (!runUntilIdle(helper, rig, 500)) {
            return;
        }
        int effAfter = rig.controller.getMemoryDatabase().getRawEfficiencyTicks(recipeA.id(), fpA);
        if (effAfter != effBefore + 1) {
            helper.fail("Expected efficiency " + (effBefore + 1) + " after thread 1 completion, got " + effAfter);
            return;
        }
        helper.succeed();
    }

    /**
     * Acceptance #5: LV..EV strictly forbid multithreading even with ST processor installed and 2 recipes ready.
     */
    private static void verifyEvForbidsMultithreading(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) {
            return;
        }
        RecipeHolder<MachineRecipe> recipeA = pair.get(0);
        RecipeHolder<MachineRecipe> recipeB = pair.get(1);

        // Install an ST Multicore Processor inside an EV hull -> MUST stay hard-locked to 1 thread!
        AssemblerRig rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.EV, TechTier.ST, TechTier.ST);
        if (rig == null) {
            return;
        }
        rig.controller.getUserConfig().setMaxThreadsLimit(32);

        if (rig.controller.getStructureCapabilities().effectiveMaxThreads() != 1) {
            helper.fail("EV tier MUST enforce effectiveMaxThreads == 1 even with ST processor, got "
                    + rig.controller.getStructureCapabilities().effectiveMaxThreads());
            return;
        }
        if (rig.controller.getStructureCapabilities().effectiveMaxParallel() != 16) {
            helper.fail("EV tier MUST clamp parallel core to 16, got "
                    + rig.controller.getStructureCapabilities().effectiveMaxParallel());
            return;
        }

        // Load BOTH recipes simultaneously and throttle power so running recipe stays active across ticks
        rig.controller.getUserConfig().setPowerCapEuPerTick(16L);
        loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
        loadRecipeInputs(rig.itemInput, recipeB.value(), 1);

        for (int t = 0; t < 10; t++) {
            refillEnergy(rig.energyInput);
            rig.controller.tick();
            int active = rig.controller.getProcessingEngine().getActiveThreadCount();
            if (active != 1) {
                helper.fail("EV machine must run strictly 1 recipe at a time, observed active threads=" + active);
                return;
            }
        }
        helper.succeed();
    }

    /**
     * Acceptance #6 + Independent Module Upgrade: IV starts at 1 thread without processor,
     * upgrades in-place to 2 threads when installing IV Multicore Processor, and runs 2 distinct recipes concurrently.
     */
    private static void verifyIvTwoConcurrentThreads(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> pair = findTwoDisjointAssemblerRecipes(helper);
        if (pair == null) {
            return;
        }
        RecipeHolder<MachineRecipe> recipeA = pair.get(0);
        RecipeHolder<MachineRecipe> recipeB = pair.get(1);

        BlockPos ctrlRel = new BlockPos(3, 3, 2);
        // Start with IV hull + IV parallel core + plain IV hull in processor slot (1 thread)
        AssemblerRig rig = buildLargeAssembler(helper, ctrlRel, TechTier.IV, TechTier.IV, null);
        if (rig == null) {
            return;
        }
        if (rig.controller.getStructureCapabilities().effectiveMaxThreads() != 1) {
            helper.fail("Without Multicore Processor, IV machine must default to 1 thread");
            return;
        }

        // In-place independent upgrade: install IV Multicore Processor at (0, 0, 2)
        helper.setBlock(ctrlRel.offset(0, 0, 2), ModuleBlocks.getMulticoreProcessor(TechTier.IV).get());
        rig.controller.tick();
        if (!rig.controller.isShapeValid() || rig.controller.getStructureCapabilities().effectiveMaxThreads() != 2) {
            helper.fail("Expected IV + IV Multicore Processor to unlock 2 threads, valid="
                    + rig.controller.isShapeValid() + ", threads="
                    + rig.controller.getStructureCapabilities().effectiveMaxThreads());
            return;
        }

        // Load BOTH recipes into physical hatches and throttle EU so both remain observable mid-flight
        rig.controller.getUserConfig().setMaxParallelLimit(1);
        rig.controller.getUserConfig().setPowerCapEuPerTick(32L);
        loadRecipeInputs(rig.itemInput, recipeA.value(), 1);
        loadRecipeInputs(rig.itemInput, recipeB.value(), 1);

        refillEnergy(rig.energyInput);
        rig.controller.tick();
        if (rig.controller.getProcessingEngine().getActiveThreadCount() != 2) {
            helper.fail("IV machine must execute 2 distinct recipes concurrently, got active="
                    + rig.controller.getProcessingEngine().getActiveThreadCount());
            return;
        }
        if (rig.controller.getProcessingEngine().getActiveRecipeIds().size() != 2) {
            helper.fail("Expected 2 distinct active recipe IDs on IV machine");
            return;
        }

        // Release power cap and verify both finish cleanly
        rig.controller.getUserConfig().setPowerCapEuPerTick(0L);
        if (!runUntilIdle(helper, rig, 500)) {
            return;
        }
        if (countItemInHatch(rig.itemOutput, recipeA.value().itemOutputs.getFirst().variant()) < recipeA.value().itemOutputs.getFirst().amount()
                || countItemInHatch(rig.itemOutput, recipeB.value().itemOutputs.getFirst().variant()) < recipeB.value().itemOutputs.getFirst().amount()) {
            helper.fail("Expected outputs from both concurrent IV recipes");
            return;
        }
        helper.succeed();
    }

    /**
     * Acceptance #7: LuV runs 4 distinct recipes simultaneously, each independently at 64 parallel (total 256).
     */
    private static void verifyLuvFourThreadsIndependent64(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> recipes = findDistinctAssemblerRecipes(helper, 4);
        if (recipes == null) {
            return;
        }
        AssemblerRig rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.LUV, TechTier.LUV, TechTier.LUV);
        if (rig == null) {
            return;
        }
        if (rig.controller.getStructureCapabilities().effectiveMaxThreads() != 4
                || rig.controller.getStructureCapabilities().effectiveMaxParallel() != 64) {
            helper.fail("Unexpected LuV capabilities: " + rig.controller.getStructureCapabilities());
            return;
        }

        rig.controller.getUserConfig().setPowerCapEuPerTick(2048L);
        ThreadScheduler scheduler = rig.controller.getThreadScheduler();
        for (RecipeHolder<MachineRecipe> holder : recipes) {
            scheduler.enqueueTask(holder.id(), 64L, buildIsolatedPoolForRecipe(holder.value(), 64));
        }

        refillEnergy(rig.energyInput);
        rig.controller.tick();

        if (scheduler.getActiveBatchCount() != 4) {
            helper.fail("Expected 4 concurrent active batches on LuV, got " + scheduler.getActiveBatchCount());
            return;
        }
        for (int i = 0; i < 4; i++) {
            ProcessingBatch batch = scheduler.getSlot(i).getActiveBatch();
            if (batch == null || batch.getBatchParallel() != 64) {
                helper.fail("Expected LuV thread " + i + " to run 64 parallel independently, got "
                        + (batch != null ? batch.getBatchParallel() : 0));
                return;
            }
        }
        if (scheduler.getTotalActiveParallelOperations() != 256L) {
            helper.fail("Expected 256 total parallel ops across 4 LuV threads, got "
                    + scheduler.getTotalActiveParallelOperations());
            return;
        }
        helper.succeed();
    }

    /**
     * Acceptance #8 & #9: LuV with only 1 recipe executes max 64 parallel (NOT 256);
     * idle threads NEVER lend parallel capacity to busy threads.
     */
    private static void verifyLuvSingleRecipeCappedNoBorrowing(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> recipes = findDistinctAssemblerRecipes(helper, 2);
        if (recipes == null) {
            return;
        }
        RecipeHolder<MachineRecipe> recipeA = recipes.get(0);
        RecipeHolder<MachineRecipe> recipeB = recipes.get(1);

        AssemblerRig rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.LUV, TechTier.LUV, TechTier.LUV);
        if (rig == null) {
            return;
        }

        rig.controller.getUserConfig().setPowerCapEuPerTick(512L);
        ThreadScheduler scheduler = rig.controller.getThreadScheduler();

        // Submit 256 operations of the SAME recipe across 4 separate submissions
        for (int i = 0; i < 4; i++) {
            scheduler.enqueueTask(recipeA.id(), 64L, buildIsolatedPoolForRecipe(recipeA.value(), 64));
        }
        if (scheduler.getQueuedRecipeCount() != 1) {
            helper.fail("All submissions of the same recipe MUST merge into 1 queue, got " + scheduler.getQueuedRecipeCount());
            return;
        }

        refillEnergy(rig.energyInput);
        rig.controller.tick();

        if (scheduler.getActiveBatchCount() != 1) {
            helper.fail("LuV single recipe must occupy strictly 1 thread (3 idle), got active=" + scheduler.getActiveBatchCount());
            return;
        }
        ProcessingBatch batch0 = scheduler.getSlot(0).getActiveBatch();
        if (batch0 == null || batch0.getBatchParallel() != 64) {
            helper.fail("LuV single recipe max parallel MUST be 64 (NOT 256), got "
                    + (batch0 != null ? batch0.getBatchParallel() : 0));
            return;
        }
        if (!scheduler.getSlot(1).isIdle() || !scheduler.getSlot(2).isIdle() || !scheduler.getSlot(3).isIdle()) {
            helper.fail("Slots 1..3 must remain IDLE when only 1 recipe exists");
            return;
        }

        // Now add 128 operations of recipe B while 2 threads remain idle: recipe B must ALSO cap at 64 (NOT 128!)
        scheduler.enqueueTask(recipeB.id(), 128L, buildIsolatedPoolForRecipe(recipeB.value(), 128));
        refillEnergy(rig.energyInput);
        rig.controller.tick();

        if (scheduler.getActiveBatchCount() != 2) {
            helper.fail("Expected 2 active threads for 2 recipes, got " + scheduler.getActiveBatchCount());
            return;
        }
        ProcessingBatch batch1 = scheduler.getSlot(1).getActiveBatch();
        if (batch1 == null || batch1.getBatchParallel() != 64) {
            helper.fail("Idle threads must NOT transfer parallel capacity: expected 64 for recipe B, got "
                    + (batch1 != null ? batch1.getBatchParallel() : 0));
            return;
        }
        if (scheduler.getTotalActiveParallelOperations() != 128L) {
            helper.fail("Expected 64 + 64 = 128 total active parallel ops, got "
                    + scheduler.getTotalActiveParallelOperations());
            return;
        }
        helper.succeed();
    }

    /**
     * Acceptance #11: Two distinct MI recipes producing the exact same output item
     * (copper_cable via styrene_rubber vs synthetic_rubber) CAN execute concurrently on separate threads.
     */
    private static void verifySameOutputDifferentRecipesParallel(GameTestHelper helper) {
        ResourceLocation styreneId = ResourceLocation.fromNamespaceAndPath(
                "modern_industrialization", "materials/copper/assembler/cable_styrene_rubber");
        ResourceLocation syntheticId = ResourceLocation.fromNamespaceAndPath(
                "modern_industrialization", "materials/copper/assembler/cable_synthetic_rubber");

        RecipeHolder<MachineRecipe> r1 = RecipeLookupCache.getById(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, styreneId);
        RecipeHolder<MachineRecipe> r2 = RecipeLookupCache.getById(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER, syntheticId);
        if (r1 == null || r2 == null) {
            helper.fail("Expected vanilla MI copper cable styrene & synthetic rubber assembler recipes");
            return;
        }
        ItemVariant out1 = r1.value().itemOutputs.getFirst().variant();
        ItemVariant out2 = r2.value().itemOutputs.getFirst().variant();
        if (!out1.equals(out2)) {
            helper.fail("Expected identical output variant for both recipes, got " + out1 + " vs " + out2);
            return;
        }

        AssemblerRig rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.IV, TechTier.IV, TechTier.IV);
        if (rig == null) {
            return;
        }
        rig.controller.getUserConfig().setMaxParallelLimit(1);
        rig.controller.getUserConfig().setPowerCapEuPerTick(32L);

        ThreadScheduler scheduler = rig.controller.getThreadScheduler();
        scheduler.enqueueTask(r1.id(), 1L, buildIsolatedPoolForRecipe(r1.value(), 1));
        scheduler.enqueueTask(r2.id(), 1L, buildIsolatedPoolForRecipe(r2.value(), 1));

        refillEnergy(rig.energyInput);
        rig.controller.tick();

        if (scheduler.getActiveBatchCount() != 2) {
            helper.fail("Distinct recipes producing identical output MUST run on separate threads, active="
                    + scheduler.getActiveBatchCount());
            return;
        }
        Integer t1 = scheduler.getThreadForRecipe(r1.id());
        Integer t2 = scheduler.getThreadForRecipe(r2.id());
        if (t1 == null || t2 == null || t1.equals(t2)) {
            helper.fail("Expected two distinct thread indices for same-output recipes, got t1=" + t1 + ", t2=" + t2);
            return;
        }
        helper.succeed();
    }

    /**
     * Acceptance #18: ST 32 threads x 512 parallel runs 16,384 concurrent operations
     * with strictly 32 LogicalThreadSlots and 32 ProcessingBatch instances (NEVER 16,384).
     */
    private static void verifySt32x512ObjectCap(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> recipes = findDistinctAssemblerRecipes(helper, 32);
        if (recipes == null) {
            return;
        }
        AssemblerRig rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.ST, TechTier.ST, TechTier.ST);
        if (rig == null) {
            return;
        }
        if (rig.controller.getStructureCapabilities().effectiveMaxThreads() != 32
                || rig.controller.getStructureCapabilities().effectiveMaxParallel() != 512) {
            helper.fail("Unexpected ST capabilities: " + rig.controller.getStructureCapabilities());
            return;
        }

        // Cap power mildly so all 32 batches remain active across multiple verification ticks
        rig.controller.getUserConfig().setPowerCapEuPerTick(32_000L);
        ThreadScheduler scheduler = rig.controller.getThreadScheduler();
        for (RecipeHolder<MachineRecipe> holder : recipes) {
            scheduler.enqueueTask(holder.id(), 512L, buildIsolatedPoolForRecipe(holder.value(), 512));
        }

        for (int t = 0; t < 5; t++) {
            refillEnergy(rig.energyInput);
            rig.controller.tick();
            if (scheduler.getAllocatedSlotCount() != 32) {
                helper.fail("Expected strictly 32 LogicalThreadSlots at ST, got " + scheduler.getAllocatedSlotCount());
                return;
            }
            if (scheduler.getActiveBatchCount() != 32) {
                helper.fail("Expected strictly 32 active ProcessingBatch objects at ST (NOT 16,384), got "
                        + scheduler.getActiveBatchCount());
                return;
            }
            if (scheduler.getTotalActiveParallelOperations() != 16_384L) {
                helper.fail("Expected 32 x 512 = 16,384 total active parallel ops, got "
                        + scheduler.getTotalActiveParallelOperations());
                return;
            }
            long draw = rig.controller.getProcessingEngine().getLastTickTotalPower();
            if (draw <= 0L || draw > 32_000L) {
                helper.fail("ST 32x512 power draw out of bounds: " + draw);
                return;
            }
        }
        helper.succeed();
    }

    /**
     * Acceptance #23: Combined power draw across all active threads NEVER exceeds
     * either structure/user power cap OR actual available energy in energy hatches.
     */
    private static void verifyMultithreadPowerCapAndFairness(GameTestHelper helper) {
        List<RecipeHolder<MachineRecipe>> recipes = findDistinctAssemblerRecipes(helper, 4);
        if (recipes == null) {
            return;
        }
        AssemblerRig rig = buildLargeAssembler(helper, new BlockPos(3, 3, 2), TechTier.LUV, TechTier.LUV, TechTier.LUV);
        if (rig == null) {
            return;
        }

        ThreadScheduler scheduler = rig.controller.getThreadScheduler();
        for (RecipeHolder<MachineRecipe> holder : recipes) {
            scheduler.enqueueTask(holder.id(), 64L, buildIsolatedPoolForRecipe(holder.value(), 64));
        }

        // Part 1: Enforce strict user/structure power cap (1000 EU/t across 4 busy threads)
        long strictCap = 1_000L;
        rig.controller.getUserConfig().setPowerCapEuPerTick(strictCap);
        for (int t = 0; t < 10; t++) {
            refillEnergy(rig.energyInput);
            rig.controller.tick();

            long totalDraw = rig.controller.getProcessingEngine().getLastTickTotalPower();
            if (totalDraw <= 0L || totalDraw > strictCap) {
                helper.fail("Combined multi-thread power exceeded cap " + strictCap + ": got " + totalDraw);
                return;
            }
            long sumSlots = 0L;
            for (int s = 0; s < 4; s++) {
                LogicalThreadSlot slot = scheduler.getSlot(s);
                if (slot.getLastTickPower() <= 0L) {
                    helper.fail("Fair PowerDistributor should allocate > 0 EU to active slot " + s);
                    return;
                }
                sumSlots += slot.getLastTickPower();
            }
            if (sumSlots != totalDraw) {
                helper.fail("Sum of per-thread power (" + sumSlots + ") != total consumed (" + totalDraw + ")");
                return;
            }
        }

        // Part 2: Supply-limited test (drain energy hatch to exactly 300 EU, lift user cap)
        rig.controller.getUserConfig().setPowerCapEuPerTick(0L);
        long currentStored = rig.energyInput.getEnergyComponent().getEu();
        if (currentStored > 300L) {
            rig.energyInput.getEnergyComponent().consumeEu(currentStored - 300L, Simulation.ACT);
        }
        rig.controller.tick();

        long supplyDraw = rig.controller.getProcessingEngine().getLastTickTotalPower();
        if (supplyDraw > 300L || supplyDraw <= 0L) {
            helper.fail("Combined multi-thread power exceeded available hatch supply 300 EU: got " + supplyDraw);
            return;
        }
        if (rig.energyInput.getEnergyComponent().getEu() < 0L) {
            helper.fail("Energy hatch went negative after multi-thread consumption");
            return;
        }
        helper.succeed();
    }

    // ==================== Shared GameTest Helpers ====================

    private record AssemblerRig(
            LargeAssemblerBlockEntity controller,
            ItemHatch itemInput,
            ItemHatch itemOutput,
            FluidHatch fluidInput,
            EnergyHatch energyInput) {}

    private static AssemblerRig buildLargeAssembler(
            GameTestHelper helper,
            BlockPos ctrlRel,
            TechTier casingTier,
            TechTier parallelCoreTier) {
        return buildLargeAssembler(helper, ctrlRel, casingTier, parallelCoreTier, null);
    }

    private static AssemblerRig buildLargeAssembler(
            GameTestHelper helper,
            BlockPos ctrlRel,
            TechTier casingTier,
            TechTier parallelCoreTier,
            @Nullable TechTier processorTier) {
        Block casing = ModuleBlocks.getCasingBlock(casingTier);

        // Fill 3x3x3 footprint for controller facing NORTH: template (x,y,z) -> world (-x, y, +z)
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

        // Place controller at (0, 0, 0)
        helper.setBlock(ctrlRel, MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().get());
        LargeAssemblerBlockEntity controller = helper.getBlockEntity(ctrlRel);
        controller.orientation.facingDirection = Direction.NORTH;
        controller.unlink();

        // Place Parallel Core at template (0, +1, +1) -> world (0, +1, +1)
        helper.setBlock(ctrlRel.offset(0, 1, 1), ModuleBlocks.getParallelCore(parallelCoreTier).get());

        // Optional Multicore Processor at template (0, 0, +2) -> world (0, 0, +2)
        if (processorTier != null) {
            helper.setBlock(ctrlRel.offset(0, 0, 2), ModuleBlocks.getMulticoreProcessor(processorTier).get());
        }

        // Place hatches on bottom layer y = -1
        BlockPos itemInRel = ctrlRel.offset(1, -1, 0);   // template (-1, -1, 0)
        BlockPos itemOutRel = ctrlRel.offset(0, -1, 0);  // template (0, -1, 0)
        BlockPos fluidInRel = ctrlRel.offset(-1, -1, 0); // template (1, -1, 0)
        BlockPos energyInRel = ctrlRel.offset(0, -1, 1); // template (0, -1, 1)

        helper.setBlock(itemInRel, MultiblockHatches.HIGHLY_ADVANCED_ITEM.input().asBlock());
        helper.setBlock(itemOutRel, MultiblockHatches.HIGHLY_ADVANCED_ITEM.output().asBlock());
        helper.setBlock(fluidInRel, MultiblockHatches.ADVANCED_FLUID.input().asBlock());
        Block energyHatchBlock = casingTier.isAtLeast(TechTier.IV)
                ? MultiblockHatches.SUPERCONDUCTOR_ENERGY.input().asBlock()
                : MultiblockHatches.EV_ENERGY.input().asBlock();
        helper.setBlock(energyInRel, energyHatchBlock);

        // Trigger initial structure match
        controller.tick();
        if (!controller.isShapeValid()) {
            helper.fail("Large Industrial Assembler failed to form: "
                    + controller.getStructureCapabilities().mismatchReason());
            return null;
        }

        return new AssemblerRig(
                controller,
                helper.getBlockEntity(itemInRel),
                helper.getBlockEntity(itemOutRel),
                helper.getBlockEntity(fluidInRel),
                helper.getBlockEntity(energyInRel));
    }

    private static List<RecipeHolder<MachineRecipe>> findDistinctAssemblerRecipes(GameTestHelper helper, int count) {
        Collection<RecipeHolder<MachineRecipe>> all =
                RecipeLookupCache.getAll(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER);
        List<RecipeHolder<MachineRecipe>> result = new ArrayList<>();
        for (RecipeHolder<MachineRecipe> holder : all) {
            MachineRecipe r = holder.value();
            if (!r.conditions.isEmpty() || r.getTotalEu() < 160L) {
                continue;
            }
            boolean valid = true;
            for (var in : r.itemInputs) {
                if (in.ingredient().getItems().length == 0) {
                    valid = false;
                    break;
                }
            }
            for (var fin : r.fluidInputs) {
                if (fin.fluid().getStacks().length == 0) {
                    valid = false;
                    break;
                }
            }
            if (valid) {
                result.add(holder);
                if (result.size() >= count) {
                    return result;
                }
            }
        }
        helper.fail("Expected at least " + count + " valid vanilla MI assembler recipes, found " + result.size());
        return null;
    }

    private static IsolatedInputPool buildIsolatedPoolForRecipe(MachineRecipe recipe, int copies) {
        IsolatedInputPool pool = new IsolatedInputPool();
        for (var in : recipe.itemInputs) {
            ItemStack sample = in.ingredient().getItems()[0];
            long needed = in.probability() <= 0.0f ? in.amount() : (long) in.amount() * copies;
            pool.depositItem(ItemVariant.of(sample), needed);
        }
        for (var fin : recipe.fluidInputs) {
            FluidStack sample = fin.fluid().getStacks()[0];
            long needed = fin.probability() <= 0.0f ? fin.amount() : fin.amount() * copies;
            pool.depositFluid(FluidVariant.of(sample), needed);
        }
        return pool;
    }

    private static void replaceAllCasingsAndCore(
            GameTestHelper helper,
            BlockPos ctrlRel,
            TechTier newCasingTier,
            TechTier newCoreTier) {
        Block newCasing = ModuleBlocks.getCasingBlock(newCasingTier);
        Set<BlockPos> keepPositions = Set.of(
                ctrlRel,
                ctrlRel.offset(0, 0, 1),   // hollow interior
                ctrlRel.offset(0, 1, 1),   // parallel core
                ctrlRel.offset(1, -1, 0),  // item input hatch
                ctrlRel.offset(0, -1, 0),  // item output hatch
                ctrlRel.offset(-1, -1, 0), // fluid input hatch
                ctrlRel.offset(0, -1, 1)   // energy input hatch
        );
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = 0; z <= 2; z++) {
                    BlockPos p = ctrlRel.offset(-x, y, z);
                    if (!keepPositions.contains(p)) {
                        helper.setBlock(p, newCasing);
                    }
                }
            }
        }
        helper.setBlock(ctrlRel.offset(0, 1, 1), ModuleBlocks.getParallelCore(newCoreTier).get());
    }

    /**
     * Dynamically picks two real vanilla MI ASSEMBLER recipes that are deterministic,
     * item-only, MV-compatible, fast enough for GameTests, and have disjoint input item sets.
     */
    private static List<RecipeHolder<MachineRecipe>> findTwoDisjointAssemblerRecipes(GameTestHelper helper) {
        Collection<RecipeHolder<MachineRecipe>> all =
                RecipeLookupCache.getAll(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER);
        List<RecipeHolder<MachineRecipe>> candidates = new ArrayList<>();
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
            boolean deterministic = true;
            for (var in : r.itemInputs) {
                if (in.probability() < 1.0f || in.ingredient().getItems().length == 0 || in.amount() > 8) {
                    deterministic = false;
                    break;
                }
            }
            for (var out : r.itemOutputs) {
                if (out.probability() < 1.0f || out.amount() > 8) {
                    deterministic = false;
                    break;
                }
            }
            if (deterministic) {
                candidates.add(holder);
            }
        }

        if (candidates.size() < 2) {
            helper.fail("Could not find 2 suitable deterministic vanilla MI assembler recipes (found " + candidates.size() + ")");
            return null;
        }

        RecipeHolder<MachineRecipe> first = candidates.get(0);
        Set<Item> firstInputs = collectInputItems(first.value());
        for (int i = 1; i < candidates.size(); i++) {
            RecipeHolder<MachineRecipe> second = candidates.get(i);
            Set<Item> secondInputs = collectInputItems(second.value());
            boolean overlaps = false;
            for (Item item : secondInputs) {
                if (firstInputs.contains(item)) {
                    overlaps = true;
                    break;
                }
            }
            if (!overlaps) {
                return List.of(first, second);
            }
        }

        return List.of(candidates.get(0), candidates.get(1));
    }

    private static Set<Item> collectInputItems(MachineRecipe recipe) {
        Set<Item> items = new HashSet<>();
        for (var in : recipe.itemInputs) {
            for (ItemStack s : in.ingredient().getItems()) {
                items.add(s.getItem());
            }
        }
        return items;
    }

    private static void loadRecipeInputs(ItemHatch hatch, MachineRecipe recipe, int copies) {
        for (var in : recipe.itemInputs) {
            ItemStack sample = in.ingredient().getItems()[0];
            ItemVariant variant = ItemVariant.of(sample);
            long total = (long) in.amount() * copies;
            InventoryBatchAccessor.insertItemVariant(hatch.getInventory().getItemStacks(), variant, total);
        }
    }

    private static void clearItemHatch(ItemHatch hatch) {
        for (ConfigurableItemStack stack : hatch.getInventory().getItemStacks()) {
            stack.empty();
        }
    }

    private static long countItemInHatch(ItemHatch hatch, ItemVariant variant) {
        long total = 0L;
        for (ConfigurableItemStack stack : hatch.getInventory().getItemStacks()) {
            if (stack.getResource().equals(variant)) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    private static void refillEnergy(EnergyHatch hatch) {
        long rem = hatch.getEnergyComponent().getRemainingCapacity();
        if (rem > 0L) {
            hatch.getEnergyComponent().insertEu(rem, Simulation.ACT);
        }
    }

    private static boolean runUntilIdle(GameTestHelper helper, AssemblerRig rig, int maxTicks) {
        for (int t = 0; t < maxTicks; t++) {
            refillEnergy(rig.energyInput);
            rig.controller.tick();
            if (rig.controller.getProcessingEngine().getCurrentState() == BatchState.IDLE) {
                return true;
            }
        }
        helper.fail("Machine did not return to IDLE within " + maxTicks + " ticks (state="
                + rig.controller.getProcessingEngine().getCurrentState()
                + ", pause=" + rig.controller.getProcessingEngine().getPauseReason() + ")");
        return false;
    }
}
