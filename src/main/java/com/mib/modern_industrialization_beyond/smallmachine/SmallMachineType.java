package com.mib.modern_industrialization_beyond.smallmachine;

import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.recipe.MIBRecipeTypes;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/**
 * Authoritative specification of all 7 single-block small mineral processing machines.
 * Each small machine shares its exact {@link MachineRecipeType} with its paired large multiblock(s)
 * so recipes are 100% unified across early single-block lines and mid/late large multiblock plants.
 */
public enum SmallMachineType {
    VIBRATING_SIFTER(
            "small_vibrating_sifter",
            "LV",
            TechTier.LV,
            32L,
            () -> MIBRecipeTypes.INDUSTRIAL_SIFTER,
            2, 4, 0, 0,
            "large_industrial_sifter"),
    ORE_WASHER(
            "small_ore_washer",
            "LV/MV",
            TechTier.MV,
            64L,
            () -> MIBRecipeTypes.ORE_WASHER,
            2, 3, 2, 2,
            "large_industrial_ore_washer"),
    MAGNETIC_SEPARATOR(
            "small_magnetic_separator",
            "MV",
            TechTier.MV,
            64L,
            () -> MIBRecipeTypes.MAGNETIC_SEPARATOR,
            2, 3, 0, 0,
            "large_industrial_flotation_cell"),
    FLOTATION_CELL(
            "small_flotation_cell",
            "MV/HV",
            TechTier.HV,
            128L,
            () -> MIBRecipeTypes.FLOTATION_CELL,
            2, 3, 2, 2,
            "large_industrial_flotation_cell"),
    ROASTER(
            "small_roaster",
            "MV",
            TechTier.MV,
            64L,
            () -> MIBRecipeTypes.INDUSTRIAL_ROASTER,
            2, 3, 1, 2,
            "large_industrial_blast_furnace"),
    LEACHING_REACTOR(
            "small_leaching_reactor",
            "MV/HV",
            TechTier.HV,
            128L,
            () -> MIBRecipeTypes.LEACHING_REACTOR,
            2, 3, 2, 2,
            "large_industrial_chemical_reactor"),
    FILTER_PRESS(
            "small_filter_press",
            "MV/HV",
            TechTier.HV,
            128L,
            () -> MIBRecipeTypes.FILTER_PRESS,
            2, 3, 2, 2,
            "large_industrial_filter_press");

    private final String id;
    private final String stageCode;
    private final TechTier maxBaseTier;
    private final long baseMaxRecipeEu;
    private final Supplier<MachineRecipeType> recipeTypeSupplier;
    private final int itemInCount;
    private final int itemOutCount;
    private final int fluidInCount;
    private final int fluidOutCount;
    private final String pairedLargeMachinePath;

    SmallMachineType(
            String id,
            String stageCode,
            TechTier maxBaseTier,
            long baseMaxRecipeEu,
            Supplier<MachineRecipeType> recipeTypeSupplier,
            int itemInCount,
            int itemOutCount,
            int fluidInCount,
            int fluidOutCount,
            String pairedLargeMachinePath) {
        this.id = id;
        this.stageCode = stageCode;
        this.maxBaseTier = maxBaseTier;
        this.baseMaxRecipeEu = baseMaxRecipeEu;
        this.recipeTypeSupplier = recipeTypeSupplier;
        this.itemInCount = itemInCount;
        this.itemOutCount = itemOutCount;
        this.fluidInCount = fluidInCount;
        this.fluidOutCount = fluidOutCount;
        this.pairedLargeMachinePath = pairedLargeMachinePath;
    }

    public String id() { return id; }
    public ResourceLocation blockId() { return MIB.id(id); }
    public String stageCode() { return stageCode; }
    public TechTier maxBaseTier() { return maxBaseTier; }
    public long baseMaxRecipeEu() { return baseMaxRecipeEu; }
    public MachineRecipeType recipeType() { return recipeTypeSupplier.get(); }
    public int itemInCount() { return itemInCount; }
    public int itemOutCount() { return itemOutCount; }
    public int fluidInCount() { return fluidInCount; }
    public int fluidOutCount() { return fluidOutCount; }
    public ResourceLocation pairedLargeMachineId() { return MIB.id(pairedLargeMachinePath); }
    public String pairedLargeMachinePath() { return pairedLargeMachinePath; }

    public static SmallMachineType byOrdinal(int ord) {
        SmallMachineType[] all = values();
        return all[Math.max(0, Math.min(ord, all.length - 1))];
    }
}
