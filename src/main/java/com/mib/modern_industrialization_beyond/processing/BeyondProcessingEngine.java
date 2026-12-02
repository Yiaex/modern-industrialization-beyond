package com.mib.modern_industrialization_beyond.processing;

import aztech.modern_industrialization.machines.components.EnergyComponent;
import aztech.modern_industrialization.machines.components.MultiblockInventoryComponent;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import aztech.modern_industrialization.machines.recipe.condition.MachineProcessCondition;
import aztech.modern_industrialization.util.Simulation;
import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import com.mib.modern_industrialization_beyond.energy.PowerDistributor;
import com.mib.modern_industrialization_beyond.machine.LubricantConsumerComponent;
import com.mib.modern_industrialization_beyond.machine.MachineUserConfig;
import com.mib.modern_industrialization_beyond.memory.EfficiencyCalculator;
import com.mib.modern_industrialization_beyond.memory.RecipeMemoryDatabase;
import com.mib.modern_industrialization_beyond.multiblock.StructureCapabilities;
import com.mib.modern_industrialization_beyond.progression.TierGateValidator;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import com.mib.modern_industrialization_beyond.recipe.RecipeFingerprint;
import com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool;
import com.mib.modern_industrialization_beyond.scheduler.LogicalThreadSlot;
import com.mib.modern_industrialization_beyond.scheduler.RecipeTaskQueue;
import com.mib.modern_industrialization_beyond.scheduler.SchedulingPolicy;
import com.mib.modern_industrialization_beyond.scheduler.ThreadScheduler;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

/**
 * Transaction-safe multi-threaded logical processing engine (1..32 independent LogicalThreadSlots).
 *
 * Enforced guarantees:
 * - Zero OS threads: pure server-tick state machine with at most 32 LogicalThreadSlots and 32 ProcessingBatches.
 * - Strict recipe uniqueness lock: no two logical threads execute the same recipeId concurrently.
 * - Independent per-thread parallel cap: idle threads NEVER lend parallel capacity to busy threads.
 * - Shared controller RecipeMemoryDatabase: 100% efficiency retention across recipe & thread switches, +1/batch.
 * - Fair proportional multi-thread power allocation via {@link PowerDistributor}, never exceeding power cap or stored EU.
 * - Atomic input consumption and once-only output materialization into persistent {@link PendingOutputBuffer}.
 */
public final class BeyondProcessingEngine {
    private final ThreadScheduler scheduler = new ThreadScheduler();
    @Nullable
    private ResourceLocation lastActiveRecipeId;
    private PauseReason machinePauseReason = PauseReason.NONE;
    private long lastTickTotalPower = 0L;
    private long lastTickCompletedOperations;

    // Idle physical recipe scan cache (keyed by inventory hash, structure rev, config rev, active recipe count)
    private int lastIdleInvHash = Integer.MIN_VALUE;
    private long lastIdleStructureRev = -1L;
    private long lastIdleConfigRev = -1L;
    private long lastIdleRecipeRev = -1L;
    private int lastIdleActiveCount = -1;
    private boolean lastIdleNoPhysicalMatch = false;

    public ThreadScheduler getThreadScheduler() {
        return scheduler;
    }

    /**
     * Convenience accessor returning the first active batch (slot 0 if active, else first busy slot).
     */
    @Nullable
    public ProcessingBatch getActiveBatch() {
        for (LogicalThreadSlot slot : scheduler.getSlots()) {
            if (slot.hasActiveBatch()) {
                return slot.getActiveBatch();
            }
        }
        return null;
    }

    public int getActiveThreadCount() {
        return scheduler.getActiveBatchCount();
    }

    public long getTotalActiveParallelOperations() {
        return scheduler.getTotalActiveParallelOperations();
    }

    public Set<ResourceLocation> getActiveRecipeIds() {
        return scheduler.getActiveRecipeIds();
    }

    @Nullable
    public ResourceLocation getLastActiveRecipeId() {
        return lastActiveRecipeId;
    }

    public PauseReason getPauseReason() {
        return machinePauseReason;
    }

    public long getLastTickCompletedOperations() {
        return lastTickCompletedOperations;
    }

    public long getLastTickTotalPower() {
        return lastTickTotalPower;
    }

    public BatchState getCurrentState() {
        boolean anyDelivering = false;
        boolean anyPausedStructure = false;
        boolean anyPausedPower = false;
        for (LogicalThreadSlot slot : scheduler.getSlots()) {
            BatchState st = slot.getState();
            if (st == BatchState.RUNNING) {
                return BatchState.RUNNING;
            }
            if (st == BatchState.DELIVERING) {
                anyDelivering = true;
            } else if (st == BatchState.PAUSED_STRUCTURE) {
                anyPausedStructure = true;
            } else if (st == BatchState.PAUSED_NO_POWER) {
                anyPausedPower = true;
            }
        }
        if (anyDelivering) {
            return BatchState.DELIVERING;
        }
        if (anyPausedStructure) {
            return BatchState.PAUSED_STRUCTURE;
        }
        if (anyPausedPower) {
            return BatchState.PAUSED_NO_POWER;
        }
        return BatchState.IDLE;
    }

    public void invalidateScanCache() {
        lastIdleNoPhysicalMatch = false;
        lastIdleInvHash = Integer.MIN_VALUE;
    }

    public void handleStructureBroken() {
        invalidateScanCache();
        lastTickTotalPower = 0L;
        machinePauseReason = PauseReason.STRUCTURE_INVALID;
        scheduler.pauseAllForBrokenStructure();
    }

    public void handleStructureRestored() {
        invalidateScanCache();
        scheduler.resumeAllAfterStructureRestored();
        if (machinePauseReason == PauseReason.STRUCTURE_INVALID) {
            machinePauseReason = PauseReason.NONE;
        }
    }

