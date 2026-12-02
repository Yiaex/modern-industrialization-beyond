package com.mib.modern_industrialization_beyond.integration.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.util.AECableType;
import appeng.helpers.patternprovider.PatternContainer;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;
import aztech.modern_industrialization.inventory.MIInventory;
import aztech.modern_industrialization.machines.BEP;
import aztech.modern_industrialization.machines.MachineComponent;
import aztech.modern_industrialization.machines.components.OrientationComponent;
import aztech.modern_industrialization.machines.gui.MachineGuiParameters;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.HatchType;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import com.mib.modern_industrialization_beyond.integration.IPatternBridge;
import com.mib.modern_industrialization_beyond.integration.PatternReturnAddress;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.MIBHatchTypes;
import com.mib.modern_industrialization_beyond.processing.PendingOutputBuffer;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.progression.TierGateValidator;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool;
import com.mib.modern_industrialization_beyond.scheduler.ThreadScheduler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Native AE2 ME Industrial Pattern Hatch for MIB large modular multiblocks.
 *
 * - Appears natively in AE2 Pattern Access Terminal grouped under its parent large machine.
 * - Resolves encoded patterns strictly to actual MI recipeId + structural fingerprint.
 * - Routes pushed inputs atomically into per-recipe {@link IsolatedInputPool}s merged by recipeId.
 * - Returns real crafted outputs + probabilistic byproducts via persistent {@link PendingMEReturnBuffer},
 *   surviving crafting cancellations, full ME storage, ME disconnects, and server restarts.
 * - Expands pattern slot & queue buffer capacity ONLY (never bypasses tier thread/parallel limits).
 */
