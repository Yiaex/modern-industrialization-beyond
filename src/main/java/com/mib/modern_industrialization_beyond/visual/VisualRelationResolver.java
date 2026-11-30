package com.mib.modern_industrialization_beyond.visual;

import com.mib.modern_industrialization_beyond.config.MIBClientConfig;
import org.jetbrains.annotations.Nullable;

/**
 * Deterministic, strictly symmetric 3-state visual relation resolver between any two adjacent
 * structural blocks on a shared exposed face:
 * - {@link Kind#FULL_CONNECT}: identical base material (seamless borderless CTM).
 * - {@link Kind#TRANSITION_CONNECT}: compatible heterogeneous structural blocks (preserves BOTH
 *   blocks' distinct base textures & tier identities while emitting an industrial border trim).
 * - {@link Kind#NONE}: incompatible or non-structural neighbor (completely isolated).
 *
 * Symmetry invariant: {@code resolve(a, b).equals(resolve(b, a))} ALWAYS holds for every pair (a, b),
 * preventing bidirectional border conflicts across chunk boundaries and block faces.
 */
public final class VisualRelationResolver {
    public enum Kind {
        NONE,
        FULL_CONNECT,
        TRANSITION_CONNECT
    }

    public record Relation(Kind kind, @Nullable TransitionGroup.Style transitionStyle) {
        public static final Relation NONE = new Relation(Kind.NONE, null);
        public static final Relation FULL = new Relation(Kind.FULL_CONNECT, null);

        public static Relation transition(TransitionGroup.Style style) {
            return new Relation(Kind.TRANSITION_CONNECT, style);
        }

        public boolean isFullConnect() {
            return kind == Kind.FULL_CONNECT;
        }

        public boolean isTransition() {
            return kind == Kind.TRANSITION_CONNECT && transitionStyle != null;
        }
    }

    private VisualRelationResolver() {}

    public static Relation resolve(@Nullable SurfaceMaterialProfile a, @Nullable SurfaceMaterialProfile b) {
        return resolve(a, null, b, null, MIBClientConfig.isCrossMaterialTransitionsEnabled());
    }

    public static Relation resolve(
            @Nullable SurfaceMaterialProfile a,
            @Nullable SurfaceMaterialProfile b,
            boolean allowCrossMaterialTransitions) {
        return resolve(a, null, b, null, allowCrossMaterialTransitions);
    }

    /**
     * Authoritative 3-layer visual connection resolver distinguishing:
     * 1. Block surface material identity ({@code materialId}),
     * 2. Multiblock structure ownership ({@link StructureOwnerId}) — ALWAYS enforced so adjacent
     *    independent multiblocks NEVER merge via FULL_CONNECT,
     * 3. Optional cross-material transition overlays ({@link TransitionGroup}), controlled by
     *    {@link MIBClientConfig#isCrossMaterialTransitionsEnabled()} ({@code cross_material_transitions}, default {@code false}).
     */
    public static Relation resolve(
            @Nullable SurfaceMaterialProfile a,
            @Nullable StructureOwnerId ownerA,
            @Nullable SurfaceMaterialProfile b,
            @Nullable StructureOwnerId ownerB) {
        return resolve(a, ownerA, b, ownerB, MIBClientConfig.isCrossMaterialTransitionsEnabled());
    }

