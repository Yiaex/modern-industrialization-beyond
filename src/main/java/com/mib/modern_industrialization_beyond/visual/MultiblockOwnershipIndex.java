package com.mib.modern_industrialization_beyond.visual;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Lightweight, 100% thread-safe, zero-BlockEntity-per-casing spatial ownership registry mapping
 * world {@link BlockPos} coordinates to their formed {@link StructureOwnerId} across BOTH
 * MIB multiblocks and MI Native multiblocks.
 *
 * Thread & Singleplayer Safety:
 * - Strictly partitions client-side and server-side state by {@code (isClientSide, dimensionKey)}
 *   so integrated-server and client render/chunk-meshing threads NEVER collide.
 * - Maintains a volatile {@link #activeClientIndex} reference so off-thread chunk-meshing wrappers
 *   ({@code RenderChunkRegion}, Sodium {@code WorldSlice}) resolve live client ownership in O(1)
 *   without casting to {@link Level}.
 * - Guarantees complete cleanup on structure break, controller removal, chunk unload, and level unload.
 */
public final class MultiblockOwnershipIndex {
    private record LevelKey(boolean clientSide, ResourceKey<Level> dimension) {}

    public static final class LevelOwnership {
        private final ConcurrentHashMap<BlockPos, StructureOwnerId> blockToOwner = new ConcurrentHashMap<>();
        private final ConcurrentHashMap<BlockPos, Set<BlockPos>> controllerToBlocks = new ConcurrentHashMap<>();
        private final ConcurrentHashMap<BlockPos, StructureOwnerId> controllerToId = new ConcurrentHashMap<>();
        private final ConcurrentHashMap<ChunkPos, Set<BlockPos>> chunkToControllers = new ConcurrentHashMap<>();

        @Nullable
        public StructureOwnerId ownerAt(BlockPos pos) {
            return blockToOwner.get(pos);
        }

        public boolean isControllerRegistered(BlockPos controllerPos) {
            return controllerToBlocks.containsKey(controllerPos);
        }

        public Set<BlockPos> registeredControllers() {
            return Collections.unmodifiableSet(controllerToBlocks.keySet());
        }

        /**
         * Registers or replaces the exact set of occupied world positions owned by {@code owner}.
         * Returns the union of previous and new occupied positions when ownership actually changed
         * (for minimal +/-1 neighbor chunk remeshing), or an empty set if unchanged.
         */
        public synchronized Set<BlockPos> register(StructureOwnerId owner, Set<BlockPos> occupiedPositions) {
            BlockPos ctrl = owner.controllerPos();
            Set<BlockPos> immutableNew = new HashSet<>(occupiedPositions.size() + 1);
            immutableNew.add(ctrl);
            for (BlockPos p : occupiedPositions) {
                immutableNew.add(p.immutable());
            }
            Set<BlockPos> frozen = Collections.unmodifiableSet(immutableNew);

            Set<BlockPos> previous = controllerToBlocks.get(ctrl);
            StructureOwnerId prevOwner = controllerToId.get(ctrl);
            if (previous != null && previous.equals(frozen) && owner.equals(prevOwner)) {
                return Set.of();
            }

            Set<BlockPos> dirty = new HashSet<>();
            if (previous != null) {
                dirty.addAll(previous);
                for (BlockPos oldPos : previous) {
                    blockToOwner.remove(oldPos, prevOwner);
                }
            }

            controllerToBlocks.put(ctrl, frozen);
            controllerToId.put(ctrl, owner);
            chunkToControllers.computeIfAbsent(new ChunkPos(ctrl), k -> ConcurrentHashMap.newKeySet()).add(ctrl);
            for (BlockPos pos : frozen) {
                blockToOwner.put(pos, owner);
                dirty.add(pos);
            }
            return dirty;
        }

        /**
         * Removes all block ownership claims for {@code controllerPos}.
         * Returns the previously owned positions (empty if controller was not registered).
         */
        public synchronized Set<BlockPos> unregisterController(BlockPos controllerPos) {
            BlockPos ctrl = controllerPos.immutable();
            Set<BlockPos> previous = controllerToBlocks.remove(ctrl);
            StructureOwnerId prevOwner = controllerToId.remove(ctrl);
            Set<BlockPos> chunkSet = chunkToControllers.get(new ChunkPos(ctrl));
            if (chunkSet != null) {
                chunkSet.remove(ctrl);
                if (chunkSet.isEmpty()) {
                    chunkToControllers.remove(new ChunkPos(ctrl));
                }
            }
            if (previous == null) {
                return Set.of();
            }
            for (BlockPos oldPos : previous) {
                if (prevOwner != null) {
                    blockToOwner.remove(oldPos, prevOwner);
                } else {
                    blockToOwner.remove(oldPos);
                }
            }
            return previous;
        }

        public synchronized Set<BlockPos> unregisterChunk(ChunkPos chunkPos) {
            Set<BlockPos> controllers = chunkToControllers.remove(chunkPos);
            if (controllers == null || controllers.isEmpty()) {
                return Set.of();
            }
            Set<BlockPos> dirty = new HashSet<>();
            for (BlockPos ctrl : Set.copyOf(controllers)) {
                dirty.addAll(unregisterController(ctrl));
            }
            return dirty;
        }

        public synchronized void clear() {
            blockToOwner.clear();
            controllerToBlocks.clear();
            controllerToId.clear();
            chunkToControllers.clear();
        }

        public int ownedBlockCount() {
            return blockToOwner.size();
        }

        public int structureCount() {
            return controllerToBlocks.size();
        }
    }

    private static final Map<LevelKey, LevelOwnership> LEVELS = new ConcurrentHashMap<>();
    @Nullable
    private static volatile LevelOwnership activeClientIndex = null;

    private MultiblockOwnershipIndex() {}

    public static LevelOwnership forLevel(Level level) {
        LevelKey key = new LevelKey(level.isClientSide(), level.dimension());
        LevelOwnership idx = LEVELS.computeIfAbsent(key, k -> new LevelOwnership());
        if (level.isClientSide()) {
            activeClientIndex = idx;
        }
        return idx;
    }

    /**
     * Resolves the {@link StructureOwnerId} owning {@code pos} in O(1), safe on both server threads
     * and client chunk-meshing worker threads ({@code RenderChunkRegion} / Sodium {@code WorldSlice}).
     */
    @Nullable
    public static StructureOwnerId ownerAt(@Nullable BlockGetter level, BlockPos pos) {
        if (level instanceof Level realLevel) {
            LevelOwnership idx = LEVELS.get(new LevelKey(realLevel.isClientSide(), realLevel.dimension()));
            return idx != null ? idx.ownerAt(pos) : null;
        }
        LevelOwnership clientIdx = activeClientIndex;
        return clientIdx != null ? clientIdx.ownerAt(pos) : null;
    }

    public static Set<BlockPos> registerStructure(Level level, StructureOwnerId owner, Set<BlockPos> occupiedPositions) {
        return forLevel(level).register(owner, occupiedPositions);
    }

    public static Set<BlockPos> unregisterController(Level level, BlockPos controllerPos) {
        LevelOwnership idx = LEVELS.get(new LevelKey(level.isClientSide(), level.dimension()));
        return idx != null ? idx.unregisterController(controllerPos) : Set.of();
    }

    public static Set<BlockPos> unregisterChunk(Level level, ChunkPos chunkPos) {
        LevelOwnership idx = LEVELS.get(new LevelKey(level.isClientSide(), level.dimension()));
        return idx != null ? idx.unregisterChunk(chunkPos) : Set.of();
    }

    public static void clearLevel(Level level) {
        LevelKey key = new LevelKey(level.isClientSide(), level.dimension());
        LevelOwnership removed = LEVELS.remove(key);
        if (removed != null) {
            if (removed == activeClientIndex) {
                activeClientIndex = null;
            }
            removed.clear();
        }
    }

    public static void clearAllClient() {
        activeClientIndex = null;
        LEVELS.entrySet().removeIf(e -> {
            if (e.getKey().clientSide()) {
                e.getValue().clear();
                return true;
            }
            return false;
        });
    }
}
