package com.mib.modern_industrialization_beyond.engineering.source;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Extracts and returns construction materials from portable containers carried by the player:
 * 1. Any backpack/satchel mod exposing NeoForge {@link Capabilities.ItemHandler#ITEM}
 *    (e.g. Sophisticated Backpacks, Traveler's Backpack, Functional Storage bags, etc.).
 * 2. Vanilla Shulker Boxes / bundle-style containers using {@link DataComponents#CONTAINER}.
 *
 * Strictly enforces max recursion depth = 2 and never touches special-NBT items or equipment.
 */
public final class BackpackContainerSource implements IMaterialSource {
    public static final BackpackContainerSource INSTANCE = new BackpackContainerSource();
    private static final int MAX_DEPTH = 2;

    private BackpackContainerSource() {}

    @Override
    public String sourceId() {
        return "backpacks";
    }

    @Override
    public boolean isAvailable(ServerPlayer player, ItemStack terminalStack) {
        return player != null && player.isAlive();
    }

    @Override
    public int countAvailable(ServerPlayer player, ItemStack terminalStack, Item item) {
        Inventory inv = player.getInventory();
        int total = 0;
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack bag = inv.items.get(i);
            if (!bag.isEmpty() && bag != terminalStack) {
                total += countInBag(bag, item, 1);
            }
        }
        return total;
    }

    @Override
    public int simulateExtract(ServerPlayer player, ItemStack terminalStack, Item item, int count) {
        return Math.min(count, countAvailable(player, terminalStack, item));
    }

    @Override
    public int extract(ServerPlayer player, ItemStack terminalStack, Item item, int count) {
        if (count <= 0) return 0;
        Inventory inv = player.getInventory();
        int remaining = count;
        for (int i = 0; i < inv.items.size() && remaining > 0; i++) {
            ItemStack bag = inv.items.get(i);
            if (!bag.isEmpty() && bag != terminalStack) {
                remaining -= extractFromBag(bag, item, remaining, 1);
            }
        }
        int extracted = count - remaining;
        if (extracted > 0) {
            inv.setChanged();
        }
        return extracted;
    }

    @Override
    public int insertReturn(ServerPlayer player, ItemStack terminalStack, ItemStack stack) {
        if (stack.isEmpty()) return 0;
        Inventory inv = player.getInventory();
        ItemStack remaining = stack.copy();
        for (int i = 0; i < inv.items.size() && !remaining.isEmpty(); i++) {
            ItemStack bag = inv.items.get(i);
            if (!bag.isEmpty() && bag != terminalStack) {
                remaining = insertIntoBag(bag, remaining);
            }
        }
        if (remaining.getCount() < stack.getCount()) {
            inv.setChanged();
        }
        return remaining.getCount();
    }

    private int countInBag(ItemStack bag, Item item, int depth) {
        if (depth > MAX_DEPTH || bag.isEmpty()) return 0;
        int total = 0;

        IItemHandler handler = bag.getCapability(Capabilities.ItemHandler.ITEM);
        if (handler != null) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack s = handler.getStackInSlot(slot);
                if (PlayerInventorySource.isSafePlainMaterial(s, item)) {
                    total += s.getCount();
                } else if (depth < MAX_DEPTH && isPortableContainer(s)) {
                    total += countInBag(s, item, depth + 1);
                }
            }
            return total;
        }

        ItemContainerContents contents = bag.get(DataComponents.CONTAINER);
        if (contents != null) {
            for (ItemStack s : contents.nonEmptyItems()) {
                if (PlayerInventorySource.isSafePlainMaterial(s, item)) {
                    total += s.getCount();
                } else if (depth < MAX_DEPTH && isPortableContainer(s)) {
                    total += countInBag(s, item, depth + 1);
                }
            }
        }
        return total;
    }

    private int extractFromBag(ItemStack bag, Item item, int needed, int depth) {
        if (depth > MAX_DEPTH || needed <= 0 || bag.isEmpty()) return 0;
        int extracted = 0;

        IItemHandler handler = bag.getCapability(Capabilities.ItemHandler.ITEM);
        if (handler != null) {
            for (int slot = 0; slot < handler.getSlots() && extracted < needed; slot++) {
                ItemStack s = handler.getStackInSlot(slot);
                if (PlayerInventorySource.isSafePlainMaterial(s, item)) {
                    int want = Math.min(needed - extracted, s.getCount());
                    ItemStack sim = handler.extractItem(slot, want, true);
                    if (!sim.isEmpty() && PlayerInventorySource.isSafePlainMaterial(sim, item)) {
                        ItemStack actual = handler.extractItem(slot, sim.getCount(), false);
                        extracted += actual.getCount();
                    }
                } else if (depth < MAX_DEPTH && isPortableContainer(s)) {
                    extracted += extractFromBag(s, item, needed - extracted, depth + 1);
                }
            }
            return extracted;
        }

        ItemContainerContents contents = bag.get(DataComponents.CONTAINER);
        if (contents != null) {
            int slots = contents.getSlots();
            NonNullList<ItemStack> list = NonNullList.withSize(Math.max(27, slots), ItemStack.EMPTY);
            contents.copyInto(list);
            boolean modified = false;
            for (int i = 0; i < list.size() && extracted < needed; i++) {
                ItemStack s = list.get(i);
                if (PlayerInventorySource.isSafePlainMaterial(s, item)) {
                    int take = Math.min(needed - extracted, s.getCount());
                    s.shrink(take);
                    if (s.isEmpty()) list.set(i, ItemStack.EMPTY);
                    extracted += take;
                    modified = true;
                } else if (depth < MAX_DEPTH && isPortableContainer(s)) {
                    int sub = extractFromBag(s, item, needed - extracted, depth + 1);
                    if (sub > 0) {
                        extracted += sub;
                        modified = true;
                    }
                }
            }
            if (modified) {
                bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(list));
            }
        }
        return extracted;
    }

    private ItemStack insertIntoBag(ItemStack bag, ItemStack toInsert) {
        if (toInsert.isEmpty() || bag.isEmpty()) return toInsert;

        IItemHandler handler = bag.getCapability(Capabilities.ItemHandler.ITEM);
        if (handler != null) {
            ItemStack rem = toInsert.copy();
            for (int slot = 0; slot < handler.getSlots() && !rem.isEmpty(); slot++) {
                rem = handler.insertItem(slot, rem, false);
            }
            return rem;
        }

        ItemContainerContents contents = bag.get(DataComponents.CONTAINER);
        if (contents != null && !toInsert.has(DataComponents.CONTAINER)) {
            int slots = Math.max(27, contents.getSlots());
            NonNullList<ItemStack> list = NonNullList.withSize(slots, ItemStack.EMPTY);
            contents.copyInto(list);
            ItemStack rem = toInsert.copy();
            // Merge into existing stacks first
            for (int i = 0; i < list.size() && !rem.isEmpty(); i++) {
                ItemStack cur = list.get(i);
                if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, rem) && cur.getCount() < cur.getMaxStackSize()) {
                    int move = Math.min(rem.getCount(), cur.getMaxStackSize() - cur.getCount());
                    cur.grow(move);
                    rem.shrink(move);
                }
            }
            // Place into empty slots
            for (int i = 0; i < list.size() && !rem.isEmpty(); i++) {
                if (list.get(i).isEmpty()) {
                    int move = Math.min(rem.getCount(), rem.getMaxStackSize());
                    list.set(i, rem.copyWithCount(move));
                    rem.shrink(move);
                }
            }
            if (rem.getCount() < toInsert.getCount()) {
                List<ItemStack> compact = new ArrayList<>(list);
                bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(compact));
            }
            return rem;
        }
        return toInsert;
    }

    private static boolean isPortableContainer(ItemStack stack) {
        return !stack.isEmpty()
                && (stack.getCapability(Capabilities.ItemHandler.ITEM) != null || stack.has(DataComponents.CONTAINER));
    }
}
