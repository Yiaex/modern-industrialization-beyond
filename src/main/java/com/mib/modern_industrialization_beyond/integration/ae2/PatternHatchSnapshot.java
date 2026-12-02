package com.mib.modern_industrialization_beyond.integration.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.condition.MachineProcessCondition;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.memory.EfficiencyCalculator;
import com.mib.modern_industrialization_beyond.multiblock.StructureCapabilities;
import com.mib.modern_industrialization_beyond.network.ThreadSlotSummary;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.progression.TierGateValidator;
import com.mib.modern_industrialization_beyond.recipe.condition.MinTierProcessCondition;
import com.mib.modern_industrialization_beyond.scheduler.LogicalThreadSlot;
import com.mib.modern_industrialization_beyond.scheduler.ThreadScheduler;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Full synchronized state snapshot for the ME Industrial Pattern Hatch GUI.
 * Strictly isolated inside integration.ae2 so core MIB never class-loads appeng.* when AE2 is absent.
 */
public record PatternHatchSnapshot(
        TechTier hatchTier,
        int slotCapacity,
        int queueCapacity,
        int installedPatterns,
        int validPatterns,
        boolean gridPresent,
        boolean gridPowered,
        boolean channelActive,
        boolean bound,
        boolean controllerShapeValid,
        String boundControllerName,
        String boundControllerTier,
        int maxThreads,
        int maxParallelPerThread,
        int activeThreadCount,
        long queuedOperations,
        long pendingReturnItems,
        long pendingReturnFluidMb,
        int priority,
        boolean terminalVisible,
        boolean waitForReturn,
        boolean waitingForReturn,
        List<PatternSlotEntry> slots,
        List<ThreadSlotSummary> threads,
        List<StockRuleEntry> stockRules) {

    public record PatternSlotEntry(
            int slotIndex,
            boolean enabled,
            String status,
            String recipeId,
            String primaryOutputName,
            int multiplier,
            int efficiencyTicks,
            int maxEfficiencyTicks,
            long baseEuPerTick,
            int durationTicks,
            String requiredTierName,
            String inputsSummary,
            String outputsSummary,
            String conditionsSummary,
            boolean canMaintainStock) {

        public static final StreamCodec<RegistryFriendlyByteBuf, PatternSlotEntry> STREAM_CODEC = StreamCodec.of(
                (buf, e) -> {
                    buf.writeVarInt(e.slotIndex);
                    buf.writeBoolean(e.enabled);
                    buf.writeUtf(e.status, 64);
                    buf.writeUtf(e.recipeId, 256);
                    buf.writeUtf(e.primaryOutputName, 128);
                    buf.writeVarInt(e.multiplier);
                    buf.writeVarInt(e.efficiencyTicks);
                    buf.writeVarInt(e.maxEfficiencyTicks);
                    buf.writeVarLong(e.baseEuPerTick);
                    buf.writeVarInt(e.durationTicks);
                    buf.writeUtf(e.requiredTierName, 32);
                    buf.writeUtf(e.inputsSummary, 512);
                    buf.writeUtf(e.outputsSummary, 512);
                    buf.writeUtf(e.conditionsSummary, 256);
                    buf.writeBoolean(e.canMaintainStock);
                },
                buf -> new PatternSlotEntry(
                        buf.readVarInt(),
                        buf.readBoolean(),
                        buf.readUtf(64),
                        buf.readUtf(256),
                        buf.readUtf(128),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarLong(),
                        buf.readVarInt(),
                        buf.readUtf(32),
                        buf.readUtf(512),
                        buf.readUtf(512),
                        buf.readUtf(256),
                        buf.readBoolean()));
    }

    public record StockRuleEntry(
            int index,
            String targetName,
            String recipeId,
            long currentStock,
            long targetStock,
            long startThreshold,
            long stopThreshold,
            int maxBatchParallel,
            boolean enabled) {

        public static final StreamCodec<RegistryFriendlyByteBuf, StockRuleEntry> STREAM_CODEC = StreamCodec.of(
                (buf, r) -> {
                    buf.writeVarInt(r.index);
                    buf.writeUtf(r.targetName, 128);
                    buf.writeUtf(r.recipeId, 256);
                    buf.writeVarLong(r.currentStock);
                    buf.writeVarLong(r.targetStock);
                    buf.writeVarLong(r.startThreshold);
                    buf.writeVarLong(r.stopThreshold);
                    buf.writeVarInt(r.maxBatchParallel);
                    buf.writeBoolean(r.enabled);
                },
                buf -> new StockRuleEntry(
                        buf.readVarInt(),
                        buf.readUtf(128),
                        buf.readUtf(256),
                        buf.readVarLong(),
                        buf.readVarLong(),
                        buf.readVarLong(),
                        buf.readVarLong(),
                        buf.readVarInt(),
                        buf.readBoolean()));
    }

    public PatternHatchSnapshot {
        slots = slots == null ? List.of() : List.copyOf(slots);
        threads = threads == null ? List.of() : List.copyOf(threads);
        stockRules = stockRules == null ? List.of() : List.copyOf(stockRules);
    }

    public static final PatternHatchSnapshot EMPTY = new PatternHatchSnapshot(
            TechTier.MV, 18, 32, 0, 0,
            false, false, false, false, false,
            "", "", 1, 1, 0, 0L, 0L, 0L, 0, true, false, false,
            List.of(), List.of(), List.of());

    public static final StreamCodec<RegistryFriendlyByteBuf, PatternHatchSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.hatchTier.tierNumber());
                buf.writeVarInt(s.slotCapacity);
                buf.writeVarInt(s.queueCapacity);
                buf.writeVarInt(s.installedPatterns);
                buf.writeVarInt(s.validPatterns);
                buf.writeBoolean(s.gridPresent);
                buf.writeBoolean(s.gridPowered);
                buf.writeBoolean(s.channelActive);
                buf.writeBoolean(s.bound);
                buf.writeBoolean(s.controllerShapeValid);
                buf.writeUtf(s.boundControllerName, 128);
                buf.writeUtf(s.boundControllerTier, 32);
                buf.writeVarInt(s.maxThreads);
                buf.writeVarInt(s.maxParallelPerThread);
                buf.writeVarInt(s.activeThreadCount);
                buf.writeVarLong(s.queuedOperations);
                buf.writeVarLong(s.pendingReturnItems);
                buf.writeVarLong(s.pendingReturnFluidMb);
                buf.writeVarInt(s.priority);
                buf.writeBoolean(s.terminalVisible);
                buf.writeBoolean(s.waitForReturn);
                buf.writeBoolean(s.waitingForReturn);
                buf.writeVarInt(s.slots.size());
                for (PatternSlotEntry slot : s.slots) {
                    PatternSlotEntry.STREAM_CODEC.encode(buf, slot);
                }
                buf.writeVarInt(s.threads.size());
                for (ThreadSlotSummary t : s.threads) {
                    ThreadSlotSummary.STREAM_CODEC.encode(buf, t);
                }
                buf.writeVarInt(s.stockRules.size());
                for (StockRuleEntry r : s.stockRules) {
                    StockRuleEntry.STREAM_CODEC.encode(buf, r);
                }
            },
            buf -> {
                TechTier tier = TechTier.byTierNumber(buf.readVarInt());
                int slotCap = buf.readVarInt();
                int queueCap = buf.readVarInt();
                int installed = buf.readVarInt();
                int valid = buf.readVarInt();
                boolean gridPresent = buf.readBoolean();
                boolean gridPowered = buf.readBoolean();
                boolean channelActive = buf.readBoolean();
                boolean bound = buf.readBoolean();
                boolean shapeValid = buf.readBoolean();
                String ctrlName = buf.readUtf(128);
                String ctrlTier = buf.readUtf(32);
                int maxThreads = buf.readVarInt();
                int maxParallel = buf.readVarInt();
                int activeThreads = buf.readVarInt();
                long queuedOps = buf.readVarLong();
                long pendingItems = buf.readVarLong();
                long pendingFluids = buf.readVarLong();
                int priority = buf.readVarInt();
                boolean terminalVisible = buf.readBoolean();
                boolean waitForReturn = buf.readBoolean();
                boolean waitingForReturn = buf.readBoolean();
                int slotCount = Math.min(128, Math.max(0, buf.readVarInt()));
                List<PatternSlotEntry> slots = new ArrayList<>(slotCount);
                for (int i = 0; i < slotCount; i++) {
                    slots.add(PatternSlotEntry.STREAM_CODEC.decode(buf));
                }
                int threadCount = Math.min(32, Math.max(0, buf.readVarInt()));
                List<ThreadSlotSummary> threads = new ArrayList<>(threadCount);
                for (int i = 0; i < threadCount; i++) {
                    threads.add(ThreadSlotSummary.STREAM_CODEC.decode(buf));
                }
                int ruleCount = Math.min(64, Math.max(0, buf.readVarInt()));
                List<StockRuleEntry> rules = new ArrayList<>(ruleCount);
                for (int i = 0; i < ruleCount; i++) {
                    rules.add(StockRuleEntry.STREAM_CODEC.decode(buf));
                }
                return new PatternHatchSnapshot(
                        tier, slotCap, queueCap, installed, valid,
                        gridPresent, gridPowered, channelActive, bound, shapeValid,
                        ctrlName, ctrlTier, maxThreads, maxParallel, activeThreads, queuedOps,
                        pendingItems, pendingFluids, priority, terminalVisible, waitForReturn, waitingForReturn, slots, threads, rules);
            });

    public static PatternHatchSnapshot capture(MEPatternHatchBlockEntity hatch) {
        IGrid grid = hatch.getGrid();
        boolean gridPresent = grid != null;
        boolean gridPowered = grid != null && grid.getEnergyService().isNetworkPowered();
        boolean channelActive = hatch.isNetworkOnline();

        BeyondMultiblockBlockEntity ctrl = hatch.getBoundController();
        boolean bound = ctrl != null;
        boolean shapeValid = ctrl != null && ctrl.isShapeValid();
        String ctrlName = ctrl != null ? ctrl.getDisplayName().getString() : "";
        String ctrlTier = ctrl != null ? ctrl.getMachineTier().code() : "";

        int maxThreads = 1;
        int maxParallel = 1;
        int activeThreads = 0;
        long queuedOps = 0L;
        List<ThreadSlotSummary> threadSummaries = new ArrayList<>();
        if (ctrl != null) {
            StructureCapabilities caps = ctrl.getStructureCapabilities();
            ThreadScheduler scheduler = ctrl.getThreadScheduler();
            maxThreads = shapeValid ? scheduler.computeAllowedThreads(caps, ctrl.getUserConfig()) : 1;
            maxParallel = shapeValid ? caps.effectiveMaxParallel() : 1;
            activeThreads = scheduler.getActiveBatchCount();
            queuedOps = scheduler.getTotalQueuedOperations();
            List<LogicalThreadSlot> allSlots = scheduler.getSlots();
            int showCount = Math.min(allSlots.size(), Math.max(1, maxThreads));
            for (int i = 0; i < showCount; i++) {
                threadSummaries.add(ThreadSlotSummary.fromSlot(allSlots.get(i)));
            }
        }

        List<PatternSlotEntry> slotEntries = new ArrayList<>();
        int installedCount = 0;
        int validCount = 0;
        var inv = hatch.getPatternInventory();
        ServerLevel serverLevel = hatch.getLevel() instanceof ServerLevel sl ? sl : null;

        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            installedCount++;
            boolean enabled = !hatch.isSlotDisabled(i);
            IPatternDetails details = hatch.getLevel() != null
                    ? PatternDetailsHelper.decodePattern(stack, hatch.getLevel())
                    : null;
            if (details == null) {
                slotEntries.add(new PatternSlotEntry(
                        i, enabled, "INVALID_PATTERN", "", stack.getHoverName().getString(),
                        0, 0, 0, 0L, 0, "", "", "", "", false));
                continue;
            }
            String primaryOut = details.getPrimaryOutput() != null
                    ? details.getPrimaryOutput().what().getDisplayName().getString()
                    : stack.getHoverName().getString();
            if (serverLevel == null || ctrl == null) {
                slotEntries.add(new PatternSlotEntry(
                        i, enabled, enabled ? "UNBOUND" : "DISABLED", "", primaryOut,
                        1, 0, 0, 0L, 0, "",
                        summarizePatternInputs(details), summarizePatternOutputs(details), "", false));
                continue;
            }

            PatternRecipeResolver.Resolution res = hatch.resolveSlot(i, details);
            if (res == null || !res.isValid() || res.recipeHolder() == null) {
                String st = res != null ? res.status().name() : "NO_MATCHING_RECIPE";
                slotEntries.add(new PatternSlotEntry(
                        i, enabled, enabled ? st : "DISABLED", "", primaryOut,
                        0, 0, 0, 0L, 0, "",
                        summarizePatternInputs(details), summarizePatternOutputs(details), "", false));
                continue;
            }

            MachineRecipe recipe = res.recipeHolder().value();
            boolean tierAndCondOk = !shapeValid || (
                    TierGateValidator.canMachineRunRecipe(
                            ctrl.getStructureCapabilities().machineTier(),
                            ctrl.getStructureCapabilities().singleRecipeMaxEu(),
                            recipe)
                    && recipe.conditionsMatch(ctrl.getConditionContext()));

            String status;
            if (!enabled) {
                status = "DISABLED";
            } else if (!tierAndCondOk) {
                status = "TIER_OR_CONDITION_BLOCKED";
            } else {
                status = "VALID";
                validCount++;
            }

            int eff = ctrl.getMemoryDatabase().getRawEfficiencyTicks(res.recipeId(), res.fingerprint());
            long maxRecEu = shapeValid ? ctrl.getStructureCapabilities().singleRecipeMaxEu() : Math.max(32L, recipe.eu);
            long baseEu = shapeValid ? Math.max(2L, recipe.eu) : recipe.eu;
            int maxEff = EfficiencyCalculator.computeMaxEfficiencyTicks(recipe.eu, recipe.getTotalEu(), baseEu, maxRecEu);
            TechTier reqTier = inferRequiredTier(recipe);

            slotEntries.add(new PatternSlotEntry(
                    i,
                    enabled,
                    status,
                    res.recipeId().toString(),
                    primaryOut,
                    res.patternMultiplier(),
                    eff,
                    maxEff,
                    recipe.eu,
                    recipe.duration,
                    reqTier.code(),
                    summarizeRecipeInputs(recipe, res.patternMultiplier()),
                    summarizeRecipeOutputs(recipe, res.patternMultiplier()),
                    summarizeConditions(recipe),
                    enabled && tierAndCondOk && details.getPrimaryOutput() != null));
        }

        List<StockRuleEntry> ruleEntries = new ArrayList<>();
        KeyCounter stored = grid != null ? grid.getStorageService().getInventory().getAvailableStacks() : null;
        int idx = 0;
        for (var entry : hatch.getStockMaintain().getRules().entrySet()) {
            AEKey key = entry.getKey();
            StockMaintainController.MaintainRule rule = entry.getValue();
            long cur = stored != null ? stored.get(key) : 0L;
            ruleEntries.add(new StockRuleEntry(
                    idx++,
                    key.getDisplayName().getString(),
                    rule.recipeId().toString(),
                    cur,
                    rule.targetStock(),
                    rule.startThreshold(),
                    rule.stopThreshold(),
                    rule.maxBatchParallel(),
                    rule.enabled()));
        }

        return new PatternHatchSnapshot(
                hatch.getHatchTier(),
                hatch.getPatternSlotCapacity(),
                hatch.computeTotalQueueCapacity(),
                installedCount,
                validCount,
                gridPresent,
                gridPowered,
                channelActive,
                bound,
                shapeValid,
                ctrlName,
                ctrlTier,
                maxThreads,
                maxParallel,
                activeThreads,
                queuedOps,
                hatch.getPendingReturnItemCount(),
                hatch.getPendingReturnFluidMb(),
                hatch.getPatternPriority(),
                hatch.isVisibleInTerminal(),
                hatch.waitsForReturn(),
                hatch.isWaitingForReturn(),
                slotEntries,
                threadSummaries,
                ruleEntries);
    }

    private static TechTier inferRequiredTier(MachineRecipe recipe) {
        TechTier tier = TechTier.LV;
        for (TechTier t : TechTier.values()) {
            if (com.mib.modern_industrialization_beyond.energy.MIBCableTiers.getEffectiveEu(t) >= recipe.eu) {
                tier = t;
                break;
            }
        }
        for (MachineProcessCondition cond : recipe.conditions) {
            if (cond instanceof MinTierProcessCondition min && !tier.isAtLeast(min.minTier())) {
                tier = min.minTier();
            }
        }
        return tier;
    }

    private static String summarizePatternInputs(IPatternDetails details) {
        StringBuilder sb = new StringBuilder();
        for (IPatternDetails.IInput in : details.getInputs()) {
            GenericStack[] possible = in.getPossibleInputs();
            if (possible.length == 0) continue;
            if (!sb.isEmpty()) sb.append(", ");
            long amt = possible[0].amount() * in.getMultiplier();
            sb.append(amt).append("x ").append(possible[0].what().getDisplayName().getString());
        }
        return truncate(sb.toString(), 480);
    }

    private static String summarizePatternOutputs(IPatternDetails details) {
        StringBuilder sb = new StringBuilder();
        for (GenericStack out : details.getOutputs()) {
            if (out == null || out.amount() <= 0L) continue;
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(out.amount()).append("x ").append(out.what().getDisplayName().getString());
        }
        return truncate(sb.toString(), 480);
    }

    private static String summarizeRecipeInputs(MachineRecipe recipe, int mult) {
        StringBuilder sb = new StringBuilder();
        for (MachineRecipe.ItemInput in : recipe.itemInputs) {
            if (!sb.isEmpty()) sb.append(", ");
            ItemStack[] stacks = in.ingredient().getItems();
            String name = stacks.length > 0 ? stacks[0].getHoverName().getString() : "?";
            long amt = (long) in.amount() * mult;
            if (in.probability() <= 0f) {
                sb.append("[NC] ").append(name);
            } else {
                sb.append(amt).append("x ").append(name);
            }
        }
        for (MachineRecipe.FluidInput fin : recipe.fluidInputs) {
            if (!sb.isEmpty()) sb.append(", ");
            FluidStack[] stacks = fin.fluid().getStacks();
            String name = stacks.length > 0 ? stacks[0].getHoverName().getString() : "Fluid";
            sb.append(fin.amount() * mult).append("mB ").append(name);
        }
        return truncate(sb.toString(), 480);
    }

    private static String summarizeRecipeOutputs(MachineRecipe recipe, int mult) {
        StringBuilder sb = new StringBuilder();
        for (MachineRecipe.ItemOutput out : recipe.itemOutputs) {
            if (!sb.isEmpty()) sb.append(", ");
            String name = out.variant().toStack(1).getHoverName().getString();
            sb.append((long) out.amount() * mult).append("x ").append(name);
            if (out.probability() < 1.0f) {
                sb.append(" (").append(Math.round(out.probability() * 100f)).append("%)");
            }
        }
        for (MachineRecipe.FluidOutput fout : recipe.fluidOutputs) {
            if (!sb.isEmpty()) sb.append(", ");
            String name = new FluidStack(fout.fluid(), 1).getHoverName().getString();
            sb.append(fout.amount() * mult).append("mB ").append(name);
            if (fout.probability() < 1.0f) {
                sb.append(" (").append(Math.round(fout.probability() * 100f)).append("%)");
            }
        }
        return truncate(sb.toString(), 480);
    }

    private static String summarizeConditions(MachineRecipe recipe) {
        if (recipe.conditions.isEmpty()) {
            return "";
        }
        List<Component> descs = new ArrayList<>();
        for (MachineProcessCondition cond : recipe.conditions) {
            cond.appendDescription(descs);
        }
        StringBuilder sb = new StringBuilder();
        for (Component c : descs) {
            if (!sb.isEmpty()) sb.append("; ");
            sb.append(c.getString());
        }
        return truncate(sb.toString(), 240);
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
