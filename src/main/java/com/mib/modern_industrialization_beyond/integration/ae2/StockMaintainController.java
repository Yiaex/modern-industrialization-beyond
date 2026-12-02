package com.mib.modern_industrialization_beyond.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.StructureCapabilities;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool;
import com.mib.modern_industrialization_beyond.scheduler.LogicalThreadSlot;
import com.mib.modern_industrialization_beyond.scheduler.ThreadScheduler;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

/**
 * Smart Low-Priority AE2 Stock Maintenance Controller (Phase 7):
 * - Supports configurable target item/fluid, recipeId, target stock, start/stop thresholds,
 *   max batch parallel, power cap, and enable/disable toggle.
 * - Low-frequency periodic polling (default every 60 ticks, never scans full ME inventory every tick).
 * - Accounts for in-flight batches of the same recipe so it never over-crafts or floods queues.
 * - Immediately yields whenever normal AE2 autocrafting tasks exist in the machine queue.
 * - Respects same-recipe uniqueness and tier caps; preflights the aggregate demand and durably compensates short withdrawals.
 */
public final class StockMaintainController {
    public record MaintainRule(
            AEKey targetKey,
            ResourceLocation recipeId,
            long targetStock,
            long startThreshold,
            long stopThreshold,
            int maxBatchParallel,
            long energyCapEuPerTick,
            boolean enabled) {
        public MaintainRule {
            targetStock = Math.max(1L, targetStock);
            stopThreshold = Math.max(1L, stopThreshold <= 0L ? targetStock : stopThreshold);
            startThreshold = Math.max(1L, Math.min(stopThreshold, startThreshold <= 0L ? stopThreshold : startThreshold));
            maxBatchParallel = Math.max(1, maxBatchParallel);
            energyCapEuPerTick = Math.max(0L, energyCapEuPerTick);
        }
    }

    private final Map<AEKey, MaintainRule> rules = new LinkedHashMap<>();
    private final Map<AEKey, Long> targetStockLevels = new LinkedHashMap<>();
    private int checkIntervalTicks = 60;
    private int tickAccumulator = 0;

    public void setRule(MaintainRule rule) {
        if (rule == null || rule.targetKey() == null || rule.recipeId() == null) return;
        rules.put(rule.targetKey(), rule);
        targetStockLevels.put(rule.targetKey(), rule.targetStock());
    }

    public void removeRule(AEKey key) {
        rules.remove(key);
        targetStockLevels.remove(key);
    }

    public Map<AEKey, MaintainRule> getRules() {
        return Collections.unmodifiableMap(rules);
    }

    public int getActiveRuleCount() {
        int c = 0;
        for (MaintainRule r : rules.values()) {
            if (r.enabled()) c++;
        }
        return c;
    }

    public void setCheckIntervalTicks(int ticks) {
        this.checkIntervalTicks = Math.max(20, Math.min(200, ticks));
    }

    // Legacy convenience API preserved for backward compatibility
    public void setTargetStock(AEKey key, long targetAmount) {
        if (key == null) return;
        if (targetAmount <= 0L) {
            targetStockLevels.remove(key);
            rules.remove(key);
        } else {
            targetStockLevels.put(key, targetAmount);
        }
    }

    public Map<AEKey, Long> getTargetStockLevels() {
        return targetStockLevels;
    }

    public boolean canRunLowPriorityMaintain(BeyondMultiblockBlockEntity controller, IGrid grid) {
        if ((rules.isEmpty() && targetStockLevels.isEmpty()) || controller == null || grid == null) {
            return false;
        }
        if (!controller.isShapeValid() || !controller.getUserConfig().isEnabled()) {
            return false;
        }
        if (!grid.getEnergyService().isNetworkPowered()) {
            return false;
        }
        ThreadScheduler scheduler = controller.getThreadScheduler();
        if (scheduler.getQueuedRecipeCount() > 0) {
            return false; // Normal AE2 crafting tasks ALWAYS preempt stock maintenance!
        }
        int allowed = scheduler.computeAllowedThreads(controller.getStructureCapabilities(), controller.getUserConfig());
        return scheduler.getActiveBatchCount() < allowed;
    }

    public long computeDeficit(IGrid grid, AEKey key) {
        MaintainRule rule = rules.get(key);
        long target = rule != null ? rule.stopThreshold() : targetStockLevels.getOrDefault(key, 0L);
        if (target <= 0L) return 0L;
        KeyCounter stored = grid.getStorageService().getInventory().getAvailableStacks();
        return Math.max(0L, target - stored.get(key));
    }