    /**
     * Advances all logical thread slots by one server tick.
     *
     * @return true if at least one logical thread actively consumed energy this tick
     */
    public boolean tick(
            ServerLevel level,
            MachineProcessCondition.Context conditionContext,
            MachineRecipeType recipeType,
            StructureCapabilities caps,
            long structureRevision,
            MultiblockInventoryComponent inventory,
            List<EnergyComponent> energyInputs,
            RecipeMemoryDatabase memoryDb,
            MachineUserConfig userConfig,
            LubricantConsumerComponent fallbackLubricant,
            boolean redstoneAllowed,
            Runnable markDirty) {
        return tick(level, conditionContext, List.of(recipeType), caps, structureRevision, inventory,
                energyInputs, memoryDb, userConfig, fallbackLubricant, redstoneAllowed, markDirty);
    }

    public boolean tick(
            ServerLevel level,
            MachineProcessCondition.Context conditionContext,
            List<MachineRecipeType> recipeTypes,
            StructureCapabilities caps,
            long structureRevision,
            MultiblockInventoryComponent inventory,
            List<EnergyComponent> energyInputs,
            RecipeMemoryDatabase memoryDb,
            MachineUserConfig userConfig,
            LubricantConsumerComponent fallbackLubricant,
            boolean redstoneAllowed,
            Runnable markDirty) {
        return tick(level, conditionContext, recipeTypes, caps, structureRevision, inventory, energyInputs, memoryDb,
                userConfig, fallbackLubricant, redstoneAllowed, 0, markDirty);
    }

