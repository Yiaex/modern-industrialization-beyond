package com.mib.modern_industrialization_beyond.visual;

import com.mib.modern_industrialization_beyond.MIB;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Connected-texture compatibility groups shared across MIB Visual Frames, MI/MIB machine hulls,
 * small electric machines, large multiblock controllers, and multiblock hatches.
 *
 * Connection decisions are strictly group-based (never raw block-ID equality):
 * two adjacent blocks connect if and only if both resolve to a non-null {@link ConnectionGroup}
 * and {@link #connectsWith(ConnectionGroup)} returns {@code true}.
 */
public enum ConnectionGroup {
    STANDARD_INDUSTRIAL("standard_industrial"),
    REINFORCED_INDUSTRIAL("reinforced_industrial"),
    HITECH_INDUSTRIAL("hitech_industrial"),
    PRECISION_INDUSTRIAL("precision_industrial"),
    QUANTUM_INDUSTRIAL("quantum_industrial"),
    SPACETIME_INDUSTRIAL("spacetime_industrial");

    private final String id;

    ConnectionGroup(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public ResourceLocation resourceId() {
        return MIB.id(id);
    }

    public Component displayName() {
        return Component.translatable("visual_group." + MIB.ID + "." + id);
    }

    /**
     * Two surfaces form a continuous connected texture iff they belong to the exact same
     * industrial connection group (preventing unintended seams/bleeding across incompatible styles).
     */
    public boolean connectsWith(@Nullable ConnectionGroup other) {
        return other != null && this == other;
    }

    @Nullable
    public static ConnectionGroup byId(@Nullable String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        for (ConnectionGroup g : values()) {
            if (g.id.equals(id)) {
                return g;
            }
        }
        return null;
    }
}
