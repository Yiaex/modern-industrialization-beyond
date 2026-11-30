package com.mib.modern_industrialization_beyond.visual;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;

/**
 * Pure, allocation-free GregTech-style 47-state Connected Texture (CTM) math core.
 *
 * Uses the 4-quadrant (TL, TR, BL, BR) 5-tile decomposition:
 * each block face is divided into 4 exact 8x8 quadrants, and each quadrant selects 1 of 5
 * sprites ({@link TileKind}) from its 3 coplanar neighbors (horizontal, vertical, diagonal).
 *
 * Tangent axes (LEFT, RIGHT, UP, DOWN in texture UV space) are mathematically aligned 1:1
 * with Modern Industrialization's {@code ModelHelper.square} and {@code ModelHelper.lockUvs},
 * preventing mirroring, rotation drift, or UV seam misalignment across all 6 faces.
 */
public final class ConnectedTextureMask {
    /** Bit flags inside an 8-bit face mask. */
    public static final int BIT_UP = 1 << 0;
    public static final int BIT_DOWN = 1 << 1;
    public static final int BIT_LEFT = 1 << 2;
    public static final int BIT_RIGHT = 1 << 3;
    public static final int BIT_UP_LEFT = 1 << 4;
    public static final int BIT_UP_RIGHT = 1 << 5;
    public static final int BIT_DOWN_LEFT = 1 << 6;
    public static final int BIT_DOWN_RIGHT = 1 << 7;

    public enum TileKind {
        SINGLE("single"),
        HORIZONTAL("horizontal"),
        VERTICAL("vertical"),
        CENTER("center"),
        INNER_CORNER("inner_corner");

        private final String suffix;

        TileKind(String suffix) {
            this.suffix = suffix;
        }

        public String suffix() {
            return suffix;
        }
    }

    public enum Quadrant {
        TOP_LEFT(0.0f, 0.5f, 0.5f, 1.0f, BIT_LEFT, BIT_UP, BIT_UP_LEFT),
        TOP_RIGHT(0.5f, 0.5f, 1.0f, 1.0f, BIT_RIGHT, BIT_UP, BIT_UP_RIGHT),
        BOTTOM_LEFT(0.0f, 0.0f, 0.5f, 0.5f, BIT_LEFT, BIT_DOWN, BIT_DOWN_LEFT),
        BOTTOM_RIGHT(0.5f, 0.0f, 1.0f, 0.5f, BIT_RIGHT, BIT_DOWN, BIT_DOWN_RIGHT);

        public final float left;
        public final float bottom;
        public final float right;
        public final float top;
        public final int horizBit;
        public final int vertBit;
        public final int diagBit;

        Quadrant(float left, float bottom, float right, float top, int horizBit, int vertBit, int diagBit) {
            this.left = left;
            this.bottom = bottom;
            this.right = right;
            this.top = top;
            this.horizBit = horizBit;
            this.vertBit = vertBit;
            this.diagBit = diagBit;
        }
    }

    /**
     * Exact coplanar neighbor axes in texture UV space for a given face:
     * - {@code left}: direction toward u=0
     * - {@code right}: direction toward u=1
     * - {@code up}: direction toward v=0
     * - {@code down}: direction toward v=1
     */
    public record FaceAxes(Direction left, Direction right, Direction up, Direction down) {
        public Vec3i upLeftOffset() {
            return add(up.getNormal(), left.getNormal());
        }

        public Vec3i upRightOffset() {
            return add(up.getNormal(), right.getNormal());
        }

        public Vec3i downLeftOffset() {
            return add(down.getNormal(), left.getNormal());
        }

        public Vec3i downRightOffset() {
            return add(down.getNormal(), right.getNormal());
        }

        private static Vec3i add(Vec3i a, Vec3i b) {
            return new Vec3i(a.getX() + b.getX(), a.getY() + b.getY(), a.getZ() + b.getZ());
        }
    }

    private static final FaceAxes[] FACE_AXES = new FaceAxes[6];

    static {
        // Aligned 1:1 with MI ModelHelper.lockUvs & ModelHelper.square:
        // NORTH (-Z): u = 1 - x, v = 1 - y -> u- = EAST (+X), u+ = WEST (-X), v- = UP (+Y), v+ = DOWN (-Y)
        FACE_AXES[Direction.NORTH.get3DDataValue()] = new FaceAxes(Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN);
        // SOUTH (+Z): u = x, v = 1 - y -> u- = WEST (-X), u+ = EAST (+X), v- = UP (+Y), v+ = DOWN (-Y)
        FACE_AXES[Direction.SOUTH.get3DDataValue()] = new FaceAxes(Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN);
        // WEST (-X): u = z, v = 1 - y -> u- = NORTH (-Z), u+ = SOUTH (+Z), v- = UP (+Y), v+ = DOWN (-Y)
        FACE_AXES[Direction.WEST.get3DDataValue()] = new FaceAxes(Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN);
        // EAST (+X): u = 1 - z, v = 1 - y -> u- = SOUTH (+Z), u+ = NORTH (-Z), v- = UP (+Y), v+ = DOWN (-Y)
        FACE_AXES[Direction.EAST.get3DDataValue()] = new FaceAxes(Direction.SOUTH, Direction.NORTH, Direction.UP, Direction.DOWN);
        // UP (+Y): u = x, v = z -> u- = WEST (-X), u+ = EAST (+X), v- = NORTH (-Z), v+ = SOUTH (+Z)
        FACE_AXES[Direction.UP.get3DDataValue()] = new FaceAxes(Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH);
        // DOWN (-Y): u = x, v = 1 - z -> u- = WEST (-X), u+ = EAST (+X), v- = SOUTH (+Z), v+ = NORTH (-Z)
        FACE_AXES[Direction.DOWN.get3DDataValue()] = new FaceAxes(Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH);
    }