    public boolean tick(
            ServerLevel level,
            MachineProcessCondition.Context conditionContext,
            List<MachineRecipeType> recipeTypes,
            StructureCapabilities caps,
            long structureRevision,
            MultiblockInventoryComponent inventory,
            List<EnergyComponent> energyInputs,
            RecipeMemoryDatabase memoryDb,
            MachineUserConfig userConfig,
            LubricantConsumerComponent fallbackLubricant,
            boolean redstoneAllowed,
            long upgradeEu,
            Runnable markDirty) {
        lastTickCompletedOperations = 0L;
        if (!caps.valid()) {
            handleStructureBroken();
            return false;
        }

        int allowedThreads = scheduler.computeAllowedThreads(caps, userConfig);
        scheduler.ensureSlotCapacity(allowedThreads);
        scheduler.resumeAllAfterStructureRestored();

        int slotCount = scheduler.getAllocatedSlotCount();
        boolean[] completedDeliveryThisTick = new boolean[slotCount];

        // Phase A: Drain DELIVERING batches across ALL allocated slots (prevents duplication & clears blocked slots)
        boolean anyBlockedDelivery = false;
        for (int i = 0; i < slotCount; i++) {
            LogicalThreadSlot slot = scheduler.getSlot(i);
            ProcessingBatch batch = slot.getActiveBatch();
            if (batch != null && batch.getState() == BatchState.DELIVERING) {
                slot.setLastTickPower(0L);
                long previousOutputRevision = batch.getPendingOutputs().mutationRevision();
                if (tryDeliverBatchOutputs(level, batch, inventory)) {
                    finalizeCompletedSlot(slot, level, recipeTypes, caps, memoryDb, markDirty);
                    completedDeliveryThisTick[i] = true;
                } else {
                    if (batch.getPendingOutputs().mutationRevision() != previousOutputRevision) markDirty.run();
                    slot.setPauseReason(PauseReason.OUTPUT_BLOCKED);
                    anyBlockedDelivery = true;
                }
            }
        }

        // Phase B: Respect master switch and redstone control (zero efficiency decay)
        if (!userConfig.isEnabled()) {
            pauseAllRunningSlots(PauseReason.DISABLED_BY_USER);
            machinePauseReason = PauseReason.DISABLED_BY_USER;
            lastTickTotalPower = 0L;
            return false;
        }
        if (!redstoneAllowed) {
            pauseAllRunningSlots(PauseReason.REDSTONE_DISABLED);
            machinePauseReason = PauseReason.REDSTONE_DISABLED;
            lastTickTotalPower = 0L;
            return false;
        }

        // Phase C: Schedule idle slots within [0 .. allowedThreads - 1]
        long availableEuForStart = computeAvailableEu(energyInputs);
        int independentParallelCap = scheduler.computeIndependentParallelLimit(caps, userConfig);
        PauseReason dispatchFailure = PauseReason.NONE;
        if (availableEuForStart > 0L) {
            for (int i = 0; i < allowedThreads; i++) {
                LogicalThreadSlot slot = scheduler.getSlot(i);
                if (!slot.isIdle() || completedDeliveryThisTick[i]) {
                    continue;
                }
                PauseReason attempt = tryDispatchQueuedTask(
                        slot, level, conditionContext, recipeTypes, caps, inventory, memoryDb, userConfig, independentParallelCap, null, markDirty);
                if (attempt == PauseReason.NONE && !slot.isIdle()) {
                    continue;
                }
                PauseReason physicalAttempt = tryDispatchPhysicalRecipe(
                        slot, level, conditionContext, recipeTypes, caps, structureRevision, inventory, memoryDb, userConfig, independentParallelCap, markDirty);
                if (physicalAttempt == PauseReason.NONE && !slot.isIdle()) {
                    continue;
                }
                PauseReason slotFail = physicalAttempt.ordinal() >= attempt.ordinal() ? physicalAttempt : attempt;
                slot.setPauseReason(slotFail);
                if (slotFail.ordinal() > dispatchFailure.ordinal()) {
                    dispatchFailure = slotFail;
                }
            }
        } else {
            for (int i = 0; i < allowedThreads; i++) {
                LogicalThreadSlot slot = scheduler.getSlot(i);
                if (slot.isIdle()) {
                    slot.setPauseReason(PauseReason.INSUFFICIENT_POWER);
                }
            }
            dispatchFailure = PauseReason.INSUFFICIENT_POWER;
        }

        // Phase D: Collect demands across ALL running/paused-power slots and allocate fairly via PowerDistributor
        long[] demands = new long[slotCount];
        MachineRecipe[] runningRecipes = new MachineRecipe[slotCount];
        int[] maxEffs = new int[slotCount];
        int[] curEffs = new int[slotCount];
        long[] singleEus = new long[slotCount];
        long[] overflowRates = upgradeEu > 0 ? new long[slotCount] : null;
        ProcessingBatch[] completed = upgradeEu > 0 ? new ProcessingBatch[slotCount] : null;
        int runnableSlots = 0;
        PauseReason runFailure = PauseReason.NONE;

        for (int i = 0; i < slotCount; i++) {
            LogicalThreadSlot slot = scheduler.getSlot(i);
            ProcessingBatch batch = slot.getActiveBatch();
            if (batch == null || batch.getState() == BatchState.DELIVERING || batch.getState() == BatchState.PAUSED_STRUCTURE) {
                continue;
            }
            MachineRecipe recipe = batch.resolveRecipe(level, recipeTypes, markDirty);
            if (recipe == null) {
                if (slot.getPauseReason() != PauseReason.RECIPE_UNAVAILABLE) {
                    batch.setState(BatchState.PAUSED_NO_POWER);
                    slot.setPauseReason(PauseReason.RECIPE_UNAVAILABLE);
                    markDirty.run();
                }
                slot.setLastTickPower(0L);
                runFailure = maxPauseReason(runFailure, PauseReason.RECIPE_UNAVAILABLE);
                continue;
            }
            if (!TierGateValidator.canMachineRunRecipe(caps.machineTier(), caps.singleRecipeMaxEu(), recipe)) {
                batch.setState(BatchState.PAUSED_NO_POWER);
                slot.setLastTickPower(0L);
                slot.setPauseReason(PauseReason.TIER_TOO_LOW);
                runFailure = maxPauseReason(runFailure, PauseReason.TIER_TOO_LOW);
                continue;
            }
            if (!recipe.conditionsMatch(conditionContext)) {
                batch.setState(BatchState.PAUSED_NO_POWER);
                slot.setLastTickPower(0L);
                slot.setPauseReason(PauseReason.CONDITION_FAILED);
                runFailure = maxPauseReason(runFailure, PauseReason.CONDITION_FAILED);
                continue;
            }

            // Also recover a saved fully powered batch that has not yet rolled its outputs.
            if (batch.getRemainingEnergy() == 0L) {
                batch.materializeOutputsOnce(recipe, ThreadLocalRandom.current());
                if (tryDeliverBatchOutputs(level, batch, inventory)) {
                    finalizeCompletedSlot(slot, level, recipeTypes, caps, memoryDb, markDirty);
                } else {
                    anyBlockedDelivery = true;
                    slot.setPauseReason(PauseReason.OUTPUT_BLOCKED);
                    markDirty.run();
                }
                continue;
            }

            int maxEff = EfficiencyCalculator.computeMaxEfficiencyTicks(
                    batch.getRecipeEu(),
                    batch.getSingleTotalEu(),
                    caps.baseRecipeEu(),
                    caps.singleRecipeMaxEu());
            int effTicks = memoryDb.getEffectiveEfficiencyTicks(
                    batch.getRecipeId(),
                    batch.getRecipeFingerprint(),
                    maxEff);
            long laneRate = EfficiencyCalculator.computeLaneRate(batch.getRecipeEu(), batch.getSingleTotalEu(),
                    caps.baseRecipeEu(), caps.singleRecipeMaxEu(), effTicks, upgradeEu);
            long singleEu = Math.min(laneRate, batch.getSingleTotalEu());
            if (overflowRates != null && i < allowedThreads && laneRate > batch.getSingleTotalEu()) {
                overflowRates[i] = SafeLongMath.mulClamped(laneRate, independentParallelCap);
            }
            long batchMaxEu = EfficiencyCalculator.computeBatchEuPerTick(singleEu, batch.getBatchParallel());
            long desired = Math.min(batchMaxEu, batch.getRemainingEnergy());

            runningRecipes[i] = recipe;
            maxEffs[i] = maxEff;
            curEffs[i] = effTicks;
            singleEus[i] = singleEu;
            demands[i] = desired;
            if (desired > 0L) {
                runnableSlots++;
            }
        }

        if (runnableSlots == 0) {
            lastTickTotalPower = 0L;
            if (anyBlockedDelivery) {
                machinePauseReason = PauseReason.OUTPUT_BLOCKED;
            } else if (runFailure != PauseReason.NONE) {
                machinePauseReason = runFailure;
            } else if (scheduler.getActiveBatchCount() == 0) {
                machinePauseReason = dispatchFailure;
            } else {
                machinePauseReason = PauseReason.NONE;
            }
            return false;
        }

        long budget = userConfig.applyPowerCap(computeAvailableEu(energyInputs));
        // Ordinary batches share the hardware limit. Only a completed one-tick recipe can spend beyond it.
        long baseBudget = Math.min(budget, caps.structureMaxEuPerTick());

        PowerDistributor.AllocationResult allocation = PowerDistributor.allocate(
                demands,
                baseBudget,
                scheduler.getPowerRoundRobinCursor());
        scheduler.setPowerRoundRobinCursor(allocation.nextRoundRobinIndex());

        long actualConsumed = consumeEuFromHatches(energyInputs, allocation.totalAllocated());
        if (actualConsumed < allocation.totalAllocated()) {
            allocation = PowerDistributor.allocate(demands, actualConsumed, scheduler.getPowerRoundRobinCursor());
        }
        lastTickTotalPower = actualConsumed;

        boolean anyActive = false;
        boolean anyStarved = false;

        for (int i = 0; i < slotCount; i++) {
            if (runningRecipes[i] == null) {
                continue;
            }
            LogicalThreadSlot slot = scheduler.getSlot(i);
            ProcessingBatch batch = slot.getActiveBatch();
            if (batch == null) {
                continue;
            }
            long give = allocation.allocations()[i];
            batch.setLastTickEffectiveEfficiency(curEffs[i]);
            batch.setLastTickMaxEfficiency(maxEffs[i]);
            batch.setLastTickSingleRecipeEu(singleEus[i]);
            slot.setLastTickPower(give);

            if (give <= 0L && batch.getRemainingEnergy() > 0L) {
                batch.setState(BatchState.PAUSED_NO_POWER);
                slot.setPauseReason(PauseReason.INSUFFICIENT_POWER);
                anyStarved = true;
                continue;
            }

            anyActive = true;
            batch.setState(BatchState.RUNNING);
            slot.setPauseReason(PauseReason.NONE);
            batch.addUsedEnergy(give);
            markDirty.run();

            if (give > 0L && isCurrentRecipe(level, recipeTypes, batch.getRecipeId(), batch.getRecipeFingerprint())) {
                boolean boosted = slot.getLubricantConsumer().tickActiveBatch(
                        batch,
                        curEffs[i],
                        maxEffs[i],
                        inventory.getFluidInputs(),
                        memoryDb,
                        userConfig,
                        level.getGameTime());
                if (boosted) {
                    batch.setLastTickEffectiveEfficiency(memoryDb.getEffectiveEfficiencyTicks(
                            batch.getRecipeId(),
                            batch.getRecipeFingerprint(),
                            maxEffs[i]));
                }
            }

            if (batch.getUsedEnergy() >= batch.getBatchTotalEu()) {
                batch.materializeOutputsOnce(runningRecipes[i], ThreadLocalRandom.current());
                if (tryDeliverBatchOutputs(level, batch, inventory)) {
                    if (completed != null && overflowRates[i] > give) completed[i] = batch;
                    finalizeCompletedSlot(slot, level, recipeTypes, caps, memoryDb, markDirty);
                } else {
                    slot.setPauseReason(PauseReason.OUTPUT_BLOCKED);
                    anyBlockedDelivery = true;
                    markDirty.run();
                }
            }
        }

        if (completed != null && budget > actualConsumed) {
            for (int i = 0; i < slotCount; i++) {
                overflowRates[i] = completed[i] == null ? 0 : overflowRates[i] - allocation.allocations()[i];
            }
            var spare = PowerDistributor.allocate(overflowRates, budget - actualConsumed, scheduler.getPowerRoundRobinCursor());
            for (int i = 0; i < slotCount; i++) {
                if (spare.allocations()[i] <= 0) continue;
                var slot = scheduler.getSlot(i);
                long extraPaid = continueOverclockedRecipe(slot, completed[i], spare.allocations()[i], level,
                        conditionContext, recipeTypes, caps, inventory, energyInputs, memoryDb, userConfig, markDirty);
                lastTickTotalPower += extraPaid;
                if (slot.getActiveBatch() != null) slot.setLastTickPower(allocation.allocations()[i] + extraPaid);
                if (slot.getState() == BatchState.DELIVERING) anyBlockedDelivery = true;
            }
        }

        if (anyActive) {
            machinePauseReason = anyBlockedDelivery ? PauseReason.OUTPUT_BLOCKED : PauseReason.NONE;
        } else if (anyBlockedDelivery) {
            machinePauseReason = PauseReason.OUTPUT_BLOCKED;
        } else if (anyStarved) {
            machinePauseReason = PauseReason.INSUFFICIENT_POWER;
        } else {
            machinePauseReason = runFailure != PauseReason.NONE ? runFailure : dispatchFailure;
        }

        return anyActive;
    }

