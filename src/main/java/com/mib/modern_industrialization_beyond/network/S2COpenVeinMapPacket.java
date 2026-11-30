package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.prospecting.VeinMapSnapshot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2COpenVeinMapPacket(VeinMapSnapshot snapshot) implements CustomPacketPayload {
    public static final Type<S2COpenVeinMapPacket> TYPE = new Type<>(MIB.id("s2c_open_vein_map"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2COpenVeinMapPacket> STREAM_CODEC =
            VeinMapSnapshot.STREAM_CODEC.map(S2COpenVeinMapPacket::new, S2COpenVeinMapPacket::snapshot);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(S2COpenVeinMapPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientEngineeringHooks.openVeinMap(packet.snapshot()));
    }
}
