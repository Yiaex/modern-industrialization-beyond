package com.mib.modern_industrialization_beyond.engineering.source;

import com.mib.modern_industrialization_beyond.engineering.TerminalConfigData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Coordinates atomic multi-source material extraction & return across:
 * 1. Player Inventory
 * 2. Portable Backpacks / Shulker Containers
 * 3. Optional Linked AE2 ME Network (strictly isolated via {@link AE2TerminalBridgeRegistry})
 */
public final class MaterialSourceChain {
    private MaterialSourceChain() {}

    public static List<IMaterialSource> activeSources(TerminalConfigData config) {
        List<IMaterialSource> sources = new ArrayList<>(3);
        if (config.useInventory()) {
            sources.add(PlayerInventorySource.INSTANCE);
        }
        if (config.useBackpacks()) {
            sources.add(BackpackContainerSource.INSTANCE);
        }
        if (config.useAe2() && AE2TerminalBridgeRegistry.get() != null) {
            sources.add(AE2TerminalBridgeRegistry.get());
        }
        return sources;
    }

    public static int countTotalAvailable(
            ServerPlayer player, ItemStack terminalStack, TerminalConfigData config, Item item) {
        if (player.isCreative()) {
            return Integer.MAX_VALUE / 4;
        }
        int total = 0;
        for (IMaterialSource src : activeSources(config)) {
            if (src.isAvailable(player, terminalStack)) {
                total += src.countAvailable(player, terminalStack, item);
            }
        }
        return total;
    }

    /**
     * Atomically verifies availability across active sources (SIMULATE), then extracts exactly {@code count}.
     * Returns true iff all {@code count} items were cleanly extracted (or player is in creative mode).
     */
    public static boolean extractExact(
            ServerPlayer player, ItemStack terminalStack, TerminalConfigData config, Item item, int count) {
        if (count <= 0) return true;
        if (player.isCreative()) return true;

        List<IMaterialSource> sources = activeSources(config);
        int simTotal = 0;
        for (IMaterialSource src : sources) {
            if (src.isAvailable(player, terminalStack)) {
                simTotal += src.simulateExtract(player, terminalStack, item, count - simTotal);
                if (simTotal >= count) break;
            }
        }
        if (simTotal < count) {
            return false;
        }

        // Execute actual extraction; rollback cleanly on any unexpected partial mismatch
        List<ItemStack> extractedSoFar = new ArrayList<>();
        int remaining = count;
        for (IMaterialSource src : sources) {
            if (remaining <= 0) break;
            if (!src.isAvailable(player, terminalStack)) continue;
            int got = src.extract(player, terminalStack, item, remaining);
            if (got > 0) {
                extractedSoFar.add(new ItemStack(item, got));
                remaining -= got;
            }
        }
        if (remaining > 0) {
            for (ItemStack refund : extractedSoFar) {
                insertReturn(player, terminalStack, config, refund);
            }
            return false;
        }
        return true;
    }

    /**
     * Returns an ItemStack across active sources (Inventory -> Backpacks -> AE2 ME).
     * Returns any leftover stack that could not fit (caller MUST cache into PendingReturnCache!).
     */
    public static ItemStack insertReturn(
            ServerPlayer player, ItemStack terminalStack, TerminalConfigData config, ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack rem = stack.copy();
        for (IMaterialSource src : activeSources(config)) {
            if (rem.isEmpty()) break;
            if (!src.isAvailable(player, terminalStack)) continue;
            int leftover = src.insertReturn(player, terminalStack, rem);
            if (leftover <= 0) {
                return ItemStack.EMPTY;
            }
            rem.setCount(leftover);
        }
        return rem;
    }
}
