package com.mib.modern_industrialization_beyond.scheduler;

import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import com.mib.modern_industrialization_beyond.integration.PatternReturnAddress;
import com.mib.modern_industrialization_beyond.processing.BatchRecipeSnapshot;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import java.util.List;
import net.minecraft.nbt.Tag;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Queued operations and escrow belonging to one recipe and one originating hatch.
 */
public final class RecipeTaskQueue {
    private final ResourceLocation recipeId;
    private long pendingOperations;
    private long enqueuedOrder;
    private long lastServedOrder;
    private int mergedSubmissionCount;
    private final IsolatedInputPool isolatedInputs = new IsolatedInputPool();
    @Nullable
    private final PatternReturnAddress returnAddress;
    @Nullable private final CompoundTag admittedDefinition;
    @Nullable private BatchRecipeSnapshot admittedSnapshot;
    private long lastDecodeAttempt = -1;

    public RecipeTaskQueue(ResourceLocation recipeId, long enqueuedOrder) {
        this(recipeId, enqueuedOrder, null);
    }

    public RecipeTaskQueue(ResourceLocation recipeId, long enqueuedOrder, @Nullable PatternReturnAddress returnAddress) {
        this(recipeId, enqueuedOrder, returnAddress, null);
    }

    RecipeTaskQueue(ResourceLocation recipeId, long enqueuedOrder, @Nullable PatternReturnAddress returnAddress,
            @Nullable CompoundTag admittedDefinition) {
        this.recipeId = recipeId;
        this.admittedDefinition = admittedDefinition;
        this.returnAddress = returnAddress;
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
    public PatternReturnAddress getReturnAddress() {
        return returnAddress;
    }

    @Nullable
    CompoundTag admittedDefinition() {
        return admittedDefinition;
    }

    @Nullable
    public BatchRecipeSnapshot admittedSnapshot(HolderLookup.Provider registries, List<MachineRecipeType> allowedTypes) {
        long revision = RecipeLookupCache.revision();
        if (admittedSnapshot == null && admittedDefinition != null && lastDecodeAttempt != revision) {
            lastDecodeAttempt = revision;
            admittedSnapshot = BatchRecipeSnapshot.decode(admittedDefinition, registries, allowedTypes);
        }
        return admittedSnapshot;
    }

    public boolean requiresAdmittedRecipe() {
        return returnAddress != null || admittedDefinition != null;
    }

    public void enqueueOperations(long operations, @Nullable IsolatedInputPool depositedInputs) {
        if (operations <= 0L) {
            return;
        }
        this.pendingOperations = SafeLongMath.addClamped(this.pendingOperations, operations);
        this.mergedSubmissionCount++;
        if (depositedInputs != null) {
            this.isolatedInputs.mergeFrom(depositedInputs);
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
        if (returnAddress != null) returnAddress.write(tag);
        if (admittedDefinition != null) tag.put("admittedRecipe", admittedDefinition.copy());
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
        RecipeTaskQueue queue = new RecipeTaskQueue(id, tag.getLong("enqueuedOrder"), PatternReturnAddress.read(tag),
                tag.contains("admittedRecipe", Tag.TAG_COMPOUND) ? tag.getCompound("admittedRecipe").copy() : null);
        queue.pendingOperations = Math.max(0L, tag.getLong("pendingOperations"));
        queue.lastServedOrder = Math.max(0L, tag.getLong("lastServedOrder"));
        queue.mergedSubmissionCount = Math.max(0, tag.getInt("mergedSubmissions"));
        if (tag.contains("isolatedInputs")) {
            queue.isolatedInputs.loadNbt(tag.getCompound("isolatedInputs"), registries);
        }
        return queue;
    }
}
