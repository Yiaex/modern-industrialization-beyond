package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBItems;
import com.mib.modern_industrialization_beyond.engineering.ConstructionTaskManager;
import com.mib.modern_industrialization_beyond.engineering.IndustrialEngineeringTerminalItem;
import com.mib.modern_industrialization_beyond.engineering.TerminalConfigData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-to-server packet updating Industrial Engineering Terminal configuration or managing active tasks.
 */
public record C2STerminalActionPacket(int actionCode, TerminalConfigData config) implements CustomPacketPayload {
    public static final int ACTION_SAVE_CONFIG = 0;
    public static final int ACTION_PAUSE_RESUME = 1;
    public static final int ACTION_CANCEL_TASK = 2;
    public static final int ACTION_CLAIM_RETURNS = 3;
    public static final int ACTION_REFRESH_STATUS = 4;

    public static final Type<C2STerminalActionPacket> TYPE = new Type<>(MIB.id("c2s_terminal_action"));

    public static final StreamCodec<ByteBuf, C2STerminalActionPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, C2STerminalActionPacket::actionCode,
            TerminalConfigData.STREAM_CODEC, C2STerminalActionPacket::config,
            C2STerminalActionPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(C2STerminalActionPacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            ItemStack terminal = findHeldTerminal(player);
            if (terminal.isEmpty()) return;

            TerminalConfigData cleanCfg = pkt.config.sanitize();
            IndustrialEngineeringTerminalItem.setConfig(terminal, cleanCfg);
            ServerLevel level = player.serverLevel();
            ConstructionTaskManager mgr = ConstructionTaskManager.get(level);

            switch (pkt.actionCode) {
                case ACTION_PAUSE_RESUME -> {
                    if (mgr.pauseOrResume(player.getUUID())) {
                        player.displayClientMessage(Component.translatable("message." + MIB.ID + ".terminal.task_toggled"), true);
                    }
                    IndustrialEngineeringTerminalItem.sendTerminalStatus(player, terminal);
                }
                case ACTION_CANCEL_TASK -> {
                    if (mgr.cancelTask(player.getUUID())) {
                        player.displayClientMessage(Component.translatable("message." + MIB.ID + ".terminal.task_cancelled"), true);
                    }
                    IndustrialEngineeringTerminalItem.sendTerminalStatus(player, terminal);
                }
                case ACTION_CLAIM_RETURNS -> {
                    int claimed = mgr.claimPendingReturns(player, terminal, cleanCfg, true);
                    player.displayClientMessage(Component.translatable("message." + MIB.ID + ".terminal.returns_claimed", claimed), true);
                    IndustrialEngineeringTerminalItem.sendTerminalStatus(player, terminal);
                }
                case ACTION_REFRESH_STATUS -> IndustrialEngineeringTerminalItem.sendTerminalStatus(player, terminal);
                default -> { /* config saved */ }
            }
        });
    }

    private static ItemStack findHeldTerminal(ServerPlayer player) {
        if (player.getMainHandItem().is(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get())) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().is(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get())) {
            return player.getOffhandItem();
        }
        return ItemStack.EMPTY;
    }
}
