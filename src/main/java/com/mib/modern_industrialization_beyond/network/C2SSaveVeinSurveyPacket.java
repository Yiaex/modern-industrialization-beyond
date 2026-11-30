package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.prospecting.ProspectingToolItem;
import com.mib.modern_industrialization_beyond.prospecting.VeinMapScanner;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SSaveVeinSurveyPacket(boolean batchRegional) implements CustomPacketPayload {
    public static final Type<C2SSaveVeinSurveyPacket> TYPE = new Type<>(MIB.id("c2s_save_vein_survey"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2SSaveVeinSurveyPacket> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> buf.writeBoolean(p.batchRegional),
            buf -> new C2SSaveVeinSurveyPacket(buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(C2SSaveVeinSurveyPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                ProspectingToolItem.Tier tier = VeinMapScanner.findHeldProspectorTier(player);
                if (tier == null || tier.level < 3) return;
                boolean batch = packet.batchRegional() && tier == ProspectingToolItem.Tier.SURVEYOR;
                int saved = ProspectingToolItem.saveCurrentAreaToReport(player.serverLevel(), player, batch);
                if (saved > 0) {
                    player.displayClientMessage(
                            Component.translatable("message." + MIB.ID + ".prospector.logged_batch", saved)
                                    .withStyle(ChatFormatting.GREEN),
                            true);
                } else {
                    player.displayClientMessage(
                            Component.translatable("message." + MIB.ID + ".prospector.no_report_item")
                                    .withStyle(ChatFormatting.RED),
                            true);
                }
            }
        });
    }
}
