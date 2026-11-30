package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMachineMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2CMachineStateSyncPacket(int containerId, MachineStateSnapshot snapshot) implements CustomPacketPayload {
    public static final Type<S2CMachineStateSyncPacket> TYPE = new Type<>(MIB.id("s2c_machine_state_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2CMachineStateSyncPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            S2CMachineStateSyncPacket::containerId,
            MachineStateSnapshot.STREAM_CODEC,
            S2CMachineStateSyncPacket::snapshot,
            S2CMachineStateSyncPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(S2CMachineStateSyncPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() != null
                    && context.player().containerMenu instanceof BeyondMachineMenu menu
                    && menu.containerId == packet.containerId()) {
                menu.applyClientStateSnapshot(packet.snapshot());
            }
        });
    }
}
