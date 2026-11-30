package com.mib.modern_industrialization_beyond.scheduler;

import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import com.mib.modern_industrialization_beyond.core.BinomialSampler;
import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import com.mib.modern_industrialization_beyond.processing.InventoryBatchAccessor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * Per-recipe isolated raw material storage using overflow-safe 64-bit long counts.
 * Prevents cross-recipe ingredient contamination for queued/pattern-submitted tasks
 * and supports safe atomic batch consumption with binomial probability sampling.
 */
public final class IsolatedInputPool {
    private final Map<ItemVariant, Long> items = new LinkedHashMap<>();
    private final Map<FluidVariant, Long> fluids = new LinkedHashMap<>();

    public boolean isEmpty() {
        return items.isEmpty() && fluids.isEmpty();
    }

    public Map<ItemVariant, Long> getItems() {
        return Collections.unmodifiableMap(items);
    }

    public Map<FluidVariant, Long> getFluids() {
        return Collections.unmodifiableMap(fluids);
    }

    public long getTotalItemCount() {
        long total = 0L;
        for (long count : items.values()) {
            total = SafeLongMath.addClamped(total, count);
        }
        return total;
    }

    public long getTotalFluidMb() {
        long total = 0L;
        for (long amount : fluids.values()) {
            total = SafeLongMath.addClamped(total, amount);
        }
        return total;
    }

    public void depositItem(ItemVariant variant, long amount) {
        if (variant == null || variant.isBlank() || amount <= 0L) {
            return;
        }
        items.merge(variant, amount, SafeLongMath::addClamped);
    }

    public void depositFluid(FluidVariant variant, long amount) {
        if (variant == null || variant.isBlank() || amount <= 0L) {
            return;
        }
        fluids.merge(variant, amount, SafeLongMath::addClamped);
    }

    public void mergeFrom(IsolatedInputPool other) {
        if (other == null || other.isEmpty()) {
            return;
        }
        other.items.forEach(this::depositItem);
        other.fluids.forEach(this::depositFluid);
    }

    public boolean simulateConsume(MachineRecipe recipe, int parallel) {
        if (parallel <= 0) {
            return false;
        }

        if (!recipe.itemInputs.isEmpty()) {
            List<Map.Entry<ItemVariant, Long>> entries = new ArrayList<>(items.entrySet());
            long[] remaining = new long[entries.size()];
            for (int i = 0; i < entries.size(); i++) {
                remaining[i] = entries.get(i).getValue();
            }

            for (MachineRecipe.ItemInput input : recipe.itemInputs) {
                long needed = input.probability() <= 0.0f
                        ? input.amount()
                        : SafeLongMath.mulClamped(input.amount(), parallel);
                if (needed <= 0L) {
                    continue;
                }
                for (int i = 0; i < entries.size() && needed > 0L; i++) {
                    if (remaining[i] <= 0L || !entries.get(i).getKey().test(input.ingredient())) {
                        continue;
                    }
                    long take = Math.min(remaining[i], needed);
                    if (input.probability() > 0.0f) {
                        remaining[i] -= take;
                    }
                    needed -= take;
                }
                if (needed > 0L) {
                    return false;
                }
            }
        }

        if (!recipe.fluidInputs.isEmpty()) {
            List<Map.Entry<FluidVariant, Long>> entries = new ArrayList<>(fluids.entrySet());
            long[] remaining = new long[entries.size()];
            for (int i = 0; i < entries.size(); i++) {
                remaining[i] = entries.get(i).getValue();
            }

            for (MachineRecipe.FluidInput input : recipe.fluidInputs) {
                long needed = input.probability() <= 0.0f
                        ? input.amount()
                        : SafeLongMath.mulClamped(input.amount(), parallel);
                if (needed <= 0L) {
                    continue;
                }
                for (int i = 0; i < entries.size() && needed > 0L; i++) {
                    if (remaining[i] <= 0L
                            || !InventoryBatchAccessor.fluidIngredientMatches(entries.get(i).getKey(), input.fluid())) {
                        continue;
                    }
                    long take = Math.min(remaining[i], needed);
                    if (input.probability() > 0.0f) {
                        remaining[i] -= take;
                    }
                    needed -= take;
                }
                if (needed > 0L) {
                    return false;
                }
            }
        }

        return true;
    }

