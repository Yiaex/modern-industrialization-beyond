package com.mib.modern_industrialization_beyond.engineering;

import com.mib.modern_industrialization_beyond.MIB;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The 9 operational modes of the Industrial Engineering Terminal.
 */
public enum TerminalMode {
    PREVIEW("preview"),
    SCAN("scan"),
    BUILD("build"),
    COMPLETE("complete"),
    REPAIR("repair"),
    DISMANTLE("dismantle"),
    UPGRADE("upgrade"),
    MIGRATE("migrate"),
    BLUEPRINT("blueprint");

    public static final Codec<TerminalMode> CODEC = Codec.STRING.xmap(
            TerminalMode::byIdOrDefault,
            TerminalMode::id);

    public static final StreamCodec<ByteBuf, TerminalMode> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(TerminalMode::byOrdinal, TerminalMode::ordinal);

    private final String id;

    TerminalMode(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public Component displayName() {
        return Component.translatable("terminal_mode." + MIB.ID + "." + id);
    }

    public boolean isMaintenanceOnly() {
        return this == MIGRATE;
    }

    public static TerminalMode[] normalModes() {
        return new TerminalMode[] {
                PREVIEW, SCAN, BUILD, COMPLETE, REPAIR, DISMANTLE, UPGRADE, BLUEPRINT
        };
    }

    public TerminalMode next() {
        return nextNormalMode();
    }

    public TerminalMode nextNormalMode() {
        TerminalMode[] normal = normalModes();
        for (int i = 0; i < normal.length; i++) {
            if (normal[i] == this) {
                return normal[(i + 1) % normal.length];
            }
        }
        return PREVIEW;
    }

    public static TerminalMode byOrdinal(int ord) {
        TerminalMode[] vals = values();
        return (ord >= 0 && ord < vals.length) ? vals[ord] : PREVIEW;
    }

    public static TerminalMode byIdOrDefault(String id) {
        if (id == null) return PREVIEW;
        String lower = id.toLowerCase(Locale.ROOT);
        for (TerminalMode m : values()) {
            if (m.id.equals(lower)) return m;
        }
        return PREVIEW;
    }
}
