package com.mib.modern_industrialization_beyond.integration;

import com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-dimension escrow for cancelled materials awaiting the original hatch instance. */
public final class PatternRefundSavedData extends SavedData {
    private final Map<PatternReturnAddress, IsolatedInputPool> escrow = new HashMap<>();

    public static PatternRefundSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(PatternRefundSavedData::new, PatternRefundSavedData::load),
                "mib_pattern_refunds");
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
