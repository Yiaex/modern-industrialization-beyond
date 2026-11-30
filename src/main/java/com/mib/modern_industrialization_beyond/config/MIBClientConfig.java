package com.mib.modern_industrialization_beyond.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

/**
 * Client-side visual & performance configuration for MIB Display 2.0 and controller effects.
 */
public final class MIBClientConfig {
    public static final MIBClientConfig INSTANCE;
    public static final ModConfigSpec SPEC;

    public final ModConfigSpec.BooleanValue enableActiveMachineOverlays;
    public final ModConfigSpec.BooleanValue crossMaterialTransitions;
    public final ModConfigSpec.DoubleValue hologramOpacity;
    public final ModConfigSpec.IntValue hologramMaxRenderDistance;
    public final ModConfigSpec.BooleanValue hologramHideCorrectDefault;

    static {
        Pair<MIBClientConfig, ModConfigSpec> pair = new ModConfigSpec.Builder().configure(MIBClientConfig::new);
        INSTANCE = pair.getLeft();
        SPEC = pair.getRight();
    }

    private MIBClientConfig(ModConfigSpec.Builder builder) {
        builder.push("visuals");
        enableActiveMachineOverlays = builder
                .comment("Enable glowing active-state controller visual effects.")
                .define("enableActiveMachineOverlays", true);
        crossMaterialTransitions = builder
                .comment("Enable automatic cross-material transition borders/seams between differing structural block types. "
                        + "Default false: same-material CTM and multiblock boundary isolation stay active while differing "
                        + "adjacent blocks render their own clean original textures with zero extra transition overlays.")
                .define("cross_material_transitions", false);
        builder.pop();

        builder.push("hologram");
        hologramOpacity = builder
                .comment("Default opacity of in-world multiblock hologram ghost blocks (0.15 to 1.0).")
                .defineInRange("hologramOpacity", 0.55, 0.15, 1.0);
        hologramMaxRenderDistance = builder
                .comment("Maximum render distance (blocks) for in-world multiblock holograms.")
                .defineInRange("hologramMaxRenderDistance", 64, 16, 128);
        hologramHideCorrectDefault = builder
                .comment("Hide already-correct blocks in world hologram by default.")
                .define("hologramHideCorrectDefault", false);
        builder.pop();
    }

    /**
     * Thread-safe & server/unit-test-safe accessor for {@code cross_material_transitions} (defaults to {@code false}
     * before client config finishes loading or on dedicated servers).
     */
    public static boolean isCrossMaterialTransitionsEnabled() {
        return SPEC.isLoaded() && INSTANCE.crossMaterialTransitions.get();
    }
}
