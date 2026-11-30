package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMachineMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SUpdateConfigPacket(
        int containerId,
        boolean enabled,
        int maxParallelLimit,
        int maxThreadsLimit,
        long powerCapEuPerTick,
        boolean autoLubricant,
        int schedulingPolicyOrdinal,
        String lockedRecipeId) implements CustomPacketPayload {

    public static final Type<C2SUpdateConfigPacket> TYPE = new Type<>(MIB.id("c2s_update_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2SUpdateConfigPacket> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.containerId);
                buf.writeBoolean(p.enabled);
                buf.writeVarInt(p.maxParallelLimit);
                buf.writeVarInt(p.maxThreadsLimit);
                buf.writeVarLong(p.powerCapEuPerTick);
                buf.writeBoolean(p.autoLubricant);
                buf.writeVarInt(p.schedulingPolicyOrdinal);
                buf.writeUtf(p.lockedRecipeId, 256);
            },
            buf -> new C2SUpdateConfigPacket(
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarLong(),
                    buf.readBoolean(),
                    buf.readVarInt(),
                    buf.readUtf(256)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(C2SUpdateConfigPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer
                    && serverPlayer.containerMenu instanceof BeyondMachineMenu menu
                    && menu.containerId == packet.containerId()) {
                menu.handleConfigUpdate(serverPlayer, packet);
            }
        });
    }
}
