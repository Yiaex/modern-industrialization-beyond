package com.mib.modern_industrialization_beyond.integration.ae2;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.menu.AEBaseMenu;
import appeng.util.inv.AppEngInternalInventory;
import com.mib.modern_industrialization_beyond.config.MIBServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Real interactive ContainerMenu for all 4 tiers of ME Industrial Pattern Hatches (18/36/54/72 slots).
 * Uses fixed slot indices for server-client stability while paging 18 slots per visible page via Slot.isActive().
 */
public class MEPatternHatchMenu extends AEBaseMenu {
    public static final int SLOTS_PER_PAGE = 18;
    public static final int GRID_COLS = 6;
    public static final int PATTERN_GRID_X = 8;
    public static final int PATTERN_GRID_Y = 38;
    public static final int PLAYER_INV_X = 8;
    public static final int PLAYER_INV_Y = 148;
    public static final int PLAYER_HOTBAR_Y = 206;

    private final BlockPos blockPos;
    private final int patternSlotCount;
    private final boolean management;
    private final int initialSlot;
    @Nullable
    private final MEPatternHatchBlockEntity serverHatch;
    @Nullable
    private final ServerPlayer serverPlayer;

    private int currentPage = 0;
    private PatternHatchSnapshot lastSentSnapshot = null;
    private int syncTickCounter = 0;
    private PatternHatchSnapshot clientSnapshot = PatternHatchSnapshot.EMPTY;

    public MEPatternHatchMenu(int containerId, Inventory playerInventory, MEPatternHatchBlockEntity hatch) {
        this(containerId, playerInventory, hatch, false, 0);
    }

    MEPatternHatchMenu(int containerId, Inventory playerInventory, MEPatternHatchBlockEntity hatch, boolean management, int selectedSlot) {
        super(MIBAE2Hatches.ME_PATTERN_HATCH_MENU.get(), containerId, playerInventory, hatch);
        this.blockPos = hatch.getBlockPos();
        this.patternSlotCount = hatch.getPatternSlotCapacity();
        this.management = management;
        this.initialSlot = Math.clamp(selectedSlot, 0, patternSlotCount - 1);
        this.currentPage = initialSlot / SLOTS_PER_PAGE;
        this.serverHatch = hatch;
        this.serverPlayer = playerInventory.player instanceof ServerPlayer sp ? sp : null;
        addSlots(new HatchContainerAdapter(hatch), playerInventory);
    }

