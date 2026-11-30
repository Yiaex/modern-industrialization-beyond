package com.mib.modern_industrialization_beyond.multiblock;

import aztech.modern_industrialization.machines.multiblocks.HatchType;
import aztech.modern_industrialization.machines.multiblocks.HatchTypes;
import com.mib.modern_industrialization_beyond.MIB;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Registers custom Modern Industrialization: Beyond hatch types into MI's HatchTypes registry.
 */
public final class MIBHatchTypes {
    public static HatchType ME_PATTERN_HATCH;
    public static HatchType LUBRICANT_HATCH;

    private static boolean initialized = false;

    private MIBHatchTypes() {}

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        ME_PATTERN_HATCH = registerOrGet(MIB.id("me_pattern_hatch"), "hatch." + MIB.ID + ".me_pattern_hatch");
        LUBRICANT_HATCH = registerOrGet(MIB.id("lubricant_hatch"), "hatch." + MIB.ID + ".lubricant_hatch");
    }

    private static HatchType registerOrGet(ResourceLocation id, String translationKey) {
        try {
            return HatchTypes.get(id);
        } catch (IllegalArgumentException ignored) {
            return HatchTypes.register(id, Component.translatable(translationKey));
        }
    }
}
