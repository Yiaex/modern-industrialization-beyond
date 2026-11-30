package com.mib.modern_industrialization_beyond.network;

import com.mib.modern_industrialization_beyond.engineering.TerminalConfigData;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.prospecting.VeinMapSnapshot;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Dedicated-server-safe callback bridge populated ONLY by {@code MIBClient}.
 * Allows common network packets in {@code src/main} to invoke client screens & hologram updates
 * with zero {@code net.minecraft.client.*} imports.
 */
public final class ClientEngineeringHooks {
    @FunctionalInterface
    public interface OpenTerminalScreenHandler {
        void open(S2COpenEngineeringScreenPacket snapshot);
    }

    @FunctionalInterface
    public interface HologramSyncHandler {
        void sync(boolean enabled, ResourceLocation machineId, String variantId, BlockPos controllerPos, Direction facing, TechTier tier);
    }

    @Nullable
    private static volatile OpenTerminalScreenHandler openTerminalHandler;
    @Nullable
    private static volatile HologramSyncHandler hologramSyncHandler;
    @Nullable
    private static volatile Consumer<VeinMapSnapshot> openVeinMapHandler;

    private ClientEngineeringHooks() {}

    public static void registerOpenTerminalHandler(OpenTerminalScreenHandler handler) {
        openTerminalHandler = handler;
    }

    public static void registerHologramSyncHandler(HologramSyncHandler handler) {
        hologramSyncHandler = handler;
    }

    public static void registerOpenVeinMapHandler(Consumer<VeinMapSnapshot> handler) {
        openVeinMapHandler = handler;
    }

    public static void openTerminalScreen(S2COpenEngineeringScreenPacket snapshot) {
        OpenTerminalScreenHandler h = openTerminalHandler;
        if (h != null) {
            h.open(snapshot);
        }
    }

    public static void syncHologram(
            boolean enabled, ResourceLocation machineId, String variantId, BlockPos controllerPos, Direction facing, TechTier tier) {
        HologramSyncHandler h = hologramSyncHandler;
        if (h != null) {
            h.sync(enabled, machineId, variantId, controllerPos, facing, tier);
        }
    }

    public static void openVeinMap(VeinMapSnapshot snapshot) {
        Consumer<VeinMapSnapshot> h = openVeinMapHandler;
        if (h != null) {
            h.accept(snapshot);
        }
    }
}
