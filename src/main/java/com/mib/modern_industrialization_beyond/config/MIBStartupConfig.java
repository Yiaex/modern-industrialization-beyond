package com.mib.modern_industrialization_beyond.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

public final class MIBStartupConfig {
    public static final MIBStartupConfig INSTANCE;
    public static final ModConfigSpec SPEC;

    public final ModConfigSpec.BooleanValue enableAe2Compat;
    public final ModConfigSpec.LongValue ivCableEu;
    public final ModConfigSpec.LongValue luvCableEu;
    public final ModConfigSpec.LongValue zpmCableEu;
    public final ModConfigSpec.LongValue stCableEu;

    static {
        Pair<MIBStartupConfig, ModConfigSpec> pair = new ModConfigSpec.Builder().configure(MIBStartupConfig::new);
        INSTANCE = pair.getLeft();
        SPEC = pair.getRight();
    }

    private MIBStartupConfig(ModConfigSpec.Builder builder) {
        builder.push("integration");
        enableAe2Compat = builder
                .comment("Enable optional Applied Energistics 2 integration (ME Industrial Pattern Hatch) when AE2 is installed.")
                .define("enableAe2Compat", true);
        builder.pop();

        builder.push("cable_tiers");
        ivCableEu = builder
                .comment("Base EU/t for T5 IV CableTier (default 65536 = 8x EV). Must be unique across all registered MI cable tiers.")
                .defineInRange("ivCableEu", 65_536L, 16_384L, 127_999_997L);
        luvCableEu = builder
                .comment("Base EU/t for T6 LuV CableTier (default 524288 = 8x IV). Must be strictly greater than IV and less than ZPM.")
                .defineInRange("luvCableEu", 524_288L, 32_768L, 127_999_998L);
        zpmCableEu = builder
                .comment("Base EU/t for T7 ZPM CableTier (default 8388608). Must be strictly greater than LuV and less than QT (128000000).")
                .defineInRange("zpmCableEu", 8_388_608L, 65_536L, 127_999_999L);
        stCableEu = builder
                .comment("Base EU/t for T9 ST CableTier (default 1024000000 = 8x QT). Capped to avoid long overflow in MI networks.")
                .defineInRange("stCableEu", 1_024_000_000L, 128_000_001L, 2_000_000_000L);
        builder.pop();
    }
}
