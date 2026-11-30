package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.prospecting.ProspectingToolItem;
import com.mib.modern_industrialization_beyond.prospecting.VeinMapScanner;
import com.mib.modern_industrialization_beyond.prospecting.VeinMapSnapshot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SRequestVeinMapPacket(int zoomLevel, int yMode, int bandIndex) implements CustomPacketPayload {
    public static final Type<C2SRequestVeinMapPacket> TYPE = new Type<>(MIB.id("c2s_request_vein_map"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2SRequestVeinMapPacket> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.zoomLevel);
                buf.writeVarInt(p.yMode);
                buf.writeVarInt(p.bandIndex);
            },
            buf -> new C2SRequestVeinMapPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(C2SRequestVeinMapPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                ProspectingToolItem.Tier tier = VeinMapScanner.findHeldProspectorTier(player);
                if (tier == null) return;
                VeinMapSnapshot snap = VeinMapScanner.scan(
                        player.serverLevel(), player, tier, packet.zoomLevel(), packet.yMode(), packet.bandIndex());
                PacketDistributor.sendToPlayer(player, new S2COpenVeinMapPacket(snap));
            }
        });
    }
}
