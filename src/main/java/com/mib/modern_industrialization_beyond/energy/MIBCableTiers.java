package com.mib.modern_industrialization_beyond.energy;

import aztech.modern_industrialization.api.energy.CableTier;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.config.MIBStartupConfig;
import com.mib.modern_industrialization_beyond.core.MIBBlocks;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.EnumMap;
import java.util.List;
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
        long ivEu = readOrDefault(MIBStartupConfig.INSTANCE.ivCableEu, TechTier.IV.defaultEuPerTick());
        long luvEu = readOrDefault(MIBStartupConfig.INSTANCE.luvCableEu, TechTier.LUV.defaultEuPerTick());
        long zpmEu = readOrDefault(MIBStartupConfig.INSTANCE.zpmCableEu, TechTier.ZPM.defaultEuPerTick());
        long stEu = readOrDefault(MIBStartupConfig.INSTANCE.stCableEu, TechTier.ST.defaultEuPerTick());

        // Resolve pre-registered tiers first. MI orders its networks by effective EU/t, so a
        // reused tier has to be validated just like a tier we register ourselves.
        var existingTiers = CableTier.allTiers();
        CableTier existingIv = lookup("iv");
        CableTier existingLuv = lookup("luv");
        CableTier existingZpm = lookup("zpm");
        CableTier existingSt = lookup("st");
        CableVoltageOrder.validate(CableTier.EV.getEu(), effective(existingIv, ivEu), effective(existingLuv, luvEu),
                effective(existingZpm, zpmEu), CableTier.SUPERCONDUCTOR.getEu(), effective(existingSt, stEu));
        rejectConflict(existingTiers, existingIv, "iv", ivEu);
        rejectConflict(existingTiers, existingLuv, "luv", luvEu);
        rejectConflict(existingTiers, existingZpm, "zpm", zpmEu);
        rejectConflict(existingTiers, existingSt, "st", stEu);

        IV = registerOrReuse(existingIv, "iv", "IV", "Insane Voltage", ivEu, MIBBlocks.IV_MACHINE_HULL.getId());
        LUV = registerOrReuse(existingLuv, "luv", "LuV", "Ludicrous Voltage", luvEu, MIBBlocks.LUV_MACHINE_HULL.getId());
        ZPM = registerOrReuse(existingZpm, "zpm", "ZPM", "Zero Point Module", zpmEu, MIBBlocks.ZPM_MACHINE_HULL.getId());
        ST = registerOrReuse(existingSt, "st", "ST", "Spacetime Voltage", stEu, MIBBlocks.ST_MACHINE_HULL.getId());

        BY_TECH_TIER.put(TechTier.LV, CableTier.LV);
        BY_TECH_TIER.put(TechTier.MV, CableTier.MV);
        BY_TECH_TIER.put(TechTier.HV, CableTier.HV);
        BY_TECH_TIER.put(TechTier.EV, CableTier.EV);
        BY_TECH_TIER.put(TechTier.IV, IV);
        BY_TECH_TIER.put(TechTier.LUV, LUV);
        BY_TECH_TIER.put(TechTier.ZPM, ZPM);
        BY_TECH_TIER.put(TechTier.QT, CableTier.SUPERCONDUCTOR);
        BY_TECH_TIER.put(TechTier.ST, ST);
        initialized = true;
    }

    private static long readOrDefault(net.neoforged.neoforge.common.ModConfigSpec.LongValue value, long fallback) {
        return MIBStartupConfig.SPEC.isLoaded() ? value.getAsLong() : fallback;
    }

    private static CableTier lookup(String name) {
        try {
            return CableTier.getTier(name);
        } catch (NoSuchElementException ignored) {
            return null;
        }
    }

    private static long effective(CableTier existing, long configured) {
        return existing == null ? configured : existing.getEu();
    }

    private static void rejectConflict(List<CableTier> existingTiers, CableTier reused, String name, long eu) {
        if (reused != null) {
            return;
        }
        for (CableTier existing : existingTiers) {
            if (existing.getEu() == eu) {
                throw new IllegalArgumentException("MIB cable tier '" + name + "' needs a unique voltage: " + eu
                        + " EU/t is already used by MI cable tier '" + existing.name
                        + "'. Change this MIB voltage under [cable_tiers] in the startup config.");
            }
        }
    }

    private static CableTier registerOrReuse(CableTier existing, String name, String shortName, String longName,
                                            long eu, ResourceLocation hullKey) {
        if (existing != null) {
            MIB.LOGGER.warn("CableTier '{}' already registered (eu={}); reusing existing tier for compatibility.", name, existing.eu);
            return existing;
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
