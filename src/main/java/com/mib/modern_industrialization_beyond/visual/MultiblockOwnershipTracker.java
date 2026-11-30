package com.mib.modern_industrialization_beyond.visual;

import aztech.modern_industrialization.machines.multiblocks.MultiblockMachineBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.ShapeMatcher;
import aztech.modern_industrialization.machines.multiblocks.ShapeTemplate;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Event-driven, zero-Mixin, zero-world-scan ownership tracker synchronizing ALL formed
 * {@link MultiblockMachineBlockEntity} instances (BOTH MIB and MI Native!) into
 * {@link MultiblockOwnershipIndex}.
 *
 * Performance invariant:
 * - NEVER iterates world blocks! Only inspects the small {@code LevelChunk.getBlockEntities()} map
 *   on chunk load / controller placement and tracks ONLY discovered multiblock controller positions.
 * - Immediately cleans up stale ownership on controller break, unform, chunk unload, and level unload.
 * - Triggers minimal +/-1 expanded region remeshes on the client whenever a structure boundary changes
 *   so adjacent independent multiblocks update their shared seams instantaneously.
 */
public final class MultiblockOwnershipTracker {
    private record TrackKey(boolean clientSide, ResourceKey<Level> dimension) {}

    private static final Map<TrackKey, Set<BlockPos>> TRACKED_CONTROLLERS = new ConcurrentHashMap<>();

