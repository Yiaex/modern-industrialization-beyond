package com.mib.modern_industrialization_beyond.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import com.mib.modern_industrialization_beyond.processing.PendingOutputBuffer;
import com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Persistent return queue for ME Industrial Pattern Hatches.
 * Guarantees that crafted outputs, probabilistic byproducts, and refunded unconsumed inputs
 * survive ME network disconnects, full storage, and server restarts without loss or duplication.
 */
public final class PendingMEReturnBuffer {
    private final Map<AEKey, Long> pending = new LinkedHashMap<>();

    public boolean isEmpty() {
        return pending.isEmpty();
    }

    public Map<AEKey, Long> getEntries() {
        return Collections.unmodifiableMap(pending);
    }

    public long getPendingItemCount() {
        long total = 0L;
        for (Map.Entry<AEKey, Long> e : pending.entrySet()) {
            if (e.getKey() instanceof AEItemKey) {
                total = SafeLongMath.addClamped(total, e.getValue());
            }
        }
        return total;
    }

    public long getPendingFluidMb() {
        long total = 0L;
        for (Map.Entry<AEKey, Long> e : pending.entrySet()) {
            if (e.getKey() instanceof AEFluidKey) {
                total = SafeLongMath.addClamped(total, e.getValue());
            }
        }
        return total;
    }

    public void add(AEKey key, long amount) {
        if (key == null || amount <= 0L) {
            return;
        }
        pending.merge(key, amount, SafeLongMath::addClamped);
    }

    /**
     * Atomically absorbs all items and fluids from a completed {@link PendingOutputBuffer}
     * and clears it so items can never exist in both buffers simultaneously.
     */
    public void absorbFromOutputBuffer(PendingOutputBuffer outputBuffer) {
        for (PendingOutputBuffer.PendingItem item : outputBuffer.getItems()) {
            AEItemKey key = AEItemKey.of(item.variant().toStack(1));
            if (key != null && item.amount() > 0L) {
                add(key, item.amount());
            }
        }
        for (PendingOutputBuffer.PendingFluid fluid : outputBuffer.getFluids()) {
            AEFluidKey key = AEFluidKey.of(fluid.variant().toStack(1));
            if (key != null && fluid.amount() > 0L) {
                add(key, fluid.amount());
            }
        }
        outputBuffer.clear();
    }

    /**
     * Atomically absorbs unconsumed inputs from a cancelled {@link IsolatedInputPool} and clears it.
     */
    public void absorbUnconsumedInputs(IsolatedInputPool pool) {
        for (Map.Entry<ItemVariant, Long> e : pool.getItems().entrySet()) {
            AEItemKey key = AEItemKey.of(e.getKey().toStack(1));
            if (key != null && e.getValue() > 0L) {
                add(key, e.getValue());
            }
        }
        for (Map.Entry<FluidVariant, Long> e : pool.getFluids().entrySet()) {
            AEFluidKey key = AEFluidKey.of(e.getKey().toStack(1));
            if (key != null && e.getValue() > 0L) {
                add(key, e.getValue());
            }
        }
        pool.clear();
    }

    /**
     * Attempts to flush pending outputs into the connected AE2 ME storage network.
     * Supports partial insertion and retains any remainder when offline or full.
     *
     * @return true if at least 1 unit was inserted into ME storage
     */
    public boolean flushToGrid(@Nullable IGrid grid, IActionSource source) {
        if (grid == null || pending.isEmpty()) {
            return false;
        }
        MEStorage storage = grid.getStorageService().getInventory();
        boolean progressed = false;
        Iterator<Map.Entry<AEKey, Long>> it = pending.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<AEKey, Long> entry = it.next();
            long amount = entry.getValue();
            if (amount <= 0L) {
                it.remove();
                continue;
            }
            long inserted = storage.insert(entry.getKey(), amount, Actionable.MODULATE, source);
            if (inserted > 0L) {
                progressed = true;
                long remaining = amount - inserted;
                if (remaining <= 0L) {
                    it.remove();
                } else {
                    entry.setValue(remaining);
                }
            }
        }
        return progressed;
    }

    public List<ItemStack> drainItemsForDrop() {
        List<ItemStack> drops = new ArrayList<>();
        Iterator<Map.Entry<AEKey, Long>> it = pending.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<AEKey, Long> entry = it.next();
            if (entry.getKey() instanceof AEItemKey itemKey) {
                long rem = entry.getValue();
                int maxStack = Math.max(1, itemKey.getMaxStackSize());
                while (rem > 0L) {
                    int take = (int) Math.min(rem, maxStack);
                    drops.add(itemKey.toStack(take));
                    rem -= take;
                }
                it.remove();
            }
        }
        return drops;
    }

    /** Move only fluids out on removal; items retain their ordinary physical drop behavior. */
    public IsolatedInputPool drainFluidsForEscrow() {
        var fluids = new IsolatedInputPool();
        var it = pending.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (entry.getKey() instanceof AEFluidKey key) {
                fluids.depositFluid(FluidVariant.of(key.toStack(1)), entry.getValue());
                it.remove();
            }
        }
        return fluids;
    }

    public CompoundTag toNbt(HolderLookup.Provider registries) {
        CompoundTag root = new CompoundTag();
        ListTag list = new ListTag();
        for (Map.Entry<AEKey, Long> e : pending.entrySet()) {
            if (e.getValue() > 0L) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.put("key", e.getKey().toTagGeneric(registries));
                itemTag.putLong("amount", e.getValue());
                list.add(itemTag);
            }
        }
        root.put("entries", list);
        return root;
    }

    public void loadNbt(CompoundTag root, HolderLookup.Provider registries) {
        pending.clear();
        if (root == null) {
            return;
        }
        ListTag list = root.getList("entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag itemTag = list.getCompound(i);
            AEKey key = AEKey.fromTagGeneric(registries, itemTag.getCompound("key"));
            long amount = itemTag.getLong("amount");
            if (key != null && amount > 0L) {
                add(key, amount);
            }
        }
    }
}
