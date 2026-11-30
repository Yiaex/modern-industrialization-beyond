package com.mib.modern_industrialization_beyond.scheduler;

import com.mib.modern_industrialization_beyond.machine.LubricantConsumerComponent;
import com.mib.modern_industrialization_beyond.processing.BatchState;
import com.mib.modern_industrialization_beyond.processing.PauseReason;
import com.mib.modern_industrialization_beyond.processing.ProcessingBatch;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * A single reusable logical thread slot (NOT an OS/Java thread).
 * At most 32 instances exist per controller even at ST (32 threads x 512 parallel = 16,384 ops).
 * Owns at most one active {@link ProcessingBatch} and an independent per-thread lubricant cadence.
 */
public final class LogicalThreadSlot {
    private final int slotIndex;
    @Nullable
    private ProcessingBatch activeBatch;
    private PauseReason pauseReason = PauseReason.NONE;
    private long lastTickPower = 0L;
    @Nullable
    private ResourceLocation lastCompletedRecipeId;
    private final LubricantConsumerComponent lubricantConsumer = new LubricantConsumerComponent();

    public LogicalThreadSlot(int slotIndex) {
        this.slotIndex = slotIndex;
    }

    public int getSlotIndex() {
        return slotIndex;
    }

    public boolean isIdle() {
        return activeBatch == null;
    }

    public boolean hasActiveBatch() {
        return activeBatch != null;
    }

    @Nullable
    public ProcessingBatch getActiveBatch() {
        return activeBatch;
    }

    public void setActiveBatch(@Nullable ProcessingBatch activeBatch) {
        this.activeBatch = activeBatch;
        if (activeBatch == null) {
            this.lastTickPower = 0L;
        }
    }

    public BatchState getState() {
        return activeBatch != null ? activeBatch.getState() : BatchState.IDLE;
    }

    public PauseReason getPauseReason() {
        return pauseReason;
    }

    public void setPauseReason(PauseReason pauseReason) {
        this.pauseReason = pauseReason == null ? PauseReason.NONE : pauseReason;
    }

    public long getLastTickPower() {
        return lastTickPower;
    }

    public void setLastTickPower(long lastTickPower) {
        this.lastTickPower = Math.max(0L, lastTickPower);
        if (activeBatch != null) {
            activeBatch.setLastTickConsumedEu(this.lastTickPower);
        }
    }

    @Nullable
    public ResourceLocation getLastCompletedRecipeId() {
        return lastCompletedRecipeId;
    }

    public void setLastCompletedRecipeId(@Nullable ResourceLocation lastCompletedRecipeId) {
        this.lastCompletedRecipeId = lastCompletedRecipeId;
    }

    public LubricantConsumerComponent getLubricantConsumer() {
        return lubricantConsumer;
    }

    public CompoundTag toNbt(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("slotIndex", slotIndex);
        if (activeBatch != null) {
            tag.put("activeBatch", activeBatch.toNbt(registries));
        }
        tag.putInt("pauseReason", pauseReason.ordinal());
        if (lastCompletedRecipeId != null) {
            tag.putString("lastCompletedRecipeId", lastCompletedRecipeId.toString());
        }
        tag.putInt("lubAcc", lubricantConsumer.getActiveTickAccumulator());
        return tag;
    }

    public void loadNbt(CompoundTag tag, HolderLookup.Provider registries) {
        activeBatch = null;
        pauseReason = PauseReason.NONE;
        lastTickPower = 0L;
        lastCompletedRecipeId = null;
        lubricantConsumer.setActiveTickAccumulator(0);

        if (tag == null) {
            return;
        }
        if (tag.contains("activeBatch")) {
            activeBatch = ProcessingBatch.fromNbt(tag.getCompound("activeBatch"), registries);
        }
        pauseReason = PauseReason.byOrdinal(tag.getInt("pauseReason"));
        if (tag.contains("lastCompletedRecipeId")) {
            lastCompletedRecipeId = ResourceLocation.tryParse(tag.getString("lastCompletedRecipeId"));
        }
        lubricantConsumer.setActiveTickAccumulator(tag.getInt("lubAcc"));
    }
}
