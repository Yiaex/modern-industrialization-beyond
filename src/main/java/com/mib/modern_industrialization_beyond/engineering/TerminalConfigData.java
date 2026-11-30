package com.mib.modern_industrialization_beyond.engineering;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Persistent user settings stored on an Industrial Engineering Terminal item.
 */
public record TerminalConfigData(
        TerminalMode mode,
        ResourceLocation selectedMachineId,
        String selectedVariantId,
        TechTier targetTier,
        boolean useInventory,
        boolean useBackpacks,
        boolean useAe2,
        int maxBlocksPerTick,
        String facingOverride,
        int specialModuleLevel) {

    public static final TerminalConfigData DEFAULT = new TerminalConfigData(
            TerminalMode.PREVIEW,
            MIB.id("large_industrial_assembler"),
            "v2_standard",
            TechTier.MV,
            true,
            true,
            true,
            8,
            "auto",
            0);

    public TerminalConfigData(
            TerminalMode mode,
            ResourceLocation selectedMachineId,
            String selectedVariantId,
            TechTier targetTier,
            boolean useInventory,
            boolean useBackpacks,
            boolean useAe2,
            int maxBlocksPerTick) {
        this(mode, selectedMachineId, selectedVariantId, targetTier,
                useInventory, useBackpacks, useAe2, maxBlocksPerTick, "auto", 0);
    }

    public TerminalConfigData {
        if (mode == null) mode = TerminalMode.PREVIEW;
        if (selectedMachineId == null) selectedMachineId = MIB.id("large_industrial_assembler");
        if (selectedVariantId == null || selectedVariantId.isBlank()) selectedVariantId = "v2_standard";
        if (targetTier == null) targetTier = TechTier.MV;
        maxBlocksPerTick = Math.max(1, Math.min(16, maxBlocksPerTick));
        facingOverride = normalizeFacing(facingOverride);
        specialModuleLevel = Math.max(0, Math.min(5, specialModuleLevel));
    }

    private static String normalizeFacing(String raw) {
        if (raw == null || raw.isBlank()) return "auto";
        String low = raw.toLowerCase(Locale.ROOT);
        return switch (low) {
            case "north", "south", "east", "west" -> low;
            default -> "auto";
        };
    }

    public Direction resolveFacing(Direction fallback) {
        Direction safeFallback = (fallback != null && fallback.getAxis().isHorizontal()) ? fallback : Direction.NORTH;
        return switch (facingOverride) {
            case "north" -> Direction.NORTH;
            case "south" -> Direction.SOUTH;
            case "east" -> Direction.EAST;
            case "west" -> Direction.WEST;
            default -> safeFallback;
        };
    }

    public String nextFacingOverride() {
        return switch (facingOverride) {
            case "auto" -> "north";
            case "north" -> "east";
            case "east" -> "south";
            case "south" -> "west";
            default -> "auto";
        };
    }

    public static final Codec<TerminalConfigData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            TerminalMode.CODEC.fieldOf("mode").forGetter(TerminalConfigData::mode),
            ResourceLocation.CODEC.fieldOf("machine").forGetter(TerminalConfigData::selectedMachineId),
            Codec.STRING.fieldOf("variant").forGetter(TerminalConfigData::selectedVariantId),
            Codec.STRING.xmap(s -> TechTier.byName(s).orElse(TechTier.MV), TechTier::idName)
                    .fieldOf("tier").forGetter(TerminalConfigData::targetTier),
            Codec.BOOL.fieldOf("use_inv").forGetter(TerminalConfigData::useInventory),
            Codec.BOOL.fieldOf("use_bp").forGetter(TerminalConfigData::useBackpacks),
            Codec.BOOL.fieldOf("use_ae2").forGetter(TerminalConfigData::useAe2),
            Codec.INT.fieldOf("bpt").forGetter(TerminalConfigData::maxBlocksPerTick),
            Codec.STRING.optionalFieldOf("facing", "auto").forGetter(TerminalConfigData::facingOverride),
            Codec.INT.optionalFieldOf("special_level", 0).forGetter(TerminalConfigData::specialModuleLevel)
    ).apply(inst, TerminalConfigData::new));

    public static final StreamCodec<ByteBuf, TerminalConfigData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TerminalConfigData decode(ByteBuf buf) {
            TerminalMode mode = TerminalMode.STREAM_CODEC.decode(buf);
            ResourceLocation machine = ResourceLocation.STREAM_CODEC.decode(buf);
            String variant = ByteBufCodecs.STRING_UTF8.decode(buf);
            TechTier tier = TechTier.byTierNumber(ByteBufCodecs.VAR_INT.decode(buf));
            boolean inv = ByteBufCodecs.BOOL.decode(buf);
            boolean bp = ByteBufCodecs.BOOL.decode(buf);
            boolean ae2 = ByteBufCodecs.BOOL.decode(buf);
            int bpt = ByteBufCodecs.VAR_INT.decode(buf);
            String facing = ByteBufCodecs.STRING_UTF8.decode(buf);
            int specialLvl = ByteBufCodecs.VAR_INT.decode(buf);
            return new TerminalConfigData(mode, machine, variant, tier, inv, bp, ae2, bpt, facing, specialLvl);
        }

        @Override
        public void encode(ByteBuf buf, TerminalConfigData v) {
            TerminalMode.STREAM_CODEC.encode(buf, v.mode);
            ResourceLocation.STREAM_CODEC.encode(buf, v.selectedMachineId);
            ByteBufCodecs.STRING_UTF8.encode(buf, v.selectedVariantId);
            ByteBufCodecs.VAR_INT.encode(buf, v.targetTier.tierNumber());
            ByteBufCodecs.BOOL.encode(buf, v.useInventory);
            ByteBufCodecs.BOOL.encode(buf, v.useBackpacks);
            ByteBufCodecs.BOOL.encode(buf, v.useAe2);
            ByteBufCodecs.VAR_INT.encode(buf, v.maxBlocksPerTick);
            ByteBufCodecs.STRING_UTF8.encode(buf, v.facingOverride);
            ByteBufCodecs.VAR_INT.encode(buf, v.specialModuleLevel);
        }
    };

    public TerminalConfigData withMode(TerminalMode nextMode) {
        return new TerminalConfigData(nextMode, selectedMachineId, selectedVariantId, targetTier,
                useInventory, useBackpacks, useAe2, maxBlocksPerTick, facingOverride, specialModuleLevel);
    }

    public TerminalConfigData withSelection(ResourceLocation machine, String variant, TechTier tier) {
        return new TerminalConfigData(mode, machine, variant, tier,
                useInventory, useBackpacks, useAe2, maxBlocksPerTick, facingOverride, specialModuleLevel);
    }

    public TerminalConfigData withSources(boolean inv, boolean bp, boolean ae2, int bpt) {
        return new TerminalConfigData(mode, selectedMachineId, selectedVariantId, targetTier,
                inv, bp, ae2, bpt, facingOverride, specialModuleLevel);
    }

    public TerminalConfigData withFacingOverride(String nextFacing) {
        return new TerminalConfigData(mode, selectedMachineId, selectedVariantId, targetTier,
                useInventory, useBackpacks, useAe2, maxBlocksPerTick, nextFacing, specialModuleLevel);
    }

    public TerminalConfigData withSpecialModuleLevel(int nextLevel) {
        return new TerminalConfigData(mode, selectedMachineId, selectedVariantId, targetTier,
                useInventory, useBackpacks, useAe2, maxBlocksPerTick, facingOverride, nextLevel);
    }

    /**
     * Validates and sanitizes this terminal configuration directly against {@link com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry}:
     * - Replaces any obsolete/unknown machineId with the first active registered definition.
     * - Replaces any deprecated {@code legacy_v1} or invalid variantId with the active public default variant.
     * - Clamps {@code targetTier} to at least {@code def.minTier()}.
     */
    public TerminalConfigData sanitize() {
        var def = com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry.get(selectedMachineId);
        if (def == null) {
            var all = com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry.allUnifiedOrdered();
            if (all.isEmpty()) {
                return this;
            }
            def = all.getFirst();
        }
        var pubVar = def.getPublicVariant(selectedVariantId);
        if (pubVar == null) {
            pubVar = def.defaultVariant();
        }
        TechTier safeTier = targetTier.isAtLeast(def.minTier()) ? targetTier : def.minTier();
        if (def.machineId().equals(selectedMachineId)
                && pubVar.variantId().equals(selectedVariantId)
                && safeTier == targetTier) {
            return this;
        }
        return withSelection(def.machineId(), pubVar.variantId(), safeTier);
    }
}
