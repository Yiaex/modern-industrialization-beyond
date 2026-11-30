package com.mib.modern_industrialization_beyond.visual;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Clean server-safe bridge allowing common BlockEntities (small machines, multiblock controllers,
 * and hatches) to notify client-only chunk/neighbor CTM remeshing without referencing client classes.
 */
public final class VisualClientBridge {
    @FunctionalInterface
    public interface RegionRemeshHook {
        void remesh(Level level, BlockPos minPos, BlockPos maxPos);
    }

    private static volatile RegionRemeshHook hook = (level, minPos, maxPos) -> {};

    private VisualClientBridge() {}

    public static void setRegionRemeshHook(RegionRemeshHook newHook) {
        hook = newHook != null ? newHook : (level, minPos, maxPos) -> {};
    }

    public static void notifyNeighborVisualChange(@Nullable Level level, BlockPos pos) {
        if (level != null && level.isClientSide) {
            hook.remesh(level, pos.offset(-1, -1, -1), pos.offset(1, 1, 1));
        }
    }

    public static void notifyRegionVisualChange(@Nullable Level level, @Nullable BlockPos minPos, @Nullable BlockPos maxPos) {
        if (level != null && level.isClientSide && minPos != null && maxPos != null) {
            hook.remesh(level, minPos.offset(-1, -1, -1), maxPos.offset(1, 1, 1));
        }
    }
}
