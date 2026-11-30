package com.mib.modern_industrialization_beyond.structure;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Per-structure independent geometric anchor & coordinate adaptation profile attached to every
 * {@link StructureVariant}. Shared as the single source of truth across:
 * - 3D Preview & World Hologram projection ({@code MultiblockPreviewScreen}, {@code HologramProjectionManager})
 * - Engineering Terminal terrain/wall/ceiling clicks ({@code IndustrialEngineeringTerminalItem})
 * - Live Structure Scanner ({@code StructureScanner})
 * - Server-authoritative Auto-Build / Dismantle planner ({@code ConstructionTaskManager})
 *
 * Eliminates all hardcoded assumptions about bottom-layer controllers, symmetric footprints,
 * or fixed +1 Y offsets!
 */
public final class StructureAnchorProfile {
    public enum AnchorMode {
        /** Controller block position itself is the world origin (clicking an existing controller). */
        CONTROLLER_ORIGIN,
        /** Lowest structural layer ({@code minY}) sits flush at {@code clickedPos.getY() + 1}. */
        GROUND_BASE_FLUSH,
        /** Highest structural layer ({@code maxY}) sits flush at {@code clickedPos.getY() - 1}. */
        CEILING_TOP_FLUSH,
        /** Rotated footprint sits flush in front of a clicked vertical wall with zero wall clipping. */
        WALL_FRONT_FLUSH
    }

    public enum ControllerVerticalPosition {
        BOTTOM,
        MIDDLE,
        TOP
    }

    public record WorldBounds(BlockPos minPos, BlockPos maxPos) {
        public int width() { return maxPos.getX() - minPos.getX() + 1; }
        public int height() { return maxPos.getY() - minPos.getY() + 1; }
        public int depth() { return maxPos.getZ() - minPos.getZ() + 1; }
    }

