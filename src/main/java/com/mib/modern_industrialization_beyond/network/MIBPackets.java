package com.mib.modern_industrialization_beyond.network;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class MIBPackets {
    private static final List<Consumer<PayloadRegistrar>> EXTRA_REGISTRARS = new ArrayList<>();

    private MIBPackets() {}

    public static synchronized void registerExtra(Consumer<PayloadRegistrar> registrarConsumer) {
        EXTRA_REGISTRARS.add(registrarConsumer);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("4");
        registrar.playToServer(C2SSwitchControllerView.TYPE, C2SSwitchControllerView.STREAM_CODEC, C2SSwitchControllerView::handle);
        registrar.playToClient(
                S2CMachineStateSyncPacket.TYPE,
                S2CMachineStateSyncPacket.STREAM_CODEC,
                S2CMachineStateSyncPacket::handle);
        registrar.playToClient(
                S2CMemoryPagePacket.TYPE,
                S2CMemoryPagePacket.STREAM_CODEC,
                S2CMemoryPagePacket::handle);
        registrar.playToServer(
                C2SQueryMemoryPagePacket.TYPE,
                C2SQueryMemoryPagePacket.STREAM_CODEC,
                C2SQueryMemoryPagePacket::handle);
        registrar.playToServer(
                C2SUpdateConfigPacket.TYPE,
                C2SUpdateConfigPacket.STREAM_CODEC,
                C2SUpdateConfigPacket::handle);
        registrar.playToServer(
                C2STerminalActionPacket.TYPE,
                C2STerminalActionPacket.STREAM_CODEC,
                C2STerminalActionPacket::handle);
        registrar.playToClient(
                S2COpenEngineeringScreenPacket.TYPE,
                S2COpenEngineeringScreenPacket.STREAM_CODEC,
                S2COpenEngineeringScreenPacket::handle);
        registrar.playToClient(
                S2CHologramSyncPacket.TYPE,
                S2CHologramSyncPacket.STREAM_CODEC,
                S2CHologramSyncPacket::handle);
        registrar.playToClient(
                S2COpenVeinMapPacket.TYPE,
                S2COpenVeinMapPacket.STREAM_CODEC,
                S2COpenVeinMapPacket::handle);
        registrar.playToServer(
                C2SRequestVeinMapPacket.TYPE,
                C2SRequestVeinMapPacket.STREAM_CODEC,
                C2SRequestVeinMapPacket::handle);
        registrar.playToServer(
                C2SSaveVeinSurveyPacket.TYPE,
                C2SSaveVeinSurveyPacket.STREAM_CODEC,
                C2SSaveVeinSurveyPacket::handle);
        for (Consumer<PayloadRegistrar> extra : EXTRA_REGISTRARS) {
            extra.accept(registrar);
        }
    }
}
