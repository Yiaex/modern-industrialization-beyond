package com.mib.modern_industrialization_beyond.network;

import aztech.modern_industrialization.machines.gui.MachineMenuServer;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMachineMenu;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SSwitchControllerView(int containerId) implements CustomPacketPayload {
    public static final Type<C2SSwitchControllerView> TYPE = new Type<>(MIB.id("switch_controller_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SSwitchControllerView> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, C2SSwitchControllerView::containerId, C2SSwitchControllerView::new);

    @Override public Type<C2SSwitchControllerView> type() { return TYPE; }

    public static void handle(C2SSwitchControllerView packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            var menu = player.containerMenu;
            if (menu.containerId != packet.containerId() || !menu.stillValid(player)) return;
            if (menu instanceof MachineMenuServer nativeMenu && nativeMenu.blockEntity instanceof BeyondMultiblockBlockEntity machine) {
                machine.openManagementMenu(player);
            } else if (menu instanceof BeyondMachineMenu details
                    && player.level().getBlockEntity(details.getBlockPos()) instanceof BeyondMultiblockBlockEntity machine) {
                machine.openMenu(player);
            }
        });
    }
}
