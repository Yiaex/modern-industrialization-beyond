package com.mib.modern_industrialization_beyond.engineering.source;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Abstraction for a material storage source used by the Industrial Engineering Terminal
 * (Player Inventory, Portable Backpacks / Shulker Containers, Optional Linked AE2 ME Network).
 */
public interface IMaterialSource {
    String sourceId();

    /**
     * Checks whether this source is currently usable for the given player and terminal stack.
     */
    boolean isAvailable(ServerPlayer player, ItemStack terminalStack);

    /**
     * Counts safe, extractable plain material items available in this source.
     */
    int countAvailable(ServerPlayer player, ItemStack terminalStack, Item item);

    /**
     * Simulates extracting up to {@code count} items; returns how many could be extracted.
     */
    int simulateExtract(ServerPlayer player, ItemStack terminalStack, Item item, int count);

    /**
     * Extracts up to {@code count} items; returns the exact count actually removed.
     */
    int extract(ServerPlayer player, ItemStack terminalStack, Item item, int count);

    /**
     * Attempts to return/insert {@code stack} into this source; returns the remaining uninserted count (0 = fully stored).
     */
    int insertReturn(ServerPlayer player, ItemStack terminalStack, ItemStack stack);
}
