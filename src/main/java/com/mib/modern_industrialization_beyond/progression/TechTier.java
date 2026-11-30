package com.mib.modern_industrialization_beyond.progression;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.config.MIBServerConfig;
import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * The nine-tier electric industrial progression of Modern Industrialization: Beyond.
 * LV through EV remain strictly single-threaded; IV unlocks independent multithreading.
 */
public enum TechTier implements StringRepresentable {
    LV(1, "lv", "LV", 32L, 2, 1),
    MV(2, "mv", "MV", 128L, 4, 1),
    HV(3, "hv", "HV", 1_024L, 8, 1),
    EV(4, "ev", "EV", 8_192L, 16, 1),
    IV(5, "iv", "IV", 65_536L, 32, 2),
    LUV(6, "luv", "LuV", 524_288L, 64, 4),
    ZPM(7, "zpm", "ZPM", 8_388_608L, 128, 8),
    QT(8, "qt", "QT", 128_000_000L, 256, 16),
    ST(9, "st", "ST", 1_024_000_000L, 512, 32);

    public static final Codec<TechTier> CODEC = StringRepresentable.fromEnum(TechTier::values);
    public static final StreamCodec<ByteBuf, TechTier> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(TechTier::byIndexOrDefault, TechTier::tierNumber);

    private final int tierNumber;
    private final String idName;
    private final String code;
    private final long defaultEuPerTick;
    private final int defaultMaxParallel;
    private final int defaultMaxThreads;

    TechTier(int tierNumber, String idName, String code, long defaultEuPerTick, int defaultMaxParallel, int defaultMaxThreads) {
        this.tierNumber = tierNumber;
        this.idName = idName;
        this.code = code;
        this.defaultEuPerTick = defaultEuPerTick;
        this.defaultMaxParallel = defaultMaxParallel;
        this.defaultMaxThreads = defaultMaxThreads;
    }

    public int tierNumber() {
        return tierNumber;
    }

    public String idName() {
        return idName;
    }

    public String code() {
        return code;
    }

    public long defaultEuPerTick() {
        return defaultEuPerTick;
    }

    public int defaultMaxParallel() {
        return defaultMaxParallel;
    }

    public int defaultMaxThreads() {
        return defaultMaxThreads;
    }

    public boolean isMultithreadingAllowed() {
        return tierNumber >= IV.tierNumber;
    }

    public boolean isAtLeast(TechTier required) {
        return this.tierNumber >= required.tierNumber;
    }

    public int configuredMaxParallel() {
        return MIBServerConfig.INSTANCE.getMaxParallel(this);
    }

    public int configuredMaxThreads() {
        return MIBServerConfig.INSTANCE.getMaxThreads(this);
    }

    /**
     * Theoretical aggregate parallelism (maxParallel * maxThreads).
     * Strictly informational; never used as a shared parallel pool across threads.
     */
    public long theoreticalCombinedParallel() {
        return SafeLongMath.mulClamped(configuredMaxParallel(), configuredMaxThreads());
    }

    public long defaultTheoreticalCombinedParallel() {
        return SafeLongMath.mulClamped(defaultMaxParallel, defaultMaxThreads);
    }

    public MutableComponent displayName() {
        return Component.translatable("tier." + MIB.ID + "." + idName);
    }

    @Override
    public String getSerializedName() {
        return idName;
    }

    public static Optional<TechTier> byName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String normalized = name.toLowerCase(Locale.ROOT);
        if ("superconductor".equals(normalized) || "sv".equals(normalized)) {
            return Optional.of(QT);
        }
        for (TechTier tier : values()) {
            if (tier.idName.equals(normalized)) {
                return Optional.of(tier);
            }
        }
        return Optional.empty();
    }

    public static TechTier byIndexOrDefault(int tierNumber) {
        for (TechTier tier : values()) {
            if (tier.tierNumber == tierNumber) {
                return tier;
            }
        }
        return LV;
    }

    public static TechTier byTierNumber(int tierNumber) {
        return byIndexOrDefault(tierNumber);
    }
}