    /** Settle fully affordable copies in bulk, then reserve and pay the fractional next copy. */
    private long continueOverclockedRecipe(LogicalThreadSlot slot, ProcessingBatch source, long budget,
            ServerLevel level, MachineProcessCondition.Context context, List<MachineRecipeType> types,
            StructureCapabilities caps, MultiblockInventoryComponent inventory, List<EnergyComponent> energyInputs,
            RecipeMemoryDatabase memory, MachineUserConfig config, Runnable markDirty) {
        ResourceLocation locked = config.getLockedRecipeId();
        if (locked != null && !locked.equals(source.getRecipeId())) return 0;
        long cost = source.getSingleTotalEu();
        long remaining = budget;
        long copiesLeft = config.getMaxParallelLimit() == 0 ? Long.MAX_VALUE
                : (long) config.effectiveParallelLimit(caps) - source.getBatchParallel();
        var holder = source.isPhysicalRecipe() ? RecipeLookupCache.getById(level, types, source.getRecipeId()) : null;
        if (source.isPhysicalRecipe() && (holder == null
                || RecipeLookupCache.getFingerprint(level, types, holder) != source.getRecipeFingerprint())) return 0;
        while (remaining > 0 && copiesLeft > 0) {
            int requested = SafeLongMath.toIntClamped(Math.min(copiesLeft, Math.max(1L, remaining / cost)));
            if (source.isPhysicalRecipe()) {
                attemptStartPhysicalRecipe(slot, level, context, types, holder, caps, inventory, memory, requested, markDirty);
            } else {
                tryDispatchQueuedTask(slot, level, context, types, caps, inventory, memory, config, requested, source, markDirty);
            }
            ProcessingBatch next = slot.getActiveBatch();
            if (next == null) break;
            long paid = consumeEuFromHatches(energyInputs, Math.min(remaining, next.getBatchTotalEu()));
            next.addUsedEnergy(paid);
            next.setLastTickSingleRecipeEu(cost);
            markDirty.run();
            remaining -= paid;
            copiesLeft -= next.getBatchParallel();
            if (next.getRemainingEnergy() > 0) break;
            // Admission above validated the same recipe fingerprint and froze its inputs.
            next.materializeOutputsOnce(next.resolveRecipe(level, types, markDirty), ThreadLocalRandom.current());
            if (!tryDeliverBatchOutputs(level, next, inventory)) {
                slot.setPauseReason(PauseReason.OUTPUT_BLOCKED);
                break;
            }
            finalizeCompletedSlot(slot, level, types, caps, memory, markDirty, false);
        }
        return budget - remaining;
    }

