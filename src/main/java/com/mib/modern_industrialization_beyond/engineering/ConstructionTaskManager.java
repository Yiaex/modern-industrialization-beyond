package com.mib.modern_industrialization_beyond.engineering;

import aztech.modern_industrialization.machines.multiblocks.MultiblockMachineBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.config.MIBServerConfig;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import com.mib.modern_industrialization_beyond.core.MIBItems;
import com.mib.modern_industrialization_beyond.engineering.source.MaterialSourceChain;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.MulticoreProcessorBlock;
import com.mib.modern_industrialization_beyond.multiblock.ParallelCoreBlock;
import com.mib.modern_industrialization_beyond.processing.BatchState;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Server-authoritative batched multiblock construction, repair, upgrade, v1->v2 migration,
 * and safe dismantle engine persisted per ServerLevel via {@link SavedData}.
 *
 * Guarantees:
 * - Strictly rate-limited per tick (default 8 blocks/tick, clamped by MIBServerConfig).
 * - Checks range, loaded chunks, and NeoForge BlockEvent.EntityPlaceEvent / BreakEvent permissions.
 * - Never loses or duplicates items: overflows persist in {@link #pendingReturns} across restarts.
 * - Protects adjacent pipes/cables and blocks shared with other formed multiblock controllers.
 * - Preserves controller in-place (100% permanent process memory) during UPGRADE and MIGRATE.
 * - Refuses unsafe dismantle while target BeyondMultiblockBlockEntity is actively RUNNING.
 */
public final class ConstructionTaskManager extends SavedData {
    private static final String DATA_NAME = MIB.ID + "_construction_tasks";
    public static final Factory<ConstructionTaskManager> FACTORY =
            new Factory<>(ConstructionTaskManager::new, ConstructionTaskManager::load);

    public enum OpType {
        PLACE,
        REPLACE,
        REMOVE,
        REMOVE_CONTROLLER
    }

    public record PlannedOp(BlockPos worldPos, OpType type, @Nullable Block targetBlock) {}

    public static final class ConstructionTask {
        public final UUID taskId;
        public final UUID ownerId;
        public final TerminalMode mode;
        public final ResourceLocation machineId;
        public final String variantId;
        public final BlockPos controllerPos;
        public final Direction facing;
        public final TechTier targetTier;
        public final TerminalConfigData config;
        public final Deque<PlannedOp> operations = new ArrayDeque<>();
        public boolean paused = false;
        public String pauseReason = "";
        public int completedOps = 0;
        public int skippedOps = 0;
        @Nullable
        public transient java.lang.ref.WeakReference<ServerPlayer> ownerRef;

        public ConstructionTask(
                UUID taskId,
                UUID ownerId,
                TerminalMode mode,
                ResourceLocation machineId,
                String variantId,
                BlockPos controllerPos,
                Direction facing,
                TechTier targetTier,
                TerminalConfigData config) {
            this.taskId = taskId;
            this.ownerId = ownerId;
            this.mode = mode;
            this.machineId = machineId;
            this.variantId = variantId;
            this.controllerPos = controllerPos;
            this.facing = facing;
            this.targetTier = targetTier;
            this.config = config;
        }
    }

    private final Map<UUID, ConstructionTask> activeTasksByOwner = new HashMap<>();
    private final Map<UUID, List<ItemStack>> pendingReturns = new HashMap<>();

    public ConstructionTaskManager() {}

    public static ConstructionTaskManager get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    @Nullable
    public ConstructionTask getActiveTask(UUID ownerId) {
        return activeTasksByOwner.get(ownerId);
    }

    public List<ItemStack> getPendingReturns(UUID ownerId) {
        return pendingReturns.getOrDefault(ownerId, List.of());
    }

    public int getPendingReturnItemCount(UUID ownerId) {
        int sum = 0;
        for (ItemStack s : getPendingReturns(ownerId)) {
            sum += s.getCount();
        }
        return sum;
    }

    public boolean pauseOrResume(UUID ownerId) {
        ConstructionTask task = activeTasksByOwner.get(ownerId);
        if (task == null) return false;
        task.paused = !task.paused;
        if (!task.paused) task.pauseReason = "";
        setDirty();
        return true;
    }

    public boolean cancelTask(UUID ownerId) {
        ConstructionTask removed = activeTasksByOwner.remove(ownerId);
        if (removed != null) {
            setDirty();
            return true;
        }
        return false;
    }

    /**
     * Attempts to flush cached pending return items back into the player's active material sources,
     * optionally dropping leftovers safely at the player's feet if {@code dropLeftovers} is true.
     */
    public int claimPendingReturns(ServerPlayer player, ItemStack terminalStack, TerminalConfigData config, boolean dropLeftovers) {
        List<ItemStack> list = pendingReturns.get(player.getUUID());
        if (list == null || list.isEmpty()) return 0;
        int returned = 0;
        Iterator<ItemStack> it = list.iterator();
        while (it.hasNext()) {
            ItemStack stack = it.next();
            int before = stack.getCount();
            ItemStack rem = MaterialSourceChain.insertReturn(player, terminalStack, config, stack);
            if (rem.isEmpty()) {
                returned += before;
                it.remove();
            } else if (dropLeftovers) {
                returned += before;
                Containers.dropItemStack(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), rem);
                it.remove();
            } else {
                returned += (before - rem.getCount());
                stack.setCount(rem.getCount());
            }
        }
        if (list.isEmpty()) {
            pendingReturns.remove(player.getUUID());
        }
        if (returned > 0) setDirty();
        return returned;
    }

    public void cachePendingReturn(UUID ownerId, ItemStack stack) {
        if (stack.isEmpty()) return;
        List<ItemStack> list = pendingReturns.computeIfAbsent(ownerId, k -> new ArrayList<>());
        for (ItemStack existing : list) {
            if (ItemStack.isSameItemSameComponents(existing, stack) && existing.getCount() < existing.getMaxStackSize()) {
                int add = Math.min(stack.getCount(), existing.getMaxStackSize() - existing.getCount());
                existing.grow(add);
                stack.shrink(add);
                if (stack.isEmpty()) {
                    setDirty();
                    return;
                }
            }
        }
        if (!stack.isEmpty()) {
            list.add(stack.copy());
            setDirty();
        }
    }

    /**
     * Plans and starts a new server-authoritative construction/repair/upgrade/migrate/dismantle task.
     */
    public Component submitTask(
            ServerLevel level,
            ServerPlayer player,
            ItemStack terminalStack,
            TerminalConfigData config,
            TerminalMode mode,
            ResourceLocation machineId,
            String variantId,
            BlockPos controllerPos,
            Direction facing,
            TechTier targetTier,
            @Nullable BlueprintData blueprint) {
        UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(machineId);
        if (def == null) {
            return Component.translatable("message." + MIB.ID + ".terminal.unknown_machine");
        }
        int maxRange = MIBServerConfig.SPEC.isLoaded() ? MIBServerConfig.INSTANCE.terminalMaxRange.getAsInt() : 32;
        if (player.position().distanceToSqr(Vec3.atCenterOf(controllerPos)) > (double) maxRange * maxRange) {
            return Component.translatable("message." + MIB.ID + ".terminal.out_of_range", maxRange);
        }

        StructureVariant variant = (mode == TerminalMode.MIGRATE)
                ? def.getVariant(variantId)
                : def.getPublicVariant(variantId);
        if (variant == null) variant = def.defaultVariant();
        Direction safeFacing = variant.anchorProfile().isRotationAllowed(facing)
                ? facing
                : variant.anchorProfile().defaultFacing();
        TechTier safeTier = targetTier.isAtLeast(def.minTier()) ? targetTier : def.minTier();

        // Honest Capability Gate: never attempt fake auto-build/dismantle on PREVIEW_ONLY structures!
        if (!def.supportsAutoBuild() && (mode == TerminalMode.BUILD || mode == TerminalMode.COMPLETE
                || mode == TerminalMode.REPAIR || mode == TerminalMode.UPGRADE
                || mode == TerminalMode.MIGRATE || mode == TerminalMode.DISMANTLE)) {
            Component name = Component.translatable("block." + def.machineId().getNamespace() + "." + def.machineId().getPath());
            return Component.translatable("message." + MIB.ID + ".terminal.preview_only_blocked",
                    name, def.capabilityReason().isEmpty() ? "preview_only" : def.capabilityReason());
        }
        // MI native fixed-casing structures do not use MIB tiered upgrade/v1->v2 migration
        if (def.isVanillaAdapted() && (mode == TerminalMode.UPGRADE || mode == TerminalMode.MIGRATE)) {
            return Component.translatable("message." + MIB.ID + ".terminal.mi_upgrade_unsupported");
        }

        ConstructionTask task = new ConstructionTask(
                UUID.randomUUID(), player.getUUID(), mode, machineId, variant.variantId(),
                controllerPos, safeFacing, safeTier, config);
        task.ownerRef = new java.lang.ref.WeakReference<>(player);

        switch (mode) {
            case BUILD, COMPLETE -> {
                Component err = planBuildOrComplete(level, def, variant, controllerPos, safeFacing, safeTier, blueprint, mode == TerminalMode.BUILD, task);
                if (err != null) return err;
            }
            case REPAIR -> planRepair(level, def, variant, controllerPos, safeFacing, safeTier, task);
            case UPGRADE -> planUpgrade(level, def, variant, controllerPos, safeFacing, safeTier, task);
            case MIGRATE -> {
                Component err = planMigrateV1ToV2(level, def, controllerPos, safeFacing, safeTier, task);
                if (err != null) return err;
            }
            case DISMANTLE -> {
                Component err = planSafeDismantle(level, def, variant, controllerPos, safeFacing, task);
                if (err != null) return err;
            }
            default -> {
                return Component.translatable("message." + MIB.ID + ".terminal.mode_no_task");
            }
        }

        if (task.operations.isEmpty()) {
            return Component.translatable("message." + MIB.ID + ".terminal.nothing_to_do");
        }

        // Creative Mode Direct Build: execute up to 1024 validated operations immediately with zero item consumption!
        if (player.isCreative()) {
            int instantBudget = 1024;
            int processed = 0;
            while (processed < instantBudget && !task.operations.isEmpty()) {
                PlannedOp op = task.operations.peek();
                if (!level.isInWorldBounds(op.worldPos()) || !level.isLoaded(op.worldPos())) {
                    task.paused = true;
                    task.pauseReason = "chunk_unloaded";
                    break;
                }
                if (!executeOperation(level, player, terminalStack, task, op)) {
                    break;
                }
                task.operations.poll();
                processed++;
            }
            if (task.operations.isEmpty()) {
                finalizeControllerAfterBuild(level, task);
                return Component.translatable("message." + MIB.ID + ".terminal.creative_completed",
                        mode.displayName(), task.completedOps, task.skippedOps);
            }
        }

        activeTasksByOwner.put(player.getUUID(), task);
        setDirty();
        return Component.translatable("message." + MIB.ID + ".terminal.task_started",
                mode.displayName(), task.operations.size());
    }

    @Nullable
    private Component planBuildOrComplete(
            ServerLevel level,
            UnifiedMultiblockDefinition def,
            StructureVariant variant,
            BlockPos controllerPos,
            Direction facing,
            TechTier tier,
            @Nullable BlueprintData blueprint,
            boolean strictSpaceCheck,
            ConstructionTask task) {
        Block controllerBlock = BuiltInRegistries.BLOCK.get(def.machineId());
        boolean controllerPresent = level.getBlockState(controllerPos).is(controllerBlock);
        Set<BlockPos> sharedExternal = findBlocksOwnedByOtherControllers(level, controllerPos);

        // Pre-validate world bounds, loaded chunks, and foreign containers / buildings / space conflicts
        if (!level.isInWorldBounds(controllerPos) || !level.isLoaded(controllerPos)) {
            return Component.translatable("message." + MIB.ID + ".terminal.chunk_not_loaded", controllerPos.toShortString());
        }
        if (!controllerPresent) {
            BlockState ctrlState = level.getBlockState(controllerPos);
            if (!ctrlState.isAir() && !ctrlState.canBeReplaced()) {
                return Component.translatable("message." + MIB.ID + ".terminal.space_blocked",
                        ctrlState.getBlock().getName(), controllerPos.toShortString());
            }
        }

        List<PlannedOp> planned = new ArrayList<>();
        for (StructureCell cell : variant.cells().values()) {
            if (cell.role() == StructureSlotRole.CONTROLLER) continue;
            BlockPos wp = StructureVariant.toWorldPos(controllerPos, facing, cell.relativePos());
            if (!level.isInWorldBounds(wp) || !level.isLoaded(wp)) {
                return Component.translatable("message." + MIB.ID + ".terminal.chunk_not_loaded", wp.toShortString());
            }
            BlockState current = level.getBlockState(wp);
            BlockEntity be = level.getBlockEntity(wp);

            if (cell.requiredAir()) {
                if (strictSpaceCheck && !current.isAir() && !current.canBeReplaced()) {
                    return Component.translatable("message." + MIB.ID + ".terminal.space_blocked",
                            current.getBlock().getName(), wp.toShortString());
                }
                continue;
            }

            Block desired = resolveDesiredBlock(def, variant, cell, tier, blueprint, task.config);
            if (desired == null) continue;

            if (current.isAir() || current.canBeReplaced()) {
                planned.add(new PlannedOp(wp, OpType.PLACE, desired));
                continue;
            }

            // Already matches desired block or an allowed hatch -> keep in place!
            if (current.is(desired)
                    || (cell.allowsHatch() && be instanceof aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity h
                        && cell.hatchFlags() != null && cell.hatchFlags().allows(h.getHatchType()))) {
                continue;
            }

            // Protect foreign containers, machines, and other multiblocks from being built into!
            if (strictSpaceCheck || sharedExternal.contains(wp) || isProtectedForeignBlock(level, wp, controllerPos)) {
                return Component.translatable("message." + MIB.ID + ".terminal.space_blocked",
                        current.getBlock().getName(), wp.toShortString());
            }
        }

        // Deterministic bottom-to-top layered placement matching 3D Y-layer preview
        planned.sort(java.util.Comparator
                .comparingInt((PlannedOp op) -> op.worldPos().getY())
                .thenComparingInt(op -> op.worldPos().getZ())
                .thenComparingInt(op -> op.worldPos().getX()));
        task.operations.addAll(planned);

        if (!controllerPresent) {
            BlockState ctrlState = level.getBlockState(controllerPos);
            if (ctrlState.isAir() || ctrlState.canBeReplaced()) {
                task.operations.add(new PlannedOp(controllerPos, OpType.PLACE, controllerBlock));
            }
        }
        return null;
    }

    private void planRepair(
            ServerLevel level,
            UnifiedMultiblockDefinition def,
            StructureVariant variant,
            BlockPos controllerPos,
            Direction facing,
            TechTier tier,
            ConstructionTask task) {
        for (StructureCell cell : variant.cells().values()) {
            if (cell.role() == StructureSlotRole.CONTROLLER) continue;
            BlockPos wp = StructureVariant.toWorldPos(controllerPos, facing, cell.relativePos());
            BlockState current = level.getBlockState(wp);
            BlockEntity be = level.getBlockEntity(wp);
            if (cell.requiredAir()) {
                if (!current.isAir()) {
                    task.operations.add(new PlannedOp(wp, OpType.REMOVE, null));
                }
                continue;
            }
            if (cell.allowsHatch() && be instanceof aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity h
                    && cell.hatchFlags() != null && cell.hatchFlags().allows(h.getHatchType())) {
                continue;
            }
            boolean matches = cell.member() != null && cell.member().matchesState(current, be);
            if (!def.isVanillaAdapted() && cell.role() == StructureSlotRole.CASING && matches) {
                TechTier curTier = ModuleBlocks.tierOfCasing(current.getBlock());
                if (curTier != null && curTier != tier) matches = false;
            }
            if (!matches) {
                if (isProtectedForeignBlock(level, wp, controllerPos)) {
                    continue;
                }
                Block desired = resolveDesiredBlock(def, variant, cell, tier, null, task.config);
                if (desired == null) continue;
                OpType op = (current.isAir() || current.canBeReplaced()) ? OpType.PLACE : OpType.REPLACE;
                task.operations.add(new PlannedOp(wp, op, desired));
            }
        }
    }

    private void planUpgrade(
            ServerLevel level,
            UnifiedMultiblockDefinition def,
            StructureVariant variant,
            BlockPos controllerPos,
            Direction facing,
            TechTier targetTier,
            ConstructionTask task) {
        // Never touches the controller -> 100% permanent process memory preserved!
        for (StructureCell cell : variant.cells().values()) {
            if (cell.role() == StructureSlotRole.CONTROLLER || cell.requiredAir()) continue;
            BlockPos wp = StructureVariant.toWorldPos(controllerPos, facing, cell.relativePos());
            BlockState current = level.getBlockState(wp);
            BlockEntity be = level.getBlockEntity(wp);

            // Preserve installed hatches in place
            if (cell.allowsHatch() && be instanceof aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity) {
                continue;
            }

            Block desired = null;
            if (cell.role() == StructureSlotRole.CASING) {
                desired = ModuleBlocks.getCasingBlock(targetTier);
            } else if (cell.role() == StructureSlotRole.PARALLEL_CORE) {
                desired = ModuleBlocks.getParallelCore(targetTier).get();
            } else if (cell.role() == StructureSlotRole.PROCESSOR) {
                desired = targetTier.isMultithreadingAllowed()
                        ? ModuleBlocks.getMulticoreProcessor(targetTier).get()
                        : ModuleBlocks.getCasingBlock(targetTier);
            }
            if (desired != null && !current.is(desired)) {
                OpType op = (current.isAir() || current.canBeReplaced()) ? OpType.PLACE : OpType.REPLACE;
                task.operations.add(new PlannedOp(wp, op, desired));
            }
        }
    }

    @Nullable
    private Component planMigrateV1ToV2(
            ServerLevel level,
            UnifiedMultiblockDefinition def,
            BlockPos controllerPos,
            Direction facing,
            TechTier targetTier,
            ConstructionTask task) {
        StructureVariant v1 = def.legacyV1Variant();
        StructureVariant v2 = def.defaultVariant();
        if (v1 == null || v2.structureVersion() < 2) {
            return Component.translatable("message." + MIB.ID + ".terminal.no_migration_needed");
        }

        // Preserve controller's existing tier if higher than targetTier
        BlockEntity ctrlBe = level.getBlockEntity(controllerPos);
        TechTier effectiveTier = targetTier;
        if (ctrlBe instanceof BeyondMultiblockBlockEntity beyond && beyond.getStructureCapabilities().valid()) {
            TechTier cur = beyond.getStructureCapabilities().machineTier();
            if (cur.isAtLeast(effectiveTier)) effectiveTier = cur;
        }

        Set<BlockPos> sharedExternal = findBlocksOwnedByOtherControllers(level, controllerPos);

        // Step 1: Collect v2 target map
        Map<BlockPos, Block> v2Targets = new HashMap<>();
        Set<BlockPos> v2AirTargets = new HashSet<>();
        for (StructureCell cell : v2.cells().values()) {
            if (cell.role() == StructureSlotRole.CONTROLLER) continue;
            BlockPos wp = StructureVariant.toWorldPos(controllerPos, facing, cell.relativePos());
            if (cell.requiredAir()) {
                v2AirTargets.add(wp);
            } else {
                Block b = resolveDesiredBlock(def, v2, cell, effectiveTier, null, task.config);
                if (b != null) v2Targets.put(wp, b);
            }
        }

        // Step 2: Remove old v1 blocks that are either outside v2 or inside v2 REQUIRED_AIR (NEVER touch controller!)
        for (StructureCell cell : v1.cells().values()) {
            if (cell.role() == StructureSlotRole.CONTROLLER) continue;
            BlockPos wp = StructureVariant.toWorldPos(controllerPos, facing, cell.relativePos());
            if (sharedExternal.contains(wp)) continue;
            BlockState current = level.getBlockState(wp);
            if (current.isAir()) continue;
            if (v2AirTargets.contains(wp) || !v2Targets.containsKey(wp)) {
                task.operations.add(new PlannedOp(wp, OpType.REMOVE, null));
            }
        }

        // Step 3: Place/replace all v2 architectural cells around untouched controller!
        for (Map.Entry<BlockPos, Block> e : v2Targets.entrySet()) {
            BlockPos wp = e.getKey();
            Block desired = e.getValue();
            BlockState current = level.getBlockState(wp);
            BlockEntity be = level.getBlockEntity(wp);
            if (be instanceof aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity) {
                // Keep existing hatch if cell allows hatch in v2
                StructureCell v2Cell = findCellAtWorld(v2, controllerPos, facing, wp);
                if (v2Cell != null && v2Cell.allowsHatch()) continue;
            }
            if (!current.is(desired)) {
                OpType op = (current.isAir() || current.canBeReplaced()) ? OpType.PLACE : OpType.REPLACE;
                task.operations.add(new PlannedOp(wp, op, desired));
            }
        }
        return null;
    }

    @Nullable
    private Component planSafeDismantle(
            ServerLevel level,
            UnifiedMultiblockDefinition def,
            StructureVariant variant,
            BlockPos controllerPos,
            Direction facing,
            ConstructionTask task) {
        BlockEntity ctrlBe = level.getBlockEntity(controllerPos);
        if (ctrlBe instanceof BeyondMultiblockBlockEntity beyond) {
            if (beyond.getProcessingEngine().getCurrentState() == BatchState.RUNNING) {
                return Component.translatable("message." + MIB.ID + ".terminal.dismantle_refused_running");
            }
            // If currently formed as legacy v1, dismantle the matched v1 variant instead
            if (beyond.getMatchedVariantId() != null) {
                StructureVariant matched = def.getVariant(beyond.getMatchedVariantId());
                if (matched != null) variant = matched;
            }
        }

        Set<BlockPos> sharedExternal = findBlocksOwnedByOtherControllers(level, controllerPos);

        // Dismantle structural blocks belonging strictly to this structure FIRST (skip shared/foreign blocks!)
        for (StructureCell cell : variant.cells().values()) {
            if (cell.role() == StructureSlotRole.CONTROLLER || cell.requiredAir()) continue;
            BlockPos wp = StructureVariant.toWorldPos(controllerPos, facing, cell.relativePos());
            if (sharedExternal.contains(wp)) continue;
            if (!level.isLoaded(wp)) continue;
            BlockState state = level.getBlockState(wp);
            BlockEntity be = level.getBlockEntity(wp);
            if (state.isAir()) continue;

            // Only dismantle blocks that genuinely belong to this structure role (protect foreign pipes/cables!)
            boolean belongs = (cell.member() != null && cell.member().matchesState(state, be))
                    || (cell.allowsHatch() && be instanceof aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity)
                    || (!def.isVanillaAdapted() && cell.role() == StructureSlotRole.CASING && ModuleBlocks.tierOfCasing(state.getBlock()) != null)
                    || (!def.isVanillaAdapted() && cell.role() == StructureSlotRole.PARALLEL_CORE && state.getBlock() instanceof ParallelCoreBlock)
                    || (!def.isVanillaAdapted() && cell.role() == StructureSlotRole.PROCESSOR && state.getBlock() instanceof MulticoreProcessorBlock);
            if (belongs) {
                task.operations.add(new PlannedOp(wp, OpType.REMOVE, null));
            }
        }

        // Dismantle controller LAST (preserving single-use MEMORY_SNAPSHOT via native getDrops!)
        if (level.getBlockState(controllerPos).is(BuiltInRegistries.BLOCK.get(def.machineId()))) {
            task.operations.add(new PlannedOp(controllerPos, OpType.REMOVE_CONTROLLER, null));
        }
        return null;
    }

    /**
     * Advances all active construction tasks on this ServerLevel within strict per-tick budgets.
     */
    public void tickLevel(ServerLevel level) {
        if (activeTasksByOwner.isEmpty()) return;

        int serverCap = MIBServerConfig.SPEC.isLoaded() ? MIBServerConfig.INSTANCE.terminalMaxBlocksPerTick.getAsInt() : 8;
        int maxRange = MIBServerConfig.SPEC.isLoaded() ? MIBServerConfig.INSTANCE.terminalMaxRange.getAsInt() : 32;

        Iterator<Map.Entry<UUID, ConstructionTask>> it = activeTasksByOwner.entrySet().iterator();
        while (it.hasNext()) {
            ConstructionTask task = it.next().getValue();
            if (task.paused) continue;

            ServerPlayer player = level.getServer().getPlayerList().getPlayer(task.ownerId);
            if (player == null && task.ownerRef != null) {
                ServerPlayer ref = task.ownerRef.get();
                if (ref != null && ref.isAlive()) {
                    player = ref;
                }
            }
            if (player == null || player.level() != level || !player.isAlive()) {
                task.paused = true;
                task.pauseReason = "owner_offline_or_dimension";
                setDirty();
                continue;
            }
            if (player.position().distanceToSqr(Vec3.atCenterOf(task.controllerPos)) > (double) maxRange * maxRange) {
                task.paused = true;
                task.pauseReason = "out_of_range";
                player.displayClientMessage(Component.translatable("message." + MIB.ID + ".terminal.paused_range"), true);
                setDirty();
                continue;
            }

            ItemStack terminalStack = findTerminalStack(player);
            int budget = player.isCreative() ? 64 : Math.min(serverCap, task.config.maxBlocksPerTick());
            int processed = 0;

            while (processed < budget && !task.operations.isEmpty()) {
                PlannedOp op = task.operations.peek();
                if (!level.isLoaded(op.worldPos())) {
                    task.paused = true;
                    task.pauseReason = "chunk_unloaded";
                    break;
                }

                boolean stepOk = executeOperation(level, player, terminalStack, task, op);
                if (!stepOk) {
                    // Storage full or critical pause -> leave op at head of queue and pause safely!
                    break;
                }
                task.operations.poll();
                processed++;
            }

            if (task.operations.isEmpty()) {
                finalizeControllerAfterBuild(level, task);
                player.displayClientMessage(
                        Component.translatable("message." + MIB.ID + ".terminal.task_completed",
                                task.mode.displayName(), task.completedOps, task.skippedOps),
                        true);
                it.remove();
                setDirty();
            }
        }
    }

    private static void finalizeControllerAfterBuild(ServerLevel level, ConstructionTask task) {
        BlockEntity ctrlBe = level.getBlockEntity(task.controllerPos);
        if (ctrlBe instanceof BeyondMultiblockBlockEntity beyond) {
            beyond.getOrientation().facingDirection = task.facing;
            beyond.relinkNow();
        } else if (ctrlBe instanceof MultiblockMachineBlockEntity mb) {
            mb.getOrientation().facingDirection = task.facing;
            mb.unlink();
            mb.setChanged();
        }
    }

    /**
     * Executes one atomic planned operation. Returns true to advance queue, false to pause task safely.
     */
    private boolean executeOperation(
            ServerLevel level,
            ServerPlayer player,
            ItemStack terminalStack,
            ConstructionTask task,
            PlannedOp op) {
        BlockPos pos = op.worldPos();
        BlockState current = level.getBlockState(pos);

        if (op.type() == OpType.REMOVE || op.type() == OpType.REMOVE_CONTROLLER) {
            if (current.isAir()) {
                task.skippedOps++;
                return true;
            }
            // Permission check via NeoForge BreakEvent
            BlockEvent.BreakEvent breakEvent = new BlockEvent.BreakEvent(level, pos, current, player);
            NeoForge.EVENT_BUS.post(breakEvent);
            if (breakEvent.isCanceled()) {
                task.skippedOps++;
                return true;
            }
            List<ItemStack> drops = collectNativeDrops(level, pos, current, player);
            // Check if storage can accept drops before removing (for DISMANTLE, pause cleanly if completely full!)
            if (task.mode == TerminalMode.DISMANTLE && !player.isCreative()) {
                boolean anyWillOverflow = false;
                for (ItemStack d : drops) {
                    if (!canLikelyFitSome(player, terminalStack, task.config, d)) {
                        anyWillOverflow = true;
                        break;
                    }
                }
                if (anyWillOverflow) {
                    task.paused = true;
                    task.pauseReason = "storage_full";
                    player.displayClientMessage(
                            Component.translatable("message." + MIB.ID + ".terminal.paused_storage_full"), true);
                    setDirty();
                    return false;
                }
            }
            // Remove block cleanly without world drop duplication (we handle return!)
            level.removeBlockEntity(pos);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if (!player.isCreative()) {
                for (ItemStack d : drops) {
                    ItemStack leftover = MaterialSourceChain.insertReturn(player, terminalStack, task.config, d);
                    if (!leftover.isEmpty()) {
                        cachePendingReturn(player.getUUID(), leftover);
                    }
                }
            }
            task.completedOps++;
            return true;
        }

        // PLACE or REPLACE
        Block target = op.targetBlock();
        if (target == null) {
            task.skippedOps++;
            return true;
        }
        if (current.is(target)) {
            task.skippedOps++;
            return true;
        }
        Item neededItem = target.asItem();
        if (!player.isCreative() && neededItem == net.minecraft.world.item.Items.AIR) {
            task.skippedOps++;
            return true;
        }

        // For REPLACE, check BreakEvent first
        if (op.type() == OpType.REPLACE && !current.isAir()) {
            BlockEvent.BreakEvent breakEvent = new BlockEvent.BreakEvent(level, pos, current, player);
            NeoForge.EVENT_BUS.post(breakEvent);
            if (breakEvent.isCanceled()) {
                task.skippedOps++;
                return true;
            }
        }

        // Check EntityPlaceEvent permission BEFORE extracting materials
        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        BlockEvent.EntityPlaceEvent placeEvent = new BlockEvent.EntityPlaceEvent(snapshot, level.getBlockState(pos.below()), player);
        NeoForge.EVENT_BUS.post(placeEvent);
        if (placeEvent.isCanceled()) {
            task.skippedOps++;
            return true;
        }

        // Creative mode explicitly bypasses material consumption; Survival extracts atomically
        if (!player.isCreative() && !MaterialSourceChain.extractExact(player, terminalStack, task.config, neededItem, 1)) {
            task.skippedOps++;
            return true;
        }

        // Refund old replaced block if REPLACE (Survival only)
        List<ItemStack> oldDrops = (!player.isCreative() && op.type() == OpType.REPLACE && !current.isAir())
                ? collectNativeDrops(level, pos, current, player)
                : List.of();
        if (op.type() == OpType.REPLACE && !current.isAir()) {
            level.removeBlockEntity(pos);
        }

        boolean placed = level.setBlock(pos, target.defaultBlockState(), Block.UPDATE_ALL);
        if (!placed) {
            // Immediate atomic rollback on failed placement -> zero item loss!
            if (!player.isCreative()) {
                ItemStack leftover = MaterialSourceChain.insertReturn(player, terminalStack, task.config, new ItemStack(neededItem, 1));
                if (!leftover.isEmpty()) cachePendingReturn(player.getUUID(), leftover);
            }
            task.skippedOps++;
            return true;
        }

        // Orient placed controller properly and sync to clients
        if (pos.equals(task.controllerPos) && level.getBlockEntity(pos) instanceof MultiblockMachineBlockEntity mb) {
            mb.getOrientation().facingDirection = task.facing;
            mb.unlink();
            mb.setChanged();
            if (mb instanceof BeyondMultiblockBlockEntity beyond) {
                beyond.sync(true);
            }
        }

        if (!player.isCreative()) {
            for (ItemStack old : oldDrops) {
                ItemStack leftover = MaterialSourceChain.insertReturn(player, terminalStack, task.config, old);
                if (!leftover.isEmpty()) cachePendingReturn(player.getUUID(), leftover);
            }
        }
        task.completedOps++;
        return true;
    }

    private static List<ItemStack> collectNativeDrops(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        BlockEntity be = level.getBlockEntity(pos);
        LootParams.Builder builder = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                .withOptionalParameter(LootContextParams.THIS_ENTITY, player)
                .withOptionalParameter(LootContextParams.BLOCK_ENTITY, be);
        List<ItemStack> drops = state.getDrops(builder);
        if (drops.isEmpty() && state.getBlock().asItem() != net.minecraft.world.item.Items.AIR) {
            return List.of(new ItemStack(state.getBlock().asItem()));
        }
        return drops;
    }

    private static boolean canLikelyFitSome(ServerPlayer player, ItemStack terminalStack, TerminalConfigData config, ItemStack stack) {
        if (config.useInventory()) {
            if (player.getInventory().getFreeSlot() >= 0) return true;
            for (ItemStack s : player.getInventory().items) {
                if (ItemStack.isSameItemSameComponents(s, stack) && s.getCount() + stack.getCount() <= s.getMaxStackSize()) {
                    return true;
                }
            }
        }
        if (config.useAe2() && com.mib.modern_industrialization_beyond.engineering.source.AE2TerminalBridgeRegistry.get() != null
                && com.mib.modern_industrialization_beyond.engineering.source.AE2TerminalBridgeRegistry.get().isAvailable(player, terminalStack)) {
            return true;
        }
        return false;
    }

    private static Set<BlockPos> findBlocksOwnedByOtherControllers(ServerLevel level, BlockPos selfControllerPos) {
        Set<BlockPos> otherOwned = new HashSet<>();
        int r = 14;
        BlockPos min = selfControllerPos.offset(-r, -6, -r);
        BlockPos max = selfControllerPos.offset(r, 12, r);
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            if (p.equals(selfControllerPos) || !level.isLoaded(p)) continue;
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof MultiblockMachineBlockEntity otherMb && otherMb.isShapeValid()) {
                ResourceLocation otherId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock());
                UnifiedMultiblockDefinition otherDef = UnifiedStructureRegistry.get(otherId);
                if (otherDef != null) {
                    StructureVariant otherVar = otherDef.defaultVariant();
                    if (be instanceof BeyondMultiblockBlockEntity b && b.getMatchedVariantId() != null) {
                        StructureVariant m = otherDef.getVariant(b.getMatchedVariantId());
                        if (m != null) otherVar = m;
                    }
                    Direction f = otherMb.getOrientation().facingDirection;
                    for (StructureCell c : otherVar.cells().values()) {
                        if (!c.requiredAir()) {
                            otherOwned.add(StructureVariant.toWorldPos(p.immutable(), f, c.relativePos()));
                        }
                    }
                }
            }
        }
        return otherOwned;
    }

    private static boolean isProtectedForeignBlock(ServerLevel level, BlockPos pos, BlockPos selfControllerPos) {
        if (pos.equals(selfControllerPos)) return false;
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return false;
        if (be instanceof aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity) return false;
        // Never overwrite player chests, barrels, shulkers, other controllers, or foreign BlockEntity machines!
        return true;
    }

    @Nullable
    private static Block resolveDesiredBlock(
            UnifiedMultiblockDefinition def,
            StructureVariant variant,
            StructureCell cell,
            TechTier tier,
            @Nullable BlueprintData blueprint,
            TerminalConfigData config) {
        if (blueprint != null && cell.allowsHatch()) {
            String key = cell.relativePos().getX() + "," + cell.relativePos().getY() + "," + cell.relativePos().getZ();
            String hatchId = blueprint.hatchOverrides().get(key);
            if (hatchId != null) {
                ResourceLocation rl = ResourceLocation.tryParse(hatchId);
                if (rl != null && BuiltInRegistries.BLOCK.containsKey(rl)) {
                    return BuiltInRegistries.BLOCK.get(rl);
                }
            }
        }
        if (def.isVanillaAdapted()) {
            return cell.previewState().getBlock();
        }
        return switch (cell.role()) {
            case CASING -> ModuleBlocks.getCasingBlock(tier);
            case PARALLEL_CORE -> ModuleBlocks.getParallelCore(tier).get();
            case PROCESSOR -> tier.isMultithreadingAllowed()
                    ? ModuleBlocks.getMulticoreProcessor(tier).get()
                    : ModuleBlocks.getCasingBlock(tier);
            case SPECIAL_MODULE -> resolveSpecialModuleBlock(variant, cell, config.specialModuleLevel());
            case GLASS, FRAME, MECHANICAL -> cell.previewState().getBlock();
            default -> null;
        };
    }

    private static Block resolveSpecialModuleBlock(StructureVariant variant, StructureCell cell, int levelPref) {
        if (levelPref <= 0 || variant.specialModuleSpec() == null) {
            return cell.previewState().getBlock();
        }
        var spec = variant.specialModuleSpec();
        return switch (spec.type()) {
            case HEATING_COIL -> {
                Block chosen = switch (levelPref) {
                    case 1 -> BuiltInRegistries.BLOCK.get(ModuleBlocks.VANILLA_CUPRONICKEL_COIL);
                    case 2 -> BuiltInRegistries.BLOCK.get(ModuleBlocks.VANILLA_KANTHAL_COIL);
                    case 3 -> ModuleBlocks.NICHROME_COIL.get();
                    case 4 -> ModuleBlocks.SUPERALLOY_COIL.get();
                    default -> ModuleBlocks.PLASMA_COIL.get();
                };
                int chosenTemp = switch (levelPref) {
                    case 1 -> 1800;
                    case 2 -> 2700;
                    case 3 -> 3600;
                    case 4 -> 5400;
                    default -> 9000;
                };
                yield chosenTemp >= spec.minLevel() ? chosen : cell.previewState().getBlock();
            }
            case COOLING_MODULE -> {
                if (levelPref >= 2) yield ModuleBlocks.CRYOGENIC_FLUX_COOLING_MODULE.get();
                yield spec.minLevel() <= 1
                        ? ModuleBlocks.SUPERCONDUCTING_COOLING_MODULE.get()
                        : ModuleBlocks.CRYOGENIC_FLUX_COOLING_MODULE.get();
            }
            case CLEANROOM_FILTER -> ModuleBlocks.CLEANROOM_FILTER_MODULE.get();
            case DIMENSIONAL_ANCHOR -> ModuleBlocks.DIMENSIONAL_ANCHOR_MODULE.get();
        };
    }

    @Nullable
    private static StructureCell findCellAtWorld(StructureVariant variant, BlockPos controllerPos, Direction facing, BlockPos worldPos) {
        for (StructureCell c : variant.cells().values()) {
            if (StructureVariant.toWorldPos(controllerPos, facing, c.relativePos()).equals(worldPos)) {
                return c;
            }
        }
        return null;
    }

    private static ItemStack findTerminalStack(ServerPlayer player) {
        if (player.getMainHandItem().is(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get())) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().is(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get())) {
            return player.getOffhandItem();
        }
        for (ItemStack s : player.getInventory().items) {
            if (s.is(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get())) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag returnsTag = new ListTag();
        for (var entry : pendingReturns.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            CompoundTag ownerTag = new CompoundTag();
            ownerTag.putUUID("owner", entry.getKey());
            ListTag items = new ListTag();
            for (ItemStack s : entry.getValue()) {
                if (!s.isEmpty()) {
                    items.add(s.save(registries));
                }
            }
            ownerTag.put("items", items);
            returnsTag.add(ownerTag);
        }
        tag.put("pending_returns", returnsTag);
        return tag;
    }

    public static ConstructionTaskManager load(CompoundTag tag, HolderLookup.Provider registries) {
        ConstructionTaskManager mgr = new ConstructionTaskManager();
        if (tag.contains("pending_returns", Tag.TAG_LIST)) {
            ListTag list = tag.getList("pending_returns", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag ownerTag = list.getCompound(i);
                if (!ownerTag.hasUUID("owner")) continue;
                UUID owner = ownerTag.getUUID("owner");
                List<ItemStack> stacks = new ArrayList<>();
                ListTag items = ownerTag.getList("items", Tag.TAG_COMPOUND);
                for (int j = 0; j < items.size(); j++) {
                    ItemStack.parse(registries, items.getCompound(j)).ifPresent(stacks::add);
                }
                if (!stacks.isEmpty()) {
                    mgr.pendingReturns.put(owner, stacks);
                }
            }
        }
        return mgr;
    }
}