    public boolean shouldPollThisTick() {
        if (++tickAccumulator >= checkIntervalTicks) {
            tickAccumulator = 0;
            return true;
        }
        return false;
    }

    /**
     * Evaluates enabled stock maintenance rules at low frequency and enqueues at most one
     * bounded low-priority maintenance batch per poll cycle if ME stock (plus in-flight output)
     * drops below {@code startThreshold}. Returns number of operations scheduled (0 if none).
     */
    public int pollAndSchedule(
            ServerLevel level,
            BeyondMultiblockBlockEntity controller,
            IGrid grid,
            IActionSource actionSource,
            BlockPos hatchPos) {
        if (!level.isLoaded(hatchPos) || !(level.getBlockEntity(hatchPos) instanceof MEPatternHatchBlockEntity hatch)) return 0;
        if (hatch.getGrid() != grid || !canRunLowPriorityMaintain(controller, grid)) {
            return 0;
        }
        StructureCapabilities caps = controller.getStructureCapabilities();
        ThreadScheduler scheduler = controller.getThreadScheduler();
        MEStorage storage = grid.getStorageService().getInventory();
        KeyCounter liveInventory = storage.getAvailableStacks();

        for (MaintainRule rule : rules.values()) {
            if (!rule.enabled()) continue;
            if (rule.energyCapEuPerTick() > 0L && controller.getProcessingEngine().getLastTickTotalPower() >= rule.energyCapEuPerTick()) {
                continue;
            }
            // Enforce same-recipe uniqueness & avoid double-scheduling if this recipe is already active
            long inFlightOps = countInFlightOperations(scheduler, rule.recipeId());
            if (inFlightOps > 0L) {
                continue;
            }
            RecipeHolder<MachineRecipe> holder = RecipeLookupCache.getById(level, controller.getSupportedRecipeTypes(), rule.recipeId());
            if (holder == null) continue;
            var snapshot = RecipeLookupCache.getBatchSnapshot(level, holder);
            if (snapshot == null) continue;
            MachineRecipe recipe = snapshot.recipe();
            if (!com.mib.modern_industrialization_beyond.progression.TierGateValidator.canMachineRunRecipe(
                    caps.machineTier(), caps.singleRecipeMaxEu(), recipe)
                    || !recipe.conditionsMatch(controller.getConditionContext())) continue;
            long outPerOp = outputAmountForKey(recipe, rule.targetKey());
            if (outPerOp <= 0L) continue;

            long stored = liveInventory.get(rule.targetKey());
            if (stored >= rule.startThreshold()) {
                continue;
            }
            long deficit = rule.stopThreshold() - stored;
            int opsNeeded = (int) Math.min(Integer.MAX_VALUE / 4L, 1L + (deficit - 1L) / outPerOp);
            int tierParallelCap = caps.effectiveMaxParallel();
            int batchOps = Math.max(1, Math.min(opsNeeded, Math.min(rule.maxBatchParallel(), tierParallelCap)));

            var demand = recipeDemand(recipe, batchOps);
            if (demand == null || !canExtract(storage, actionSource, demand)) {
                if (batchOps == 1) continue;
                batchOps = 1;
                demand = recipeDemand(recipe, 1);
                if (demand == null || !canExtract(storage, actionSource, demand)) continue;
            }

            IsolatedInputPool pool = withdraw(storage, actionSource, demand, hatch::refundUnconsumedInputs);
            if (pool == null) {
                continue;
            }
            scheduler.enqueueTask(rule.recipeId(), batchOps, pool,
                    new com.mib.modern_industrialization_beyond.integration.PatternReturnAddress(hatchPos, hatch.returnIdentity()), snapshot);
            return batchOps;
        }
        return 0;
    }

    private static long countInFlightOperations(ThreadScheduler scheduler, ResourceLocation recipeId) {
        long total = 0L;
        for (LogicalThreadSlot slot : scheduler.getSlots()) {
            if (slot.hasActiveBatch() && recipeId.equals(slot.getActiveBatch().getRecipeId())) {
                total += slot.getActiveBatch().getBatchParallel();
            }
        }
        return total;
    }

