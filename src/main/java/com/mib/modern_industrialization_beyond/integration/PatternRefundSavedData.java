package com.mib.modern_industrialization_beyond.integration;

import com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-dimension escrow for cancelled materials awaiting the original hatch instance. */
public final class PatternRefundSavedData extends SavedData {
    public static final String SAVE_ID = "mib_pattern_refunds";

    private final Map<PatternReturnAddress, IsolatedInputPool> escrow = new HashMap<>();

    public static PatternRefundSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(PatternRefundSavedData::new, PatternRefundSavedData::load),
                SAVE_ID);
    }

    public void deposit(PatternReturnAddress address, IsolatedInputPool materials) {
        if (materials.isEmpty()) return;
        escrow.computeIfAbsent(address, key -> new IsolatedInputPool()).mergeFrom(materials);
        materials.clear();
        setDirty();
    }

    public void refundIfAvailable(ServerLevel level, PatternReturnAddress address) {
        IsolatedInputPool materials = escrow.get(address);
        if (materials == null) return;
        IPatternBridge bridge = address.resolve(level);
        if (bridge == null || !bridge.isNetworkOnline()) return;
        bridge.refundUnconsumedInputs(materials);
        if (materials.isEmpty()) escrow.remove(address);
        setDirty();
    }

    public List<UUID> strandedHatches(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return List.of();
        return escrow.keySet().stream()
                .filter(address -> address.pos().equals(pos) && address.hatchId() != null && address.resolve(level) == null)
                .map(PatternReturnAddress::hatchId).sorted().toList();
    }

    /** Deliberate operator recovery only. Normal retry always requires the old hatch UUID. */
    public boolean recoverStranded(ServerLevel level, PatternReturnAddress address, BlockPos destination) {
        if (address.hatchId() == null || !level.isLoaded(address.pos()) || address.resolve(level) != null
                || !level.isLoaded(destination)) return false;
        var materials = escrow.get(address);
        if (materials == null || materials.isEmpty()
                || !(level.getBlockEntity(destination) instanceof IPatternBridge bridge) || !bridge.isNetworkOnline()) {
            return false;
        }
        bridge.refundUnconsumedInputs(materials);
        if (!materials.isEmpty()) {
            setDirty();
            return false;
        }
        escrow.remove(address);
        setDirty();
        return true;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        escrow.forEach((address, pool) -> {
            if (!pool.isEmpty()) {
                CompoundTag entry = new CompoundTag();
                address.write(entry);
                entry.put("materials", pool.toNbt(registries));
                entries.add(entry);
            }
        });
        tag.put("refunds", entries);
        return tag;
    }

    public static PatternRefundSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        PatternRefundSavedData result = new PatternRefundSavedData();
        ListTag entries = tag.getList("refunds", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            PatternReturnAddress address = PatternReturnAddress.read(entry);
            if (address == null) continue;
            IsolatedInputPool materials = new IsolatedInputPool();
            materials.loadNbt(entry.getCompound("materials"), registries);
            result.deposit(address, materials);
        }
        return result;
    }
}
