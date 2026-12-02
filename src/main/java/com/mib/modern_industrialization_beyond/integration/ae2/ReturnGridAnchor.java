package com.mib.modern_industrialization_beyond.integration.ae2;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.storage.IStorageProvider;
import appeng.parts.AEBasePart;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** Identifies an external, saved AE2 device on the network that owns a pending refund. */
record ReturnGridAnchor(ResourceKey<Level> dimension, BlockPos pos, UUID device, @Nullable Direction partSide) {
    private static final String DEVICE_ID = "mib_refund_network_device";

    @Nullable static ReturnGridAnchor capture(@Nullable IGrid grid, BlockEntity hatch) {
        if (grid == null) return null;
        BlockEntity selected = null;
        Direction side = null;
        for (var node : grid.getNodes()) {
            var owner = node.getOwner();
            var part = owner instanceof AEBasePart p ? p : null;
            var device = part != null ? part.getBlockEntity() : owner instanceof BlockEntity be ? be : null;
            if (device == null || device == hatch || device.getLevel() == null) continue;
            boolean storage = node.getService(IStorageProvider.class) != null;
            if (selected == null || storage) {
                selected = device;
                side = part == null ? null : part.getSide();
            }
            if (storage) break;
        }
        if (selected == null) return null;
        var data = selected.getPersistentData();
        if (!data.hasUUID(DEVICE_ID)) {
            data.putUUID(DEVICE_ID, UUID.randomUUID());
            selected.setChanged();
        }
        return new ReturnGridAnchor(selected.getLevel().dimension(), selected.getBlockPos(), data.getUUID(DEVICE_ID), side);
    }

    boolean matches(ServerLevel context, @Nullable IGrid grid) {
        if (grid == null) return false;
        var level = context.getServer().getLevel(dimension);
        if (level == null || !level.hasChunkAt(pos)) return false;
        var block = level.getBlockEntity(pos);
        if (block == null || !block.getPersistentData().hasUUID(DEVICE_ID)
                || !block.getPersistentData().getUUID(DEVICE_ID).equals(device)) return false;
        if (partSide == null) return grid.getMachines(block.getClass()).contains(block);
        var host = GridHelper.getNodeHost(level, pos);
        var node = host == null ? null : host.getGridNode(partSide);
        return node != null && node.getGrid() == grid;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putString("dimension", dimension.location().toString());
        tag.putLong("pos", pos.asLong());
        tag.putUUID("device", device);
        if (partSide != null) tag.putString("side", partSide.getName());
        return tag;
    }

    @Nullable static ReturnGridAnchor load(CompoundTag tag) {
        if (!tag.hasUUID("device")) return null;
        var dimension = ResourceLocation.tryParse(tag.getString("dimension"));
        if (dimension == null) return null;
        return new ReturnGridAnchor(ResourceKey.create(Registries.DIMENSION, dimension), BlockPos.of(tag.getLong("pos")),
                tag.getUUID("device"), Direction.byName(tag.getString("side")));
    }
}
