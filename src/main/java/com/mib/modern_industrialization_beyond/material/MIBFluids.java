package com.mib.modern_industrialization_beyond.material;

import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Industrial process fluids spanning IV..ST: photoresist, CVD carbon vapor,
 * high-energy plasma, dense UU matter, liquid antimatter, and spacetime flux.
 */
public final class MIBFluids {
    public record RegisteredFluid(
            String id,
            int argbColor,
            DeferredHolder<FluidType, FluidType> type,
            DeferredHolder<Fluid, FlowingFluid> source,
            DeferredHolder<Fluid, FlowingFluid> flowing,
            DeferredItem<BucketItem> bucket) {}

    private static final List<RegisteredFluid> ALL = new ArrayList<>();

    public static final RegisteredFluid ELECTRONIC_ETCHANT = register("electronic_etchant", 0xFF33E888, 300, 1400);
    public static final RegisteredFluid HYDROFLUORIC_ACID = register("hydrofluoric_acid", 0xFF99F066, 300, 1150);
    public static final RegisteredFluid NATURAL_GAS = register("natural_gas", 0xFFE6D99A, 290, 200);
    public static final RegisteredFluid MINERAL_BRINE = register("mineral_brine", 0xFF70C5D8, 305, 1300);
    public static final RegisteredFluid GEOTHERMAL_FLUID = register("geothermal_fluid", 0xFFE86C2C, 850, 1100);
    public static final RegisteredFluid RARE_GAS_MIXTURE = register("rare_gas_mixture", 0xFFB596FF, 280, 150);
    public static final RegisteredFluid FLOTATION_REAGENT = register("flotation_reagent", 0xFFE6C85A, 300, 950);
    public static final RegisteredFluid MINERAL_WASTEWATER = register("mineral_wastewater", 0xFF6B7B6E, 300, 1150);
    public static final RegisteredFluid PHOTORESIST_FLUID = register("photoresist_fluid", 0xFFD98A2B, 300, 1200);
    public static final RegisteredFluid CARBON_VAPOR_PRECURSOR = register("carbon_vapor_precursor", 0xFF3A4454, 900, 600);
    public static final RegisteredFluid HIGH_ENERGY_PLASMA = register("high_energy_plasma", 0xFFFF55CC, 12000, 100);
    public static final RegisteredFluid DENSE_UU_MATTER = register("dense_uu_matter", 0xFFAA22FF, 300, 4000);
    public static final RegisteredFluid LIQUID_ANTIMATTER = register("liquid_antimatter", 0xFF22FFEE, 50, 8000);
    public static final RegisteredFluid SPACETIME_FLUX = register("spacetime_flux", 0xFF88AAFF, 50, 9999);

    private MIBFluids() {}

    @SuppressWarnings("unchecked")
    private static RegisteredFluid register(String name, int argbColor, int temperature, int density) {
        DeferredHolder<FluidType, FluidType> fluidType = MIBRegistries.FLUID_TYPES.register(
                name,
                () -> new FluidType(FluidType.Properties.create()
                        .temperature(temperature)
                        .density(density)
                        .viscosity(1000)
                        .lightLevel(temperature > 3000 ? 12 : 2)));

        BaseFlowingFluid.Properties[] propsRef = new BaseFlowingFluid.Properties[1];

        DeferredHolder<Fluid, FlowingFluid> source = MIBRegistries.FLUIDS.register(
                name, () -> new BaseFlowingFluid.Source(propsRef[0]));
        DeferredHolder<Fluid, FlowingFluid> flowing = MIBRegistries.FLUIDS.register(
                "flowing_" + name, () -> new BaseFlowingFluid.Flowing(propsRef[0]));
        DeferredItem<BucketItem> bucket = MIBRegistries.ITEMS.register(
                name + "_bucket",
                () -> new BucketItem(source.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));

        propsRef[0] = new BaseFlowingFluid.Properties(fluidType, source, flowing).bucket(bucket);

        RegisteredFluid reg = new RegisteredFluid(name, argbColor, fluidType, source, flowing, bucket);
        ALL.add(reg);
        return reg;
    }

    public static List<RegisteredFluid> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static void init() {
        // Trigger static registration
    }
}
