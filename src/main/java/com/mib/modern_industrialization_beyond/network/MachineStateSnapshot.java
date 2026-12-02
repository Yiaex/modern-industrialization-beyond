package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.machine.MachineUserConfig;
import com.mib.modern_industrialization_beyond.multiblock.StructureCapabilities;
import com.mib.modern_industrialization_beyond.processing.BatchState;
import com.mib.modern_industrialization_beyond.processing.BeyondProcessingEngine;
import com.mib.modern_industrialization_beyond.processing.PauseReason;
import com.mib.modern_industrialization_beyond.processing.ProcessingBatch;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.scheduler.LogicalThreadSlot;
import com.mib.modern_industrialization_beyond.scheduler.SchedulingPolicy;
import com.mib.modern_industrialization_beyond.scheduler.ThreadScheduler;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.fml.ModList;

/**
 * Immutable snapshot of controller status, active threads (up to 32), queue/buffer diagnostics, and config.
 * Used with dirty-checking on the server so packets are sent only when fields actually change.
 */
public record MachineStateSnapshot(
        boolean shapeValid,
        String mismatchReason,
        TechTier machineTier,
        TechTier parallelCoreTier,
        int effectiveMaxParallel,
        int effectiveMaxThreads,
        long singleRecipeMaxEu,
        long structureMaxEuPerTick,
        long lastTickTotalPower,
        long overclockBonusEu,
        long completedLastTick,
        long availableEnergyInHatches,
        int rememberedRecipeCount,
        int activeThreadCount,
        int queuedRecipeCount,
        long totalActiveParallelOps,
        BatchState batchState,
        PauseReason pauseReason,
        String activeRecipeId,
        int activeBatchParallel,
        long activeBatchUsedEu,
        long activeBatchTotalEu,
        long activeBatchConsumedEu,
        int activeBatchEffTicks,
        int activeBatchMaxEffTicks,
        long pendingItemCount,
        long pendingFluidMb,
        boolean configEnabled,
        int configMaxParallel,
        int configMaxThreads,
        long configPowerCap,
        boolean configAutoLubricant,
        SchedulingPolicy configPolicy,
        String configLockedRecipeId,
        boolean ae2Loaded,
        int patternHatchCount,
        int patternHatchOnlineCount,
        int installedPatternCount,
        long pendingMeReturnItems,
        long pendingMeReturnFluidMb,
        int structureVersion,
        int sizeTier,
        String propertySummary,
        int stockMaintainRules,
        String machineId,
        List<ThreadSlotSummary> activeThreads) {

    public MachineStateSnapshot {
        activeThreads = activeThreads == null ? List.of() : List.copyOf(activeThreads);
        if (propertySummary == null) propertySummary = "";
        if (machineId == null) machineId = "";
    }

    public static final MachineStateSnapshot EMPTY = new MachineStateSnapshot(
            false,
            "loading",
            TechTier.MV,
            TechTier.MV,
            1,
            1,
            128L,
            128L,
            0L,
            0L,
            0L,
            0L,
            0,
            0,
            0,
            0L,
            BatchState.IDLE,
            PauseReason.NONE,
            "",
            0,
            0L,
            0L,
            0L,
            0,
            0,
            0L,
            0L,
            true,
            0,
            0,
            0L,
            true,
            SchedulingPolicy.ROUND_ROBIN,
            "",
            false,
            0,
            0,
            0,
            0L,
            0L,
            2,
            1,
            "",
            0,
            "",
            List.of());

    public static final StreamCodec<RegistryFriendlyByteBuf, MachineStateSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeBoolean(s.shapeValid);
                buf.writeUtf(s.mismatchReason, 128);
                buf.writeVarInt(s.machineTier.tierNumber());
                buf.writeVarInt(s.parallelCoreTier.tierNumber());
                buf.writeVarInt(s.effectiveMaxParallel);
                buf.writeVarInt(s.effectiveMaxThreads);
                buf.writeVarLong(s.singleRecipeMaxEu);
                buf.writeVarLong(s.structureMaxEuPerTick);
                buf.writeVarLong(s.lastTickTotalPower);
                buf.writeVarLong(s.overclockBonusEu);
                buf.writeVarLong(s.completedLastTick);
                buf.writeVarLong(s.availableEnergyInHatches);
                buf.writeVarInt(s.rememberedRecipeCount);
                buf.writeVarInt(s.activeThreadCount);
                buf.writeVarInt(s.queuedRecipeCount);
                buf.writeVarLong(s.totalActiveParallelOps);
                buf.writeVarInt(s.batchState.ordinal());
                buf.writeVarInt(s.pauseReason.ordinal());
                buf.writeUtf(s.activeRecipeId, 256);
                buf.writeVarInt(s.activeBatchParallel);
                buf.writeVarLong(s.activeBatchUsedEu);
                buf.writeVarLong(s.activeBatchTotalEu);
                buf.writeVarLong(s.activeBatchConsumedEu);
                buf.writeVarInt(s.activeBatchEffTicks);
                buf.writeVarInt(s.activeBatchMaxEffTicks);
                buf.writeVarLong(s.pendingItemCount);
                buf.writeVarLong(s.pendingFluidMb);
                buf.writeBoolean(s.configEnabled);
                buf.writeVarInt(s.configMaxParallel);
                buf.writeVarInt(s.configMaxThreads);
                buf.writeVarLong(s.configPowerCap);
                buf.writeBoolean(s.configAutoLubricant);
                buf.writeVarInt(s.configPolicy.ordinal());
                buf.writeUtf(s.configLockedRecipeId, 256);
                buf.writeBoolean(s.ae2Loaded);
                buf.writeVarInt(s.patternHatchCount);
                buf.writeVarInt(s.patternHatchOnlineCount);
                buf.writeVarInt(s.installedPatternCount);
                buf.writeVarLong(s.pendingMeReturnItems);
                buf.writeVarLong(s.pendingMeReturnFluidMb);
                buf.writeVarInt(s.structureVersion);
                buf.writeVarInt(s.sizeTier);
                buf.writeUtf(s.propertySummary, 256);
                buf.writeVarInt(s.stockMaintainRules);
                buf.writeUtf(s.machineId, 128);
                buf.writeVarInt(s.activeThreads.size());
                for (ThreadSlotSummary t : s.activeThreads) {
                    ThreadSlotSummary.STREAM_CODEC.encode(buf, t);
                }
            },
            buf -> {
                boolean shapeValid = buf.readBoolean();
                String mismatchReason = buf.readUtf(128);
                TechTier machineTier = TechTier.byIndexOrDefault(buf.readVarInt());
                TechTier parallelCoreTier = TechTier.byIndexOrDefault(buf.readVarInt());
                int effectiveMaxParallel = buf.readVarInt();
                int effectiveMaxThreads = buf.readVarInt();
                long singleRecipeMaxEu = buf.readVarLong();
                long structureMaxEuPerTick = buf.readVarLong();
                long lastTickTotalPower = buf.readVarLong();
                long overclockBonusEu = buf.readVarLong();
                long completedLastTick = buf.readVarLong();
                long availableEnergyInHatches = buf.readVarLong();
                int rememberedRecipeCount = buf.readVarInt();
                int activeThreadCount = buf.readVarInt();
                int queuedRecipeCount = buf.readVarInt();
                long totalActiveParallelOps = buf.readVarLong();
                BatchState batchState = BatchState.byOrdinal(buf.readVarInt());
                PauseReason pauseReason = PauseReason.byOrdinal(buf.readVarInt());
                String activeRecipeId = buf.readUtf(256);
                int activeBatchParallel = buf.readVarInt();
                long activeBatchUsedEu = buf.readVarLong();
                long activeBatchTotalEu = buf.readVarLong();
                long activeBatchConsumedEu = buf.readVarLong();
                int activeBatchEffTicks = buf.readVarInt();
                int activeBatchMaxEffTicks = buf.readVarInt();
                long pendingItemCount = buf.readVarLong();
                long pendingFluidMb = buf.readVarLong();
                boolean configEnabled = buf.readBoolean();
                int configMaxParallel = buf.readVarInt();
                int configMaxThreads = buf.readVarInt();
                long configPowerCap = buf.readVarLong();
                boolean configAutoLubricant = buf.readBoolean();
                SchedulingPolicy configPolicy = SchedulingPolicy.byOrdinal(buf.readVarInt());
                String configLockedRecipeId = buf.readUtf(256);
                boolean ae2Loaded = buf.readBoolean();
                int patternHatchCount = buf.readVarInt();
                int patternHatchOnlineCount = buf.readVarInt();
                int installedPatternCount = buf.readVarInt();
                long pendingMeReturnItems = buf.readVarLong();
                long pendingMeReturnFluidMb = buf.readVarLong();
                int structureVersion = buf.readVarInt();
                int sizeTier = buf.readVarInt();
                String propertySummary = buf.readUtf(256);
                int stockMaintainRules = buf.readVarInt();
                String machineId = buf.readUtf(128);
                int threadCount = Math.min(ThreadScheduler.MAX_LOGICAL_THREADS, Math.max(0, buf.readVarInt()));
                List<ThreadSlotSummary> threads = new ArrayList<>(threadCount);
                for (int i = 0; i < threadCount; i++) {
                    threads.add(ThreadSlotSummary.STREAM_CODEC.decode(buf));
                }
                return new MachineStateSnapshot(
                        shapeValid,
                        mismatchReason,
                        machineTier,
                        parallelCoreTier,
                        effectiveMaxParallel,
                        effectiveMaxThreads,
                        singleRecipeMaxEu,
                        structureMaxEuPerTick,
                        lastTickTotalPower,
                        overclockBonusEu,
                        completedLastTick,
                        availableEnergyInHatches,
                        rememberedRecipeCount,
                        activeThreadCount,
                        queuedRecipeCount,
                        totalActiveParallelOps,
                        batchState,
                        pauseReason,
                        activeRecipeId,
                        activeBatchParallel,
                        activeBatchUsedEu,
                        activeBatchTotalEu,
                        activeBatchConsumedEu,
                        activeBatchEffTicks,
                        activeBatchMaxEffTicks,
                        pendingItemCount,
                        pendingFluidMb,
                        configEnabled,
                        configMaxParallel,
                        configMaxThreads,
                        configPowerCap,
                        configAutoLubricant,
                        configPolicy,
                        configLockedRecipeId,
                        ae2Loaded,
                        patternHatchCount,
                        patternHatchOnlineCount,
                        installedPatternCount,
                        pendingMeReturnItems,
                        pendingMeReturnFluidMb,
                        structureVersion,
                        sizeTier,
                        propertySummary,
                        stockMaintainRules,
                        machineId,
                        threads);
            });

    public static MachineStateSnapshot capture(BeyondMultiblockBlockEntity be) {
        StructureCapabilities caps = be.getStructureCapabilities();
        BeyondProcessingEngine engine = be.getProcessingEngine();
        ThreadScheduler scheduler = engine.getThreadScheduler();
        ProcessingBatch primaryBatch = engine.getActiveBatch();
        MachineUserConfig cfg = be.getUserConfig();

        List<ThreadSlotSummary> summaries = new ArrayList<>();
        long totalPendingItems = 0L;
        long totalPendingFluid = 0L;
        for (LogicalThreadSlot slot : scheduler.getSlots()) {
            if (slot.hasActiveBatch()) {
                ThreadSlotSummary summary = ThreadSlotSummary.fromSlot(slot);
                summaries.add(summary);
                totalPendingItems += summary.pendingItems();
                totalPendingFluid += summary.pendingFluidMb();
            }
        }

        int patternHatchCount = be.getPatternBridges().size();
        int patternHatchOnline = 0;
        int installedPatterns = 0;
        long pendingMeItems = 0L;
        long pendingMeFluids = 0L;
        int stockMaintainRules = 0;
        for (var bridge : be.getPatternBridges()) {
            if (bridge.isNetworkOnline()) {
                patternHatchOnline++;
            }
            installedPatterns += bridge.getInstalledPatternCount();
            pendingMeItems += bridge.getPendingReturnItemCount();
            pendingMeFluids += bridge.getPendingReturnFluidMb();
            stockMaintainRules += bridge.getStockMaintainRuleCount();
        }

        StringBuilder propSb = new StringBuilder();
        if (caps.coilTemperatureK() > 0) appendProp(propSb, "Coil:" + caps.coilTemperatureK() + "K");
        if (caps.coolingLevel() > 0) appendProp(propSb, "Cool:L" + caps.coolingLevel());
        if (caps.cleanroomLevel() > 0) appendProp(propSb, "Clean:L" + caps.cleanroomLevel());
        if (caps.dimensionalAnchorLevel() > 0) appendProp(propSb, "Anchor:L" + caps.dimensionalAnchorLevel());
        for (var e : caps.machineProperties().entrySet()) {
            if (!"cooling_level".equals(e.getKey()) && e.getValue() > 0) {
                appendProp(propSb, e.getKey() + "=" + e.getValue());
            }
        }
        String machineIdStr = be.getMultiblockDefinition() != null
                ? be.getMultiblockDefinition().machineId().toString()
                : "";

        return new MachineStateSnapshot(
                caps.valid(),
                caps.mismatchReason(),
                caps.valid() ? caps.machineTier() : be.getMinMachineTier(),
                caps.parallelCoreTier(),
                caps.effectiveMaxParallel(),
                caps.effectiveMaxThreads(),
                caps.singleRecipeMaxEu(),
                caps.structureMaxEuPerTick(),
                engine.getLastTickTotalPower(),
                be.getOverclockBonusEu(),
                engine.getLastTickCompletedOperations(),
                BeyondProcessingEngine.computeAvailableEu(be.getEnergyComponents()),
                be.getMemoryDatabase().size(),
                engine.getActiveThreadCount(),
                scheduler.getQueuedRecipeCount(),
                engine.getTotalActiveParallelOperations(),
                engine.getCurrentState(),
                engine.getPauseReason(),
                primaryBatch != null ? primaryBatch.getRecipeId().toString() : "",
                primaryBatch != null ? primaryBatch.getBatchParallel() : 0,
                primaryBatch != null ? primaryBatch.getUsedEnergy() : 0L,
                primaryBatch != null ? primaryBatch.getBatchTotalEu() : 0L,
                primaryBatch != null ? primaryBatch.getLastTickConsumedEu() : 0L,
                primaryBatch != null ? primaryBatch.getLastTickEffectiveEfficiency() : 0,
                primaryBatch != null ? primaryBatch.getLastTickMaxEfficiency() : 0,
                totalPendingItems,
                totalPendingFluid,
                cfg.isEnabled(),
                cfg.getMaxParallelLimit(),
                cfg.getMaxThreadsLimit(),
                cfg.getPowerCapEuPerTick(),
                cfg.isAutoLubricant(),
                cfg.getSchedulingPolicy(),
                cfg.getLockedRecipeId() != null ? cfg.getLockedRecipeId().toString() : "",
                ModList.get().isLoaded("ae2"),
                patternHatchCount,
                patternHatchOnline,
                installedPatterns,
                pendingMeItems,
                pendingMeFluids,
                caps.structureVersion(),
                caps.sizeTier(),
                propSb.toString(),
                stockMaintainRules,
                machineIdStr,
                summaries);
    }

    private static void appendProp(StringBuilder sb, String item) {
        if (!sb.isEmpty()) sb.append(" | ");
        sb.append(item);
    }
}
