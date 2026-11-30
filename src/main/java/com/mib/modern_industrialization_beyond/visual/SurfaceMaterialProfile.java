package com.mib.modern_industrialization_beyond.visual;

import com.mib.modern_industrialization_beyond.MIB;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Unified surface visual profile for any MIB or verified MI native structural block.
 *
 * Strictly separates THREE orthogonal responsibilities (fixing the 0.2.6 tier convergence bug):
 * 1. {@code materialId} + {@code renderStrategy} + {@code ctmPrefix}: determines the block's OWN
 *    base appearance (NEVER overwritten by connection groups or transitions!).
 * 2. {@code connectionGroup}: determines which surfaces may form FULL_CONNECT seamless plating
 *    (only when both share the same {@code materialId}, or explicitly share an identical frame body).
 * 3. {@code transitionGroup} + {@code transitionPriority}: determines deterministic, symmetric
 *    industrial border transitions ({@link TransitionGroup.Style}) between heterogeneous blocks.
 */
public record SurfaceMaterialProfile(
        String materialId,
        RenderStrategy renderStrategy,
        @Nullable String ctmTextureFolder,
        @Nullable ConnectionGroup connectionGroup,
        TransitionGroup transitionGroup,
        int transitionPriority,
        boolean translucentOrCutout) {

    public enum RenderStrategy {
        /** Uses dedicated 5-tile CTM pixel art at textures/block/ctm/<folder>/{single,horizontal,vertical,center,inner_corner}.png. */
        DEDICATED_5TILE_CTM,
        /** Preserves 100% of the block's native MI/original sprite, applying interior-UV seamless CTM on connected edges + transitions. */
        NATIVE_SPRITE_CTM,
        /** Preserves 100% of the block's original BakedModel quads untouched, only layering transparent industrial transition edge trims. */
        NATIVE_SPRITE_TRANSITION_ONLY
    }

    /** CTM sprite resource path (only valid for {@link RenderStrategy#DEDICATED_5TILE_CTM}). */
    @Nullable
    public ResourceLocation ctmTexture(ConnectedTextureMask.TileKind kind) {
        if (ctmTextureFolder == null || ctmTextureFolder.isEmpty()) {
            return null;
        }
        return MIB.id("block/ctm/" + ctmTextureFolder + "/" + kind.suffix());
    }
}
