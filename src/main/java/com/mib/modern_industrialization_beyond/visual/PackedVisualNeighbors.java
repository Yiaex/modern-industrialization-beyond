package com.mib.modern_industrialization_beyond.visual;

import com.mib.modern_industrialization_beyond.config.MIBClientConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

/**
 * Allocation-free bit-packed representation of all 6 faces' 8-neighbor FULL_CONNECT CTM masks
 * AND 4-edge TRANSITION_CONNECT styles ({@link TransitionGroup.Style}) for a single block.
 *
 * Bit layout:
 * - {@code ctmMasks}: 48 bits (6 faces x 8 bits), identical to {@link ConnectedTextureMask}.
 * - {@code transitionLow}: 48 bits for faces 0..3 (DOWN, UP, NORTH, SOUTH) -> 12 bits/face = 4 edges x 3 bits.
 * - {@code transitionHigh}: 24 bits for faces 4..5 (WEST, EAST) -> 12 bits/face = 4 edges x 3 bits.
 * Per-face 12-bit edge packing: bits 0..2 = UP, bits 3..5 = DOWN, bits 6..8 = LEFT, bits 9..11 = RIGHT.
 */
public record PackedVisualNeighbors(long ctmMasks, long transitionLow, int transitionHigh) {
    public static final PackedVisualNeighbors EMPTY = new PackedVisualNeighbors(0L, 0L, 0);

    public static final int EDGE_UP = 0;
    public static final int EDGE_DOWN = 1;
    public static final int EDGE_LEFT = 2;
    public static final int EDGE_RIGHT = 3;

    @FunctionalInterface
    public interface ProfileLookup {
        @Nullable
        SurfaceMaterialProfile profileAt(BlockPos pos);
    }

    @FunctionalInterface
    public interface OwnerLookup {
        @Nullable
        StructureOwnerId ownerAt(BlockPos pos);
    }

    public boolean hasAnyConnectionOrTransition() {
        return ctmMasks != 0L || transitionLow != 0L || transitionHigh != 0;
    }

    public int unpackCtmFaceMask(Direction face) {
        return ConnectedTextureMask.unpackFaceMask(ctmMasks, face);
    }

    public int unpackFaceTransitions(Direction face) {
        int f = face.get3DDataValue();
        if (f < 4) {
            return (int) ((transitionLow >>> (f * 12)) & 0xFFFL);
        }
        return (transitionHigh >>> ((f - 4) * 12)) & 0xFFF;
    }

    @Nullable
    public static TransitionGroup.Style edgeStyle(int faceTransitions12Bit, int edgeIndex) {
        int code = (faceTransitions12Bit >>> (edgeIndex * 3)) & 0x7;
        return TransitionGroup.Style.fromCode(code);
    }

    public static PackedVisualNeighbors compute(
            BlockPos pos,
            @Nullable SurfaceMaterialProfile self,
            ProfileLookup lookup) {
        return compute(pos, self, null, lookup, p -> null, MIBClientConfig.isCrossMaterialTransitionsEnabled());
    }

    public static PackedVisualNeighbors compute(
            BlockPos pos,
            @Nullable SurfaceMaterialProfile self,
            @Nullable StructureOwnerId selfOwner,
            ProfileLookup lookup,
            OwnerLookup ownerLookup) {
        return compute(pos, self, selfOwner, lookup, ownerLookup, MIBClientConfig.isCrossMaterialTransitionsEnabled());
    }