    private void pauseAllRunningSlots(PauseReason reason) {
        for (LogicalThreadSlot slot : scheduler.getSlots()) {
            slot.setLastTickPower(0L);
            if (slot.getState() != BatchState.DELIVERING) {
                slot.setPauseReason(reason);
            }
        }
    }

    private void finalizeCompletedSlot(
            LogicalThreadSlot slot,
            ServerLevel level,
            List<MachineRecipeType> recipeTypes,
            StructureCapabilities caps,
            RecipeMemoryDatabase memoryDb,
            Runnable markDirty) {
        finalizeCompletedSlot(slot, level, recipeTypes, caps, memoryDb, markDirty, true);
    }

    private void finalizeCompletedSlot(LogicalThreadSlot slot, ServerLevel level, List<MachineRecipeType> recipeTypes,
            StructureCapabilities caps, RecipeMemoryDatabase memoryDb, Runnable markDirty, boolean trainEfficiency) {
        ProcessingBatch batch = slot.getActiveBatch();
        if (batch == null) return;
        int maxEff = EfficiencyCalculator.computeMaxEfficiencyTicks(
                batch.getRecipeEu(),
                batch.getSingleTotalEu(),
                caps.baseRecipeEu(),
                caps.singleRecipeMaxEu());
        if (isCurrentRecipe(level, recipeTypes, batch.getRecipeId(), batch.getRecipeFingerprint())) {
            memoryDb.recordBatchCompletion(batch.getRecipeId(), batch.getRecipeFingerprint(), batch.getBatchParallel(),
                    maxEff, level.getGameTime(), trainEfficiency);
        }
        lastTickCompletedOperations += batch.getBatchParallel();
        lastActiveRecipeId = batch.getRecipeId();
        scheduler.releaseSlot(slot.getSlotIndex());
        invalidateScanCache();
        markDirty.run();
    }

    private PauseReason tryDispatchQueuedTask(
            LogicalThreadSlot slot,
            ServerLevel level,
            MachineProcessCondition.Context conditionContext,
            List<MachineRecipeType> recipeTypes,
            StructureCapabilities caps,
            MultiblockInventoryComponent inventory,
            RecipeMemoryDatabase memoryDb,
            MachineUserConfig userConfig,
            int independentParallelCap,
            @Nullable ProcessingBatch continuation,
            Runnable markDirty) {
        if (scheduler.getQueuedRecipeCount() == 0) {
            return PauseReason.NONE;
        }

        ResourceLocation locked = userConfig.getLockedRecipeId();
        List<RecipeTaskQueue> eligible = new ArrayList<>();
        for (RecipeTaskQueue q : scheduler.getQueuedRecipes()) {
            if (q.getPendingOperations() <= 0L || (q.getReturnAddress() != null && q.getReturnAddress().resolve(level) == null)) {
                continue;
            }
            if (continuation != null && (!continuation.getRecipeId().equals(q.getRecipeId())
                    || !java.util.Objects.equals(continuation.getReturnAddress(), q.getReturnAddress()))) continue;
            if (locked != null && !locked.equals(q.getRecipeId())) {
                continue;
            }
            if (scheduler.isRecipeActive(q.getRecipeId())) {
                continue;
            }
            eligible.add(q);
        }
        if (eligible.isEmpty()) {
            return PauseReason.NONE;
        }

        sortQueuedCandidates(eligible, level, recipeTypes, memoryDb, userConfig.getSchedulingPolicy());

        PauseReason bestFailure = PauseReason.NO_RECIPE_MATCH;
        for (RecipeTaskQueue q : eligible) {
            var snapshot = resolveQueuedRecipe(q, level, recipeTypes);
            if (snapshot == null) {
                bestFailure = maxPauseReason(bestFailure, PauseReason.RECIPE_UNAVAILABLE);
                continue;
            }
            MachineRecipe recipe = snapshot.recipe();
            if (continuation != null && RecipeFingerprint.compute(recipe) != continuation.getRecipeFingerprint()) continue;
            if (!TierGateValidator.canMachineRunRecipe(caps.machineTier(), caps.singleRecipeMaxEu(), recipe)) {
                bestFailure = maxPauseReason(bestFailure, PauseReason.TIER_TOO_LOW);
                continue;
            }
            if (!recipe.conditionsMatch(conditionContext)) {
                bestFailure = maxPauseReason(bestFailure, PauseReason.CONDITION_FAILED);
                continue;
            }

            int maxForBatch = (int) Math.min(independentParallelCap, q.getPendingOperations());
            if (maxForBatch <= 0) {
                continue;
            }

            int chosenParallel;
            IsolatedInputPool isolated = q.getIsolatedInputs();
            if (q.getReturnAddress() != null || !isolated.isEmpty()) {
                chosenParallel = isolated.computeMaxAffordableParallel(recipe, maxForBatch);
                if (chosenParallel <= 0) {
                    bestFailure = maxPauseReason(bestFailure, PauseReason.MISSING_INPUT);
                    continue;
                }
                if (continuation != null && q.getReturnAddress() == null) {
                    chosenParallel = InventoryBatchAccessor.computeMaxFittableParallel(
                            recipe, inventory.getItemOutputs(), inventory.getFluidOutputs(), chosenParallel);
                    if (chosenParallel <= 0) {
                        bestFailure = maxPauseReason(bestFailure, PauseReason.OUTPUT_BLOCKED);
                        continue;
                    }
                }
                if (!isolated.consumeAtomic(recipe, chosenParallel, ThreadLocalRandom.current())) {
                    bestFailure = maxPauseReason(bestFailure, PauseReason.MISSING_INPUT);
                    continue;
                }
            } else {
                int affordable = InventoryBatchAccessor.computeMaxAffordableParallel(
                        recipe, inventory.getItemInputs(), inventory.getFluidInputs(), maxForBatch);
                if (affordable <= 0) {
                    bestFailure = maxPauseReason(bestFailure, PauseReason.MISSING_INPUT);
                    continue;
                }
                int fittable = InventoryBatchAccessor.computeMaxFittableParallel(
                        recipe, inventory.getItemOutputs(), inventory.getFluidOutputs(), affordable);
                if (fittable <= 0) {
                    bestFailure = maxPauseReason(bestFailure, PauseReason.OUTPUT_BLOCKED);
                    continue;
                }
                if (!InventoryBatchAccessor.consumeInputsAtomic(
                        recipe, inventory.getItemInputs(), inventory.getFluidInputs(), fittable, ThreadLocalRandom.current())) {
                    bestFailure = maxPauseReason(bestFailure, PauseReason.MISSING_INPUT);
                    continue;
                }
                chosenParallel = fittable;
            }

            q.consumeScheduledOperations(chosenParallel);
            var address = q.getReturnAddress();
            if (q.getPendingOperations() == 0L && address != null && !isolated.isEmpty()) {
                var refunds = com.mib.modern_industrialization_beyond.integration.PatternRefundSavedData.get(level);
                refunds.deposit(address, isolated);
                refunds.refundIfAvailable(level, address);
            }
            scheduler.cleanupExhaustedQueue(q);

            long fp = RecipeFingerprint.compute(recipe);
            if (isCurrentRecipe(level, recipeTypes, q.getRecipeId(), fp)) {
                memoryDb.getOrValidate(q.getRecipeId(), fp);
            }
            long singleTotalEu = recipe.getTotalEu();
            long batchTotalEu = EfficiencyCalculator.computeBatchTotalEu(singleTotalEu, chosenParallel);
            ProcessingBatch batch = new ProcessingBatch(
                    q.getRecipeId(), fp, recipe.eu, singleTotalEu, chosenParallel, batchTotalEu);
            batch.setRecipeSnapshot(snapshot);
            batch.setReturnAddress(address);
            if (scheduler.assignBatchToSlot(slot.getSlotIndex(), batch, q)) {
                lastActiveRecipeId = q.getRecipeId();
                invalidateScanCache();
                markDirty.run();
                return PauseReason.NONE;
            }
        }
        return bestFailure;
    }

