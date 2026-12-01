package com.mib.modern_industrialization_beyond.integration;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** The original hatch instance, not just an address that a new hatch can later occupy. */
public record PatternReturnAddress(BlockPos pos, @Nullable UUID hatchId) {
    public PatternReturnAddress {
        pos = pos.immutable();
    }

    public void write(CompoundTag tag) {
        tag.putLong("returnBridgePos", pos.asLong());
        if (hatchId != null) tag.putUUID("returnBridgeId", hatchId);
    }

    @Nullable
    public static PatternReturnAddress read(CompoundTag tag) {
        return tag.contains("returnBridgePos") ? new PatternReturnAddress(BlockPos.of(tag.getLong("returnBridgePos")),
                tag.hasUUID("returnBridgeId") ? tag.getUUID("returnBridgeId") : null) : null;
    }

    @Nullable
    public IPatternBridge resolve(ServerLevel level) {
        if (hatchId == null || !level.isLoaded(pos)) return null;
        return level.getBlockEntity(pos) instanceof IPatternBridge bridge && hatchId.equals(bridge.returnIdentity())
                ? bridge : null;
    }
}
