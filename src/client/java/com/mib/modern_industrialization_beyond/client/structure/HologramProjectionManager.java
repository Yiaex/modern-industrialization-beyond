package com.mib.modern_industrialization_beyond.client.structure;

import com.mib.modern_industrialization_beyond.config.MIBClientConfig;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureDiagnostic;
import com.mib.modern_industrialization_beyond.structure.StructureScanner;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Client-side state manager for the active in-world Multiblock Hologram projection.
 * Throttles live world scans to once every 5 ticks so rendering remains zero-entity and ultra-lightweight.
 */
public final class HologramProjectionManager {
    public enum LayerMode {
        FULL,
        SINGLE_LAYER,
        CUMULATIVE
    }

    private static boolean active = false;
    private static ResourceLocation machineId;
    private static String variantId = "v2_standard";
    private static BlockPos anchorPos = BlockPos.ZERO;
    private static Direction facing = Direction.NORTH;
    private static TechTier targetTier = TechTier.MV;

    private static LayerMode layerMode = LayerMode.FULL;
    private static int activeLayerY = 0;
    private static boolean hideCorrect = false;
    private static boolean locked = true;
    private static float opacity = 0.55f;

    private static long lastScanTick = -100L;
    @Nullable
    private static StructureDiagnostic.ScanResult cachedScan;

    private HologramProjectionManager() {}

    public static void project(
            ResourceLocation id, String variant, BlockPos pos, Direction dir, TechTier tier) {
        active = true;
        machineId = id;
        variantId = variant;
        anchorPos = pos.immutable();
        facing = dir;
        targetTier = tier;
        layerMode = LayerMode.FULL;
        hideCorrect = MIBClientConfig.SPEC.isLoaded() && MIBClientConfig.INSTANCE.hologramHideCorrectDefault.getAsBoolean();
        opacity = MIBClientConfig.SPEC.isLoaded() ? (float) MIBClientConfig.INSTANCE.hologramOpacity.getAsDouble() : 0.55f;
        cachedScan = null;
        lastScanTick = -100L;
    }

    public static void clear() {
        active = false;
        cachedScan = null;
    }

    public static boolean isActive() {
        return active && machineId != null;
    }

    public static BlockPos getAnchorPos() { return anchorPos; }
    public static Direction getFacing() { return facing; }
    public static TechTier getTargetTier() { return targetTier; }
    public static LayerMode getLayerMode() { return layerMode; }
    public static int getActiveLayerY() { return activeLayerY; }
    public static boolean isHideCorrect() { return hideCorrect; }
    public static boolean isLocked() { return locked; }
    public static float getOpacity() { return opacity; }

    public static void setLayerMode(LayerMode mode) { layerMode = mode; }
    public static void setActiveLayerY(int y) { activeLayerY = y; }
    public static void setHideCorrect(boolean hide) { hideCorrect = hide; }
    public static void setLocked(boolean lock) { locked = lock; }
    public static void setOpacity(float op) { opacity = Math.max(0.15f, Math.min(1.0f, op)); }
    public static void rotateClockwise() {
        facing = facing.getClockWise();
        cachedScan = null;
    }

    @Nullable
    public static UnifiedMultiblockDefinition getDefinition() {
        return machineId != null ? UnifiedStructureRegistry.get(machineId) : null;
    }

    @Nullable
    public static StructureVariant getVariant() {
        UnifiedMultiblockDefinition def = getDefinition();
        if (def == null) return null;
        StructureVariant v = def.getPublicVariant(variantId);
        return v != null ? v : def.defaultVariant();
    }

    @Nullable
    public static StructureDiagnostic.ScanResult getOrRefreshScan(Level level) {
        if (!isActive() || level == null) return null;
        long now = level.getGameTime();
        if (cachedScan != null && Math.abs(now - lastScanTick) < 5L) {
            return cachedScan;
        }
        UnifiedMultiblockDefinition def = getDefinition();
        StructureVariant v = getVariant();
        if (def == null || v == null) return null;
        cachedScan = StructureScanner.scan(level, anchorPos, facing, def, v, targetTier);
        lastScanTick = now;
        return cachedScan;
    }
}
