package com.mib.modern_industrialization_beyond.integration.ae2;

import com.mib.modern_industrialization_beyond.MIB;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SPatternHatchActionPacket(
        int containerId,
        Action action,
        int slotIndex,
        long targetStock,
        long startThreshold,
        int maxBatchParallel) implements CustomPacketPayload {

    public enum Action {
        TOGGLE_ENABLE,
        MOVE_UP,
        MOVE_DOWN,
        UPSERT_STOCK_RULE,
        TOGGLE_STOCK_RULE,
        REMOVE_STOCK_RULE,
        FORCE_REFRESH,
        SET_PRIORITY,
        SET_TERMINAL_VISIBLE,
        SET_WAIT_FOR_RETURN,
        SET_PAGE,
        SWITCH_VIEW;

        public static Action byOrdinal(int ord) {
            Action[] vals = values();
            return (ord >= 0 && ord < vals.length) ? vals[ord] : FORCE_REFRESH;
        }
    }

    public static final Type<C2SPatternHatchActionPacket> TYPE = new Type<>(MIB.id("c2s_pattern_hatch_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2SPatternHatchActionPacket> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.containerId);
                buf.writeVarInt(p.action.ordinal());
                buf.writeVarInt(p.slotIndex);
                buf.writeVarLong(p.targetStock);
                buf.writeVarLong(p.startThreshold);
                buf.writeVarInt(p.maxBatchParallel);
            },
            buf -> new C2SPatternHatchActionPacket(
                    buf.readVarInt(),
                    Action.byOrdinal(buf.readVarInt()),
                    buf.readVarInt(),
                    buf.readVarLong(),
                    buf.readVarLong(),
                    buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(C2SPatternHatchActionPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer
                    && serverPlayer.containerMenu instanceof MEPatternHatchMenu menu
                    && menu.containerId == packet.containerId()) {
                menu.handleAction(serverPlayer, packet);
            }
        });
    }
}
