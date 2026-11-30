package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMachineMenu;
import com.mib.modern_industrialization_beyond.memory.RecipeMemoryEntry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2CMemoryPagePacket(
        int containerId,
        List<RecipeMemoryEntry> entries,
        int totalMatched,
        int totalStored,
        int page,
        int totalPages,
        int sortModeOrdinal,
        String searchQuery) implements CustomPacketPayload {

    public static final Type<S2CMemoryPagePacket> TYPE = new Type<>(MIB.id("s2c_memory_page"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2CMemoryPagePacket> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.containerId);
                buf.writeVarInt(p.entries.size());
                for (RecipeMemoryEntry entry : p.entries) {
                    RecipeMemoryEntry.STREAM_CODEC.encode(buf, entry);
                }
                buf.writeVarInt(p.totalMatched);
                buf.writeVarInt(p.totalStored);
                buf.writeVarInt(p.page);
                buf.writeVarInt(p.totalPages);
                buf.writeVarInt(p.sortModeOrdinal);
                buf.writeUtf(p.searchQuery, 128);
            },
            buf -> {
                int containerId = buf.readVarInt();
                int count = buf.readVarInt();
                List<RecipeMemoryEntry> list = new ArrayList<>(Math.min(count, 64));
                for (int i = 0; i < count; i++) {
                    list.add(RecipeMemoryEntry.STREAM_CODEC.decode(buf));
                }
                return new S2CMemoryPagePacket(
                        containerId,
                        List.copyOf(list),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readUtf(128));
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(S2CMemoryPagePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() != null
                    && context.player().containerMenu instanceof BeyondMachineMenu menu
                    && menu.containerId == packet.containerId()) {
                menu.applyClientMemoryPage(packet);
            }
        });
    }
}
