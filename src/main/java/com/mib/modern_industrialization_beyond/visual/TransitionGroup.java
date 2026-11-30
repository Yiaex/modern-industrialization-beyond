package com.mib.modern_industrialization_beyond.visual;

import com.mib.modern_industrialization_beyond.MIB;
import net.minecraft.resources.ResourceLocation;

/**
 * Semantic surface category used to determine symmetric border transitions between heterogeneous
 * industrial structural blocks. Completely independent from base textures and tech tiers.
 */
public enum TransitionGroup {
    /** MIB replaceable visual frames, MIB tier hulls, and MI electric tier hulls. */
    CASING_METAL("casing_metal", 10),
    /** MI native multiblock casings (bronze, steel, heatproof, frostproof, stainless, titanium, nuclear, iridium, bricks). */
    MI_NATIVE_CASING("mi_native_casing", 12),
    /** Multiblock I/O, energy, and pattern hatches. */
    HATCH_PORT("hatch_port", 20),
    /** Transparent reinforced industrial / reaction vessel glass. */
    STRUCTURAL_GLASS("structural_glass", 30),
    /** Load-bearing steel structural frames, conveyor trusses, and MI pipe casings. */
    LOAD_FRAME("load_frame", 25),
    /** Functional mechanical modules, coils, parallel cores, and multicore processors. */
    FUNCTIONAL_MODULE("functional_module", 28);

    private final String id;
    private final int priority;

    TransitionGroup(String id, int priority) {
        this.id = id;
        this.priority = priority;
    }

    public String id() {
        return id;
    }

    public int priority() {
        return priority;
    }

    /**
     * Bespoke industrial border overlay styles emitted along exposed coplanar seams between
     * compatible heterogeneous structural blocks. Each style has its own 4 directional 16x16
     * transparent-center edge sprites (top, bottom, left, right).
     */
    public enum Style {
        HATCH_BEZEL("hatch_bezel"),
        GLASS_WINDOW_FRAME("glass_window_frame"),
        STRUCTURAL_FLANGE("structural_flange"),
        MODULE_MOUNT("module_mount"),
        METAL_SPLICE("metal_splice"),
        STRUCTURE_SEAM("structure_seam");

        private final String id;

        Style(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        /** 1-based compact code (1..5) for bit-packed TransitionMask storage (0 = NONE). */
        public int code() {
            return ordinal() + 1;
        }

        public static Style fromCode(int code) {
            if (code <= 0 || code > values().length) {
                return null;
            }
            return values()[code - 1];
        }

        /** Edge overlay texture path (relative to textures/ without .png): top, bottom, left, or right. */
        public ResourceLocation edgeTexture(String edgeName) {
            return MIB.id("block/transitions/" + id + "/" + edgeName);
        }
    }
}
