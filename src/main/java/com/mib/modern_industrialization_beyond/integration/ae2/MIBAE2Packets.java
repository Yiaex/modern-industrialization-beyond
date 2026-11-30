package com.mib.modern_industrialization_beyond.integration.ae2;

import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers AE2-specific networking payloads strictly inside integration.ae2.
 */
public final class MIBAE2Packets {
    private MIBAE2Packets() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(
                S2CPatternHatchSyncPacket.TYPE,
                S2CPatternHatchSyncPacket.STREAM_CODEC,
                S2CPatternHatchSyncPacket::handle);
        registrar.playToServer(
                C2SPatternHatchActionPacket.TYPE,
                C2SPatternHatchActionPacket.STREAM_CODEC,
                C2SPatternHatchActionPacket::handle);
    }
}