    private static boolean isCurrentRecipe(ServerLevel level, List<MachineRecipeType> recipeTypes,
            ResourceLocation recipeId, long fingerprint) {
        var current = RecipeLookupCache.getById(level, recipeTypes, recipeId);
        return current != null && RecipeLookupCache.getFingerprint(level, recipeTypes, current) == fingerprint;
    }

    @Nullable
    private static BatchRecipeSnapshot resolveQueuedRecipe(RecipeTaskQueue queue, ServerLevel level, List<MachineRecipeType> recipeTypes) {
        var snapshot = queue.admittedSnapshot(level.registryAccess(), recipeTypes);
        if (snapshot != null || queue.requiresAdmittedRecipe()) return snapshot;
        var current = RecipeLookupCache.getById(level, recipeTypes, queue.getRecipeId());
        return current == null ? null : RecipeLookupCache.getBatchSnapshot(level, current);
    }

    private void sortQueuedCandidates(
            List<RecipeTaskQueue> eligible,
            ServerLevel level,
            List<MachineRecipeType> recipeTypes,
            RecipeMemoryDatabase memoryDb,
            SchedulingPolicy policy) {
        switch (policy) {
            case ROUND_ROBIN -> eligible.sort(Comparator.comparingLong(RecipeTaskQueue::getLastServedOrder)
                    .thenComparingLong(RecipeTaskQueue::getEnqueuedOrder));
            case HIGHEST_EFFICIENCY -> eligible.sort(Comparator.comparingInt((RecipeTaskQueue q) -> {
                        var snapshot = resolveQueuedRecipe(q, level, recipeTypes);
                        return snapshot == null ? 0
                                : memoryDb.getRawEfficiencyTicks(q.getRecipeId(), RecipeFingerprint.compute(snapshot.recipe()));
                    }).reversed().thenComparingLong(RecipeTaskQueue::getEnqueuedOrder));
            case SHORTEST_JOB_FIRST -> eligible.sort(Comparator.comparingLong((RecipeTaskQueue q) -> {
                        var snapshot = resolveQueuedRecipe(q, level, recipeTypes);
                        return snapshot != null ? snapshot.recipe().getTotalEu() : Long.MAX_VALUE;
                    }).thenComparingLong(RecipeTaskQueue::getEnqueuedOrder));
            case FIFO -> eligible.sort(Comparator.comparingLong(RecipeTaskQueue::getEnqueuedOrder));
        }
    }

