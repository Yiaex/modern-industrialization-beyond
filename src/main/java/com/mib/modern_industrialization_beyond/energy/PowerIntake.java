package com.mib.modern_industrialization_beyond.energy;

import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import com.mib.modern_industrialization_beyond.progression.TechTier;

public enum PowerIntake {
    BUSBAR("busbar_input_hatch", 60),
    COUPLER("flux_coupling_hatch", 32);

    public static final int LINK_RANGE = 16;
    private final String suffix;
    private final int bufferTicks;

    PowerIntake(String suffix, int bufferTicks) {
        this.suffix = suffix;
        this.bufferTicks = bufferTicks;
    }

    public String id(TechTier tier) {
        return tier.idName() + "_" + suffix;
    }

    public long rate(TechTier tier) {
        long multiplier = this == BUSBAR ? 16L << (tier.tierNumber() - 1) : switch (tier) {
            case LV -> 64;
            case MV -> 128;
            case HV -> 256;
            case EV -> 512;
            case IV -> 2_048;
            case LUV -> 8_192;
            case ZPM -> 32_768;
            case QT -> 65_536;
            case ST -> 131_072;
        };
        return SafeLongMath.mulClamped(MIBCableTiers.getEffectiveEu(tier), multiplier);
    }

    public long capacity(TechTier tier) {
        return SafeLongMath.mulClamped(rate(tier), bufferTicks);
    }
}