    private static long outputAmountForKey(MachineRecipe recipe, AEKey targetKey) {
        if (targetKey instanceof AEItemKey itemKey) {
            long sum = 0L;
            for (var out : recipe.itemOutputs) {
                if (out.probability() >= 1.0f && itemKey.equals(AEItemKey.of(out.variant().toStack(1)))) {
                    sum = SafeLongMath.addClamped(sum, out.amount());
                }
            }
            return sum;
        }
        if (targetKey instanceof AEFluidKey fluidKey) {
            long sum = 0L;
            for (var out : recipe.fluidOutputs) {
                if (out.probability() >= 1.0f && fluidKey.equals(AEFluidKey.of(out.fluid()))) {
                    sum = SafeLongMath.addClamped(sum, out.amount());
                }
            }
            return sum;
        }
        return 0L;
    }

    @Nullable
    private static Map<AEKey, Long> recipeDemand(MachineRecipe recipe, int ops) {
        if (ops <= 0) return null;
        Map<AEKey, Long> demand = new LinkedHashMap<>();
        try {
            for (var in : recipe.itemInputs) {
                var alternatives = in.ingredient().getItems();
                if (in.probability() < 1.0f || alternatives.length == 0 || in.amount() <= 0) return null;
                var key = AEItemKey.of(alternatives[0]);
                if (key == null) return null;
                demand.merge(key, Math.multiplyExact((long) in.amount(), ops), Math::addExact);
            }
            for (var in : recipe.fluidInputs) {
                var alternatives = in.fluid().getStacks();
                if (in.probability() < 1.0f || alternatives.length == 0 || in.amount() <= 0) return null;
                var key = AEFluidKey.of(alternatives[0]);
                if (key == null) return null;
                demand.merge(key, Math.multiplyExact(in.amount(), ops), Math::addExact);
            }
        } catch (ArithmeticException excessiveDemand) {
            return null;
        }
        return demand;
    }

    private static boolean canExtract(MEStorage storage, IActionSource src, Map<AEKey, Long> demand) {
        for (var entry : demand.entrySet()) {
            if (storage.extract(entry.getKey(), entry.getValue(), Actionable.SIMULATE, src) < entry.getValue()) return false;
        }
        return true;
    }

    /**
     * Simulation is not an AE2 transaction: a provider may still return less on MODULATE.
     * Give the exact amounts actually removed to the persistent hatch before abandoning the batch.
     */
    @Nullable
    static IsolatedInputPool withdraw(MEStorage storage, IActionSource src, Map<AEKey, Long> demand,
            Consumer<IsolatedInputPool> compensate) {
        IsolatedInputPool pool = new IsolatedInputPool();
        for (var entry : demand.entrySet()) {
            AEKey key = entry.getKey();
            long wanted = entry.getValue();
            long got = storage.extract(key, wanted, Actionable.MODULATE, src);
            if (got > 0) {
                if (key instanceof AEItemKey item) pool.depositItem(ItemVariant.of(item.toStack(1)), got);
                else if (key instanceof AEFluidKey fluid) pool.depositFluid(FluidVariant.of(fluid.toStack(1)), got);
            }
            if (got < wanted) {
                if (!pool.isEmpty()) compensate.accept(pool);
                return null;
            }
        }
        return pool;
    }

    public CompoundTag toNbt(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("interval", checkIntervalTicks);
        ListTag list = new ListTag();
        for (MaintainRule rule : rules.values()) {
            CompoundTag rt = new CompoundTag();
            rt.put("key", rule.targetKey().toTagGeneric(registries));
            rt.putString("recipe", rule.recipeId().toString());
            rt.putLong("target", rule.targetStock());
            rt.putLong("start", rule.startThreshold());
            rt.putLong("stop", rule.stopThreshold());
            rt.putInt("batch", rule.maxBatchParallel());
            rt.putLong("ecap", rule.energyCapEuPerTick());
            rt.putBoolean("enabled", rule.enabled());
            list.add(rt);
        }
        tag.put("rules", list);
        return tag;
    }

    public void loadNbt(CompoundTag tag, HolderLookup.Provider registries) {
        rules.clear();
        targetStockLevels.clear();
        if (tag.contains("interval")) setCheckIntervalTicks(tag.getInt("interval"));
        if (tag.contains("rules", Tag.TAG_LIST)) {
            ListTag list = tag.getList("rules", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag rt = list.getCompound(i);
                AEKey key = AEKey.fromTagGeneric(registries, rt.getCompound("key"));
                ResourceLocation rec = ResourceLocation.tryParse(rt.getString("recipe"));
                if (key != null && rec != null) {
                    setRule(new MaintainRule(
                            key, rec,
                            rt.getLong("target"),
                            rt.getLong("start"),
                            rt.getLong("stop"),
                            rt.getInt("batch"),
                            rt.getLong("ecap"),
                            rt.getBoolean("enabled")));
                }
            }
        }
    }
}
