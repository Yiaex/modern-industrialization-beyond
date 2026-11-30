package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.engineering.AE2LinkStatus;
import com.mib.modern_industrialization_beyond.engineering.TerminalConfigData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Opens or live-refreshes the Industrial Engineering Terminal workstation on the client with
 * real-time construction task progress, honest live AE2 network reachability, and offhand blueprint status.
 */
public record S2COpenEngineeringScreenPacket(
        TerminalConfigData config,
        boolean hasActiveTask,
        boolean taskPaused,
        String activeTaskMachineId,
        int completedOps,
        int remainingOps,
        String pauseReason,
        int pendingReturns,
        int ae2StatusCode,
        String ae2PosSummary,
        boolean hasOffhandBlueprint,
        String offhandBlueprintSummary) implements CustomPacketPayload {

    public static final Type<S2COpenEngineeringScreenPacket> TYPE =
            new Type<>(MIB.id("s2c_open_engineering_screen"));

    public static final StreamCodec<ByteBuf, S2COpenEngineeringScreenPacket> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public S2COpenEngineeringScreenPacket decode(ByteBuf buf) {
            TerminalConfigData cfg = TerminalConfigData.STREAM_CODEC.decode(buf);
            boolean hasTask = ByteBufCodecs.BOOL.decode(buf);
            boolean paused = ByteBufCodecs.BOOL.decode(buf);
            String taskMachine = ByteBufCodecs.STRING_UTF8.decode(buf);
            int completed = ByteBufCodecs.VAR_INT.decode(buf);
            int remaining = ByteBufCodecs.VAR_INT.decode(buf);
            String pauseReason = ByteBufCodecs.STRING_UTF8.decode(buf);
            int pending = ByteBufCodecs.VAR_INT.decode(buf);
            int ae2Code = ByteBufCodecs.VAR_INT.decode(buf);
            String ae2Pos = ByteBufCodecs.STRING_UTF8.decode(buf);
            boolean hasBp = ByteBufCodecs.BOOL.decode(buf);
            String bpSummary = ByteBufCodecs.STRING_UTF8.decode(buf);
            return new S2COpenEngineeringScreenPacket(
                    cfg, hasTask, paused, taskMachine, completed, remaining, pauseReason,
                    pending, ae2Code, ae2Pos, hasBp, bpSummary);
        }

        @Override
        public void encode(ByteBuf buf, S2COpenEngineeringScreenPacket pkt) {
            TerminalConfigData.STREAM_CODEC.encode(buf, pkt.config);
            ByteBufCodecs.BOOL.encode(buf, pkt.hasActiveTask);
            ByteBufCodecs.BOOL.encode(buf, pkt.taskPaused);
            ByteBufCodecs.STRING_UTF8.encode(buf, pkt.activeTaskMachineId != null ? pkt.activeTaskMachineId : "");
            ByteBufCodecs.VAR_INT.encode(buf, pkt.completedOps);
            ByteBufCodecs.VAR_INT.encode(buf, pkt.remainingOps);
            ByteBufCodecs.STRING_UTF8.encode(buf, pkt.pauseReason != null ? pkt.pauseReason : "");
            ByteBufCodecs.VAR_INT.encode(buf, pkt.pendingReturns);
            ByteBufCodecs.VAR_INT.encode(buf, pkt.ae2StatusCode);
            ByteBufCodecs.STRING_UTF8.encode(buf, pkt.ae2PosSummary != null ? pkt.ae2PosSummary : "");
            ByteBufCodecs.BOOL.encode(buf, pkt.hasOffhandBlueprint);
            ByteBufCodecs.STRING_UTF8.encode(buf, pkt.offhandBlueprintSummary != null ? pkt.offhandBlueprintSummary : "");
        }
    };

    public AE2LinkStatus ae2Status() {
        return AE2LinkStatus.byOrdinal(ae2StatusCode);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(S2COpenEngineeringScreenPacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientEngineeringHooks.openTerminalScreen(pkt));
    }
}
