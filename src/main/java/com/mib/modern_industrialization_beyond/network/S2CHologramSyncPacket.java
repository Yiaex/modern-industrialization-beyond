package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Instructs the client's World Hologram Projection Manager to project or clear a multiblock hologram.
 */
public record S2CHologramSyncPacket(
        boolean enabled,
        ResourceLocation machineId,
        String variantId,
        BlockPos controllerPos,
        Direction facing,
        TechTier tier) implements CustomPacketPayload {

    public static final Type<S2CHologramSyncPacket> TYPE = new Type<>(MIB.id("s2c_hologram_sync"));

    public static final StreamCodec<ByteBuf, S2CHologramSyncPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, S2CHologramSyncPacket::enabled,
            ResourceLocation.STREAM_CODEC, S2CHologramSyncPacket::machineId,
            ByteBufCodecs.STRING_UTF8, S2CHologramSyncPacket::variantId,
            BlockPos.STREAM_CODEC, S2CHologramSyncPacket::controllerPos,
            Direction.STREAM_CODEC, S2CHologramSyncPacket::facing,
            ByteBufCodecs.VAR_INT.map(TechTier::byTierNumber, TechTier::tierNumber), S2CHologramSyncPacket::tier,
            S2CHologramSyncPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(S2CHologramSyncPacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientEngineeringHooks.syncHologram(
                pkt.enabled, pkt.machineId, pkt.variantId, pkt.controllerPos, pkt.facing, pkt.tier));
    }
}
