package com.mib.modern_industrialization_beyond.engineering.source;

import org.jetbrains.annotations.Nullable;

/**
 * Core-side bridge slot populated ONLY by {@code MIBAE2Bootstrap} when Applied Energistics 2 is installed.
 * Keeps core engineering packages 100% free of {@code appeng.*} imports so AE2=false builds never crash.
 */
public final class AE2TerminalBridgeRegistry {
    @Nullable
    private static volatile IMaterialSource ae2Source;

    private AE2TerminalBridgeRegistry() {}

    public static void register(IMaterialSource source) {
        ae2Source = source;
    }

    @Nullable
    public static IMaterialSource get() {
        return ae2Source;
    }

    public static boolean isAe2BridgeInstalled() {
        return ae2Source != null;
    }
}
