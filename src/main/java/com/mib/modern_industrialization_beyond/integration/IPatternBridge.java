package com.mib.modern_industrialization_beyond.integration;

import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.processing.PendingOutputBuffer;
import com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * Core-side abstraction for optional pattern-based automation bridges (e.g. AE2 ME Pattern Hatch).
 * Contains ZERO references to appeng.* classes so MIB runs cleanly without AE2 installed.
 */
public interface IPatternBridge {
    record PatternSummary(
            int slotIndex,
            String status,
            String resolvedRecipeId,
            int multiplier,
            int memoryEfficiencyTicks) {}

    java.util.UUID returnIdentity();

    boolean isNetworkOnline();

    int getInstalledPatternCount();

    int getPatternSlotCapacity();

    int getQueueBufferCapacity();

    long getPendingReturnItemCount();

    long getPendingReturnFluidMb();

    void bindController(@Nullable BeyondMultiblockBlockEntity controller);

    /**
     * Atomically transfers all materialized outputs from {@code completedOutputs} into this bridge's
     * persistent return buffer for immediate or deferred ME network insertion.
     */
    void enqueueReturnOutputs(PendingOutputBuffer completedOutputs);

    /**
     * Refunds ONLY unconsumed raw materials from a cancelled unstarted task back to the automation network.
     */
    void refundUnconsumedInputs(IsolatedInputPool unconsumedInputs);

    default int getStockMaintainRuleCount() {
        return 0;
    }

    List<PatternSummary> collectPatternSummaries();
}
