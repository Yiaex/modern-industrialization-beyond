package com.mib.modern_industrialization_beyond.integration.ae2;

import com.mib.modern_industrialization_beyond.MIB;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2CPatternHatchSyncPacket(int containerId, PatternHatchSnapshot snapshot) implements CustomPacketPayload {
    public static final Type<S2CPatternHatchSyncPacket> TYPE = new Type<>(MIB.id("s2c_pattern_hatch_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2CPatternHatchSyncPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            S2CPatternHatchSyncPacket::containerId,
            PatternHatchSnapshot.STREAM_CODEC,
            S2CPatternHatchSyncPacket::snapshot,
            S2CPatternHatchSyncPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(S2CPatternHatchSyncPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() != null
                    && context.player().containerMenu instanceof MEPatternHatchMenu menu
                    && menu.containerId == packet.containerId()) {
                menu.applyClientSnapshot(packet.snapshot());
            }
        });
    }
}
