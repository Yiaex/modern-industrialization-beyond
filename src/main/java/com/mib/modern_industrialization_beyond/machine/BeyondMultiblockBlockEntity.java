package com.mib.modern_industrialization_beyond.machine;

import aztech.modern_industrialization.api.machine.holder.EnergyListComponentHolder;
import aztech.modern_industrialization.api.machine.holder.MultiblockInventoryComponentHolder;
import aztech.modern_industrialization.inventory.MIInventory;
import aztech.modern_industrialization.machines.BEP;
import aztech.modern_industrialization.machines.MachineBlockEntity;
import aztech.modern_industrialization.machines.MachineComponent;
import aztech.modern_industrialization.machines.components.EnergyComponent;
import aztech.modern_industrialization.machines.components.UpgradeComponent;
import aztech.modern_industrialization.machines.guicomponents.SlotPanel;
import aztech.modern_industrialization.machines.components.IsActiveComponent;
import aztech.modern_industrialization.machines.components.MultiblockInventoryComponent;
import aztech.modern_industrialization.machines.components.OrientationComponent;
import aztech.modern_industrialization.machines.components.RedstoneControlComponent;
import aztech.modern_industrialization.machines.gui.MachineGuiParameters;
import aztech.modern_industrialization.machines.models.MachineCasing;
import aztech.modern_industrialization.machines.models.MachineModelClientData;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.MultiblockMachineBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.ShapeMatcher;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import aztech.modern_industrialization.machines.recipe.condition.MachineProcessCondition;
import aztech.modern_industrialization.util.Tickable;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.memory.EfficiencyCalculator;
import com.mib.modern_industrialization_beyond.memory.MemorySnapshotData;
import com.mib.modern_industrialization_beyond.memory.ProcessMemoryChipItem;
import com.mib.modern_industrialization_beyond.memory.RecipeMemoryDatabase;
import com.mib.modern_industrialization_beyond.multiblock.ModularShapeMatcher;
import com.mib.modern_industrialization_beyond.multiblock.StructureCapabilities;
import com.mib.modern_industrialization_beyond.processing.BeyondProcessingEngine;
import com.mib.modern_industrialization_beyond.processing.ProcessingBatch;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.progression.TieredMachineHolder;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

/**
 * Base controller BlockEntity for all Modern Industrialization: Beyond large modular multiblocks.
 *
 * Extends MI's {@link MultiblockMachineBlockEntity} directly (zero Mixin):
 * - Reuses MI's chunk-event-driven ShapeMatcher, wrench orientation, hatch inventories, and REI shape preview.
 * - Replaces CrafterComponent with full 64-bit long {@link BeyondProcessingEngine} + {@link RecipeMemoryDatabase}.
 * - Uses MI's machine menu for the controller and a separate menu for detailed MIB management.
 */