    private static final List<Direction> HORIZONTAL_ROTATIONS = List.of(
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    private final String variantId;
    private final int sizeTier;
    private final int minX, maxX, minY, maxY, minZ, maxZ;
    private final BlockPos controllerRelativePos;
    private final BlockPos buildOrigin;
    private final AnchorMode defaultAnchorMode;
    private final Direction defaultFacing;
    private final List<Direction> allowedRotations;
    private final boolean asymmetric;
    private final ControllerVerticalPosition controllerVerticalPosition;

    public StructureAnchorProfile(
            String variantId,
            int sizeTier,
            int minX, int maxX,
            int minY, int maxY,
            int minZ, int maxZ) {
        this.variantId = variantId;
        this.sizeTier = Math.max(1, sizeTier);
        this.minX = minX;
        this.maxX = maxX;
        this.minY = minY;
        this.maxY = maxY;
        this.minZ = minZ;
        this.maxZ = maxZ;
        this.controllerRelativePos = BlockPos.ZERO;
        this.buildOrigin = new BlockPos(minX, minY, minZ);
        this.defaultAnchorMode = AnchorMode.GROUND_BASE_FLUSH;
        this.defaultFacing = Direction.NORTH;
        this.allowedRotations = HORIZONTAL_ROTATIONS;
        this.asymmetric = (minX != -maxX) || (minZ != -maxZ);
        if (minY == 0 && maxY > 0) {
            this.controllerVerticalPosition = ControllerVerticalPosition.BOTTOM;
        } else if (maxY == 0 && minY < 0) {
            this.controllerVerticalPosition = ControllerVerticalPosition.TOP;
        } else {
            this.controllerVerticalPosition = ControllerVerticalPosition.MIDDLE;
        }
    }

    public String variantId() { return variantId; }
    public int sizeTier() { return sizeTier; }
    public int width() { return maxX - minX + 1; }
    public int height() { return maxY - minY + 1; }
    public int depth() { return maxZ - minZ + 1; }
    public int minX() { return minX; }
    public int maxX() { return maxX; }
    public int minY() { return minY; }
    public int maxY() { return maxY; }
    public int minZ() { return minZ; }
    public int maxZ() { return maxZ; }

    /** Relative position of the controller in structure-local coordinates (always {@code (0,0,0)}). */
    public BlockPos controllerRelativePos() { return controllerRelativePos; }

    /** Local minimum corner {@code (minX, minY, minZ)} of the structure's bounding volume. */
    public BlockPos buildOrigin() { return buildOrigin; }

    public AnchorMode defaultAnchorMode() { return defaultAnchorMode; }

    /** Lowest structural layer Y in controller-relative space ({@code minY}). */
    public int baseLayerY() { return minY; }

    /**
     * Exact Y lift required above the desired base layer so the structure's lowest block sits flush
     * on that layer without underground clipping or floating ({@code -minY}).
     */
    public int yOffset() { return -minY; }

    public Direction defaultFacing() { return defaultFacing; }

    public List<Direction> allowedRotations() { return allowedRotations; }

    public boolean isRotationAllowed(Direction facing) {
        return facing != null && allowedRotations.contains(facing);
    }

    public boolean isAsymmetric() { return asymmetric; }

    public ControllerVerticalPosition controllerVerticalPosition() { return controllerVerticalPosition; }

    /**
     * Pure horizontal rotation matching MI's {@code ShapeMatcher.toWorldPos(controllerPos, facing, relPos)}
     * identically (verified directly against MI 2.5.13 {@code ShapeMatcher} bytecode), safe for
     * standalone unit tests without needing Minecraft's full bootstrap:
     * - NORTH: (-x, +y, +z)
     * - SOUTH: (+x, +y, -z)
     * - EAST:  (-z, +y, -x)
     * - WEST:  (+z, +y, +x)
     */
    public static BlockPos transformLocalToWorld(BlockPos controllerPos, Direction facing, BlockPos rel) {
        int rx = rel.getX();
        int ry = rel.getY();
        int rz = rel.getZ();
        return switch (facing) {
            case SOUTH -> controllerPos.offset(rx, ry, -rz);
            case EAST -> controllerPos.offset(-rz, ry, -rx);
            case WEST -> controllerPos.offset(rz, ry, rx);
            default -> controllerPos.offset(-rx, ry, rz); // NORTH
        };
    }

    /**
     * Computes exact rotated world bounding box for this structure when its controller sits at
     * {@code controllerPos} facing {@code facing}. Works accurately for ANY asymmetric footprint!
     */
    public WorldBounds computeWorldBounds(BlockPos controllerPos, Direction facing) {
        Direction safeFacing = isRotationAllowed(facing) ? facing : defaultFacing;
        int loX = Integer.MAX_VALUE, loY = Integer.MAX_VALUE, loZ = Integer.MAX_VALUE;
        int hiX = Integer.MIN_VALUE, hiY = Integer.MIN_VALUE, hiZ = Integer.MIN_VALUE;

        int[] xs = { minX, maxX };
        int[] ys = { minY, maxY };
        int[] zs = { minZ, maxZ };
        for (int x : xs) {
            for (int y : ys) {
                for (int z : zs) {
                    BlockPos wp = transformLocalToWorld(controllerPos, safeFacing, new BlockPos(x, y, z));
                    if (wp.getX() < loX) loX = wp.getX();
                    if (wp.getY() < loY) loY = wp.getY();
                    if (wp.getZ() < loZ) loZ = wp.getZ();
                    if (wp.getX() > hiX) hiX = wp.getX();
                    if (wp.getY() > hiY) hiY = wp.getY();
                    if (wp.getZ() > hiZ) hiZ = wp.getZ();
                }
            }
        }
        return new WorldBounds(new BlockPos(loX, loY, loZ), new BlockPos(hiX, hiY, hiZ));
    }

    /**
     * Authoritative controller world-coordinate solver when a player uses the Engineering Terminal
     * on a non-controller terrain/floor/ceiling/wall block:
     * - {@link Direction#UP} (floor top): structure's {@code minY} layer sits flush at {@code clickedPos.getY() + 1}
     *   (works accurately for bottom, middle, AND top-mounted controllers!).
     * - {@link Direction#DOWN} (ceiling underside): structure's {@code maxY} layer sits flush at {@code clickedPos.getY() - 1}.
     * - Horizontal wall ({@code NORTH/SOUTH/EAST/WEST}): shifts the rotated asymmetric bounding box cleanly
     *   along {@code clickedFace} so ZERO blocks clip into the clicked wall, with base layer aligned cleanly!
     */
    public BlockPos resolveControllerPosForFaceClick(
            BlockPos clickedPos,
            Direction clickedFace,
            Direction structureFacing) {
        Direction safeFacing = isRotationAllowed(structureFacing) ? structureFacing : defaultFacing;

        if (clickedFace == Direction.UP) {
            // Lowest layer (controllerY + minY) == clickedPos.Y + 1  ==>  controllerY == clickedPos.Y + 1 - minY
            return new BlockPos(clickedPos.getX(), clickedPos.getY() + 1 - minY, clickedPos.getZ());
        }
        if (clickedFace == Direction.DOWN) {
            // Highest layer (controllerY + maxY) == clickedPos.Y - 1  ==>  controllerY == clickedPos.Y - 1 - maxY
            return new BlockPos(clickedPos.getX(), clickedPos.getY() - 1 - maxY, clickedPos.getZ());
        }

        // Horizontal side wall click: keep entire rotated asymmetric footprint strictly outside the clicked wall!
        WorldBounds localRot = computeWorldBounds(BlockPos.ZERO, safeFacing);
        int targetY = clickedPos.getY() - minY;
        return switch (clickedFace) {
            case EAST -> new BlockPos(
                    clickedPos.getX() + 1 - localRot.minPos().getX(),
                    targetY,
                    clickedPos.getZ());
            case WEST -> new BlockPos(
                    clickedPos.getX() - 1 - localRot.maxPos().getX(),
                    targetY,
                    clickedPos.getZ());
            case SOUTH -> new BlockPos(
                    clickedPos.getX(),
                    targetY,
                    clickedPos.getZ() + 1 - localRot.minPos().getZ());
            case NORTH -> new BlockPos(
                    clickedPos.getX(),
                    targetY,
                    clickedPos.getZ() - 1 - localRot.maxPos().getZ());
            default -> new BlockPos(clickedPos.getX(), clickedPos.getY() + 1 - minY, clickedPos.getZ());
        };
    }

    /**
     * Authoritative world-hologram anchor solver when projecting a structure from the 3D Preview Screen:
     * places the structure's lowest layer flush at {@code playerFeetPos.getY()} and its nearest rotated face
     * cleanly {@code clearanceBlocks} blocks in front of the player (zero underground burial, zero floating!).
     */
    public BlockPos resolveHologramPosInFrontOfPlayer(
            BlockPos playerFeetPos,
            Direction playerLookDir,
            Direction structureFacing,
            int clearanceBlocks) {
        Direction look = isRotationAllowed(playerLookDir) ? playerLookDir : Direction.NORTH;
        Direction safeFacing = isRotationAllowed(structureFacing) ? structureFacing : look.getOpposite();
        int clearance = Math.max(1, clearanceBlocks);
        WorldBounds localRot = computeWorldBounds(BlockPos.ZERO, safeFacing);
        int controllerY = playerFeetPos.getY() - minY;

        return switch (look) {
            case EAST -> new BlockPos(
                    playerFeetPos.getX() + clearance - localRot.minPos().getX(),
                    controllerY,
                    playerFeetPos.getZ());
            case WEST -> new BlockPos(
                    playerFeetPos.getX() - clearance - localRot.maxPos().getX(),
                    controllerY,
                    playerFeetPos.getZ());
            case SOUTH -> new BlockPos(
                    playerFeetPos.getX(),
                    controllerY,
                    playerFeetPos.getZ() + clearance - localRot.minPos().getZ());
            case NORTH -> new BlockPos(
                    playerFeetPos.getX(),
                    controllerY,
                    playerFeetPos.getZ() - clearance - localRot.maxPos().getZ());
            default -> new BlockPos(playerFeetPos.getX(), controllerY, playerFeetPos.getZ() + clearance);
        };
    }

    public String compactSummary() {
        return width() + "x" + height() + "x" + depth()
                + " Y[" + minY + ".." + maxY + "] +" + yOffset()
                + (asymmetric ? " [Asym]" : "");
    }
}