    public int computeMaxAffordableParallel(MachineRecipe recipe, int maxParallel) {
        if (maxParallel <= 0 || !simulateConsume(recipe, 1)) {
            return 0;
        }
        if (maxParallel == 1) {
            return 1;
        }
        if (simulateConsume(recipe, maxParallel)) {
            return maxParallel;
        }
        int lo = 1;
        int hi = maxParallel - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (simulateConsume(recipe, mid)) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    public boolean consumeAtomic(MachineRecipe recipe, int parallel, RandomGenerator random) {
        if (!simulateConsume(recipe, parallel)) {
            return false;
        }

        for (MachineRecipe.ItemInput input : recipe.itemInputs) {
            if (input.probability() <= 0.0f) {
                continue;
            }
            int copies = BinomialSampler.sample(parallel, input.probability(), random);
            long remaining = SafeLongMath.mulClamped(input.amount(), copies);
            Iterator<Map.Entry<ItemVariant, Long>> it = items.entrySet().iterator();
            while (it.hasNext() && remaining > 0L) {
                Map.Entry<ItemVariant, Long> entry = it.next();
                if (!entry.getKey().test(input.ingredient())) {
                    continue;
                }
                long avail = entry.getValue();
                long take = Math.min(avail, remaining);
                long left = avail - take;
                remaining -= take;
                if (left <= 0L) {
                    it.remove();
                } else {
                    entry.setValue(left);
                }
            }
        }

        for (MachineRecipe.FluidInput input : recipe.fluidInputs) {
            if (input.probability() <= 0.0f) {
                continue;
            }
            int copies = BinomialSampler.sample(parallel, input.probability(), random);
            long remaining = SafeLongMath.mulClamped(input.amount(), copies);
            Iterator<Map.Entry<FluidVariant, Long>> it = fluids.entrySet().iterator();
            while (it.hasNext() && remaining > 0L) {
                Map.Entry<FluidVariant, Long> entry = it.next();
                if (!InventoryBatchAccessor.fluidIngredientMatches(entry.getKey(), input.fluid())) {
                    continue;
                }
                long avail = entry.getValue();
                long take = Math.min(avail, remaining);
                long left = avail - take;
                remaining -= take;
                if (left <= 0L) {
                    it.remove();
                } else {
                    entry.setValue(left);
                }
            }
        }

        return true;
    }

    public List<ItemStack> drainItemsForDrop() {
        List<ItemStack> drops = new ArrayList<>();
        for (Map.Entry<ItemVariant, Long> entry : items.entrySet()) {
            long rem = entry.getValue();
            int maxStack = Math.max(1, entry.getKey().getMaxStackSize());
            while (rem > 0L) {
                int count = (int) Math.min(rem, maxStack);
                drops.add(entry.getKey().toStack(count));
                rem -= count;
            }
        }
        items.clear();
        return drops;
    }

    public void clear() {
        items.clear();
        fluids.clear();
    }

    public CompoundTag toNbt(HolderLookup.Provider registries) {
        CompoundTag root = new CompoundTag();
        ListTag itemList = new ListTag();
        for (Map.Entry<ItemVariant, Long> entry : items.entrySet()) {
            if (entry.getValue() > 0L && !entry.getKey().isBlank()) {
                Tag encoded = entry.getKey().toNbt(registries);
                if (encoded instanceof CompoundTag variantTag) {
                    CompoundTag tag = new CompoundTag();
                    tag.put("variant", variantTag);
                    tag.putLong("amount", entry.getValue());
                    itemList.add(tag);
                }
            }
        }
        root.put("items", itemList);

        ListTag fluidList = new ListTag();
        for (Map.Entry<FluidVariant, Long> entry : fluids.entrySet()) {
            if (entry.getValue() > 0L && !entry.getKey().isBlank()) {
                Tag encoded = entry.getKey().toNbt(registries);
                if (encoded instanceof CompoundTag variantTag) {
                    CompoundTag tag = new CompoundTag();
                    tag.put("variant", variantTag);
                    tag.putLong("amount", entry.getValue());
                    fluidList.add(tag);
                }
            }
        }
        root.put("fluids", fluidList);
        return root;
    }

    public void loadNbt(CompoundTag root, HolderLookup.Provider registries) {
        clear();
        if (root == null) {
            return;
        }
        ListTag itemList = root.getList("items", Tag.TAG_COMPOUND);
        for (int i = 0; i < itemList.size(); i++) {
            CompoundTag tag = itemList.getCompound(i);
            ItemVariant variant = ItemVariant.fromNbt(tag.getCompound("variant"), registries);
            long amount = tag.getLong("amount");
            if (!variant.isBlank() && amount > 0L) {
                depositItem(variant, amount);
            }
        }
        ListTag fluidList = root.getList("fluids", Tag.TAG_COMPOUND);
        for (int i = 0; i < fluidList.size(); i++) {
            CompoundTag tag = fluidList.getCompound(i);
            FluidVariant variant = FluidVariant.fromNbt(tag.getCompound("variant"), registries);
            long amount = tag.getLong("amount");
            if (!variant.isBlank() && amount > 0L) {
                depositFluid(variant, amount);
            }
        }
    }
}
