package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.processing.BatchState;
import com.mib.modern_industrialization_beyond.processing.PauseReason;
import com.mib.modern_industrialization_beyond.processing.ProcessingBatch;
import com.mib.modern_industrialization_beyond.scheduler.LogicalThreadSlot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Compact per-slot telemetry summary synchronized to GUI Tab 0 / Tab 3.
 */
public record ThreadSlotSummary(
        int slotIndex,
        BatchState state,
        PauseReason pauseReason,
        String recipeId,
        int batchParallel,
        long usedEu,
        long totalEu,
        long consumedEu,
        int effTicks,
        int maxEffTicks,
        long pendingItems,
        long pendingFluidMb) {

    public static final StreamCodec<RegistryFriendlyByteBuf, ThreadSlotSummary> STREAM_CODEC = StreamCodec.of(
            (buf, t) -> {
                buf.writeVarInt(t.slotIndex);
                buf.writeVarInt(t.state.ordinal());
                buf.writeVarInt(t.pauseReason.ordinal());
                buf.writeUtf(t.recipeId, 256);
                buf.writeVarInt(t.batchParallel);
                buf.writeVarLong(t.usedEu);
                buf.writeVarLong(t.totalEu);
                buf.writeVarLong(t.consumedEu);
                buf.writeVarInt(t.effTicks);
                buf.writeVarInt(t.maxEffTicks);
                buf.writeVarLong(t.pendingItems);
                buf.writeVarLong(t.pendingFluidMb);
            },
            buf -> new ThreadSlotSummary(
                    buf.readVarInt(),
                    BatchState.byOrdinal(buf.readVarInt()),
                    PauseReason.byOrdinal(buf.readVarInt()),
                    buf.readUtf(256),
                    buf.readVarInt(),
                    buf.readVarLong(),
                    buf.readVarLong(),
                    buf.readVarLong(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarLong(),
                    buf.readVarLong()));

    public static ThreadSlotSummary fromSlot(LogicalThreadSlot slot) {
        ProcessingBatch batch = slot.getActiveBatch();
        if (batch == null) {
            return new ThreadSlotSummary(
                    slot.getSlotIndex(),
                    BatchState.IDLE,
                    slot.getPauseReason(),
                    "",
                    0,
                    0L,
                    0L,
                    0L,
                    0,
                    0,
                    0L,
                    0L);
        }
        return new ThreadSlotSummary(
                slot.getSlotIndex(),
                batch.getState(),
                slot.getPauseReason(),
                batch.getRecipeId().toString(),
                batch.getBatchParallel(),
                batch.getUsedEnergy(),
                batch.getBatchTotalEu(),
                slot.getLastTickPower(),
                batch.getLastTickEffectiveEfficiency(),
                batch.getLastTickMaxEfficiency(),
                batch.getPendingOutputs().getTotalItemCount(),
                batch.getPendingOutputs().getTotalFluidMb());
    }
}