    public static Relation resolve(
            @Nullable SurfaceMaterialProfile a,
            @Nullable StructureOwnerId ownerA,
            @Nullable SurfaceMaterialProfile b,
            @Nullable StructureOwnerId ownerB,
            boolean allowCrossMaterialTransitions) {
        if (a == null || b == null) {
            return Relation.NONE;
        }

        // 1. Cross-structure boundary isolation (strictly symmetric, ALWAYS enforced!).
        //    Two distinct formed multiblocks (or a formed multiblock beside an unowned block)
        //    NEVER merge via FULL_CONNECT, even when sharing identical casing materials.
        //    When cross_material_transitions=false, returns Relation.NONE so both blocks retain
        //    their own crisp original outer frames with zero added dark/colored seam overlay.
        if (!java.util.Objects.equals(ownerA, ownerB)) {
            return allowCrossMaterialTransitions
                    ? Relation.transition(TransitionGroup.Style.STRUCTURE_SEAM)
                    : Relation.NONE;
        }

        // 2. FULL_CONNECT: exact same surface materialId within the SAME structure (or both unowned).
        //    Functional modules keep their own standalone borders even beside identical modules
        //    so distinct gearboxes/coils remain crisp unless they are casings, frames, or glass.
        if (a.materialId().equals(b.materialId())) {
            if (a.renderStrategy() == SurfaceMaterialProfile.RenderStrategy.NATIVE_SPRITE_TRANSITION_ONLY) {
                return Relation.NONE;
            }
            return Relation.FULL;
        }

        // 3. Cross-material transition overlays gated by cross_material_transitions (default: false).
        //    When disabled, differing adjacent blocks cleanly render their own original materials.
        if (!allowCrossMaterialTransitions) {
            return Relation.NONE;
        }

        // 2. TRANSITION_CONNECT: symmetric transition matrix on (groupA, groupB)
        TransitionGroup ga = a.transitionGroup();
        TransitionGroup gb = b.transitionGroup();

        // Glass <-> any structural metal/frame/hatch/glass gets crisp metallic window mullion & gasket
        if (ga == TransitionGroup.STRUCTURAL_GLASS || gb == TransitionGroup.STRUCTURAL_GLASS) {
            TransitionGroup other = (ga == TransitionGroup.STRUCTURAL_GLASS) ? gb : ga;
            if (other == TransitionGroup.CASING_METAL
                    || other == TransitionGroup.MI_NATIVE_CASING
                    || other == TransitionGroup.LOAD_FRAME
                    || other == TransitionGroup.HATCH_PORT
                    || other == TransitionGroup.STRUCTURAL_GLASS) {
                return Relation.transition(TransitionGroup.Style.GLASS_WINDOW_FRAME);
            }
            return Relation.NONE;
        }

        // Load-bearing frame / MI pipe casing <-> casing/hatch/module/other frame gets bolted steel flange
        if (ga == TransitionGroup.LOAD_FRAME || gb == TransitionGroup.LOAD_FRAME) {
            TransitionGroup other = (ga == TransitionGroup.LOAD_FRAME) ? gb : ga;
            if (other == TransitionGroup.CASING_METAL
                    || other == TransitionGroup.MI_NATIVE_CASING
                    || other == TransitionGroup.HATCH_PORT
                    || other == TransitionGroup.FUNCTIONAL_MODULE
                    || other == TransitionGroup.LOAD_FRAME) {
                return Relation.transition(TransitionGroup.Style.STRUCTURAL_FLANGE);
            }
            return Relation.NONE;
        }

        // Functional module / coil / parallel core / processor <-> casing/hatch gets flush mounting bezel
        if (ga == TransitionGroup.FUNCTIONAL_MODULE || gb == TransitionGroup.FUNCTIONAL_MODULE) {
            TransitionGroup other = (ga == TransitionGroup.FUNCTIONAL_MODULE) ? gb : ga;
            if (other == TransitionGroup.CASING_METAL
                    || other == TransitionGroup.MI_NATIVE_CASING
                    || other == TransitionGroup.HATCH_PORT) {
                return Relation.transition(TransitionGroup.Style.MODULE_MOUNT);
            }
            return Relation.NONE;
        }

        // Hatch <-> different casing or different hatch gets recessed embedded hatch bezel
        if (ga == TransitionGroup.HATCH_PORT || gb == TransitionGroup.HATCH_PORT) {
            TransitionGroup other = (ga == TransitionGroup.HATCH_PORT) ? gb : ga;
            if (other == TransitionGroup.CASING_METAL
                    || other == TransitionGroup.MI_NATIVE_CASING
                    || other == TransitionGroup.HATCH_PORT) {
                return Relation.transition(TransitionGroup.Style.HATCH_BEZEL);
            }
            return Relation.NONE;
        }

        // Different metal casings (e.g., LV beside MV, or MIB IV hull beside MI Clean Stainless)
        // NEVER merge base colors; emit clean machined metallic splice strip along the seam!
        if ((ga == TransitionGroup.CASING_METAL || ga == TransitionGroup.MI_NATIVE_CASING)
                && (gb == TransitionGroup.CASING_METAL || gb == TransitionGroup.MI_NATIVE_CASING)) {
            return Relation.transition(TransitionGroup.Style.METAL_SPLICE);
        }

        return Relation.NONE;
    }
}
