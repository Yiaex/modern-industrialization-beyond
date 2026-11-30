package com.mib.modern_industrialization_beyond.visual;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.Nullable;

/**
 * Authoritative specification of MIB's replaceable Machine Visual Frame profiles.
 *
 * Visual Frame Profiles decouple machine appearance (metallic shell, CTM group, trim styling)
 * from functional mechanics (voltage tier, EU consumption, recipes, processing speed, storage).
 * When placed physically as multiblock outer structure blocks, each frame also carries an explicit
 * {@link TechTier} structural rating so illegal low-tier materials can never bypass validation.
 */
public enum VisualFrameProfile {
    STANDARD_INDUSTRIAL(
            "standard_industrial",
            "standard_industrial_frame",
            ConnectionGroup.STANDARD_INDUSTRIAL,
            TechTier.LV,
            MapColor.METAL,
            5.0f, 10.0f),
    REINFORCED_INDUSTRIAL(
            "reinforced_industrial",
            "reinforced_industrial_frame",
            ConnectionGroup.REINFORCED_INDUSTRIAL,
            TechTier.HV,
            MapColor.COLOR_GRAY,
            6.5f, 16.0f),
    HITECH_INDUSTRIAL(
            "hitech_industrial",
            "hitech_industrial_frame",
            ConnectionGroup.HITECH_INDUSTRIAL,
            TechTier.IV,
            MapColor.COLOR_BLUE,
            7.5f, 24.0f),
    PRECISION_INDUSTRIAL(
            "precision_industrial",
            "precision_industrial_frame",
            ConnectionGroup.PRECISION_INDUSTRIAL,
            TechTier.ZPM,
            MapColor.COLOR_LIGHT_BLUE,
            8.5f, 40.0f),
    QUANTUM_INDUSTRIAL(
            "quantum_industrial",
            "quantum_industrial_frame",
            ConnectionGroup.QUANTUM_INDUSTRIAL,
            TechTier.QT,
            MapColor.COLOR_PURPLE,
            10.0f, 1200.0f),
    SPACETIME_INDUSTRIAL(
            "spacetime_industrial",
            "spacetime_industrial_frame",
            ConnectionGroup.SPACETIME_INDUSTRIAL,
            TechTier.ST,
            MapColor.COLOR_BLACK,
            12.0f, 6000.0f);

    private final String id;
    private final String blockPath;
    private final ConnectionGroup connectionGroup;
    private final TechTier structuralTier;
    private final MapColor mapColor;
    private final float destroyTime;
    private final float explosionResistance;

    VisualFrameProfile(
            String id,
            String blockPath,
            ConnectionGroup connectionGroup,
            TechTier structuralTier,
            MapColor mapColor,
            float destroyTime,
            float explosionResistance) {
        this.id = id;
        this.blockPath = blockPath;
        this.connectionGroup = connectionGroup;
        this.structuralTier = structuralTier;
        this.mapColor = mapColor;
        this.destroyTime = destroyTime;
        this.explosionResistance = explosionResistance;
    }

    public String id() {
        return id;
    }

    public ResourceLocation casingKey() {
        return MIB.id(id);
    }

    public String blockPath() {
        return blockPath;
    }

    public ResourceLocation blockId() {
        return MIB.id(blockPath);
    }

    public ConnectionGroup connectionGroup() {
        return connectionGroup;
    }

    public TechTier structuralTier() {
        return structuralTier;
    }

    public MapColor mapColor() {
        return mapColor;
    }

    public float destroyTime() {
        return destroyTime;
    }

    public float explosionResistance() {
        return explosionResistance;
    }

    public Component displayName() {
        return Component.translatable("block." + MIB.ID + "." + blockPath);
    }

    /** CTM sprite resource path (relative to textures/ without .png) for the given tile kind. */
    public ResourceLocation ctmTexture(ConnectedTextureMask.TileKind kind) {
        return MIB.id("block/ctm/" + id + "/" + kind.suffix());
    }

    public static VisualFrameProfile defaultForTier(TechTier tier) {
        return switch (tier) {
            case LV, MV -> STANDARD_INDUSTRIAL;
            case HV -> REINFORCED_INDUSTRIAL;
            case EV, IV -> HITECH_INDUSTRIAL;
            case LUV, ZPM -> PRECISION_INDUSTRIAL;
            case QT -> QUANTUM_INDUSTRIAL;
            case ST -> SPACETIME_INDUSTRIAL;
        };
    }

    @Nullable
    public static VisualFrameProfile byId(@Nullable String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        for (VisualFrameProfile p : values()) {
            if (p.id.equals(id) || p.blockPath.equals(id) || p.casingKey().toString().equals(id)) {
                return p;
            }
        }
        return null;
    }

    @Nullable
    public static VisualFrameProfile byCasingKey(@Nullable ResourceLocation key) {
        if (key == null) {
            return null;
        }
        for (VisualFrameProfile p : values()) {
            if (p.casingKey().equals(key)) {
                return p;
            }
        }
        return null;
    }
}
