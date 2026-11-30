package com.mib.modern_industrialization_beyond.engineering;

import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Pure structural blueprint metadata stored on an Industrial Blueprint item.
 *
 * HARD SECURITY INVARIANT:
 * Strictly stores ONLY structural geometry/tier/hatch layout metadata.
 * NEVER stores process memory, inventories, fluids, energy, AE2 patterns, or network credentials.
 */
public record BlueprintData(
        ResourceLocation machineId,
        int structureVersion,
        String variantId,
        TechTier casingTier,
        TechTier coreTier,
        String facingName,
        Map<String, String> hatchOverrides) {

    public BlueprintData {
        if (variantId == null || variantId.isBlank()) variantId = "v2_standard";
        if (casingTier == null) casingTier = TechTier.MV;
        if (coreTier == null) coreTier = casingTier;
        if (facingName == null || facingName.isBlank()) facingName = "north";
        hatchOverrides = hatchOverrides == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(hatchOverrides));
    }

    public Direction facing() {
        Direction dir = Direction.byName(facingName);
        return (dir != null && dir.getAxis().isHorizontal()) ? dir : Direction.NORTH;
    }

    public static final Codec<BlueprintData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            ResourceLocation.CODEC.fieldOf("machine_id").forGetter(BlueprintData::machineId),
            Codec.INT.fieldOf("version").forGetter(BlueprintData::structureVersion),
            Codec.STRING.fieldOf("variant_id").forGetter(BlueprintData::variantId),
            Codec.STRING.xmap(s -> TechTier.byName(s).orElse(TechTier.MV), TechTier::idName)
                    .fieldOf("casing_tier").forGetter(BlueprintData::casingTier),
            Codec.STRING.xmap(s -> TechTier.byName(s).orElse(TechTier.MV), TechTier::idName)
                    .fieldOf("core_tier").forGetter(BlueprintData::coreTier),
            Codec.STRING.fieldOf("facing").forGetter(BlueprintData::facingName),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("hatches", Map.of())
                    .forGetter(BlueprintData::hatchOverrides)
    ).apply(inst, BlueprintData::new));

    public static final StreamCodec<ByteBuf, BlueprintData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public BlueprintData decode(ByteBuf buf) {
            ResourceLocation id = ResourceLocation.STREAM_CODEC.decode(buf);
            int ver = ByteBufCodecs.VAR_INT.decode(buf);
            String variant = ByteBufCodecs.STRING_UTF8.decode(buf);
            TechTier casing = TechTier.byTierNumber(ByteBufCodecs.VAR_INT.decode(buf));
            TechTier core = TechTier.byTierNumber(ByteBufCodecs.VAR_INT.decode(buf));
            String facing = ByteBufCodecs.STRING_UTF8.decode(buf);
            int count = ByteBufCodecs.VAR_INT.decode(buf);
            Map<String, String> hatches = new LinkedHashMap<>();
            for (int i = 0; i < count; i++) {
                String k = ByteBufCodecs.STRING_UTF8.decode(buf);
                String v = ByteBufCodecs.STRING_UTF8.decode(buf);
                hatches.put(k, v);
            }
            return new BlueprintData(id, ver, variant, casing, core, facing, hatches);
        }

        @Override
        public void encode(ByteBuf buf, BlueprintData v) {
            ResourceLocation.STREAM_CODEC.encode(buf, v.machineId);
            ByteBufCodecs.VAR_INT.encode(buf, v.structureVersion);
            ByteBufCodecs.STRING_UTF8.encode(buf, v.variantId);
            ByteBufCodecs.VAR_INT.encode(buf, v.casingTier.tierNumber());
            ByteBufCodecs.VAR_INT.encode(buf, v.coreTier.tierNumber());
            ByteBufCodecs.STRING_UTF8.encode(buf, v.facingName);
            ByteBufCodecs.VAR_INT.encode(buf, v.hatchOverrides.size());
            for (var e : v.hatchOverrides.entrySet()) {
                ByteBufCodecs.STRING_UTF8.encode(buf, e.getKey());
                ByteBufCodecs.STRING_UTF8.encode(buf, e.getValue());
            }
        }
    };
}
