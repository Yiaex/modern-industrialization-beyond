package com.mib.modern_industrialization_beyond.energy;

import aztech.modern_industrialization.api.energy.CableTier;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.config.MIBStartupConfig;
import com.mib.modern_industrialization_beyond.core.MIBBlocks;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.EnumMap;
import java.util.Map;
import java.util.NoSuchElementException;
import net.minecraft.resources.ResourceLocation;

/**
 * Registers the four new MIB cable tiers (IV, LuV, ZPM, ST) into Modern Industrialization's
 * CableTier registry while reusing vanilla MI LV, MV, HV, EV, and SUPERCONDUCTOR (mapped to QT).
 */
public final class MIBCableTiers {
    public static CableTier IV;
    public static CableTier LUV;
    public static CableTier ZPM;
    public static CableTier ST;

    private static final Map<TechTier, CableTier> BY_TECH_TIER = new EnumMap<>(TechTier.class);
    private static boolean initialized = false;

    private MIBCableTiers() {}

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        long ivEu = readOrDefault(MIBStartupConfig.INSTANCE.ivCableEu, TechTier.IV.defaultEuPerTick());
        long luvEu = readOrDefault(MIBStartupConfig.INSTANCE.luvCableEu, TechTier.LUV.defaultEuPerTick());
        long zpmEu = readOrDefault(MIBStartupConfig.INSTANCE.zpmCableEu, TechTier.ZPM.defaultEuPerTick());
        long stEu = readOrDefault(MIBStartupConfig.INSTANCE.stCableEu, TechTier.ST.defaultEuPerTick());

        IV = registerOrLookup("iv", "IV", "Insane Voltage", ivEu, MIBBlocks.IV_MACHINE_HULL.getId());
        LUV = registerOrLookup("luv", "LuV", "Ludicrous Voltage", luvEu, MIBBlocks.LUV_MACHINE_HULL.getId());
        ZPM = registerOrLookup("zpm", "ZPM", "Zero Point Module", zpmEu, MIBBlocks.ZPM_MACHINE_HULL.getId());
        ST = registerOrLookup("st", "ST", "Spacetime Voltage", stEu, MIBBlocks.ST_MACHINE_HULL.getId());

        BY_TECH_TIER.put(TechTier.LV, CableTier.LV);
        BY_TECH_TIER.put(TechTier.MV, CableTier.MV);
        BY_TECH_TIER.put(TechTier.HV, CableTier.HV);
        BY_TECH_TIER.put(TechTier.EV, CableTier.EV);
        BY_TECH_TIER.put(TechTier.IV, IV);
        BY_TECH_TIER.put(TechTier.LUV, LUV);
        BY_TECH_TIER.put(TechTier.ZPM, ZPM);
        BY_TECH_TIER.put(TechTier.QT, CableTier.SUPERCONDUCTOR);
        BY_TECH_TIER.put(TechTier.ST, ST);
    }

    private static long readOrDefault(net.neoforged.neoforge.common.ModConfigSpec.LongValue value, long fallback) {
        return MIBStartupConfig.SPEC.isLoaded() ? value.getAsLong() : fallback;
    }

    private static CableTier registerOrLookup(String name, String shortName, String longName, long eu, ResourceLocation hullKey) {
        try {
            CableTier existing = CableTier.getTier(name);
            MIB.LOGGER.warn("CableTier '{}' already registered (eu={}); reusing existing tier for compatibility.", name, existing.eu);
            return existing;
        } catch (NoSuchElementException ignored) {
            // Expected when no other mod registered this tier name
        }

        CableTier tier = new CableTier(name, shortName, longName, eu, hullKey, false);
        CableTier.addTier(tier);
        MIB.LOGGER.info("Registered MIB CableTier '{}' ({} EU/t, max transfer {} EU/t).", name, eu, tier.getMaxTransfer());
        return tier;
    }

    public static CableTier of(TechTier techTier) {
        CableTier tier = BY_TECH_TIER.get(techTier);
        if (tier != null) {
            return tier;
        }
        return switch (techTier) {
            case LV -> CableTier.LV;
            case MV -> CableTier.MV;
            case HV -> CableTier.HV;
            case EV -> CableTier.EV;
            case QT -> CableTier.SUPERCONDUCTOR;
            default -> throw new IllegalStateException("MIBCableTiers not initialized before querying " + techTier);
        };
    }

    public static long getEffectiveEu(TechTier techTier) {
        CableTier tier = BY_TECH_TIER.get(techTier);
        return tier != null ? tier.getEu() : techTier.defaultEuPerTick();
    }

    public static TechTier fromCableTier(CableTier cableTier) {
        for (var entry : BY_TECH_TIER.entrySet()) {
            if (entry.getValue() == cableTier) {
                return entry.getKey();
            }
        }
        return TechTier.byName(cableTier.name).orElse(TechTier.LV);
    }
}
