package com.mib.modern_industrialization_beyond.scheduler;

import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Per-recipe merged task queue.
 * Multiple tasks or AE2 patterns referencing the exact same actual MI {@code recipeId}
 * ALWAYS merge into this single queue so only one logical thread executes that recipe at a time.
 */
public final class RecipeTaskQueue {
    private final ResourceLocation recipeId;
    private long pendingOperations;
    private long enqueuedOrder;
    private long lastServedOrder;
    private int mergedSubmissionCount;
    private final IsolatedInputPool isolatedInputs = new IsolatedInputPool();
    @Nullable
    private net.minecraft.core.BlockPos returnBridgePos;

    public RecipeTaskQueue(ResourceLocation recipeId, long enqueuedOrder) {
        this.recipeId = recipeId;
        this.enqueuedOrder = enqueuedOrder;
        this.lastServedOrder = 0L;
        this.pendingOperations = 0L;
        this.mergedSubmissionCount = 0;
    }

    public ResourceLocation getRecipeId() {
        return recipeId;
    }

    public long getPendingOperations() {
        return pendingOperations;
    }

    public long getEnqueuedOrder() {
        return enqueuedOrder;
    }

    public long getLastServedOrder() {
        return lastServedOrder;
    }

    public void markServed(long serveOrder) {
        this.lastServedOrder = serveOrder;
    }

    public int getMergedSubmissionCount() {
        return mergedSubmissionCount;
    }

    public IsolatedInputPool getIsolatedInputs() {
        return isolatedInputs;
    }

    @Nullable
    public net.minecraft.core.BlockPos getReturnBridgePos() {
        return returnBridgePos;
    }

    public void setReturnBridgePos(@Nullable net.minecraft.core.BlockPos returnBridgePos) {
        if (returnBridgePos != null) {
            this.returnBridgePos = returnBridgePos;
        }
    }

    public void enqueueOperations(long operations, @Nullable IsolatedInputPool depositedInputs) {
        enqueueOperations(operations, depositedInputs, null);
    }

    public void enqueueOperations(
            long operations,
            @Nullable IsolatedInputPool depositedInputs,
            @Nullable net.minecraft.core.BlockPos bridgePos) {
        if (operations <= 0L) {
            return;
        }
        this.pendingOperations = SafeLongMath.addClamped(this.pendingOperations, operations);
        this.mergedSubmissionCount++;
        if (depositedInputs != null) {
            this.isolatedInputs.mergeFrom(depositedInputs);
        }
        if (bridgePos != null) {
            this.returnBridgePos = bridgePos;
        }
    }

    public void consumeScheduledOperations(int dispatchedParallel) {
        if (dispatchedParallel <= 0) {
            return;
        }
        this.pendingOperations = Math.max(0L, this.pendingOperations - dispatchedParallel);
    }

    public boolean isExhausted() {
        return pendingOperations <= 0L && isolatedInputs.isEmpty();
    }

    public CompoundTag toNbt(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("recipeId", recipeId.toString());
        tag.putLong("pendingOperations", pendingOperations);
        tag.putLong("enqueuedOrder", enqueuedOrder);
        tag.putLong("lastServedOrder", lastServedOrder);
        tag.putInt("mergedSubmissions", mergedSubmissionCount);
        if (returnBridgePos != null) {
            tag.putLong("returnBridgePos", returnBridgePos.asLong());
        }
        if (!isolatedInputs.isEmpty()) {
            tag.put("isolatedInputs", isolatedInputs.toNbt(registries));
        }
        return tag;
    }

    @Nullable
    public static RecipeTaskQueue fromNbt(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag == null || !tag.contains("recipeId")) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("recipeId"));
        if (id == null) {
            return null;
        }
        RecipeTaskQueue queue = new RecipeTaskQueue(id, tag.getLong("enqueuedOrder"));
        queue.pendingOperations = Math.max(0L, tag.getLong("pendingOperations"));
        queue.lastServedOrder = Math.max(0L, tag.getLong("lastServedOrder"));
        queue.mergedSubmissionCount = Math.max(0, tag.getInt("mergedSubmissions"));
        if (tag.contains("returnBridgePos")) {
            queue.returnBridgePos = net.minecraft.core.BlockPos.of(tag.getLong("returnBridgePos"));
        }
        if (tag.contains("isolatedInputs")) {
            queue.isolatedInputs.loadNbt(tag.getCompound("isolatedInputs"), registries);
        }
        return queue;
    }
}
