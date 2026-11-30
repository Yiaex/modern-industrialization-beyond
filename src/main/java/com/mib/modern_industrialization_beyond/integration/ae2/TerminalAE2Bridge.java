package com.mib.modern_industrialization_beyond.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.features.GridLinkables;
import appeng.api.features.IGridLinkableHandler;
import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import com.mib.modern_industrialization_beyond.core.MIBItems;
import com.mib.modern_industrialization_beyond.engineering.source.AE2TerminalBridgeRegistry;
import com.mib.modern_industrialization_beyond.engineering.source.IMaterialSource;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Isolated AE2 wireless bridge for the Industrial Engineering Terminal.
 *
 * Security & authenticity guarantees:
 * - Registers native AE2 {@link GridLinkables} support so players link the terminal directly in an AE2 Wireless Access Point.
 * - Strictly verifies grid power, active WAP status, player dimension, and actual wireless range on every operation.
 * - Uses genuine {@link MEStorage#extract} / {@link MEStorage#insert} with {@link Actionable#SIMULATE} and {@link Actionable#MODULATE}.
 * - Only class-loaded when AE2 is present; never referenced by core classes.
 */
public final class TerminalAE2Bridge implements IMaterialSource {
    public static final TerminalAE2Bridge INSTANCE = new TerminalAE2Bridge();

    private TerminalAE2Bridge() {}

    public static void register() {
        GridLinkables.register(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get(), new IGridLinkableHandler() {
            @Override
            public boolean canLink(ItemStack stack) {
                return stack.is(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());
            }

            @Override
            public void link(ItemStack itemStack, GlobalPos pos) {
                itemStack.set(MIBDataComponents.LINKED_AE2_POS.get(), pos);
            }

            @Override
            public void unlink(ItemStack itemStack) {
                itemStack.remove(MIBDataComponents.LINKED_AE2_POS.get());
            }
        });
        AE2TerminalBridgeRegistry.register(INSTANCE);
        MIB.LOGGER.info("Registered AE2 GridLinkables and wireless ME storage bridge for Industrial Engineering Terminal.");
    }

    /**
     * Resolves an actively reachable, powered AE2 {@link IGrid} for the player and linked terminal.
     * Verifies both grid power and that at least one active {@link IWirelessAccessPoint} on that grid
     * covers the player's current dimension and Euclidean position within its actual wireless range.
     */
    @Nullable
    public static IGrid resolveReachableGrid(ServerPlayer player, ItemStack terminalStack) {
        if (player == null || terminalStack.isEmpty()) return null;
        GlobalPos linkedPos = terminalStack.get(MIBDataComponents.LINKED_AE2_POS.get());
        if (linkedPos == null) return null;

        MinecraftServer server = player.getServer();
        if (server == null) return null;
        ServerLevel wapLevel = server.getLevel(linkedPos.dimension());
        if (wapLevel == null || !wapLevel.isLoaded(linkedPos.pos())) return null;

        BlockEntity be = wapLevel.getBlockEntity(linkedPos.pos());
        if (!(be instanceof IWirelessAccessPoint linkedWap)) return null;

        IGrid grid = linkedWap.getGrid();
        if (grid == null || !grid.getEnergyService().isNetworkPowered()) {
            return null;
        }

        // Check if ANY active Wireless Access Point on this grid covers the player in their current dimension
        Vec3 playerPos = player.position();
        for (IGridNode node : grid.getNodes()) {
            if (node.getOwner() instanceof IWirelessAccessPoint ap && ap.isActive()) {
                var loc = ap.getLocation();
                if (loc.isInWorld(player.level())) {
                    double range = ap.getRange();
                    if (range >= Double.MAX_VALUE / 4.0) {
                        return grid;
                    }
                    double distSq = playerPos.distanceToSqr(
                            loc.getPos().getX() + 0.5,
                            loc.getPos().getY() + 0.5,
                            loc.getPos().getZ() + 0.5);
                    if (distSq <= range * range) {
                        return grid;
                    }
                }
            }
        }
        return null;
    }

    @Override
    public String sourceId() {
        return "ae2_me";
    }

    @Override
    public boolean isAvailable(ServerPlayer player, ItemStack terminalStack) {
        return resolveReachableGrid(player, terminalStack) != null;
    }

    @Override
    public int countAvailable(ServerPlayer player, ItemStack terminalStack, Item item) {
        IGrid grid = resolveReachableGrid(player, terminalStack);
        if (grid == null) return 0;
        MEStorage storage = grid.getStorageService().getInventory();
        AEItemKey key = AEItemKey.of(item);
        long sim = storage.extract(key, Integer.MAX_VALUE / 4L, Actionable.SIMULATE, IActionSource.ofPlayer(player));
        return (int) Math.min(Integer.MAX_VALUE / 4L, Math.max(0L, sim));
    }

    @Override
    public int simulateExtract(ServerPlayer player, ItemStack terminalStack, Item item, int count) {
        if (count <= 0) return 0;
        IGrid grid = resolveReachableGrid(player, terminalStack);
        if (grid == null) return 0;
        MEStorage storage = grid.getStorageService().getInventory();
        long sim = storage.extract(AEItemKey.of(item), count, Actionable.SIMULATE, IActionSource.ofPlayer(player));
        return (int) Math.min(count, Math.max(0L, sim));
    }

    @Override
    public int extract(ServerPlayer player, ItemStack terminalStack, Item item, int count) {
        if (count <= 0) return 0;
        IGrid grid = resolveReachableGrid(player, terminalStack);
        if (grid == null) return 0;
        MEStorage storage = grid.getStorageService().getInventory();
        long extracted = storage.extract(AEItemKey.of(item), count, Actionable.MODULATE, IActionSource.ofPlayer(player));
        return (int) Math.min(count, Math.max(0L, extracted));
    }

    @Override
    public int insertReturn(ServerPlayer player, ItemStack terminalStack, ItemStack stack) {
        if (stack.isEmpty()) return 0;
        IGrid grid = resolveReachableGrid(player, terminalStack);
        if (grid == null) return stack.getCount();
        MEStorage storage = grid.getStorageService().getInventory();
        AEItemKey key = AEItemKey.of(stack);
        if (key == null) return stack.getCount();
        long inserted = storage.insert(key, stack.getCount(), Actionable.MODULATE, IActionSource.ofPlayer(player));
        return Math.max(0, stack.getCount() - (int) inserted);
    }
}
