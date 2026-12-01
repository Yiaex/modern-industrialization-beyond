package com.mib.modern_industrialization_beyond.processing;

import aztech.modern_industrialization.inventory.ConfigurableFluidStack;
import aztech.modern_industrialization.inventory.ConfigurableItemStack;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * Persistent, overflow-safe output delivery buffer for materialized batch outputs.
 * Once a processing batch finishes energy accumulation, outputs are rolled ONCE into this buffer
 * and incrementally delivered to output hatches until completely empty, preventing duplication
 * or loss under output blockage, structure breaks, or server restarts.
 */
public final class PendingOutputBuffer {
    public static final class PendingItem {
        private final ItemVariant variant;
        private long amount;

        public PendingItem(ItemVariant variant, long amount) {
            this.variant = variant;
            this.amount = amount;
        }

        public ItemVariant variant() {
            return variant;
        }

        public long amount() {
            return amount;
        }

        void add(long delta) {
            this.amount = SafeLongMath.addClamped(this.amount, delta);
        }

        void subtract(long delta) {
            this.amount = Math.max(0L, this.amount - delta);
        }
    }

    public static final class PendingFluid {
        private final FluidVariant variant;
        private long amount;

        public PendingFluid(FluidVariant variant, long amount) {
            this.variant = variant;
            this.amount = amount;
        }

        public FluidVariant variant() {
            return variant;
        }

        public long amount() {
            return amount;
        }

        void add(long delta) {
            this.amount = SafeLongMath.addClamped(this.amount, delta);
        }

        void subtract(long delta) {
            this.amount = Math.max(0L, this.amount - delta);
        }
    }

    private final List<PendingItem> items = new ArrayList<>();
    private final List<PendingFluid> fluids = new ArrayList<>();

    private long mutationRevision;

    public long mutationRevision() {
        return mutationRevision;
    }

    public boolean isEmpty() {
        return items.isEmpty() && fluids.isEmpty();
    }

    public List<PendingItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public List<PendingFluid> getFluids() {
        return Collections.unmodifiableList(fluids);
    }

    public long getTotalItemCount() {
        long total = 0L;
        for (PendingItem item : items) {
            total = SafeLongMath.addClamped(total, item.amount);
        }
        return total;
    }

    public long getTotalFluidMb() {
        long total = 0L;
        for (PendingFluid fluid : fluids) {
            total = SafeLongMath.addClamped(total, fluid.amount);
        }
        return total;
    }

    public void addItem(ItemVariant variant, long amount) {
        if (variant == null || variant.isBlank() || amount <= 0L) {
            return;
        }
        mutationRevision++;
        for (PendingItem existing : items) {
            if (existing.variant.equals(variant)) {
                existing.add(amount);
                return;
            }
        }
        items.add(new PendingItem(variant, amount));
    }

    public void addFluid(FluidVariant variant, long amount) {
        if (variant == null || variant.isBlank() || amount <= 0L) {
            return;
        }
        mutationRevision++;
        for (PendingFluid existing : fluids) {
            if (existing.variant.equals(variant)) {
                existing.add(amount);
                return;
            }
        }
        fluids.add(new PendingFluid(variant, amount));
    }

    /**
     * Attempts to deliver all pending items and fluids into the multiblock output hatches.
     * Supports partial delivery across multiple ticks without ever regenerating outputs.
     *
     * @return true if every pending item and fluid has been fully delivered
     */
    public boolean tryDeliverTo(List<ConfigurableItemStack> itemOutputs, List<ConfigurableFluidStack> fluidOutputs) {
        Iterator<PendingItem> itemIt = items.iterator();
        while (itemIt.hasNext()) {
            PendingItem entry = itemIt.next();
            if (entry.amount <= 0L) {
                itemIt.remove();
                continue;
            }
            long inserted = InventoryBatchAccessor.insertItemVariant(itemOutputs, entry.variant, entry.amount);
            if (inserted > 0L) {
                entry.subtract(inserted);
                mutationRevision++;
            }
            if (entry.amount <= 0L) {
                itemIt.remove();
            }
        }

        Iterator<PendingFluid> fluidIt = fluids.iterator();
        while (fluidIt.hasNext()) {
            PendingFluid entry = fluidIt.next();
            if (entry.amount <= 0L) {
                fluidIt.remove();
                continue;
            }
            long inserted = InventoryBatchAccessor.insertFluidVariant(fluidOutputs, entry.variant, entry.amount);
            if (inserted > 0L) {
                entry.subtract(inserted);
                mutationRevision++;
            }
            if (entry.amount <= 0L) {
                fluidIt.remove();
            }
        }

        return isEmpty();
    }

    /**
     * Drains all pending item outputs as legal Minecraft ItemStacks for safe world drop
     * when a controller block is broken. Clears drained items so they cannot be duplicated.
     */
    public List<ItemStack> drainItemsForDrop() {
        List<ItemStack> drops = new ArrayList<>();
        for (PendingItem entry : items) {
            long remaining = entry.amount;
            int maxStack = Math.max(1, entry.variant.getMaxStackSize());
            while (remaining > 0L) {
                int count = (int) Math.min(remaining, maxStack);
                drops.add(entry.variant.toStack(count));
                remaining -= count;
            }
        }
        if (!items.isEmpty()) mutationRevision++;
        items.clear();
        return drops;
    }

    public void clear() {
        if (!isEmpty()) mutationRevision++;
        items.clear();
        fluids.clear();
    }

    public CompoundTag toNbt(HolderLookup.Provider registries) {
        CompoundTag root = new CompoundTag();
        ListTag itemList = new ListTag();
        for (PendingItem entry : items) {
            if (entry.amount > 0L && !entry.variant.isBlank()) {
                Tag encoded = entry.variant.toNbt(registries);
                if (encoded instanceof CompoundTag variantTag) {
                    CompoundTag tag = new CompoundTag();
                    tag.put("variant", variantTag);
                    tag.putLong("amount", entry.amount);
                    itemList.add(tag);
                }
            }
        }
        root.put("items", itemList);

        ListTag fluidList = new ListTag();
        for (PendingFluid entry : fluids) {
            if (entry.amount > 0L && !entry.variant.isBlank()) {
                Tag encoded = entry.variant.toNbt(registries);
                if (encoded instanceof CompoundTag variantTag) {
                    CompoundTag tag = new CompoundTag();
                    tag.put("variant", variantTag);
                    tag.putLong("amount", entry.amount);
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
                addItem(variant, amount);
            }
        }
        ListTag fluidList = root.getList("fluids", Tag.TAG_COMPOUND);
        for (int i = 0; i < fluidList.size(); i++) {
            CompoundTag tag = fluidList.getCompound(i);
            FluidVariant variant = FluidVariant.fromNbt(tag.getCompound("variant"), registries);
            long amount = tag.getLong("amount");
            if (!variant.isBlank() && amount > 0L) {
                addFluid(variant, amount);
            }
        }
    }
}
