package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMachineMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SQueryMemoryPagePacket(
        int containerId,
        String searchQuery,
        int sortModeOrdinal,
        int requestedPage,
        int pageSize) implements CustomPacketPayload {

    public static final Type<C2SQueryMemoryPagePacket> TYPE = new Type<>(MIB.id("c2s_query_memory_page"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2SQueryMemoryPagePacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            C2SQueryMemoryPagePacket::containerId,
            ByteBufCodecs.stringUtf8(128),
            C2SQueryMemoryPagePacket::searchQuery,
            ByteBufCodecs.VAR_INT,
            C2SQueryMemoryPagePacket::sortModeOrdinal,
            ByteBufCodecs.VAR_INT,
            C2SQueryMemoryPagePacket::requestedPage,
            ByteBufCodecs.VAR_INT,
            C2SQueryMemoryPagePacket::pageSize,
            C2SQueryMemoryPagePacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(C2SQueryMemoryPagePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer
                    && serverPlayer.containerMenu instanceof BeyondMachineMenu menu
                    && menu.containerId == packet.containerId()) {
                menu.handleMemoryPageQuery(serverPlayer, packet);
            }
        });
    }
}
