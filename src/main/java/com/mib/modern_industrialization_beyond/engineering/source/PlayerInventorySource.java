package com.mib.modern_industrialization_beyond.engineering.source;

import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Extracts and returns plain construction materials from the player's main inventory.
 * Strictly skips armor slots, equipped terminal/tools, and items carrying special NBT/DataComponents
 * (process memory snapshots, blueprints, container contents, enchantments, custom names).
 */
public final class PlayerInventorySource implements IMaterialSource {
    public static final PlayerInventorySource INSTANCE = new PlayerInventorySource();

    private PlayerInventorySource() {}

    @Override
    public String sourceId() {
        return "player_inventory";
    }

    @Override
    public boolean isAvailable(ServerPlayer player, ItemStack terminalStack) {
        return player != null && player.isAlive();
    }

    /**
     * Strict safety predicate ensuring the terminal never consumes valuable NBT items
     * (memory-bearing controllers, memory chips, filled backpacks, enchanted gear, blueprints).
     */
    public static boolean isSafePlainMaterial(ItemStack stack, Item targetItem) {
        if (stack.isEmpty() || !stack.is(targetItem)) {
            return false;
        }
        if (stack.has(MIBDataComponents.MEMORY_SNAPSHOT.get())
                || stack.has(MIBDataComponents.BLUEPRINT_DATA.get())
                || stack.has(MIBDataComponents.TERMINAL_CONFIG.get())
                || stack.has(MIBDataComponents.LINKED_AE2_POS.get())) {
            return false;
        }
        if (stack.has(DataComponents.CONTAINER)
                || stack.has(DataComponents.CUSTOM_DATA)
                || stack.has(DataComponents.BLOCK_ENTITY_DATA)
                || stack.isEnchanted()
                || stack.isDamaged()) {
            return false;
        }
        return true;
    }

    @Override
    public int countAvailable(ServerPlayer player, ItemStack terminalStack, Item item) {
        Inventory inv = player.getInventory();
        int total = 0;
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack s = inv.items.get(i);
            if (s != terminalStack && isSafePlainMaterial(s, item)) {
                total += s.getCount();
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
            ItemStack s = inv.items.get(i);
            if (s == terminalStack || !isSafePlainMaterial(s, item)) {
                continue;
            }
            int take = Math.min(remaining, s.getCount());
            s.shrink(take);
            if (s.isEmpty()) {
                inv.items.set(i, ItemStack.EMPTY);
            }
            remaining -= take;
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
        ItemStack copy = stack.copy();
        player.getInventory().add(copy);
        player.getInventory().setChanged();
        return copy.getCount();
    }
}