    private PauseReason tryDispatchPhysicalRecipe(
            LogicalThreadSlot slot,
            ServerLevel level,
            MachineProcessCondition.Context conditionContext,
            List<MachineRecipeType> recipeTypes,
            StructureCapabilities caps,
            long structureRevision,
            MultiblockInventoryComponent inventory,
            RecipeMemoryDatabase memoryDb,
            MachineUserConfig userConfig,
            int independentParallelCap,
            Runnable markDirty) {

        int invHash = inventory.hash();
        long configRev = userConfig.getRevision();
        int activeCount = scheduler.getActiveBatchCount();
        if (lastIdleNoPhysicalMatch
                && invHash == lastIdleInvHash
                && structureRevision == lastIdleStructureRev
                && configRev == lastIdleConfigRev
                && RecipeLookupCache.revision() == lastIdleRecipeRev
                && activeCount == lastIdleActiveCount) {
            return slot.getPauseReason() != PauseReason.NONE ? slot.getPauseReason() : PauseReason.NO_RECIPE_MATCH;
        }

        // 1. Locked recipe path
        ResourceLocation locked = userConfig.getLockedRecipeId();
        if (locked != null) {
            if (scheduler.isRecipeActive(locked)) {
                return PauseReason.NONE;
            }
            RecipeHolder<MachineRecipe> holder = RecipeLookupCache.getById(level, recipeTypes, locked);
            if (holder == null) {
                cacheNoPhysicalMatch(invHash, structureRevision, configRev, activeCount);
                return PauseReason.NO_RECIPE_MATCH;
            }
            PauseReason res = attemptStartPhysicalRecipe(
                    slot, level, conditionContext, recipeTypes, holder, caps, inventory, memoryDb, independentParallelCap, markDirty);
            if (res != PauseReason.NONE) {
                cacheNoPhysicalMatch(invHash, structureRevision, configRev, activeCount);
            }
            return res;
        }

        // 2. Gather all runnable physical candidates not currently active on another thread
        record PhysicalCandidate(RecipeHolder<MachineRecipe> holder, int fittableParallel, long fingerprint) {}

        Collection<RecipeHolder<MachineRecipe>> allRecipes = RecipeLookupCache.getAll(level, recipeTypes);
        List<PhysicalCandidate> candidates = new ArrayList<>();
        PauseReason bestFailure = PauseReason.NO_RECIPE_MATCH;

        for (RecipeHolder<MachineRecipe> holder : allRecipes) {
            if (scheduler.isRecipeActive(holder.id())) {
                continue;
            }
            MachineRecipe recipe = holder.value();
            int affordable = InventoryBatchAccessor.computeMaxAffordableParallel(
                    recipe, inventory.getItemInputs(), inventory.getFluidInputs(), independentParallelCap);
            if (affordable <= 0) {
                bestFailure = maxPauseReason(bestFailure, PauseReason.MISSING_INPUT);
                continue;
            }
            if (!TierGateValidator.canMachineRunRecipe(caps.machineTier(), caps.singleRecipeMaxEu(), recipe)) {
                bestFailure = maxPauseReason(bestFailure, PauseReason.TIER_TOO_LOW);
                continue;
            }
            if (!recipe.conditionsMatch(conditionContext)) {
                bestFailure = maxPauseReason(bestFailure, PauseReason.CONDITION_FAILED);
                continue;
            }
            int fittable = InventoryBatchAccessor.computeMaxFittableParallel(
                    recipe, inventory.getItemOutputs(), inventory.getFluidOutputs(), affordable);
            if (fittable <= 0) {
                bestFailure = maxPauseReason(bestFailure, PauseReason.OUTPUT_BLOCKED);
                continue;
            }
            long fp = RecipeLookupCache.getFingerprint(level, recipeTypes, holder);
            candidates.add(new PhysicalCandidate(holder, fittable, fp));
        }

        if (candidates.isEmpty()) {
            cacheNoPhysicalMatch(invHash, structureRevision, configRev, activeCount);
            return bestFailure;
        }

        // Order candidates by SchedulingPolicy
        SchedulingPolicy policy = userConfig.getSchedulingPolicy();
        switch (policy) {
            case ROUND_ROBIN -> candidates.sort(Comparator.comparingLong((PhysicalCandidate c) ->
                    scheduler.getLastServedOrder(c.holder().id()))
                    .thenComparing(c -> c.holder().id().toString()));
            case HIGHEST_EFFICIENCY -> candidates.sort(Comparator.comparingInt((PhysicalCandidate c) ->
                    memoryDb.getRawEfficiencyTicks(c.holder().id(), c.fingerprint())).reversed()
                    .thenComparing(c -> c.holder().id().toString()));
            case SHORTEST_JOB_FIRST -> candidates.sort(Comparator.comparingLong((PhysicalCandidate c) ->
                    c.holder().value().getTotalEu())
                    .thenComparing(c -> c.holder().id().toString()));
            case FIFO -> candidates.sort(Comparator.comparing(c -> c.holder().id().toString()));
        }

        for (PhysicalCandidate chosen : candidates) {
            PauseReason res = startPhysicalBatch(
                    slot, level, chosen.holder(), chosen.fingerprint(), chosen.fittableParallel(), inventory, memoryDb, markDirty);
            if (res == PauseReason.NONE) {
                return PauseReason.NONE;
            }
            bestFailure = maxPauseReason(bestFailure, res);
        }
        cacheNoPhysicalMatch(invHash, structureRevision, configRev, activeCount);
        return bestFailure;
    }

