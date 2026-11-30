package com.mib.modern_industrialization_beyond.worldgen.fluid;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegistry;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Underground 3x3-chunk fluid reservoir archetypes spanning Overworld, Nether, and End.
 * Reuses MI's Crude Oil directly and adds MIB's audited Natural Gas, Lithium-Rich Mineral Brine,
 * Deep Geothermal Fluid, and Rare-Gas Mixture reservoirs with finite capacity + slow recharge floor.
 */
public enum FluidReservoirType {
    CRUDE_OIL(
            "crude_oil_reservoir",
            ResourceLocation.parse("modern_industrialization:crude_oil"),
            Set.of(VeinRegistry.OVERWORLD),
            34, 1_500_000L, 4_000_000L, 250, 25, "MV"),
    NATURAL_GAS(
            "natural_gas_reservoir",
            MIB.id("natural_gas"),
            Set.of(VeinRegistry.OVERWORLD),
            28, 2_000_000L, 5_000_000L, 350, 35, "MV"),
    MINERAL_BRINE(
            "mineral_brine_reservoir",
            MIB.id("mineral_brine"),
            Set.of(VeinRegistry.OVERWORLD),
            22, 1_200_000L, 3_500_000L, 220, 25, "HV"),
    GEOTHERMAL_FLUID(
            "geothermal_fluid_reservoir",
            MIB.id("geothermal_fluid"),
            Set.of(VeinRegistry.OVERWORLD, VeinRegistry.NETHER),
            24, 2_500_000L, 6_000_000L, 300, 40, "HV"),
    RARE_GAS_MIXTURE(
            "rare_gas_reservoir",
            MIB.id("rare_gas_mixture"),
            Set.of(VeinRegistry.OVERWORLD, VeinRegistry.END),
            12, 800_000L, 2_200_000L, 160, 18, "EV");

    public final String id;
    public final ResourceLocation fluidId;
    public final Set<ResourceLocation> dimensions;
    public final int weight;
    public final long minCapacityMb;
    public final long maxCapacityMb;
    public final int peakYieldMb;
    public final int floorYieldMb;
    public final String stageCode;

    FluidReservoirType(
            String id,
            ResourceLocation fluidId,
            Set<ResourceLocation> dimensions,
            int weight,
            long minCapacityMb,
            long maxCapacityMb,
            int peakYieldMb,
            int floorYieldMb,
            String stageCode) {
        this.id = id;
        this.fluidId = fluidId;
        this.dimensions = dimensions;
        this.weight = weight;
        this.minCapacityMb = minCapacityMb;
        this.maxCapacityMb = maxCapacityMb;
        this.peakYieldMb = peakYieldMb;
        this.floorYieldMb = floorYieldMb;
        this.stageCode = stageCode;
    }

    public String displayNameKey() {
        return "reservoir." + MIB.ID + "." + id;
    }

    public Fluid resolveFluid() {
        if (!BuiltInRegistries.FLUID.containsKey(fluidId)) {
            return Fluids.EMPTY;
        }
        return BuiltInRegistries.FLUID.get(fluidId);
    }

    public static FluidReservoirType byId(String id) {
        for (FluidReservoirType t : values()) {
            if (t.id.equals(id)) return t;
        }
        return null;
    }
}
