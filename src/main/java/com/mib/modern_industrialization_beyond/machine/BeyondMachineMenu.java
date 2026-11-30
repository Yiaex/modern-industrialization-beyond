package com.mib.modern_industrialization_beyond.machine;

import com.mib.modern_industrialization_beyond.config.MIBServerConfig;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import com.mib.modern_industrialization_beyond.memory.RecipeMemoryDatabase;
import com.mib.modern_industrialization_beyond.network.C2SQueryMemoryPagePacket;
import com.mib.modern_industrialization_beyond.network.C2SUpdateConfigPacket;
import com.mib.modern_industrialization_beyond.network.MachineStateSnapshot;
import com.mib.modern_industrialization_beyond.network.S2CMachineStateSyncPacket;
import com.mib.modern_industrialization_beyond.network.S2CMemoryPagePacket;
import com.mib.modern_industrialization_beyond.processing.ProcessingBatch;
import com.mib.modern_industrialization_beyond.scheduler.SchedulingPolicy;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * 5-tab industrial controller menu with throttled dirty-field incremental sync (Tab 0/3/4)
 * and server-side paginated/searchable process memory queries (Tab 1).
 */
public class BeyondMachineMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    @Nullable
    private final BeyondMultiblockBlockEntity serverBlockEntity;
    @Nullable
    private final ServerPlayer serverPlayer;

    private MachineStateSnapshot lastSentSnapshot = null;
    private int syncTickCounter = 0;

    // Client-side synced caches
    private MachineStateSnapshot clientSnapshot = MachineStateSnapshot.EMPTY;
    @Nullable
    private S2CMemoryPagePacket clientMemoryPage = null;

    public BeyondMachineMenu(int containerId, Inventory playerInventory, BeyondMultiblockBlockEntity blockEntity) {
        super(MIBRegistries.BEYOND_MACHINE_MENU.get(), containerId);
        this.blockPos = blockEntity.getBlockPos();
        this.serverBlockEntity = blockEntity;
        this.serverPlayer = playerInventory.player instanceof ServerPlayer sp ? sp : null;
    }

    public BeyondMachineMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf extraData) {
        super(MIBRegistries.BEYOND_MACHINE_MENU.get(), containerId);
        this.blockPos = extraData.readBlockPos();
        BlockEntity be = playerInventory.player.level().getBlockEntity(blockPos);
        this.serverBlockEntity = be instanceof BeyondMultiblockBlockEntity beyond ? beyond : null;
        this.serverPlayer = null;
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public MachineStateSnapshot getClientSnapshot() {
        return clientSnapshot;
    }

    @Nullable
    public S2CMemoryPagePacket getClientMemoryPage() {
        return clientMemoryPage;
    }

    public void applyClientStateSnapshot(MachineStateSnapshot snapshot) {
        this.clientSnapshot = snapshot;
    }

    public void applyClientMemoryPage(S2CMemoryPagePacket pagePacket) {
        this.clientMemoryPage = pagePacket;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (serverBlockEntity == null || serverPlayer == null) {
            return;
        }
        int interval = MIBServerConfig.SPEC.isLoaded()
                ? MIBServerConfig.INSTANCE.guiSyncIntervalTicks.getAsInt()
                : 4;
        if (lastSentSnapshot == null || ++syncTickCounter >= Math.max(1, interval)) {
            syncTickCounter = 0;
            MachineStateSnapshot current = MachineStateSnapshot.capture(serverBlockEntity);
            if (!current.equals(lastSentSnapshot)) {
                lastSentSnapshot = current;
                PacketDistributor.sendToPlayer(serverPlayer, new S2CMachineStateSyncPacket(containerId, current));
            }
        }
    }

    public void handleMemoryPageQuery(ServerPlayer player, C2SQueryMemoryPagePacket packet) {
        if (serverBlockEntity == null || !stillValid(player)) {
            return;
        }
        Set<ResourceLocation> activeIds = serverBlockEntity.getProcessingEngine().getActiveRecipeIds();

        RecipeMemoryDatabase.SortMode sortMode = RecipeMemoryDatabase.SortMode.byOrdinal(packet.sortModeOrdinal());
        RecipeMemoryDatabase.MemoryPageResult result = serverBlockEntity.getMemoryDatabase().queryPage(
                packet.searchQuery(),
                sortMode,
                packet.requestedPage(),
                packet.pageSize(),
                activeIds);

        PacketDistributor.sendToPlayer(
                player,
                new S2CMemoryPagePacket(
                        containerId,
                        result.items(),
                        result.totalMatched(),
                        result.totalStored(),
                        result.page(),
                        result.totalPages(),
                        sortMode.ordinal(),
                        packet.searchQuery()));
    }

    public void handleConfigUpdate(ServerPlayer player, C2SUpdateConfigPacket packet) {
        if (serverBlockEntity == null || !stillValid(player)) {
            return;
        }
        MachineUserConfig cfg = serverBlockEntity.getUserConfig();
        cfg.setEnabled(packet.enabled());
        cfg.setMaxParallelLimit(packet.maxParallelLimit());
        cfg.setMaxThreadsLimit(packet.maxThreadsLimit());
        cfg.setPowerCapEuPerTick(packet.powerCapEuPerTick());
        cfg.setAutoLubricant(packet.autoLubricant());
        cfg.setSchedulingPolicy(SchedulingPolicy.byOrdinal(packet.schedulingPolicyOrdinal()));

        String lockStr = packet.lockedRecipeId() == null ? "" : packet.lockedRecipeId().trim();
        cfg.setLockedRecipeId(lockStr.isEmpty() ? null : ResourceLocation.tryParse(lockStr));

        serverBlockEntity.getProcessingEngine().invalidateScanCache();
        serverBlockEntity.setChanged();
        // Force immediate sync back to client with clamped/applied config
        lastSentSnapshot = null;
        broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (serverBlockEntity == null) {
            return player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
        }
        return !serverBlockEntity.isRemoved()
                && player.level() == serverBlockEntity.getLevel()
                && player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
    }
}
