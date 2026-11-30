package com.mib.modern_industrialization_beyond.recipe;

import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Central registration point for MIB's custom MI-compatible MachineRecipeTypes
 * spanning Phase 5 general large machines and Phase 6 IV..ST tier manufacturing centers.
 */
public final class MIBRecipeTypes {
    private static final List<MachineRecipeType> REGISTERED = new ArrayList<>();

    // Phase 5 general large machine recipe types
    public static final MachineRecipeType FLUID_SOLIDIFIER = create("fluid_solidifier")
            .withFluidInputs()
            .withItemInputs()
            .withItemOutputs();
    public static final MachineRecipeType INDUSTRIAL_ASSEMBLY_LINE = create("industrial_assembly_line")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();

    // 0.2.2 Mineral Beneficiation & Hydro-Metallurgy recipe types
    public static final MachineRecipeType INDUSTRIAL_SIFTER = create("industrial_sifter")
            .withItemInputs()
            .withItemOutputs();
    public static final MachineRecipeType ORE_WASHER = create("ore_washer")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();
    public static final MachineRecipeType FLOTATION_CELL = create("flotation_cell")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();
    public static final MachineRecipeType FILTER_PRESS = create("filter_press")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();

    // 0.2.3 Unified Small + Large Mineral Beneficiation & Hydro-Metallurgy recipe types
    public static final MachineRecipeType MAGNETIC_SEPARATOR = create("magnetic_separator")
            .withItemInputs()
            .withItemOutputs();
    public static final MachineRecipeType INDUSTRIAL_ROASTER = create("industrial_roaster")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();
    public static final MachineRecipeType LEACHING_REACTOR = create("leaching_reactor")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();

    // Phase 6 IV..ST stage-exclusive recipe types
    public static final MachineRecipeType PRECISION_MANUFACTURING = create("precision_manufacturing")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();
    public static final MachineRecipeType NANO_MANUFACTURING = create("nano_manufacturing")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();
    public static final MachineRecipeType PLASMA_PROCESSING = create("plasma_processing")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();
    public static final MachineRecipeType LARGE_FUSION = create("large_fusion")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();
    public static final MachineRecipeType QUANTUM_MANUFACTURING = create("quantum_manufacturing")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();
    public static final MachineRecipeType MATTER_REPLICATION = create("matter_replication")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();
    public static final MachineRecipeType SPACETIME_MANUFACTURING = create("spacetime_manufacturing")
            .withItemInputs()
            .withFluidInputs()
            .withItemOutputs()
            .withFluidOutputs();

    private MIBRecipeTypes() {}

    public static MachineRecipeType create(String path) {
        MachineRecipeType type = new MachineRecipeType(MIB.id(path));
        MIBRegistries.RECIPE_TYPES.register(path, () -> type);
        MIBRegistries.RECIPE_SERIALIZERS.register(path, () -> type);
        REGISTERED.add(type);
        return type;
    }

    public static List<MachineRecipeType> all() {
        return Collections.unmodifiableList(REGISTERED);
    }

    public static void init() {
        // Trigger static initialization
    }
}
