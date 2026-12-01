package com.mib.modern_industrialization_beyond.scheduler;

import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import com.mib.modern_industrialization_beyond.integration.PatternReturnAddress;
import com.mib.modern_industrialization_beyond.machine.MachineUserConfig;
import com.mib.modern_industrialization_beyond.multiblock.StructureCapabilities;
import com.mib.modern_industrialization_beyond.processing.BatchState;
import com.mib.modern_industrialization_beyond.processing.BatchRecipeSnapshot;
import com.mib.modern_industrialization_beyond.processing.PauseReason;
import com.mib.modern_industrialization_beyond.processing.ProcessingBatch;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Pure main-thread logical multithreading coordinator (zero OS/Java threads).
 *
 * Enforced invariants:
 * 1. Fixed hard cap of at most {@link #MAX_LOGICAL_THREADS} (32) {@link LogicalThreadSlot}s and
 *    at most 32 active {@link ProcessingBatch} objects even at ST (32 x 512 = 16,384 operations).
 * 2. Strict recipe uniqueness BiMap lock: no two logical threads may execute the same {@code recipeId}
 *    concurrently; different {@code recipeId}s producing identical outputs ARE allowed concurrently.
 * 3. Independent per-thread parallel ceiling: each slot receives at most
 *    {@code effectiveParallelLimit(caps)} copies; idle threads NEVER lend parallel capacity.
 * 4. Hard progression thread gate: LV..EV strictly allow 1 thread; IV..ST allow min(casing, processor, userConfig).
 */
public final class ThreadScheduler {
    public static final int MAX_LOGICAL_THREADS = TechTier.ST.defaultMaxThreads(); // 32

    private final List<LogicalThreadSlot> slots = new ArrayList<>();
    private final Map<ResourceLocation, Integer> activeRecipeToThread = new HashMap<>();
    private final Map<Integer, ResourceLocation> threadToActiveRecipe = new HashMap<>();
    private record QueueKey(ResourceLocation recipeId, @Nullable PatternReturnAddress address, @Nullable CompoundTag definition) {
        static QueueKey forQueue(RecipeTaskQueue q) {
            return new QueueKey(q.getRecipeId(), q.getReturnAddress(), q.admittedDefinition());
        }
    }

    private final Map<QueueKey, RecipeTaskQueue> queuedRecipes = new LinkedHashMap<>();

    private int powerRoundRobinCursor = 0;
    private long sequenceCounter = 0L;
    private final Map<ResourceLocation, Long> lastServedByRecipe = new HashMap<>();

    public ThreadScheduler() {
        // Always start with slot 0 allocated for single-threaded operation
        ensureSlotCapacity(1);
    }

    /**
     * Ensures slots [0 .. targetCount - 1] exist, strictly bounded by {@link #MAX_LOGICAL_THREADS}.
     */
    public void ensureSlotCapacity(int targetCount) {
        int clamped = Math.max(1, Math.min(MAX_LOGICAL_THREADS, targetCount));
        while (slots.size() < clamped) {
            slots.add(new LogicalThreadSlot(slots.size()));
        }
    }

    public int getAllocatedSlotCount() {
        return slots.size();
    }

    public List<LogicalThreadSlot> getSlots() {
        return Collections.unmodifiableList(slots);
    }

    public LogicalThreadSlot getSlot(int index) {
        return slots.get(index);
    }

    /**
     * Effective maximum threads allowed to accept NEW work under current structure & user config.
     * LV..EV are strictly locked to 1 regardless of installed processor or user config.
     */
    public int computeAllowedThreads(StructureCapabilities caps, MachineUserConfig userConfig) {
        if (!caps.valid()) {
            return 1;
        }
        int allowed = userConfig.effectiveThreadLimit(caps);
        if (!caps.machineTier().isMultithreadingAllowed()) {
            allowed = 1;
        }
        return Math.max(1, Math.min(MAX_LOGICAL_THREADS, allowed));
    }

    /**
     * Independent per-thread parallel limit. Idle threads NEVER transfer parallel capacity.
     */
    public int computeIndependentParallelLimit(StructureCapabilities caps, MachineUserConfig userConfig) {
        if (!caps.valid()) {
            return 1;
        }
        return Math.max(1, userConfig.effectiveParallelLimit(caps));
    }

    public boolean isRecipeActive(ResourceLocation recipeId) {
        return activeRecipeToThread.containsKey(recipeId);
    }

    @Nullable
    public Integer getThreadForRecipe(ResourceLocation recipeId) {
        return activeRecipeToThread.get(recipeId);
    }

    public Set<ResourceLocation> getActiveRecipeIds() {
        return Collections.unmodifiableSet(activeRecipeToThread.keySet());
    }

    public int getActiveBatchCount() {
        int count = 0;
        for (LogicalThreadSlot slot : slots) {
            if (slot.hasActiveBatch()) {
                count++;
            }
        }
        return count;
    }

    public long getTotalActiveParallelOperations() {
        long total = 0L;
        for (LogicalThreadSlot slot : slots) {
            ProcessingBatch batch = slot.getActiveBatch();
            if (batch != null) {
                total = SafeLongMath.addClamped(total, batch.getBatchParallel());
            }
        }
        return total;
    }

    public int getQueuedRecipeCount() {
        return queuedRecipes.size();
    }

    public java.util.Collection<RecipeTaskQueue> getQueuedRecipes() {
        return Collections.unmodifiableCollection(queuedRecipes.values());
    }

    @Nullable
    public RecipeTaskQueue getQueue(ResourceLocation recipeId) {
        return queuedRecipes.values().stream().filter(q -> q.getRecipeId().equals(recipeId)).findFirst().orElse(null);
    }

    /**
     * Enqueues operations for an actual MI {@code recipeId}.
     * Only identical recipe/origin/definition triples merge. Active slots remain unique by recipe ID.
     */
    public RecipeTaskQueue enqueueTask(
            ResourceLocation recipeId,
            long operations,
            @Nullable IsolatedInputPool depositedInputs) {
        return enqueueTask(recipeId, operations, depositedInputs, null);
    }

    public RecipeTaskQueue enqueueTask(
            ResourceLocation recipeId,
            long operations,
            @Nullable IsolatedInputPool depositedInputs,
            @Nullable PatternReturnAddress returnAddress) {
        return enqueueTask(recipeId, operations, depositedInputs, returnAddress, null);
    }

    public RecipeTaskQueue enqueueTask(
            ResourceLocation recipeId, long operations, @Nullable IsolatedInputPool depositedInputs,
            @Nullable PatternReturnAddress returnAddress, @Nullable BatchRecipeSnapshot snapshot) {
        if (recipeId == null || operations <= 0L) {
            throw new IllegalArgumentException("Invalid task enqueue: recipeId=" + recipeId + ", ops=" + operations);
        }
        RecipeTaskQueue queue = queuedRecipes.computeIfAbsent(
                new QueueKey(recipeId, returnAddress, snapshot == null ? null : snapshot.toNbt()),
                key -> new RecipeTaskQueue(key.recipeId(), ++sequenceCounter, key.address(), key.definition()));
        queue.enqueueOperations(operations, depositedInputs);
        return queue;
    }

    public long getTotalQueuedOperations() {
        long total = 0L;
        for (RecipeTaskQueue q : queuedRecipes.values()) {
            total = SafeLongMath.addClamped(total, q.getPendingOperations());
        }
        return total;
    }

    public List<RecipeTaskQueue> cancelQueuedRecipe(ResourceLocation recipeId) {
        return cancelQueues(queue -> queue.getRecipeId().equals(recipeId));
    }

    /** Older queues with a known hatch can be refunded without touching new orders or guessing ownership. */
    public List<RecipeTaskQueue> cancelLegacyPatternQueues() {
        return cancelQueues(queue -> queue.admittedDefinition() == null
                && queue.getReturnAddress() != null && queue.getReturnAddress().hatchId() != null);
    }

    private List<RecipeTaskQueue> cancelQueues(java.util.function.Predicate<RecipeTaskQueue> selection) {
        List<RecipeTaskQueue> cancelled = new ArrayList<>();
        queuedRecipes.values().removeIf(queue -> {
            if (!selection.test(queue)) return false;
            cancelled.add(queue);
            return true;
        });
        return cancelled;
    }

    public void cleanupExhaustedQueue(RecipeTaskQueue queue) {
        if (queue.isExhausted()) {
            queuedRecipes.remove(QueueKey.forQueue(queue), queue);
        }
    }

    /**
     * Atomically binds {@code batch} to idle slot {@code slotIndex} and acquires the recipe uniqueness lock.
     *
     * @return true if bound; false if slot is invalid/busy or recipe is already active on another thread
     */
    public boolean assignBatchToSlot(int slotIndex, ProcessingBatch batch) {
        return assignBatchToSlot(slotIndex, batch, null);
    }

    public boolean assignBatchToSlot(int slotIndex, ProcessingBatch batch, @Nullable RecipeTaskQueue sourceQueue) {
        if (slotIndex < 0 || slotIndex >= MAX_LOGICAL_THREADS || batch == null) {
            return false;
        }
        ensureSlotCapacity(slotIndex + 1);
        LogicalThreadSlot slot = slots.get(slotIndex);
        if (!slot.isIdle()) {
            return false;
        }
        ResourceLocation recipeId = batch.getRecipeId();
        if (activeRecipeToThread.containsKey(recipeId)) {
            return false;
        }
        slot.setActiveBatch(batch);
        slot.setPauseReason(PauseReason.NONE);
        activeRecipeToThread.put(recipeId, slotIndex);
        threadToActiveRecipe.put(slotIndex, recipeId);
        long serveSeq = ++sequenceCounter;
        lastServedByRecipe.put(recipeId, serveSeq);
        RecipeTaskQueue q = sourceQueue == null ? queuedRecipes.get(new QueueKey(recipeId, batch.getReturnAddress(), null)) : sourceQueue;
        if (q != null) {
            q.markServed(serveSeq);
        }
        return true;
    }

    /**
     * Releases slot {@code slotIndex} back to IDLE and releases its recipe uniqueness lock.
     */
    public void releaseSlot(int slotIndex) {
        if (slotIndex < 0 || slotIndex >= slots.size()) {
            return;
        }
        LogicalThreadSlot slot = slots.get(slotIndex);
        ResourceLocation prev = threadToActiveRecipe.remove(slotIndex);
        if (prev != null) {
            activeRecipeToThread.remove(prev, slotIndex);
            slot.setLastCompletedRecipeId(prev);
        } else if (slot.getActiveBatch() != null) {
            ResourceLocation batchRecipe = slot.getActiveBatch().getRecipeId();
            activeRecipeToThread.remove(batchRecipe, slotIndex);
            slot.setLastCompletedRecipeId(batchRecipe);
        }
        slot.setActiveBatch(null);
        slot.setLastTickPower(0L);
        slot.setPauseReason(PauseReason.NONE);
    }

    public long getLastServedOrder(ResourceLocation recipeId) {
        return lastServedByRecipe.getOrDefault(recipeId, 0L);
    }

    public int getPowerRoundRobinCursor() {
        return powerRoundRobinCursor;
    }

    public void setPowerRoundRobinCursor(int cursor) {
        this.powerRoundRobinCursor = Math.max(0, cursor);
    }

    public void pauseAllForBrokenStructure() {
        for (LogicalThreadSlot slot : slots) {
            slot.setLastTickPower(0L);
            slot.setPauseReason(PauseReason.STRUCTURE_INVALID);
            ProcessingBatch batch = slot.getActiveBatch();
            if (batch != null) {
                batch.setState(BatchState.PAUSED_STRUCTURE);
            }
        }
    }

    public void resumeAllAfterStructureRestored() {
        for (LogicalThreadSlot slot : slots) {
            ProcessingBatch batch = slot.getActiveBatch();
            if (batch != null && batch.getState() == BatchState.PAUSED_STRUCTURE) {
                batch.setState(batch.isOutputsMaterialized() ? BatchState.DELIVERING : BatchState.RUNNING);
                slot.setPauseReason(batch.isOutputsMaterialized() ? PauseReason.OUTPUT_BLOCKED : PauseReason.NONE);
            } else if (slot.getPauseReason() == PauseReason.STRUCTURE_INVALID) {
                slot.setPauseReason(PauseReason.NONE);
            }
        }
    }

    /**
     * Drains all undelivered pending output items AND unconsumed isolated input pool items
     * when a controller is broken so nothing is ever voided.
     */
    public List<ItemStack> drainAllItemsForDrop() {
        List<ItemStack> drops = new ArrayList<>();
        for (LogicalThreadSlot slot : slots) {
            ProcessingBatch batch = slot.getActiveBatch();
            if (batch != null && !batch.getPendingOutputs().isEmpty()) {
                drops.addAll(batch.getPendingOutputs().drainItemsForDrop());
            }
        }
        for (RecipeTaskQueue queue : queuedRecipes.values()) {
            if (!queue.getIsolatedInputs().isEmpty()) {
                drops.addAll(queue.getIsolatedInputs().drainItemsForDrop());
            }
        }
        queuedRecipes.clear();
        return drops;
    }

    public CompoundTag toNbt(HolderLookup.Provider registries) {
        CompoundTag root = new CompoundTag();
        root.putInt("powerRrCursor", powerRoundRobinCursor);
        root.putLong("seqCounter", sequenceCounter);

        ListTag slotList = new ListTag();
        for (LogicalThreadSlot slot : slots) {
            slotList.add(slot.toNbt(registries));
        }
        root.put("slots", slotList);

        if (!queuedRecipes.isEmpty()) {
            ListTag queueList = new ListTag();
            for (RecipeTaskQueue queue : queuedRecipes.values()) {
                if (!queue.isExhausted()) {
                    queueList.add(queue.toNbt(registries));
                }
            }
            root.put("queues", queueList);
        }
        return root;
    }

    public void loadNbt(CompoundTag root, HolderLookup.Provider registries) {
        slots.clear();
        activeRecipeToThread.clear();
        threadToActiveRecipe.clear();
        queuedRecipes.clear();
        lastServedByRecipe.clear();
        powerRoundRobinCursor = 0;
        sequenceCounter = 0L;

        if (root == null) {
            ensureSlotCapacity(1);
            return;
        }

        powerRoundRobinCursor = Math.max(0, root.getInt("powerRrCursor"));
        sequenceCounter = Math.max(0L, root.getLong("seqCounter"));

        ListTag slotList = root.getList("slots", Tag.TAG_COMPOUND);
        int maxIdx = 0;
        for (int i = 0; i < slotList.size(); i++) {
            int idx = slotList.getCompound(i).getInt("slotIndex");
            if (idx >= 0 && idx < MAX_LOGICAL_THREADS) {
                maxIdx = Math.max(maxIdx, idx);
            }
        }
        ensureSlotCapacity(Math.max(1, maxIdx + 1));

        for (int i = 0; i < slotList.size(); i++) {
            CompoundTag slotTag = slotList.getCompound(i);
            int idx = slotTag.getInt("slotIndex");
            if (idx < 0 || idx >= slots.size()) {
                continue;
            }
            LogicalThreadSlot slot = slots.get(idx);
            slot.loadNbt(slotTag, registries);
            ProcessingBatch batch = slot.getActiveBatch();
            if (batch != null) {
                ResourceLocation recipeId = batch.getRecipeId();
                if (!activeRecipeToThread.containsKey(recipeId)) {
                    activeRecipeToThread.put(recipeId, idx);
                    threadToActiveRecipe.put(idx, recipeId);
                } else {
                    // Defensive invariant guard against corrupted saves with duplicate active recipe IDs
                    slot.setActiveBatch(null);
                }
            }
        }

        ListTag queueList = root.getList("queues", Tag.TAG_COMPOUND);
        for (int i = 0; i < queueList.size(); i++) {
            RecipeTaskQueue q = RecipeTaskQueue.fromNbt(queueList.getCompound(i), registries);
            if (q != null && !q.isExhausted()) {
                queuedRecipes.put(QueueKey.forQueue(q), q);
            }
        }
    }
}
