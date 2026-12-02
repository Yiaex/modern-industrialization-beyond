package com.mib.modern_industrialization_beyond.processing;

import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import com.mib.modern_industrialization_beyond.core.BinomialSampler;
import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import java.util.random.RandomGenerator;
import java.util.List;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Single batched recipe execution record for one logical thread slot.
 * Stores all energy accounting in full 64-bit long (avoiding MI CrafterComponent's int NBT bug)
 * and enforces once-only output materialization into a persistent {@link PendingOutputBuffer}.
 */
public final class ProcessingBatch {
    private final ResourceLocation recipeId;
    private final long recipeFingerprint;
    private final long recipeEu;
    private final long singleTotalEu;
    private final int batchParallel;
    private final long batchTotalEu;

    @Nullable private CompoundTag recipeSnapshot;
    @Nullable private MachineRecipe snapshotRecipe;
    private long lastRestoreAttempt = -1L;

    private boolean physicalRecipe;
    private long usedEnergy;
    private BatchState state;
    private boolean outputsMaterialized;
    private final PendingOutputBuffer pendingOutputs = new PendingOutputBuffer();

    private long lastTickConsumedEu;
    private long lastTickSingleRecipeEu;
    private int lastTickEffectiveEfficiency;
    private int lastTickMaxEfficiency;
    private int lubricantTickAccumulator;
    @Nullable
    private com.mib.modern_industrialization_beyond.integration.PatternReturnAddress returnAddress;

    public ProcessingBatch(
            ResourceLocation recipeId,
            long recipeFingerprint,
            long recipeEu,
            long singleTotalEu,
            int batchParallel,
            long batchTotalEu) {
        this.recipeId = recipeId;
        this.recipeFingerprint = recipeFingerprint;
        this.recipeEu = recipeEu;
        this.singleTotalEu = singleTotalEu;
        this.batchParallel = Math.max(1, batchParallel);
        this.batchTotalEu = Math.max(1L, batchTotalEu);
        this.usedEnergy = 0L;
        this.state = BatchState.RUNNING;
        this.outputsMaterialized = false;
    }

    public boolean isPhysicalRecipe() {
        return physicalRecipe;
    }

    public void markPhysicalRecipe() {
        physicalRecipe = true;
    }

    public void setRecipeSnapshot(BatchRecipeSnapshot snapshot) {
        recipeSnapshot = snapshot.toNbt();
        snapshotRecipe = snapshot.recipe();
    }

    @Nullable
    public MachineRecipe resolveRecipe(ServerLevel level, List<MachineRecipeType> recipeTypes, Runnable markDirty) {
        if (recipeSnapshot == null) {
            // Legacy saves contain no consumed-input ledger. Never substitute a different recipe
            // and never release the thread with already-consumed inputs. Resume after restoring
            // the matching recipe; freeze a snapshot as soon as the match is verified.
            var current = RecipeLookupCache.getById(level, recipeTypes, recipeId);
            if (current == null || current.value().eu != recipeEu || current.value().getTotalEu() != singleTotalEu
                    || RecipeLookupCache.getFingerprint(level, recipeTypes, current) != recipeFingerprint) return null;
            var snapshot = RecipeLookupCache.getBatchSnapshot(level, current);
            if (snapshot == null) return null;
            setRecipeSnapshot(snapshot);
            markDirty.run();
        }
        long revision = RecipeLookupCache.revision();
        if (snapshotRecipe == null && lastRestoreAttempt != revision) {
            lastRestoreAttempt = revision;
            var recipe = BatchRecipeSnapshot.restore(recipeSnapshot, level.registryAccess(), recipeTypes);
            if (recipe != null && recipe.eu == recipeEu && recipe.getTotalEu() == singleTotalEu) snapshotRecipe = recipe;
        }
        return snapshotRecipe;
    }

    public boolean hasRecipeSnapshot() {
        return recipeSnapshot != null;
    }

    public ResourceLocation getRecipeId() {
        return recipeId;
    }

    public long getRecipeFingerprint() {
        return recipeFingerprint;
    }

    public long getRecipeEu() {
        return recipeEu;
    }

    public long getSingleTotalEu() {
        return singleTotalEu;
    }

    public int getBatchParallel() {
        return batchParallel;
    }

    public long getBatchTotalEu() {
        return batchTotalEu;
    }

    public long getUsedEnergy() {
        return usedEnergy;
    }

    public long getRemainingEnergy() {
        return Math.max(0L, batchTotalEu - usedEnergy);
    }

    public float getProgress() {
        if (batchTotalEu <= 0L) {
            return 1.0f;
        }
        return (float) Math.min(1.0d, (double) usedEnergy / (double) batchTotalEu);
    }

    public BatchState getState() {
        return state;
    }

    public void setState(BatchState state) {
        this.state = state;
    }

    public boolean isOutputsMaterialized() {
        return outputsMaterialized;
    }

    public PendingOutputBuffer getPendingOutputs() {
        return pendingOutputs;
    }

    public long getLastTickConsumedEu() {
        return lastTickConsumedEu;
    }

    public void setLastTickConsumedEu(long lastTickConsumedEu) {
        this.lastTickConsumedEu = lastTickConsumedEu;
    }

    public long getLastTickSingleRecipeEu() {
        return lastTickSingleRecipeEu;
    }

    public void setLastTickSingleRecipeEu(long lastTickSingleRecipeEu) {
        this.lastTickSingleRecipeEu = lastTickSingleRecipeEu;
    }

    public int getLastTickEffectiveEfficiency() {
        return lastTickEffectiveEfficiency;
    }

    public void setLastTickEffectiveEfficiency(int lastTickEffectiveEfficiency) {
        this.lastTickEffectiveEfficiency = lastTickEffectiveEfficiency;
    }

    public int getLastTickMaxEfficiency() {
        return lastTickMaxEfficiency;
    }

    public void setLastTickMaxEfficiency(int lastTickMaxEfficiency) {
        this.lastTickMaxEfficiency = lastTickMaxEfficiency;
    }

    public int getLubricantTickAccumulator() {
        return lubricantTickAccumulator;
    }

    public void setLubricantTickAccumulator(int lubricantTickAccumulator) {
        this.lubricantTickAccumulator = lubricantTickAccumulator;
    }

    @Nullable
    public com.mib.modern_industrialization_beyond.integration.PatternReturnAddress getReturnAddress() {
        return returnAddress;
    }

    public void setReturnAddress(@Nullable com.mib.modern_industrialization_beyond.integration.PatternReturnAddress returnAddress) {
        this.returnAddress = returnAddress;
    }

    public void addUsedEnergy(long delta) {
        if (delta <= 0L) {
            return;
        }
        this.usedEnergy = Math.min(this.batchTotalEu, SafeLongMath.addClamped(this.usedEnergy, delta));
    }

    /**
     * Rolls all deterministic and probabilistic outputs ONCE into {@link #pendingOutputs}.
     * Subsequent invocations are strict no-ops to guarantee zero duplication under blockage or reload.
     */
    public void materializeOutputsOnce(MachineRecipe recipe, RandomGenerator random) {
        if (outputsMaterialized) {
            return;
        }
        outputsMaterialized = true;
        state = BatchState.DELIVERING;

        for (MachineRecipe.ItemOutput out : recipe.itemOutputs) {
            int copies = out.probability() >= 1.0f
                    ? batchParallel
                    : BinomialSampler.sample(batchParallel, out.probability(), random);
            if (copies > 0) {
                long totalCount = SafeLongMath.mulClamped(out.amount(), copies);
                pendingOutputs.addItem(out.variant(), totalCount);
            }
        }

        for (MachineRecipe.FluidOutput out : recipe.fluidOutputs) {
            int copies = out.probability() >= 1.0f
                    ? batchParallel
                    : BinomialSampler.sample(batchParallel, out.probability(), random);
            if (copies > 0) {
                long totalMb = SafeLongMath.mulClamped(out.amount(), copies);
                pendingOutputs.addFluid(FluidVariant.of(out.fluid()), totalMb);
            }
        }
    }

    public CompoundTag toNbt(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("recipeId", recipeId.toString());
        if (physicalRecipe) tag.putBoolean("physicalRecipe", true);
        tag.putLong("fingerprint", recipeFingerprint);
        tag.putLong("recipeEu", recipeEu);
        tag.putLong("singleTotalEu", singleTotalEu);
        tag.putInt("batchParallel", batchParallel);
        tag.putLong("batchTotalEu", batchTotalEu);
        tag.putLong("usedEnergy", usedEnergy);
        tag.putInt("state", state.ordinal());
        tag.putBoolean("outputsMaterialized", outputsMaterialized);
        tag.putInt("lubricantAcc", lubricantTickAccumulator);
        if (recipeSnapshot != null && !outputsMaterialized) tag.put("recipeSnapshot", recipeSnapshot.copy());
        if (returnAddress != null) returnAddress.write(tag);
        if (!pendingOutputs.isEmpty()) {
            tag.put("pendingOutputs", pendingOutputs.toNbt(registries));
        }
        return tag;
    }

    @Nullable
    public static ProcessingBatch fromNbt(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag == null || !tag.contains("recipeId")) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("recipeId"));
        if (id == null) {
            return null;
        }
        long fp = tag.getLong("fingerprint");
        long recipeEu = Math.max(1L, tag.getLong("recipeEu"));
        long singleTotalEu = Math.max(1L, tag.getLong("singleTotalEu"));
        int parallel = Math.max(1, tag.getInt("batchParallel"));
        long batchTotalEu = Math.max(1L, tag.getLong("batchTotalEu"));

        ProcessingBatch batch = new ProcessingBatch(id, fp, recipeEu, singleTotalEu, parallel, batchTotalEu);
        batch.physicalRecipe = tag.getBoolean("physicalRecipe");
        batch.usedEnergy = Math.max(0L, Math.min(batchTotalEu, tag.getLong("usedEnergy")));
        batch.state = BatchState.byOrdinal(tag.getInt("state"));
        batch.outputsMaterialized = tag.getBoolean("outputsMaterialized");
        batch.lubricantTickAccumulator = Math.max(0, tag.getInt("lubricantAcc"));
        batch.returnAddress = com.mib.modern_industrialization_beyond.integration.PatternReturnAddress.read(tag);
        if (tag.contains("recipeSnapshot")) {
            batch.recipeSnapshot = tag.contains("recipeSnapshot", Tag.TAG_COMPOUND)
                    ? tag.getCompound("recipeSnapshot").copy() : new CompoundTag();
        }
        if (tag.contains("pendingOutputs")) {
            batch.pendingOutputs.loadNbt(tag.getCompound("pendingOutputs"), registries);
        }
        if (batch.outputsMaterialized && batch.state != BatchState.PAUSED_STRUCTURE) {
            batch.state = BatchState.DELIVERING;
        }
        return batch;
    }
}