    private MultiblockOwnershipTracker() {}

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof Level level) || !(event.getChunk() instanceof LevelChunk chunk)) {
            return;
        }
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            if (be instanceof MultiblockMachineBlockEntity mb) {
                trackAndSyncController(level, mb);
            }
        }
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof Level level)) {
            return;
        }
        ChunkPos cp = event.getChunk().getPos();
        Set<BlockPos> tracked = TRACKED_CONTROLLERS.get(new TrackKey(level.isClientSide(), level.dimension()));
        if (tracked != null) {
            tracked.removeIf(p -> (p.getX() >> 4) == cp.x && (p.getZ() >> 4) == cp.z);
        }
        Set<BlockPos> removed = MultiblockOwnershipIndex.unregisterChunk(level, cp);
        if (level.isClientSide() && !removed.isEmpty()) {
            remeshDirtyPositions(level, removed);
        }
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) {
            TRACKED_CONTROLLERS.remove(new TrackKey(level.isClientSide(), level.dimension()));
            MultiblockOwnershipIndex.clearLevel(level);
        }
    }

    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof Level level && !level.isClientSide()) {
            BlockPos pos = event.getPos();
            if (level.getBlockEntity(pos) instanceof MultiblockMachineBlockEntity mb) {
                trackAndSyncController(level, mb);
            }
        }
    }

    public static void onBlockBroken(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof Level level && !level.isClientSide()) {
            BlockPos pos = event.getPos();
            if (level.getBlockEntity(pos) instanceof MultiblockMachineBlockEntity) {
                unregisterController(level, pos);
            }
        }
    }

    /**
     * Lightweight tick hook (called on ServerLevel & ClientLevel): ONLY checks already-discovered
     * multiblock controller BlockPositions (typically 0..20 per loaded area, ~0.002ms/tick).
     * Picks up MI native multiblocks forming/unforming automatically without any Mixin!
     */
    public static void tickTrackedControllers(Level level) {
        TrackKey key = new TrackKey(level.isClientSide(), level.dimension());
        Set<BlockPos> tracked = TRACKED_CONTROLLERS.get(key);
        if (tracked == null || tracked.isEmpty()) {
            return;
        }
        for (BlockPos pos : Set.copyOf(tracked)) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof MultiblockMachineBlockEntity mb && !mb.isRemoved()) {
                syncController(level, mb);
            } else {
                tracked.remove(pos);
                Set<BlockPos> removed = MultiblockOwnershipIndex.unregisterController(level, pos);
                if (level.isClientSide() && !removed.isEmpty()) {
                    remeshDirtyPositions(level, removed);
                }
            }
        }
    }

    /**
     * Client-side lazy scan of ONLY the chunk BlockEntity map (0..5 entries) around {@code pos}
     * to discover newly placed MI native controllers immediately when a player places them on client.
     */
    public static void discoverClientControllersNear(Level clientLevel, BlockPos pos) {
        if (!clientLevel.isClientSide()) {
            return;
        }
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!clientLevel.hasChunk(cx + dx, cz + dz)) {
                    continue;
                }
                LevelChunk chunk = clientLevel.getChunk(cx + dx, cz + dz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof MultiblockMachineBlockEntity mb) {
                        trackAndSyncController(clientLevel, mb);
                    }
                }
            }
        }
    }

    public static void trackAndSyncController(Level level, MultiblockMachineBlockEntity controller) {
        if (level == null || controller == null || controller.isRemoved()) {
            return;
        }
        TrackKey key = new TrackKey(level.isClientSide(), level.dimension());
        TRACKED_CONTROLLERS.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet())
                .add(controller.getBlockPos().immutable());
        syncController(level, controller);
    }

    public static void syncController(Level level, MultiblockMachineBlockEntity controller) {
        if (level == null || controller == null) {
            return;
        }
        BlockPos ctrlPos = controller.getBlockPos().immutable();
        boolean valid;
        if (controller instanceof BeyondMultiblockBlockEntity beyond) {
            // MI invokes onRematch() before updating shapeValid.shapeValid; structureCapabilities (server)
            // and matchedVariantId (synced to client, cleared on break) are always up-to-date first!
            valid = level.isClientSide()
                    ? (beyond.isShapeValid() || beyond.getMatchedVariantId() != null)
                    : beyond.getStructureCapabilities().valid();
        } else {
            valid = controller.isShapeValid();
        }

        if (!valid || controller.isRemoved()) {
            Set<BlockPos> removed = MultiblockOwnershipIndex.unregisterController(level, ctrlPos);
            if (level.isClientSide() && !removed.isEmpty()) {
                remeshDirtyPositions(level, removed);
            }
            return;
        }

        Set<BlockPos> occupied = computeOccupiedWorldPositions(level, controller);
        if (occupied.isEmpty()) {
            return;
        }
        ResourceLocation machineId = BuiltInRegistries.BLOCK.getKey(controller.getBlockState().getBlock());
        boolean miNative = !(controller instanceof BeyondMultiblockBlockEntity);
        StructureOwnerId owner = new StructureOwnerId(ctrlPos, machineId, miNative);
        Set<BlockPos> dirty = MultiblockOwnershipIndex.registerStructure(level, owner, occupied);
        if (level.isClientSide() && !dirty.isEmpty()) {
            remeshDirtyPositions(level, dirty);
        }
    }

    public static void unregisterController(Level level, BlockPos controllerPos) {
        if (level == null || controllerPos == null) {
            return;
        }
        BlockPos ctrl = controllerPos.immutable();
        Set<BlockPos> tracked = TRACKED_CONTROLLERS.get(new TrackKey(level.isClientSide(), level.dimension()));
        if (tracked != null) {
            tracked.remove(ctrl);
        }
        Set<BlockPos> removed = MultiblockOwnershipIndex.unregisterController(level, ctrl);
        if (level.isClientSide() && !removed.isEmpty()) {
            remeshDirtyPositions(level, removed);
        }
    }

    public static void clearAllClient() {
        TRACKED_CONTROLLERS.entrySet().removeIf(e -> e.getKey().clientSide());
        MultiblockOwnershipIndex.clearAllClient();
    }

    /**
     * Computes the exact set of world BlockPositions belonging to a formed MIB or MI Native
     * multiblock directly from its active unified variant / MI {@link ShapeTemplate}.
     */
    public static Set<BlockPos> computeOccupiedWorldPositions(Level level, MultiblockMachineBlockEntity controller) {
        BlockPos ctrlPos = controller.getBlockPos();
        Direction facing = controller.getOrientation().facingDirection;
        if (facing == null || !facing.getAxis().isHorizontal()) {
            facing = Direction.NORTH;
        }

        Set<BlockPos> out = new HashSet<>();
        out.add(ctrlPos.immutable());

        if (controller instanceof BeyondMultiblockBlockEntity beyond) {
            UnifiedMultiblockDefinition def = beyond.getMultiblockDefinition();
            if (def != null) {
                StructureVariant variant = beyond.getMatchedVariantId() != null
                        ? def.getVariant(beyond.getMatchedVariantId())
                        : def.defaultVariant();
                if (variant == null) {
                    variant = def.defaultVariant();
                }
                for (StructureCell cell : variant.cells().values()) {
                    if (!cell.requiredAir()) {
                        out.add(StructureVariant.toWorldPos(ctrlPos, facing, cell.relativePos()).immutable());
                    }
                }
                return out;
            }
        }

        // MI Native (or fallback) path: read active ShapeTemplate directly from MI controller!
        ShapeTemplate template = controller.getActiveShape();
        if (template != null && template.simpleMembers != null) {
            for (var entry : template.simpleMembers.entrySet()) {
                if (entry.getValue() != null && entry.getValue().getPreviewState().isAir()) {
                    continue;
                }
                out.add(ShapeMatcher.toWorldPos(ctrlPos, facing, entry.getKey()).immutable());
            }
            if (template.hatchFlags != null) {
                for (BlockPos rel : template.hatchFlags.keySet()) {
                    out.add(ShapeMatcher.toWorldPos(ctrlPos, facing, rel).immutable());
                }
            }
        } else {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(controller.getBlockState().getBlock());
            UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(id);
            if (def != null) {
                for (StructureCell cell : def.defaultVariant().cells().values()) {
                    if (!cell.requiredAir()) {
                        out.add(StructureVariant.toWorldPos(ctrlPos, facing, cell.relativePos()).immutable());
                    }
                }
            }
        }
        return out;
    }

    private static void remeshDirtyPositions(Level level, Set<BlockPos> positions) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos p : positions) {
            if (p.getX() < minX) minX = p.getX();
            if (p.getY() < minY) minY = p.getY();
            if (p.getZ() < minZ) minZ = p.getZ();
            if (p.getX() > maxX) maxX = p.getX();
            if (p.getY() > maxY) maxY = p.getY();
            if (p.getZ() > maxZ) maxZ = p.getZ();
        }
        if (minX <= maxX) {
            // Expand by +/-1 so any adjacent neighboring multiblock also refreshes its shared boundary seam!
            VisualClientBridge.notifyRegionVisualChange(
                    level,
                    new BlockPos(minX - 1, minY - 1, minZ - 1),
                    new BlockPos(maxX + 1, maxY + 1, maxZ + 1));
        }
    }
}