public abstract class BeyondMultiblockBlockEntity extends MultiblockMachineBlockEntity
        implements Tickable, TieredMachineHolder, MultiblockInventoryComponentHolder, EnergyListComponentHolder {

    protected final MultiblockInventoryComponent inventory = new MultiblockInventoryComponent();
    protected final List<EnergyComponent> energyInputs = new ArrayList<>();
    protected final List<com.mib.modern_industrialization_beyond.integration.IPatternBridge> patternBridges = new ArrayList<>();
    private final UpgradeComponent overclockUpgrades = new UpgradeComponent();
    protected final IsActiveComponent isActive = new IsActiveComponent();
    protected final RedstoneControlComponent redstoneControl = new RedstoneControlComponent();
    protected final com.mib.modern_industrialization_beyond.visual.VisualFrameComponent visualFrame;

    protected final RecipeMemoryDatabase memoryDatabase = new RecipeMemoryDatabase();
    protected final MachineUserConfig userConfig = new MachineUserConfig();
    protected final LubricantConsumerComponent lubricantConsumer = new LubricantConsumerComponent();
    protected final BeyondProcessingEngine processingEngine = new BeyondProcessingEngine();
    private long lastProcessingGameTime = Long.MIN_VALUE;
    private long worldTickPower;
    private long worldTickCompleted;

    private StructureCapabilities structureCapabilities = StructureCapabilities.INVALID;
    private long structureRevision = 0L;
    private int savedStructureVersion = 2;
    @Nullable
    private String matchedVariantId = null;
    @Nullable
    private ResourceLocation resolvedCasingKey = null;
    @Nullable
    private BlockPos syncedStructureMinPos = null;
    @Nullable
    private BlockPos syncedStructureMaxPos = null;
    @Nullable
    private ModularShapeMatcher activeModularMatcher = null;
    private final java.util.Set<BlockPos> linkedHatchPositions = new java.util.HashSet<>();

    private final MachineProcessCondition.Context conditionContext = () -> BeyondMultiblockBlockEntity.this;

    protected BeyondMultiblockBlockEntity(BEP bep, ResourceLocation blockId) {
        super(
                bep,
                new MachineGuiParameters.Builder(blockId, false).backgroundHeight(200).build(),
                new OrientationComponent.Params(false, false, false));

        this.visualFrame = new com.mib.modern_industrialization_beyond.visual.VisualFrameComponent(
                this::onVisualFrameChanged,
                this::notifyClientVisualRemesh);
        registerComponents(isActive, redstoneControl, overclockUpgrades, visualFrame, new VisualStructureSyncComponent(), new BeyondPersistenceComponent());
        registerGuiComponent(new SlotPanel(this).withRedstoneControl(redstoneControl).withUpgrades(overclockUpgrades),
                new ControllerPanel(this));
    }

    public abstract MachineRecipeType getRecipeType();

    /**
     * All recipe types this multiblock controller can process (primary + any secondary beneficiation modes).
     */
    public List<MachineRecipeType> getSupportedRecipeTypes() {
        return List.of(getRecipeType());
    }

    public abstract TechTier getMinMachineTier();

    @Nullable
    public abstract BlockPos getParallelCoreTemplatePos();

    @Nullable
    public abstract BlockPos getProcessorTemplatePos();

    @Nullable
    public com.mib.modern_industrialization_beyond.multiblock.SpecialModuleSpec getSpecialModuleSpec() {
        return null;
    }

    public RecipeMemoryDatabase getMemoryDatabase() {
        return memoryDatabase;
    }

    public MachineUserConfig getUserConfig() {
        return userConfig;
    }

    public long getOverclockBonusEu() {
        return overclockUpgrades.getAddMaxEUPerTick();
    }

    public LubricantConsumerComponent getLubricantConsumer() {
        return lubricantConsumer;
    }

    public BeyondProcessingEngine getProcessingEngine() {
        return processingEngine;
    }

    public long getWorldTickPower() {
        return worldTickPower;
    }

    public long getWorldTickCompleted() {
        return worldTickCompleted;
    }

    public com.mib.modern_industrialization_beyond.scheduler.ThreadScheduler getThreadScheduler() {
        return processingEngine.getThreadScheduler();
    }

    public StructureCapabilities getStructureCapabilities() {
        return structureCapabilities;
    }

    public long getStructureRevision() {
        return structureRevision;
    }

    public int getSavedStructureVersion() {
        return savedStructureVersion;
    }

    @Nullable
    public String getMatchedVariantId() {
        return matchedVariantId;
    }

    @Nullable
    public UnifiedMultiblockDefinition getMultiblockDefinition() {
        return UnifiedStructureRegistry.get(guiParams.blockId);
    }

    public boolean isMachineActive() {
        return isActive.isActive;
    }

    @Override
    public TechTier getMachineTier() {
        return structureCapabilities.valid() ? structureCapabilities.machineTier() : getMinMachineTier();
    }

    @Override
    public MultiblockInventoryComponent getMultiblockInventoryComponent() {
        return inventory;
    }

    @Override
    public List<EnergyComponent> getEnergyComponents() {
        return Collections.unmodifiableList(energyInputs);
    }

    public List<com.mib.modern_industrialization_beyond.integration.IPatternBridge> getPatternBridges() {
        return Collections.unmodifiableList(patternBridges);
    }

    public MachineProcessCondition.Context getConditionContext() {
        return conditionContext;
    }

    public void relinkNow() {
        unlink();
        link();
        sync(true);
        setChanged();
    }

    public boolean cancelQueuedRecipe(ResourceLocation recipeId) {
        if (!(level instanceof ServerLevel serverLevel)) return false;
        var cancelled = processingEngine.getThreadScheduler().cancelQueuedRecipe(recipeId);
        refundCancelledQueues(serverLevel, cancelled);
        return !cancelled.isEmpty();
    }

    public int refundLegacyPatternQueues() {
        if (!(level instanceof ServerLevel serverLevel)) return 0;
        var cancelled = processingEngine.getThreadScheduler().cancelLegacyPatternQueues();
        refundCancelledQueues(serverLevel, cancelled);
        return cancelled.size();
    }

    private void refundCancelledQueues(ServerLevel serverLevel,
            List<com.mib.modern_industrialization_beyond.scheduler.RecipeTaskQueue> cancelled) {
        if (cancelled.isEmpty()) return;
        for (var queue : cancelled) {
            var materials = queue.getIsolatedInputs();
            if (materials.isEmpty()) continue;
            var address = queue.getReturnAddress();
            if (address != null) {
                var refunds = com.mib.modern_industrialization_beyond.integration.PatternRefundSavedData.get(serverLevel);
                refunds.deposit(address, materials);
                refunds.refundIfAvailable(serverLevel, address);
            } else {
                for (ItemStack drop : materials.drainItemsForDrop()) {
                    net.minecraft.world.Containers.dropItemStack(
                            level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, drop);
                }
                // Internal legacy calls with no origin cannot be assigned to any ME network.
                var recovery = new com.mib.modern_industrialization_beyond.integration.PatternReturnAddress(worldPosition, null);
                com.mib.modern_industrialization_beyond.integration.PatternRefundSavedData.get(serverLevel).deposit(recovery, materials);
            }
        }
        setChanged();
    }

    @Override
    public final MIInventory getInventory() {
        return MIInventory.EMPTY;
    }

    public com.mib.modern_industrialization_beyond.visual.VisualFrameComponent getVisualFrame() {
        return visualFrame;
    }

    public MachineCasing getResolvedMachineCasing() {
        if (visualFrame.hasCustomFrame()) {
            return com.mib.modern_industrialization_beyond.visual.MIBVisualFrames.casingOf(visualFrame.getFrameProfile());
        }
        if (resolvedCasingKey != null) {
            MachineCasing resolved = aztech.modern_industrialization.machines.models.MachineCasings.registeredCasings.get(resolvedCasingKey);
            if (resolved != null) {
                return resolved;
            }
        }
        return com.mib.modern_industrialization_beyond.visual.MIBIndustrialCasings.casingOf(getMachineTier());
    }

    @Override
    public MachineModelClientData getMachineModelData() {
        return new MachineModelClientData(getResolvedMachineCasing(), orientation.facingDirection).active(isActive.isActive);
    }

    private void onVisualFrameChanged() {
        if (activeModularMatcher != null
                && activeModularMatcher.isMatchSuccessful()
                && structureCapabilities.valid()) {
            MachineCasing targetCasing = activeModularMatcher.resolveStructureCasing(visualFrame.getFrameProfile());
            resolvedCasingKey = targetCasing.key;
            activeModularMatcher.applyCasingToMatchedHatches(targetCasing);
        } else {
            resolvedCasingKey = visualFrame.hasCustomFrame()
                    ? com.mib.modern_industrialization_beyond.visual.MIBVisualFrames.casingOf(visualFrame.getFrameProfile()).key
                    : null;
        }
    }

    private void notifyClientVisualRemesh() {
        if (syncedStructureMinPos != null && syncedStructureMaxPos != null) {
            // Expand by +/-1 block so adjacent independent multiblocks immediately refresh shared boundary seams!
            com.mib.modern_industrialization_beyond.visual.VisualClientBridge.notifyRegionVisualChange(
                    level,
                    syncedStructureMinPos.offset(-1, -1, -1),
                    syncedStructureMaxPos.offset(1, 1, 1));
        } else {
            com.mib.modern_industrialization_beyond.visual.VisualClientBridge.notifyNeighborVisualChange(level, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        if (level != null) {
            com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipTracker.unregisterController(level, worldPosition);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null) {
            com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipTracker.unregisterController(level, worldPosition);
        }
        super.onChunkUnloaded();
    }

    @Override
    public ShapeMatcher createShapeMatcher() {
        UnifiedMultiblockDefinition def = getMultiblockDefinition();
        ModularShapeMatcher matcher;
        if (def != null) {
            matcher = new ModularShapeMatcher(
                    level,
                    worldPosition,
                    orientation.facingDirection,
                    def,
                    shapeValid);
        } else {
            matcher = new ModularShapeMatcher(
                    level,
                    worldPosition,
                    orientation.facingDirection,
                    getActiveShape(),
                    shapeValid,
                    getMinMachineTier(),
                    getParallelCoreTemplatePos(),
                    getProcessorTemplatePos(),
                    getSpecialModuleSpec());
        }
        this.activeModularMatcher = matcher;
        return matcher;
    }

    @Override
    protected void onRematch(ShapeMatcher shapeMatcher) {
        if (shapeMatcher instanceof ModularShapeMatcher m) {
            this.activeModularMatcher = m;
        }
        structureRevision++;
        energyInputs.clear();
        for (var bridge : patternBridges) {
            bridge.bindController(null);
        }
        patternBridges.clear();
        java.util.Set<BlockPos> previouslyLinked = new java.util.HashSet<>(linkedHatchPositions);
        linkedHatchPositions.clear();

        if (shapeMatcher.isMatchSuccessful()
                && shapeMatcher instanceof ModularShapeMatcher modular
                && modular.getCapabilities().valid()) {
            structureCapabilities = modular.getCapabilities();
            savedStructureVersion = structureCapabilities.structureVersion();
            matchedVariantId = modular.getMatchedVariant() != null ? modular.getMatchedVariant().variantId() : null;
            inventory.rebuild(shapeMatcher);

            MachineCasing targetCasing = modular.resolveStructureCasing(visualFrame.getFrameProfile());
            resolvedCasingKey = targetCasing.key;
            syncedStructureMinPos = modular.getStructureMinPos();
            syncedStructureMaxPos = modular.getStructureMaxPos();
            modular.applyCasingToMatchedHatches(targetCasing);

            for (HatchBlockEntity hatch : shapeMatcher.getMatchedHatches()) {
                BlockPos hPos = hatch.getBlockPos().immutable();
                linkedHatchPositions.add(hPos);
                previouslyLinked.remove(hPos);
                hatch.appendEnergyInputs(energyInputs);
                if (hatch instanceof com.mib.modern_industrialization_beyond.integration.IPatternBridge bridge) {
                    bridge.bindController(this);
                    patternBridges.add(bridge);
                }
            }
            processingEngine.handleStructureRestored();
            sync(true);
        } else {
            matchedVariantId = null;
            resolvedCasingKey = visualFrame.hasCustomFrame()
                    ? com.mib.modern_industrialization_beyond.visual.MIBVisualFrames.casingOf(visualFrame.getFrameProfile()).key
                    : null;
            structureCapabilities = (shapeMatcher instanceof ModularShapeMatcher modular)
                    ? modular.getCapabilities()
                    : StructureCapabilities.INVALID;
            processingEngine.handleStructureBroken();
            sync(true);
        }

        // Immediately update spatial ownership index so adjacent independent multiblocks isolate cleanly
        if (level != null) {
            com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipTracker.trackAndSyncController(level, this);
        }

        // Immediately sync any hatches that were just unlinked so default appearance restores cleanly with zero loss
        if (level != null && !level.isClientSide) {
            for (BlockPos unlinkedPos : previouslyLinked) {
                if (level.isLoaded(unlinkedPos) && level.getBlockEntity(unlinkedPos) instanceof HatchBlockEntity oldHatch) {
                    oldHatch.sync(true);
                }
            }
        }
        setChanged();
    }

    @Override
    public void tick() {
        if (level == null || level.isClientSide) {
            return;
        }
        link();

        boolean active = false;
        if (level instanceof ServerLevel serverLevel) {
            boolean redstoneAllowed = redstoneControl.doAllowNormalOperation(this);
            active = processingEngine.tick(
                    serverLevel,
                    conditionContext,
                    getSupportedRecipeTypes(),
                    structureCapabilities,
                    structureRevision,
                    inventory,
                    energyInputs,
                    memoryDatabase,
                    userConfig,
                    lubricantConsumer,
                    redstoneAllowed,
                    getOverclockBonusEu(),
                    this::setChanged);
            if (lastProcessingGameTime != serverLevel.getGameTime()) {
                lastProcessingGameTime = serverLevel.getGameTime();
                worldTickPower = 0;
                worldTickCompleted = 0;
            }
            worldTickPower = SafeLongMath.addClamped(worldTickPower, processingEngine.getLastTickTotalPower());
            worldTickCompleted = SafeLongMath.addClamped(worldTickCompleted, processingEngine.getLastTickCompletedOperations());
        }

        isActive.updateActive(active, this);
    }

    public void openManagementMenu(ServerPlayer player) {
        player.openMenu(
                new SimpleMenuProvider(
                        (syncId, inv, p) -> new BeyondMachineMenu(syncId, inv, this),
                        getDisplayName()),
                buf -> buf.writeBlockPos(worldPosition));
    }

    @Override
    protected ItemInteractionResult useItemOn(Player player, InteractionHand hand, Direction face) {
        ItemStack held = player.getItemInHand(hand);

        if (held.isEmpty() && player.isShiftKeyDown() && !overclockUpgrades.getDrop().isEmpty()) {
            if (level != null && !level.isClientSide) {
                ItemStack removed = overclockUpgrades.getDrop();
                overclockUpgrades.setStackServer(this, ItemStack.EMPTY);
                player.setItemInHand(hand, removed);
            }
            return ItemInteractionResult.sidedSuccess(player.level().isClientSide);
        }
        var upgradeResult = overclockUpgrades.onUse(this, player, hand);
        if (upgradeResult.consumesAction()) {
            ItemStack installed = overclockUpgrades.getDrop();
            player.displayClientMessage(Component.translatable("message." + MIB.ID + ".overclock.installed",
                    installed.getHoverName(), installed.getCount(), overclockUpgrades.getAddMaxEUPerTick()), true);
            return upgradeResult;
        }

        // 1. One-way Process Memory Chip transfer
        if (held.getItem() instanceof ProcessMemoryChipItem) {
            return handleMemoryChipInteraction(player, held);
        }

        // 1.5. Replaceable Visual Frame appearance swap (zero structural disruption, updates all hatches!)
        ItemInteractionResult frameResult = visualFrame.onUse(this, player, hand);
        if (frameResult.consumesAction()) {
            return frameResult;
        }

        // 2. Manual Lubricant injection (25 mB = +1 efficiencyTick) matching MI LubricantHelper
        if (level instanceof ServerLevel serverLevel && structureCapabilities.valid()) {
            ItemInteractionResult lubResult = tryManualLubricant(serverLevel, player, hand);
            if (lubResult.consumesAction()) {
                setChanged();
                return lubResult;
            }
        }

        // 3. Redstone module / standard MI interactions
        ItemInteractionResult redstoneResult = redstoneControl.onUse(this, player, hand);
        if (redstoneResult.consumesAction()) {
            return redstoneResult;
        }

        return super.useItemOn(player, hand, face);
    }

    private ItemInteractionResult handleMemoryChipInteraction(Player player, ItemStack chipStack) {
        if (!ProcessMemoryChipItem.hasMemory(chipStack)) {
            if (memoryDatabase.isEmpty()) {
                player.displayClientMessage(Component.translatable("message." + MIB.ID + ".memory_chip.controller_empty"), true);
                return ItemInteractionResult.SUCCESS;
            }
            MemorySnapshotData extracted = memoryDatabase.extractAllToSnapshot();
            ProcessMemoryChipItem.setSnapshot(chipStack, extracted);
            setChanged();
            player.displayClientMessage(
                    Component.translatable("message." + MIB.ID + ".memory_chip.extracted", extracted.size()),
                    true);
            return ItemInteractionResult.SUCCESS;
        } else {
            MemorySnapshotData snapshot = ProcessMemoryChipItem.getSnapshot(chipStack);
            int merged = memoryDatabase.mergeSnapshot(snapshot);
            ProcessMemoryChipItem.clearSnapshot(chipStack);
            setChanged();
            player.displayClientMessage(
                    Component.translatable("message." + MIB.ID + ".memory_chip.imported", merged),
                    true);
            return ItemInteractionResult.SUCCESS;
        }
    }

    private ItemInteractionResult tryManualLubricant(ServerLevel serverLevel, Player player, InteractionHand hand) {
        ProcessingBatch batch = processingEngine.getActiveBatch();
        ResourceLocation targetRecipeId = batch != null ? batch.getRecipeId() : processingEngine.getLastActiveRecipeId();
        if (targetRecipeId == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        RecipeHolder<MachineRecipe> holder = RecipeLookupCache.getById(serverLevel, getSupportedRecipeTypes(), targetRecipeId);
        if (holder == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        MachineRecipe recipe = holder.value();
        long fp = RecipeLookupCache.getFingerprint(serverLevel, getSupportedRecipeTypes(), holder);
        int maxEff = EfficiencyCalculator.computeMaxEfficiencyTicks(
                recipe.eu,
                recipe.getTotalEu(),
                structureCapabilities.baseRecipeEu(),
                structureCapabilities.singleRecipeMaxEu());
        int currentEff = memoryDatabase.getEffectiveEfficiencyTicks(targetRecipeId, fp, maxEff);
        return lubricantConsumer.onManualUse(
                player,
                hand,
                targetRecipeId,
                fp,
                currentEff,
                maxEff,
                memoryDatabase,
                serverLevel.getGameTime());
    }

    @Override
    public void onPlaced(@Nullable LivingEntity placer, ItemStack itemStack) {
        super.onPlaced(placer, itemStack);
        if (level != null && !level.isClientSide && itemStack.has(MIBDataComponents.MEMORY_SNAPSHOT.get())) {
            MemorySnapshotData snapshot = itemStack.get(MIBDataComponents.MEMORY_SNAPSHOT.get());
            if (snapshot != null && !snapshot.isEmpty()) {
                memoryDatabase.mergeSnapshot(snapshot);
                setChanged();
            }
            // Strictly single-use consumption even if placed in creative mode
            itemStack.remove(MIBDataComponents.MEMORY_SNAPSHOT.get());
        }
    }

    @Override
    public List<ItemStack> dropExtra() {
        List<ItemStack> extra = new ArrayList<>(super.dropExtra());
        extra.addAll(processingEngine.getThreadScheduler().drainAllItemsForDrop());
        return extra;
    }

    private final class VisualStructureSyncComponent implements MachineComponent {
        private static final String TAG_CASING = "mib_resolved_casing";
        private static final String TAG_BBOX = "mib_visual_bbox";
        private static final String TAG_VARIANT = "mib_matched_variant";

        @Override
        public void writeNbt(CompoundTag tag, HolderLookup.Provider registries) {
            if (resolvedCasingKey != null) {
                tag.putString(TAG_CASING, resolvedCasingKey.toString());
            }
            if (matchedVariantId != null) {
                tag.putString(TAG_VARIANT, matchedVariantId);
            }
        }

        @Override
        public void readNbt(CompoundTag tag, HolderLookup.Provider registries, boolean isUpgradingMachine) {
            resolvedCasingKey = tag.contains(TAG_CASING) ? ResourceLocation.tryParse(tag.getString(TAG_CASING)) : null;
            matchedVariantId = tag.contains(TAG_VARIANT) ? tag.getString(TAG_VARIANT) : null;
        }

        @Override
        public void writeClientNbt(CompoundTag tag, HolderLookup.Provider registries) {
            if (resolvedCasingKey != null) {
                tag.putString(TAG_CASING, resolvedCasingKey.toString());
            }
            if (matchedVariantId != null) {
                tag.putString(TAG_VARIANT, matchedVariantId);
            }
            if (syncedStructureMinPos != null && syncedStructureMaxPos != null) {
                tag.putIntArray(TAG_BBOX, new int[] {
                        syncedStructureMinPos.getX(), syncedStructureMinPos.getY(), syncedStructureMinPos.getZ(),
                        syncedStructureMaxPos.getX(), syncedStructureMaxPos.getY(), syncedStructureMaxPos.getZ()
                });
            }
        }

        @Override
        public void readClientNbt(CompoundTag tag, HolderLookup.Provider registries) {
            ResourceLocation prev = resolvedCasingKey;
            String prevVar = matchedVariantId;
            resolvedCasingKey = tag.contains(TAG_CASING) ? ResourceLocation.tryParse(tag.getString(TAG_CASING)) : null;
            matchedVariantId = tag.contains(TAG_VARIANT) ? tag.getString(TAG_VARIANT) : null;
            if (tag.contains(TAG_BBOX)) {
                int[] bb = tag.getIntArray(TAG_BBOX);
                if (bb.length == 6) {
                    syncedStructureMinPos = new BlockPos(bb[0], bb[1], bb[2]);
                    syncedStructureMaxPos = new BlockPos(bb[3], bb[4], bb[5]);
                }
            }
            if (level != null && level.isClientSide) {
                com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipTracker.trackAndSyncController(level, BeyondMultiblockBlockEntity.this);
            }
            if (!java.util.Objects.equals(prev, resolvedCasingKey)
                    || !java.util.Objects.equals(prevVar, matchedVariantId)
                    || tag.getBoolean("remesh")) {
                notifyClientVisualRemesh();
            }
        }
    }

    private final class BeyondPersistenceComponent implements MachineComponent.ServerOnly {
        @Override
        public void writeNbt(CompoundTag tag, HolderLookup.Provider registries) {
            tag.put("mib_memory", memoryDatabase.saveNbt());
            tag.put("mib_config", userConfig.toNbt());
            tag.put("mib_engine", processingEngine.toNbt(registries));
            tag.putInt("mib_lub_acc", lubricantConsumer.getActiveTickAccumulator());
            tag.putInt("mib_structure_version", savedStructureVersion);
        }

        @Override
        public void readNbt(CompoundTag tag, HolderLookup.Provider registries, boolean isUpgradingMachine) {
            if (tag.contains("mib_memory")) {
                memoryDatabase.loadNbt(tag.getCompound("mib_memory"));
            }
            if (tag.contains("mib_config")) {
                userConfig.loadNbt(tag.getCompound("mib_config"));
            }
            if (tag.contains("mib_engine")) {
                processingEngine.loadNbt(tag.getCompound("mib_engine"), registries);
            }
            lubricantConsumer.setActiveTickAccumulator(tag.getInt("mib_lub_acc"));
            if (tag.contains("mib_structure_version")) {
                savedStructureVersion = tag.getInt("mib_structure_version");
            } else if (tag.contains("mib_memory") || tag.contains("mib_engine")) {
                // Pre-0.2.0 save without explicit version tag -> mark as legacy v1 for smooth migration
                savedStructureVersion = 1;
            }
        }
    }
}