    private PauseReason attemptStartPhysicalRecipe(
            LogicalThreadSlot slot,
            ServerLevel level,
            MachineProcessCondition.Context conditionContext,
            List<MachineRecipeType> recipeTypes,
            RecipeHolder<MachineRecipe> holder,
            StructureCapabilities caps,
            MultiblockInventoryComponent inventory,
            RecipeMemoryDatabase memoryDb,
            int independentParallelCap,
            Runnable markDirty) {
        if (scheduler.isRecipeActive(holder.id())) {
            return PauseReason.NONE;
        }
        MachineRecipe recipe = holder.value();
        int affordable = InventoryBatchAccessor.computeMaxAffordableParallel(
                recipe, inventory.getItemInputs(), inventory.getFluidInputs(), independentParallelCap);
        if (affordable <= 0) {
            return PauseReason.MISSING_INPUT;
        }
        if (!TierGateValidator.canMachineRunRecipe(caps.machineTier(), caps.singleRecipeMaxEu(), recipe)) {
            return PauseReason.TIER_TOO_LOW;
        }
        if (!recipe.conditionsMatch(conditionContext)) {
            return PauseReason.CONDITION_FAILED;
        }
        int fittable = InventoryBatchAccessor.computeMaxFittableParallel(
                recipe, inventory.getItemOutputs(), inventory.getFluidOutputs(), affordable);
        if (fittable <= 0) {
            return PauseReason.OUTPUT_BLOCKED;
        }
        long fp = RecipeLookupCache.getFingerprint(level, recipeTypes, holder);
        return startPhysicalBatch(slot, level, holder, fp, fittable, inventory, memoryDb, markDirty);
    }

    private PauseReason startPhysicalBatch(
            LogicalThreadSlot slot,
            ServerLevel level,
            RecipeHolder<MachineRecipe> holder,
            long fingerprint,
            int batchParallel,
            MultiblockInventoryComponent inventory,
            RecipeMemoryDatabase memoryDb,
            Runnable markDirty) {
        MachineRecipe recipe = holder.value();
        var snapshot = RecipeLookupCache.getBatchSnapshot(level, holder);
        if (snapshot == null) return PauseReason.RECIPE_UNAVAILABLE;
        if (!InventoryBatchAccessor.consumeInputsAtomic(
                recipe, inventory.getItemInputs(), inventory.getFluidInputs(), batchParallel, ThreadLocalRandom.current())) {
            return PauseReason.MISSING_INPUT;
        }
        memoryDb.getOrValidate(holder.id(), fingerprint);
        long singleTotalEu = recipe.getTotalEu();
        long batchTotalEu = EfficiencyCalculator.computeBatchTotalEu(singleTotalEu, batchParallel);
        ProcessingBatch batch = new ProcessingBatch(
                holder.id(), fingerprint, recipe.eu, singleTotalEu, batchParallel, batchTotalEu);
        batch.markPhysicalRecipe();
        batch.setRecipeSnapshot(snapshot);
        if (!scheduler.assignBatchToSlot(slot.getSlotIndex(), batch)) {
            return PauseReason.NO_RECIPE_MATCH;
        }
        lastActiveRecipeId = holder.id();
        lastIdleNoPhysicalMatch = false;
        markDirty.run();
        return PauseReason.NONE;
    }

    private boolean tryDeliverBatchOutputs(
            ServerLevel level,
            ProcessingBatch batch,
            MultiblockInventoryComponent inventory) {
        var address = batch.getReturnAddress();
        if (address != null) {
            var bridge = address.resolve(level);
            if (bridge == null) return false;
            bridge.enqueueReturnOutputs(batch.getPendingOutputs());
            return batch.getPendingOutputs().isEmpty();
        }
        return batch.getPendingOutputs().tryDeliverTo(inventory.getItemOutputs(), inventory.getFluidOutputs());
    }

    private void cacheNoPhysicalMatch(int invHash, long structureRevision, long configRev, int activeCount) {
        lastIdleInvHash = invHash;
        lastIdleStructureRev = structureRevision;
        lastIdleConfigRev = configRev;
        lastIdleActiveCount = activeCount;
        lastIdleRecipeRev = RecipeLookupCache.revision();
        lastIdleNoPhysicalMatch = true;
    }

    private static PauseReason maxPauseReason(PauseReason a, PauseReason b) {
        return b.ordinal() > a.ordinal() ? b : a;
    }

    public static long computeAvailableEu(List<EnergyComponent> energyInputs) {
        long total = 0L;
        for (EnergyComponent energy : energyInputs) {
            total = SafeLongMath.addClamped(total, Math.max(0L, energy.getEu()));
        }
        return total;
    }

    public static long consumeEuFromHatches(List<EnergyComponent> energyInputs, long amount) {
        if (amount <= 0L) {
            return 0L;
        }
        long consumed = 0L;
        for (EnergyComponent energy : energyInputs) {
            long rem = amount - consumed;
            if (rem <= 0L) {
                break;
            }
            consumed += energy.consumeEu(rem, Simulation.ACT);
        }
        return consumed;
    }

    public CompoundTag toNbt(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put("scheduler", scheduler.toNbt(registries));
        if (lastActiveRecipeId != null) {
            tag.putString("lastActiveRecipeId", lastActiveRecipeId.toString());
        }
        tag.putInt("pauseReason", machinePauseReason.ordinal());
        return tag;
    }

    public void loadNbt(CompoundTag tag, HolderLookup.Provider registries) {
        lastActiveRecipeId = null;
        machinePauseReason = PauseReason.NONE;
        lastTickTotalPower = 0L;
        invalidateScanCache();

        if (tag == null) {
            scheduler.loadNbt(null, registries);
            return;
        }
        if (tag.contains("scheduler")) {
            scheduler.loadNbt(tag.getCompound("scheduler"), registries);
        } else {
            // Backward-compatible migration from Phase 2 single-batch save format
            scheduler.loadNbt(null, registries);
            if (tag.contains("activeBatch")) {
                ProcessingBatch legacy = ProcessingBatch.fromNbt(tag.getCompound("activeBatch"), registries);
                if (legacy != null) {
                    scheduler.assignBatchToSlot(0, legacy);
                }
            }
        }
        if (tag.contains("lastActiveRecipeId")) {
            lastActiveRecipeId = ResourceLocation.tryParse(tag.getString("lastActiveRecipeId"));
        }
        machinePauseReason = PauseReason.byOrdinal(tag.getInt("pauseReason"));
    }
}