    @FunctionalInterface
    public interface ConnectionPredicate {
        boolean connects(BlockPos neighborPos, Direction face);
    }

    private ConnectedTextureMask() {}

    public static FaceAxes axesFor(Direction face) {
        return FACE_AXES[face.get3DDataValue()];
    }

    /**
     * Computes a compact 8-bit neighbor connectivity mask for a single face of {@code pos}.
     * Diagonal bits are only tested when BOTH adjacent orthogonal neighbors connect (classic CTM rule).
     */
    public static int computeFaceMask(BlockPos pos, Direction face, ConnectionPredicate predicate) {
        FaceAxes axes = axesFor(face);
        int mask = 0;
        boolean up = predicate.connects(pos.relative(axes.up), face);
        boolean down = predicate.connects(pos.relative(axes.down), face);
        boolean left = predicate.connects(pos.relative(axes.left), face);
        boolean right = predicate.connects(pos.relative(axes.right), face);

        if (up) mask |= BIT_UP;
        if (down) mask |= BIT_DOWN;
        if (left) mask |= BIT_LEFT;
        if (right) mask |= BIT_RIGHT;

        if (up && left && predicate.connects(pos.offset(axes.upLeftOffset()), face)) {
            mask |= BIT_UP_LEFT;
        }
        if (up && right && predicate.connects(pos.offset(axes.upRightOffset()), face)) {
            mask |= BIT_UP_RIGHT;
        }
        if (down && left && predicate.connects(pos.offset(axes.downLeftOffset()), face)) {
            mask |= BIT_DOWN_LEFT;
        }
        if (down && right && predicate.connects(pos.offset(axes.downRightOffset()), face)) {
            mask |= BIT_DOWN_RIGHT;
        }
        return mask;
    }

    /**
     * Packs all 6 face 8-bit masks into a single 48-bit {@code long} for zero-overhead ModelData storage.
     */
    public static long computeAllFacesPacked(BlockPos pos, ConnectionPredicate predicate) {
        long packed = 0L;
        for (Direction face : Direction.values()) {
            long faceMask = computeFaceMask(pos, face, predicate) & 0xFFL;
            packed |= (faceMask << (face.get3DDataValue() * 8));
        }
        return packed;
    }

    public static int unpackFaceMask(long packed, Direction face) {
        return (int) ((packed >>> (face.get3DDataValue() * 8)) & 0xFFL);
    }

    /**
     * Canonicalizes an arbitrary 8-bit face mask so redundant diagonal bits (where either adjacent
     * orthogonal bit is 0) are cleared, yielding exactly the 47 canonical CTM states for quad caching.
     */
    public static int canonicalize(int rawMask) {
        int m = rawMask & 0x0F;
        if ((m & (BIT_UP | BIT_LEFT)) == (BIT_UP | BIT_LEFT) && (rawMask & BIT_UP_LEFT) != 0) m |= BIT_UP_LEFT;
        if ((m & (BIT_UP | BIT_RIGHT)) == (BIT_UP | BIT_RIGHT) && (rawMask & BIT_UP_RIGHT) != 0) m |= BIT_UP_RIGHT;
        if ((m & (BIT_DOWN | BIT_LEFT)) == (BIT_DOWN | BIT_LEFT) && (rawMask & BIT_DOWN_LEFT) != 0) m |= BIT_DOWN_LEFT;
        if ((m & (BIT_DOWN | BIT_RIGHT)) == (BIT_DOWN | BIT_RIGHT) && (rawMask & BIT_DOWN_RIGHT) != 0) m |= BIT_DOWN_RIGHT;
        return m;
    }

    /**
     * Resolves which of the 5 CTM tiles supplies the given quadrant for a canonical face mask.
     */
    public static TileKind resolveQuadrantTile(int faceMask, Quadrant q) {
        boolean h = (faceMask & q.horizBit) != 0;
        boolean v = (faceMask & q.vertBit) != 0;
        if (!h && !v) {
            return TileKind.SINGLE;
        }
        if (h && !v) {
            return TileKind.HORIZONTAL;
        }
        if (!h) {
            return TileKind.VERTICAL;
        }
        boolean d = (faceMask & q.diagBit) != 0;
        return d ? TileKind.CENTER : TileKind.INNER_CORNER;
    }
}