    public MEPatternHatchMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        super(MIBAE2Hatches.ME_PATTERN_HATCH_MENU.get(), containerId, playerInventory, null);
        this.blockPos = extraData.readBlockPos();
        this.patternSlotCount = Math.max(18, Math.min(72, extraData.readVarInt()));
        this.management = extraData.readBoolean();
        this.initialSlot = Math.clamp(extraData.readVarInt(), 0, patternSlotCount - 1);
        this.currentPage = initialSlot / SLOTS_PER_PAGE;
        BlockEntity be = playerInventory.player.level().getBlockEntity(blockPos);
        this.serverHatch = be instanceof MEPatternHatchBlockEntity hatch ? hatch : null;
        this.serverPlayer = null;
        addSlots(new SimpleContainer(patternSlotCount), playerInventory);
    }

    public boolean isManagement() { return management; }
    public int getInitialSlot() { return initialSlot; }

    private void addSlots(Container patternContainer, Inventory playerInventory) {
        for (int i = 0; i < patternSlotCount; i++) {
            int local = i % SLOTS_PER_PAGE;
            int cols = management ? GRID_COLS : 9;
            int x = PATTERN_GRID_X + local % cols * 18;
            int y = management ? PATTERN_GRID_Y + local / cols * 18 : (local < 9 ? 45 : 97);
            addSlot(new PatternSlot(patternContainer, i, x, y));
        }

        // Player 3x9 inventory
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9,
                        PLAYER_INV_X + col * 18, (management ? PLAYER_INV_Y : 131) + row * 18));
            }
        }
        // Player hotbar
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, PLAYER_INV_X + col * 18, management ? PLAYER_HOTBAR_Y : 189));
        }
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public int getPatternSlotCount() {
        return patternSlotCount;
    }

    public int getTotalPages() {
        return Math.max(1, (patternSlotCount + SLOTS_PER_PAGE - 1) / SLOTS_PER_PAGE);
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public void setCurrentPage(int page) {
        int next = Math.clamp(page, 0, getTotalPages() - 1);
        if (currentPage == next) return;
        currentPage = next;
        if (getPlayer().level().isClientSide()) {
            PacketDistributor.sendToServer(new C2SPatternHatchActionPacket(containerId,
                    C2SPatternHatchActionPacket.Action.SET_PAGE, next, 0, 0, 0));
        }
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (slotId >= 0 && slotId < patternSlotCount && !getSlot(slotId).isActive()) return;
        super.clicked(slotId, button, type, player);
    }

    public PatternHatchSnapshot getClientSnapshot() {
        return clientSnapshot;
    }

    public void applyClientSnapshot(PatternHatchSnapshot snapshot) {
        this.clientSnapshot = snapshot;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (serverHatch == null || serverPlayer == null) {
            return;
        }
        int interval = MIBServerConfig.SPEC.isLoaded()
                ? MIBServerConfig.INSTANCE.guiSyncIntervalTicks.getAsInt()
                : 4;
        if (lastSentSnapshot == null || ++syncTickCounter >= Math.max(1, interval)) {
            syncTickCounter = 0;
            PatternHatchSnapshot current = PatternHatchSnapshot.capture(serverHatch);
            if (!current.equals(lastSentSnapshot)) {
                lastSentSnapshot = current;
                PacketDistributor.sendToPlayer(serverPlayer, new S2CPatternHatchSyncPacket(containerId, current));
            }
        }
    }

    public void handleAction(ServerPlayer player, C2SPatternHatchActionPacket packet) {
        if (serverHatch == null || !stillValid(player)) {
            return;
        }
        switch (packet.action()) {
            case SET_PRIORITY -> serverHatch.setPatternPriority(packet.slotIndex());
            case SET_TERMINAL_VISIBLE -> serverHatch.setTerminalVisible(packet.slotIndex() != 0);
            case SET_WAIT_FOR_RETURN -> serverHatch.setWaitForReturn(packet.slotIndex() != 0);
            case SET_PAGE -> { setCurrentPage(packet.slotIndex()); return; }
            case SWITCH_VIEW -> { serverHatch.openView(player, !management, packet.slotIndex()); return; }
            case TOGGLE_ENABLE -> serverHatch.toggleSlotEnabled(packet.slotIndex());
            case MOVE_UP -> serverHatch.movePatternSlot(packet.slotIndex(), packet.slotIndex() - 1);
            case MOVE_DOWN -> serverHatch.movePatternSlot(packet.slotIndex(), packet.slotIndex() + 1);
            case UPSERT_STOCK_RULE -> serverHatch.upsertStockRuleFromSlot(
                    packet.slotIndex(),
                    packet.targetStock(),
                    packet.startThreshold(),
                    packet.maxBatchParallel());
            case TOGGLE_STOCK_RULE -> serverHatch.toggleStockRuleByIndex(packet.slotIndex());
            case REMOVE_STOCK_RULE -> serverHatch.removeStockRuleByIndex(packet.slotIndex());
            case FORCE_REFRESH -> serverHatch.forceRefreshAndFlush();
        }
        lastSentSnapshot = null;
        broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index < patternSlotCount) {
            // Move pattern from hatch -> player inventory
            if (!moveItemStackTo(stack, patternSlotCount, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Move encoded pattern from player inventory -> hatch pattern slots
            if (!PatternDetailsHelper.isEncodedPattern(stack)) {
                return ItemStack.EMPTY;
            }
            if (!moveItemStackTo(stack, 0, patternSlotCount, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (serverHatch == null) {
            return player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
        }
        return !serverHatch.isRemoved()
                && player.level() == serverHatch.getLevel()
                && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
    }

    private final class PatternSlot extends Slot {
        private final int patternIndex;

        private PatternSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
            this.patternIndex = index;
        }

        @Override
        public boolean isActive() {
            return (patternIndex / SLOTS_PER_PAGE) == currentPage;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return !stack.isEmpty() && PatternDetailsHelper.isEncodedPattern(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return 1;
        }
    }

    private static final class HatchContainerAdapter implements Container {
        private final MEPatternHatchBlockEntity hatch;
        private final AppEngInternalInventory inv;

        private HatchContainerAdapter(MEPatternHatchBlockEntity hatch) {
            this.hatch = hatch;
            this.inv = hatch.getPatternInventory();
        }

        @Override
        public int getContainerSize() {
            return inv.size();
        }

        @Override
        public boolean isEmpty() {
            for (int i = 0; i < inv.size(); i++) {
                if (!inv.getStackInSlot(i).isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return (slot >= 0 && slot < inv.size()) ? inv.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            if (slot < 0 || slot >= inv.size() || amount <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack cur = inv.getStackInSlot(slot);
            if (cur.isEmpty()) {
                return ItemStack.EMPTY;
            }
            ItemStack split = cur.split(amount);
            inv.setItemDirect(slot, cur.isEmpty() ? ItemStack.EMPTY : cur);
            hatch.onChangeInventory(inv, slot);
            return split;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            if (slot < 0 || slot >= inv.size()) {
                return ItemStack.EMPTY;
            }
            ItemStack cur = inv.getStackInSlot(slot);
            inv.setItemDirect(slot, ItemStack.EMPTY);
            hatch.onChangeInventory(inv, slot);
            return cur;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot < 0 || slot >= inv.size()) {
                return;
            }
            inv.setItemDirect(slot, stack);
            hatch.onChangeInventory(inv, slot);
        }

        @Override
        public void setChanged() {
            hatch.refreshPatterns();
            hatch.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return !hatch.isRemoved()
                    && player.distanceToSqr(
                            hatch.getBlockPos().getX() + 0.5,
                            hatch.getBlockPos().getY() + 0.5,
                            hatch.getBlockPos().getZ() + 0.5) <= 64.0;
        }

        @Override
        public void clearContent() {
            inv.clear();
            hatch.refreshPatterns();
            hatch.setChanged();
        }
    }
}