public class MEPatternHatchBlockEntity extends HatchBlockEntity
        implements IInWorldGridNodeHost, PatternContainer, ICraftingProvider, IGridTickable, InternalInventoryHost, IActionHost, IPatternBridge {

    private final TechTier hatchTier;
    private final int patternSlotCapacity;
    private final int queueBufferCapacity;
    private int patternPriority;
    private boolean terminalVisible = true;
    private boolean waitForReturn;

    private final AppEngInternalInventory patternInventory;
    private record IncomingBatch(KeyCounter[] inputs, int copies) {}
    @Nullable private IncomingBatch incomingBatch;
    @Nullable private ReturnGridAnchor refundGrid;
    private final PendingMEReturnBuffer returnBuffer = new PendingMEReturnBuffer();
    private final StockMaintainController stockMaintain = new StockMaintainController();

    private final IManagedGridNode mainNode;
    private final IActionSource actionSource;

    @Nullable
    private BeyondMultiblockBlockEntity boundController;
    private final Set<Integer> disabledSlots = new LinkedHashSet<>();
    private final List<IPatternDetails> availablePatterns = new ArrayList<>();
    private long resolvedRecipeRevision = -1;
    private final Map<IPatternDetails, PatternRecipeResolver.Resolution> resolvedPatternMap = new HashMap<>();
    private final Map<Integer, PatternRecipeResolver.Resolution> slotResolutionCache = new HashMap<>();

    public MEPatternHatchBlockEntity(
            BEP bep,
            ResourceLocation blockId,
            TechTier hatchTier,
            int patternSlotCapacity,
            int queueBufferCapacity) {
        super(bep, new MachineGuiParameters.Builder(blockId, false).build(), OrientationComponent.Params.noFacingNoOutput());
        this.hatchTier = hatchTier;
        this.patternSlotCapacity = patternSlotCapacity;
        this.queueBufferCapacity = queueBufferCapacity;
        this.patternInventory = new AppEngInternalInventory(this, patternSlotCapacity, 1);

        this.mainNode = GridHelper.createManagedNode(this, new IGridNodeListener<>() {
                    @Override
                    public void onSaveChanges(MEPatternHatchBlockEntity owner, IGridNode node) {
                        owner.setChanged();
                    }

                    @Override
                    public void onStateChanged(MEPatternHatchBlockEntity owner, IGridNode node, State state) {
                        owner.onGridStateChanged();
                    }
                })
                .setInWorldNode(true)
                .setFlags(GridFlags.REQUIRE_CHANNEL)
                .setIdlePowerUsage(2.0)
                .addService(ICraftingProvider.class, this)
                .addService(IGridTickable.class, this);

        this.actionSource = IActionSource.ofMachine(this);

        registerComponents(new MachineComponent.ServerOnly() {
            @Override
            public void writeNbt(CompoundTag tag, HolderLookup.Provider registries) {
                patternInventory.writeToNBT(tag, "mib_ae2_patterns", registries);
                tag.putInt("mib_pattern_priority", patternPriority);
                tag.putBoolean("mib_terminal_visible", terminalVisible);
                tag.putBoolean("mib_wait_for_return", waitForReturn);
                tag.putIntArray("mib_ae2_disabled_slots", disabledSlots.stream().mapToInt(Integer::intValue).toArray());
                tag.put("mib_ae2_return_buffer", returnBuffer.toNbt(registries));
                if (refundGrid != null) tag.put("mib_ae2_refund_grid", refundGrid.save());
                tag.put("mib_ae2_stock_maintain", stockMaintain.toNbt(registries));
                CompoundTag nodeTag = new CompoundTag();
                mainNode.saveToNBT(nodeTag);
                tag.put("mib_ae2_grid_node", nodeTag);
                tag.putUUID("mib_ae2_return_identity", returnIdentity);
            }

            @Override
            public void readNbt(CompoundTag tag, HolderLookup.Provider registries, boolean isUpgradingMachine) {
                patternInventory.readFromNBT(tag, "mib_ae2_patterns", registries);
                patternPriority = tag.getInt("mib_pattern_priority");
                terminalVisible = !tag.contains("mib_terminal_visible") || tag.getBoolean("mib_terminal_visible");
                waitForReturn = tag.getBoolean("mib_wait_for_return");
                disabledSlots.clear();
                if (tag.contains("mib_ae2_disabled_slots")) {
                    for (int slotIdx : tag.getIntArray("mib_ae2_disabled_slots")) {
                        if (slotIdx >= 0 && slotIdx < patternSlotCapacity) {
                            disabledSlots.add(slotIdx);
                        }
                    }
                }
                refundGrid = ReturnGridAnchor.load(tag.getCompound("mib_ae2_refund_grid"));
                if (tag.contains("mib_ae2_return_buffer")) {
                    returnBuffer.loadNbt(tag.getCompound("mib_ae2_return_buffer"), registries);
                }
                if (tag.contains("mib_ae2_stock_maintain")) {
                    stockMaintain.loadNbt(tag.getCompound("mib_ae2_stock_maintain"), registries);
                }
                if (tag.hasUUID("mib_ae2_return_identity")) {
                    returnIdentity = tag.getUUID("mib_ae2_return_identity");
                }
                if (tag.contains("mib_ae2_grid_node")) {
                    mainNode.loadFromNBT(tag.getCompound("mib_ae2_grid_node"));
                }
            }
        });
    }

    private java.util.UUID returnIdentity = java.util.UUID.randomUUID();

    @Override
    public java.util.UUID returnIdentity() {
        return returnIdentity;
    }

    public TechTier getHatchTier() {
        return hatchTier;
    }

    public AppEngInternalInventory getPatternInventory() {
        return patternInventory;
    }

    public PendingMEReturnBuffer getReturnBuffer() {
        return returnBuffer;
    }

    public StockMaintainController getStockMaintain() {
        return stockMaintain;
    }

    public IManagedGridNode getMainNode() {
        return mainNode;
    }

    @Nullable
    public BeyondMultiblockBlockEntity getBoundController() {
        return boundController;
    }

    public boolean isSlotDisabled(int slot) {
        return disabledSlots.contains(slot);
    }

    public boolean toggleSlotEnabled(int slot) {
        if (slot < 0 || slot >= patternSlotCapacity) {
            return false;
        }
        if (patternInventory.getStackInSlot(slot).isEmpty()) {
            disabledSlots.remove(slot);
            return false;
        }
        if (!disabledSlots.remove(slot)) {
            disabledSlots.add(slot);
        }
        refreshPatterns();
        setChanged();
        return true;
    }

    public boolean movePatternSlot(int from, int to) {
        if (from < 0 || from >= patternSlotCapacity || to < 0 || to >= patternSlotCapacity || from == to) {
            return false;
        }
        ItemStack a = patternInventory.getStackInSlot(from).copy();
        ItemStack b = patternInventory.getStackInSlot(to).copy();
        boolean disA = disabledSlots.remove(from);
        boolean disB = disabledSlots.remove(to);
        patternInventory.setItemDirect(from, b);
        patternInventory.setItemDirect(to, a);
        if (disA && !a.isEmpty()) {
            disabledSlots.add(to);
        }
        if (disB && !b.isEmpty()) {
            disabledSlots.add(from);
        }
        refreshPatterns();
        setChanged();
        return true;
    }

    public boolean upsertStockRuleFromSlot(int slot, long targetStock, long startThreshold, int maxBatchParallel) {
        if (slot < 0 || slot >= patternSlotCapacity || !(level instanceof ServerLevel serverLevel) || boundController == null) {
            return false;
        }
        ItemStack stack = patternInventory.getStackInSlot(slot);
        if (stack.isEmpty()) {
            return false;
        }
        IPatternDetails details = PatternDetailsHelper.decodePattern(stack, serverLevel);
        if (details == null || details.getPrimaryOutput() == null) {
            return false;
        }
        PatternRecipeResolver.Resolution res = resolveSlot(slot, details);
        if (res == null || !res.isValid() || res.recipeId() == null) {
            return false;
        }
        AEKey targetKey = details.getPrimaryOutput().what();
        long clampedTarget = Math.max(1L, Math.min(1_000_000_000L, targetStock));
        long clampedStart = Math.max(1L, Math.min(clampedTarget, startThreshold <= 0L ? Math.max(1L, clampedTarget * 3L / 4L) : startThreshold));
        int clampedBatch = Math.max(1, Math.min(64, maxBatchParallel));
        stockMaintain.setRule(new StockMaintainController.MaintainRule(
                targetKey, res.recipeId(), clampedTarget, clampedStart, clampedTarget, clampedBatch, 0L, true));
        setChanged();
        return true;
    }

    public boolean toggleStockRuleByIndex(int idx) {
        List<Map.Entry<AEKey, StockMaintainController.MaintainRule>> list = new ArrayList<>(stockMaintain.getRules().entrySet());
        if (idx < 0 || idx >= list.size()) {
            return false;
        }
        StockMaintainController.MaintainRule cur = list.get(idx).getValue();
        stockMaintain.setRule(new StockMaintainController.MaintainRule(
                cur.targetKey(), cur.recipeId(), cur.targetStock(), cur.startThreshold(), cur.stopThreshold(),
                cur.maxBatchParallel(), cur.energyCapEuPerTick(), !cur.enabled()));
        setChanged();
        return true;
    }

    public boolean removeStockRuleByIndex(int idx) {
        List<Map.Entry<AEKey, StockMaintainController.MaintainRule>> list = new ArrayList<>(stockMaintain.getRules().entrySet());
        if (idx < 0 || idx >= list.size()) {
            return false;
        }
        stockMaintain.removeRule(list.get(idx).getKey());
        setChanged();
        return true;
    }

    public void forceRefreshAndFlush() {
        refreshPatterns();
        if (mainNode.isActive() && mainNode.getGrid() != null && !returnBuffer.isEmpty()) {
            flushReturns(mainNode.getGrid());
        }
        setChanged();
    }

    @Nullable
    public PatternRecipeResolver.Resolution resolveSlot(int slot, IPatternDetails details) {
        if (!(level instanceof ServerLevel serverLevel) || boundController == null) {
            return null;
        }
        refreshIfRecipeRevisionChanged();
        PatternRecipeResolver.Resolution cached = slotResolutionCache.get(slot);
        if (cached != null) {
            return cached;
        }
        PatternRecipeResolver.Resolution res = PatternRecipeResolver.resolve(serverLevel, boundController.getSupportedRecipeTypes(), details);
        slotResolutionCache.put(slot, res);
        resolvedPatternMap.put(details, res);
        return res;
    }

    @Override
    public void openMenu(ServerPlayer player) {
        openView(player, false, 0);
    }

    void openView(ServerPlayer player, boolean management, int selectedSlot) {
        player.openMenu(
                new SimpleMenuProvider(
                        (syncId, inv, p) -> new MEPatternHatchMenu(syncId, inv, this, management, selectedSlot),
                        getDisplayName()),
                buf -> {
                    buf.writeBlockPos(worldPosition);
                    buf.writeVarInt(patternSlotCapacity);
                    buf.writeBoolean(management);
                    buf.writeVarInt(selectedSlot);
                });
    }

    public void ensureGridNodeCreated() {
        if (level != null && !level.isClientSide && !mainNode.isReady()) {
            mainNode.create(level, worldPosition);
            refreshPatterns();
        }
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        GridHelper.onFirstTick(this, MEPatternHatchBlockEntity::ensureGridNodeCreated);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        mainNode.destroy();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        mainNode.destroy();
    }

    @Override
    public HatchType getHatchType() {
        MIBHatchTypes.init();
        return MIBHatchTypes.ME_PATTERN_HATCH;
    }

    @Override
    public boolean upgradesToSteel() {
        return false;
    }

    @Override
    public MIInventory getInventory() {
        return MIInventory.EMPTY;
    }

    @Override
    public List<ItemStack> dropExtra() {
        List<ItemStack> drops = new ArrayList<>(super.dropExtra());
        for (ItemStack stack : patternInventory) {
            if (!stack.isEmpty()) {
                drops.add(stack.copy());
            }
        }
        patternInventory.clear();
        if (level instanceof ServerLevel serverLevel && !returnBuffer.isEmpty()) {
            com.mib.modern_industrialization_beyond.integration.PatternRefundSavedData.get(serverLevel)
                    .deposit(new com.mib.modern_industrialization_beyond.integration.PatternReturnAddress(
                            worldPosition, returnIdentity), returnBuffer.drainFluidsForEscrow());
        }
        drops.addAll(returnBuffer.drainItemsForDrop());
        return drops;
    }

    @Override
    protected void tickTransfer() {
        if (level == null || level.isClientSide) {
            return;
        }
        refreshIfRecipeRevisionChanged();
        if (level instanceof ServerLevel serverLevel && (serverLevel.getGameTime() & 31L) == 0L) {
            com.mib.modern_industrialization_beyond.integration.PatternRefundSavedData.get(serverLevel)
                    .refundIfAvailable(serverLevel,
                            new com.mib.modern_industrialization_beyond.integration.PatternReturnAddress(worldPosition, returnIdentity));
        }
        if (mainNode.isActive()) {
            IGrid grid = mainNode.getGrid();
            if (grid != null) {
                if (!returnBuffer.isEmpty() && flushReturns(grid)) {
                    setChanged();
                }
                if (permitsRefundNetwork(grid) && boundController != null && level instanceof ServerLevel serverLevel
                        && stockMaintain.getActiveRuleCount() > 0 && stockMaintain.shouldPollThisTick() && !isWaitingForReturn()) {
                    if (stockMaintain.pollAndSchedule(serverLevel, boundController, grid, actionSource, worldPosition) > 0) {
                        boundController.setChanged();
                        setChanged();
                    }
                }
            }
        }
    }

    private void onGridStateChanged() {
        if (mainNode.isActive()) {
            IGrid grid = mainNode.getGrid();
            if (grid != null && !returnBuffer.isEmpty()) {
                if (flushReturns(grid)) {
                    setChanged();
                }
                if (!returnBuffer.isEmpty()) {
                    mainNode.ifPresent((g, node) -> g.getTickManager().alertDevice(node));
                }
            }
            refreshPatterns();
        }
    }

    private void refreshIfRecipeRevisionChanged() {
        if (resolvedRecipeRevision != RecipeLookupCache.revision()) refreshPatterns();
    }

    public void refreshPatterns() {
        resolvedRecipeRevision = RecipeLookupCache.revision();
        availablePatterns.clear();
        resolvedPatternMap.clear();
        slotResolutionCache.clear();
        if (level == null || level.isClientSide) {
            return;
        }
        ServerLevel serverLevel = level instanceof ServerLevel sl ? sl : null;
        for (int i = 0; i < patternInventory.size(); i++) {
            ItemStack stack = patternInventory.getStackInSlot(i);
            if (stack.isEmpty()) {
                disabledSlots.remove(i);
                continue;
            }
            IPatternDetails details = PatternDetailsHelper.decodePattern(stack, level);
            if (details == null) {
                continue;
            }
            boolean disabled = disabledSlots.contains(i);
            if (serverLevel != null && boundController != null) {
                PatternRecipeResolver.Resolution resolution =
                        PatternRecipeResolver.resolve(serverLevel, boundController.getSupportedRecipeTypes(), details);
                resolvedPatternMap.put(details, resolution);
                slotResolutionCache.put(i, resolution);
                if (!disabled && resolution.isValid() && resolution.recipeHolder() != null) {
                    boolean runnable = !boundController.isShapeValid()
                            || (TierGateValidator.canMachineRunRecipe(
                                    boundController.getStructureCapabilities().machineTier(),
                                    boundController.getStructureCapabilities().singleRecipeMaxEu(),
                                    resolution.recipeHolder().value())
                                && resolution.recipeHolder().value().conditionsMatch(boundController.getConditionContext()));
                    if (runnable) {
                        availablePatterns.add(details);
                    }
                }
            } else if (!disabled) {
                availablePatterns.add(details);
            }
        }
        ICraftingProvider.requestUpdate(mainNode);
    }

    // ==================== IPatternBridge ====================

    @Override
    public boolean isNetworkOnline() {
        return mainNode.isActive() && permitsRefundNetwork(mainNode.getGrid());
    }

    @Override
    public int getInstalledPatternCount() {
        int count = 0;
        for (ItemStack stack : patternInventory) {
            if (!stack.isEmpty()) {
                count++;
            }
        }
        return count;
    }

    @Override
    public int getPatternSlotCapacity() {
        return patternSlotCapacity;
    }

    @Override
    public int getQueueBufferCapacity() {
        return queueBufferCapacity;
    }

    @Override
    public long getPendingReturnItemCount() {
        return returnBuffer.getPendingItemCount();
    }

    @Override
    public long getPendingReturnFluidMb() {
        return returnBuffer.getPendingFluidMb();
    }

    @Override
    public int getStockMaintainRuleCount() {
        return stockMaintain.getActiveRuleCount();
    }

    @Override
    public void bindController(@Nullable BeyondMultiblockBlockEntity controller) {
        if (this.boundController != controller) {
            this.boundController = controller;
            refreshPatterns();
        }
    }

    @Override
    public void enqueueReturnOutputs(PendingOutputBuffer completedOutputs) {
        returnBuffer.absorbFromOutputBuffer(completedOutputs);
        if (mainNode.isActive() && mainNode.getGrid() != null) {
            flushReturns(mainNode.getGrid());
        }
        mainNode.ifPresent((grid, node) -> grid.getTickManager().alertDevice(node));
        setChanged();
    }

    @Override
    public void refundUnconsumedInputs(IsolatedInputPool unconsumedInputs) {
        // Bind a remainder while the source is identifiable. Legacy, unbound returns retain their saved semantics.
        if (refundGrid == null && mainNode.isActive() && !unconsumedInputs.isEmpty()) {
            refundGrid = ReturnGridAnchor.capture(mainNode.getGrid(), this);
        }
        returnBuffer.absorbUnconsumedInputs(unconsumedInputs);
        if (mainNode.isActive() && mainNode.getGrid() != null) {
            flushReturns(mainNode.getGrid());
        }
        mainNode.ifPresent((grid, node) -> grid.getTickManager().alertDevice(node));
        setChanged();
    }

    private boolean permitsRefundNetwork(@Nullable IGrid grid) {
        return refundGrid == null || (level instanceof ServerLevel server && refundGrid.matches(server, grid));
    }

    private boolean flushReturns(@Nullable IGrid grid) {
        if (!permitsRefundNetwork(grid)) return false;
        boolean progressed = returnBuffer.flushToGrid(grid, actionSource);
        if (returnBuffer.isEmpty()) refundGrid = null;
        return progressed;
    }

    @Override
    public List<PatternSummary> collectPatternSummaries() {
        List<PatternSummary> summaries = new ArrayList<>();
        if (level == null) {
            return summaries;
        }
        ServerLevel serverLevel = level instanceof ServerLevel sl ? sl : null;
        for (int i = 0; i < patternInventory.size(); i++) {
            ItemStack stack = patternInventory.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            IPatternDetails details = PatternDetailsHelper.decodePattern(stack, level);
            if (details == null) {
                summaries.add(new PatternSummary(i, "INVALID_PATTERN", "", 0, 0));
                continue;
            }
            if (serverLevel == null || boundController == null) {
                summaries.add(new PatternSummary(i, "UNBOUND", "", 0, 0));
                continue;
            }
            boolean disabled = disabledSlots.contains(i);
            PatternRecipeResolver.Resolution res = resolveSlot(i, details);
            if (res == null) {
                summaries.add(new PatternSummary(i, "UNBOUND", "", 0, 0));
                continue;
            }
            int eff = res.isValid()
                    ? boundController.getMemoryDatabase().getRawEfficiencyTicks(res.recipeId(), res.fingerprint())
                    : 0;
            summaries.add(new PatternSummary(
                    i,
                    disabled ? "DISABLED" : res.status().name(),
                    res.recipeId() != null ? res.recipeId().toString() : "",
                    res.patternMultiplier(),
                    eff));
        }
        return summaries;
    }

    // ==================== AE2 ICraftingProvider ====================

    @Override public int getPatternPriority() { return patternPriority; }
    @Override public boolean isVisibleInTerminal() { return terminalVisible; }
    public boolean waitsForReturn() { return waitForReturn; }

    public void setPatternPriority(int priority) {
        if (patternPriority == priority) return;
        patternPriority = priority;
        ICraftingProvider.requestUpdate(mainNode);
        setChanged();
    }

    public void setTerminalVisible(boolean visible) {
        terminalVisible = visible;
        setChanged();
    }

    public void setWaitForReturn(boolean enabled) {
        waitForReturn = enabled;
        setChanged();
    }

    boolean isWaitingForReturn() {
        if (!waitForReturn) return false;
        if (!returnBuffer.isEmpty()) return true;
        if (boundController == null) return false;
        var origin = new PatternReturnAddress(worldPosition, returnIdentity);
        var scheduler = boundController.getThreadScheduler();
        for (var queue : scheduler.getQueuedRecipes()) {
            if (queue.getPendingOperations() > 0 && origin.equals(queue.getReturnAddress())) return true;
        }
        for (var slot : scheduler.getSlots()) {
            var batch = slot.getActiveBatch();
            if (batch != null && origin.equals(batch.getReturnAddress())) return true;
        }
        return false;
    }

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        return List.copyOf(availablePatterns);
    }

    @Override
    public boolean isBusy() {
        if (boundController == null || !boundController.isShapeValid() || !permitsRefundNetwork(mainNode.getGrid())) {
            return true;
        }
        return isWaitingForReturn() || boundController.getThreadScheduler().getTotalQueuedOperations() >= computeTotalQueueCapacity();
    }

    int computeTotalQueueCapacity() {
        if (boundController == null) {
            return queueBufferCapacity;
        }
        long sum = 0L;
        for (IPatternBridge bridge : boundController.getPatternBridges()) {
            sum += bridge.getQueueBufferCapacity();
        }
        int parallel = boundController.getUserConfig().effectiveParallelLimit(boundController.getStructureCapabilities());
        return (int) Math.min(Integer.MAX_VALUE, Math.max(queueBufferCapacity, sum) * Math.max(1, parallel));
    }

    int bulkPatternLimit(IPatternDetails details) {
        if (boundController == null || !(level instanceof ServerLevel serverLevel) || isBusy()) return 0;
        refreshIfRecipeRevisionChanged();
        var resolution = resolvePushedPattern(serverLevel, details);
        if (!resolution.isValid()) return 0;
        return availableBulkOperations() / resolution.patternMultiplier();
    }

    int availableBulkOperations() {
        if (boundController == null || isBusy()) return 0;
        long free = computeTotalQueueCapacity() - boundController.getThreadScheduler().getTotalQueuedOperations();
        int parallel = boundController.getUserConfig().effectiveParallelLimit(boundController.getStructureCapabilities());
        long max = Math.min(free, (long) queueBufferCapacity * Math.max(1, parallel));
        return (int) max;
    }

    private PatternRecipeResolver.Resolution resolvePushedPattern(ServerLevel server, IPatternDetails pattern) {
        return resolvedPatternMap.computeIfAbsent(pattern,
                d -> PatternRecipeResolver.resolve(server, boundController.getSupportedRecipeTypes(), d));
    }

    boolean dispatchCpuBatch(KeyCounter[] inputs, int copies, BooleanSupplier dispatch) {
        // Keep the ordinary AE2 provider call available to other integrations. Only this exact
        // input array has been reserved for multiple copies by the calling CPU.
        var previous = incomingBatch;
        incomingBatch = new IncomingBatch(inputs, copies);
        try {
            return dispatch.getAsBoolean();
        } finally {
            incomingBatch = previous;
        }
    }

    @Override
    public boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] inputHolder) {
        int copies = incomingBatch != null && incomingBatch.inputs() == inputHolder ? incomingBatch.copies() : 1;
        return pushPatterns(patternDetails, inputHolder, copies);
    }

    boolean pushPatterns(IPatternDetails patternDetails, KeyCounter[] inputHolder, int copies) {
        if (copies < 1) return false;
        if (boundController == null || !boundController.isShapeValid() || !(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (isBusy()) {
            return false;
        }
        if (isPatternExplicitlyDisabled(patternDetails)) {
            return false;
        }
        refreshIfRecipeRevisionChanged();
        PatternRecipeResolver.Resolution resolution = resolvePushedPattern(serverLevel, patternDetails);
        if (!resolution.isValid() || resolution.recipeHolder() == null) {
            return false;
        }
        var caps = boundController.getStructureCapabilities();
        if (!TierGateValidator.canMachineRunRecipe(caps.machineTier(), caps.singleRecipeMaxEu(), resolution.recipeHolder().value())) {
            return false;
        }
        if (!resolution.recipeHolder().value().conditionsMatch(boundController.getConditionContext())) {
            return false;
        }

        // Convert AE2 KeyCounter[] inputs into isolated pool (ownership transfers atomically to MIB)
        IsolatedInputPool deposited = new IsolatedInputPool();
        for (KeyCounter counter : inputHolder) {
            if (counter == null) {
                continue;
            }
            for (var entry : counter) {
                AEKey key = entry.getKey();
                long amount = entry.getLongValue();
                if (amount <= 0L) {
                    continue;
                }
                if (key instanceof AEItemKey itemKey) {
                    deposited.depositItem(ItemVariant.of(itemKey.toStack(1)), amount);
                } else if (key instanceof AEFluidKey fluidKey) {
                    deposited.depositFluid(FluidVariant.of(fluidKey.toStack(1)), amount);
                } else {
                    return false;
                }
            }
        }

        if (copies > 1 && copies > bulkPatternLimit(patternDetails)) return false;
        int ops = Math.multiplyExact(resolution.patternMultiplier(), copies);
        var snapshot = RecipeLookupCache.getBatchSnapshot(serverLevel, resolution.recipeHolder());
        if (snapshot == null || !deposited.simulateConsume(snapshot.recipe(), ops)) {
            return false;
        }

        // Keep accepted semantics even if a later reload changes or removes the recipe.
        ThreadScheduler scheduler = boundController.getThreadScheduler();
        scheduler.enqueueTask(resolution.recipeId(), ops, deposited,
                new PatternReturnAddress(worldPosition, returnIdentity), snapshot);
        boundController.setChanged();
        setChanged();
        return true;
    }

    // ==================== AE2 PatternContainer ====================

    @Override
    @Nullable
    public IGrid getGrid() {
        return mainNode.getGrid();
    }

    @Override
    public InternalInventory getTerminalPatternInventory() {
        return patternInventory;
    }

    @Override
    public PatternContainerGroup getTerminalGroup() {
        if (boundController != null) {
            AEItemKey icon = AEItemKey.of(boundController.getBlockState().getBlock().asItem());
            Component name = boundController.getDisplayName();
            return new PatternContainerGroup(icon, name, List.of());
        }
        AEItemKey icon = AEItemKey.of(getBlockState().getBlock().asItem());
        return new PatternContainerGroup(icon, getDisplayName(), List.of());
    }

    // ==================== AE2 IGridTickable & Host ====================

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(4, 40, returnBuffer.isEmpty());
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        if (!returnBuffer.isEmpty()) {
            boolean progressed = flushReturns(node.getGrid());
            if (progressed) {
                setChanged();
            }
            return returnBuffer.isEmpty() ? TickRateModulation.SLEEP
                    : progressed ? TickRateModulation.URGENT : TickRateModulation.SLOWER;
        }
        return TickRateModulation.SLEEP;
    }

    @Override
    public @Nullable IGridNode getGridNode(Direction dir) {
        return mainNode.getNode();
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return AECableType.SMART;
    }

    @Override
    public @Nullable IGridNode getActionableNode() {
        return mainNode.getNode();
    }

    @Override
    public void saveChangedInventory(AppEngInternalInventory inv) {
        setChanged();
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inv, int slot) {
        refreshPatterns();
        setChanged();
    }

    private boolean isPatternExplicitlyDisabled(IPatternDetails details) {
        if (disabledSlots.isEmpty() || level == null) {
            return false;
        }
        boolean foundDisabled = false;
        for (int i = 0; i < patternInventory.size(); i++) {
            ItemStack st = patternInventory.getStackInSlot(i);
            if (st.isEmpty()) continue;
            IPatternDetails slotDetails = PatternDetailsHelper.decodePattern(st, level);
            if (details.equals(slotDetails)) {
                if (!disabledSlots.contains(i)) {
                    return false;
                }
                foundDisabled = true;
            }
        }
        return foundDisabled;
    }

    @Override
    public boolean isClientSide() {
        return level == null || level.isClientSide;
    }
}
