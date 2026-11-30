package com.mib.modern_industrialization_beyond.engineering;

import com.mib.modern_industrialization_beyond.MIB;
import net.minecraft.network.chat.Component;

/**
 * Honest real-time Applied Energistics 2 wireless network status for the Industrial Engineering Terminal.
 * Never reports {@link #ONLINE} merely because an old link NBT tag exists on the item!
 */
public enum AE2LinkStatus {
    NOT_INSTALLED("not_installed", 0xFF94A3B8),
    UNLINKED("unlinked", 0xFFFACC15),
    OFFLINE_OR_OUT_OF_RANGE("offline", 0xFFF87171),
    ONLINE("online", 0xFF4ADE80);

    private final String id;
    private final int color;

    AE2LinkStatus(String id, int color) {
        this.id = id;
        this.color = color;
    }

    public String id() {
        return id;
    }

    public int color() {
        return color;
    }

    public boolean isUsable() {
        return this == ONLINE;
    }

    public Component displayName() {
        return Component.translatable("gui." + MIB.ID + ".terminal.ae2_status." + id);
    }

    public static AE2LinkStatus byOrdinal(int ord) {
        AE2LinkStatus[] vals = values();
        return (ord >= 0 && ord < vals.length) ? vals[ord] : NOT_INSTALLED;
    }
}