    public static PackedVisualNeighbors compute(
            BlockPos pos,
            @Nullable SurfaceMaterialProfile self,
            @Nullable StructureOwnerId selfOwner,
            ProfileLookup lookup,
            OwnerLookup ownerLookup,
            boolean allowCrossMaterialTransitions) {
        if (self == null) {
            return EMPTY;
        }
        long ctm = 0L;
        long tLow = 0L;
        int tHigh = 0;

        for (Direction face : Direction.values()) {
            int f = face.get3DDataValue();
            ConnectedTextureMask.FaceAxes axes = ConnectedTextureMask.axesFor(face);

            BlockPos upPos = pos.relative(axes.up());
            BlockPos downPos = pos.relative(axes.down());
            BlockPos leftPos = pos.relative(axes.left());
            BlockPos rightPos = pos.relative(axes.right());

            var relUp = VisualRelationResolver.resolve(self, selfOwner, lookup.profileAt(upPos), ownerLookup.ownerAt(upPos), allowCrossMaterialTransitions);
            var relDown = VisualRelationResolver.resolve(self, selfOwner, lookup.profileAt(downPos), ownerLookup.ownerAt(downPos), allowCrossMaterialTransitions);
            var relLeft = VisualRelationResolver.resolve(self, selfOwner, lookup.profileAt(leftPos), ownerLookup.ownerAt(leftPos), allowCrossMaterialTransitions);
            var relRight = VisualRelationResolver.resolve(self, selfOwner, lookup.profileAt(rightPos), ownerLookup.ownerAt(rightPos), allowCrossMaterialTransitions);

            int faceCtm = 0;
            if (relUp.isFullConnect()) faceCtm |= ConnectedTextureMask.BIT_UP;
            if (relDown.isFullConnect()) faceCtm |= ConnectedTextureMask.BIT_DOWN;
            if (relLeft.isFullConnect()) faceCtm |= ConnectedTextureMask.BIT_LEFT;
            if (relRight.isFullConnect()) faceCtm |= ConnectedTextureMask.BIT_RIGHT;

            if (relUp.isFullConnect() && relLeft.isFullConnect()) {
                BlockPos ulPos = pos.offset(axes.upLeftOffset());
                if (VisualRelationResolver.resolve(self, selfOwner, lookup.profileAt(ulPos), ownerLookup.ownerAt(ulPos), allowCrossMaterialTransitions).isFullConnect()) {
                    faceCtm |= ConnectedTextureMask.BIT_UP_LEFT;
                }
            }
            if (relUp.isFullConnect() && relRight.isFullConnect()) {
                BlockPos urPos = pos.offset(axes.upRightOffset());
                if (VisualRelationResolver.resolve(self, selfOwner, lookup.profileAt(urPos), ownerLookup.ownerAt(urPos), allowCrossMaterialTransitions).isFullConnect()) {
                    faceCtm |= ConnectedTextureMask.BIT_UP_RIGHT;
                }
            }
            if (relDown.isFullConnect() && relLeft.isFullConnect()) {
                BlockPos dlPos = pos.offset(axes.downLeftOffset());
                if (VisualRelationResolver.resolve(self, selfOwner, lookup.profileAt(dlPos), ownerLookup.ownerAt(dlPos), allowCrossMaterialTransitions).isFullConnect()) {
                    faceCtm |= ConnectedTextureMask.BIT_DOWN_LEFT;
                }
            }
            if (relDown.isFullConnect() && relRight.isFullConnect()) {
                BlockPos drPos = pos.offset(axes.downRightOffset());
                if (VisualRelationResolver.resolve(self, selfOwner, lookup.profileAt(drPos), ownerLookup.ownerAt(drPos), allowCrossMaterialTransitions).isFullConnect()) {
                    faceCtm |= ConnectedTextureMask.BIT_DOWN_RIGHT;
                }
            }
            ctm |= ((faceCtm & 0xFFL) << (f * 8));

            int faceTrans = 0;
            if (allowCrossMaterialTransitions) {
                if (relUp.isTransition()) faceTrans |= (relUp.transitionStyle().code() << (EDGE_UP * 3));
                if (relDown.isTransition()) faceTrans |= (relDown.transitionStyle().code() << (EDGE_DOWN * 3));
                if (relLeft.isTransition()) faceTrans |= (relLeft.transitionStyle().code() << (EDGE_LEFT * 3));
                if (relRight.isTransition()) faceTrans |= (relRight.transitionStyle().code() << (EDGE_RIGHT * 3));
            }

            if (f < 4) {
                tLow |= ((faceTrans & 0xFFFL) << (f * 12));
            } else {
                tHigh |= ((faceTrans & 0xFFF) << ((f - 4) * 12));
            }
        }
        return new PackedVisualNeighbors(ctm, tLow, tHigh);
    }
}
