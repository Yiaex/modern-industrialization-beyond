package com.mib.modern_industrialization_beyond.integration.viewer;

import aztech.modern_industrialization.compat.rei.machines.MachineCategoryParams;
import aztech.modern_industrialization.compat.rei.machines.ReiMachineRecipes;
import aztech.modern_industrialization.compat.rei.machines.SteamMode;
import aztech.modern_industrialization.inventory.SlotPositions;
import aztech.modern_industrialization.machines.guicomponents.ProgressBar;
import aztech.modern_industrialization.machines.init.MIMachineRecipeTypes;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.recipe.MIBRecipeTypes;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * Integrates all 20 MIB large modular machines and 9 custom MachineRecipeTypes
 * with Modern Industrialization's unified JEI / EMI / REI viewer pipeline.
 *
 * - Registers all 9 custom MIB recipe categories + workstations so JEI/EMI/REI display
 *   every MIB processing recipe with slots, EU/t, duration, and custom process conditions.
 * - Attaches all 11 vanilla-type MIB large machines as workstations to matching vanilla MI categories.
 */
public final class MIBViewerIntegration {
    private static boolean initialized = false;

    private MIBViewerIntegration() {}

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        // 1. Register 9 custom MIB recipe categories for JEI / EMI / REI
        registerCustomCategory("large_fluid_solidifier", "Large Fluid Solidifier", MIBRecipeTypes.FLUID_SOLIDIFIER, 2, 2, 2, 0);
        registerCustomCategory("industrial_assembly_line", "Industrial Assembly Line", MIBRecipeTypes.INDUSTRIAL_ASSEMBLY_LINE, 4, 2, 2, 1);
        registerCustomCategory("precision_manufacturing_center", "IV Precision Manufacturing Center", MIBRecipeTypes.PRECISION_MANUFACTURING, 4, 2, 2, 1);
        registerCustomCategory("nano_manufacturing_center", "LuV Nanomaterial Manufacturing Center", MIBRecipeTypes.NANO_MANUFACTURING, 4, 2, 2, 2);
        registerCustomCategory("plasma_processing_center", "ZPM Plasma Processing Center", MIBRecipeTypes.PLASMA_PROCESSING, 4, 2, 2, 2);
        registerCustomCategory("large_fusion_reactor", "ZPM Large Fusion Reactor", MIBRecipeTypes.LARGE_FUSION, 2, 2, 2, 2);
        registerCustomCategory("quantum_manufacturing_center", "QT Quantum Manufacturing Center", MIBRecipeTypes.QUANTUM_MANUFACTURING, 4, 2, 2, 2);
        registerCustomCategory("large_matter_replicator", "QT Large Matter Replicator Factory", MIBRecipeTypes.MATTER_REPLICATION, 2, 2, 2, 2);
        registerCustomCategory("spacetime_manufacturing_center", "ST Spacetime Manufacturing Center", MIBRecipeTypes.SPACETIME_MANUFACTURING, 4, 3, 2, 2);

        // 0.2.2 + 0.2.3 Unified Small + Large Mineral Beneficiation Categories + Native MI JEI Click Areas
        var smallProgressRect = com.mib.modern_industrialization_beyond.smallmachine.SmallElectricMineralMachineBlockEntity.PROGRESS_BAR.toRectangle();

        registerCustomCategory("large_industrial_sifter", "Industrial Sifter", MIBRecipeTypes.INDUSTRIAL_SIFTER, 2, 4, 0, 0);
        registerSmallWorkstationAndClickArea("small_vibrating_sifter", "large_industrial_sifter", smallProgressRect);

        registerCustomCategory("large_industrial_ore_washer", "Industrial Ore Washer", MIBRecipeTypes.ORE_WASHER, 2, 3, 2, 2);
        registerSmallWorkstationAndClickArea("small_ore_washer", "large_industrial_ore_washer", smallProgressRect);

        registerCustomCategory("large_industrial_flotation_cell", "Industrial Flotation Cell", MIBRecipeTypes.FLOTATION_CELL, 2, 3, 2, 2);
        registerSmallWorkstationAndClickArea("small_flotation_cell", "large_industrial_flotation_cell", smallProgressRect);

        registerCustomCategory("large_industrial_filter_press", "Industrial Filter Press", MIBRecipeTypes.FILTER_PRESS, 2, 3, 2, 2);
        registerSmallWorkstationAndClickArea("small_filter_press", "large_industrial_filter_press", smallProgressRect);

        // 0.2.3 Unified Small + Large Magnetic Separation, Roasting & Leaching Categories
        registerPredicatedCategory(
                "small_magnetic_separator",
                "Magnetic Separator",
                MIB.id("small_magnetic_separator"),
                MIBRecipeTypes.MAGNETIC_SEPARATOR,
                recipe -> true,
                2, 3, 0, 0);
        ReiMachineRecipes.registerMachineClickArea(MIB.id("small_magnetic_separator"), smallProgressRect);
        ReiMachineRecipes.registerRecipeCategoryForMachine(MIB.id("small_magnetic_separator"), MIB.id("small_magnetic_separator"));
        ReiMachineRecipes.registerWorkstation(MIB.id("small_magnetic_separator"), MIBMachines.LARGE_INDUSTRIAL_FLOTATION_CELL.block().getId());
        ReiMachineRecipes.registerRecipeCategoryForMachine(
                MIBMachines.LARGE_INDUSTRIAL_FLOTATION_CELL.block().getId(),
                MIB.id("small_magnetic_separator"),
                ReiMachineRecipes.MachineScreenPredicate.MULTIBLOCK);

        registerPredicatedCategory(
                "small_roaster",
                "Industrial Roaster",
                MIB.id("small_roaster"),
                MIBRecipeTypes.INDUSTRIAL_ROASTER,
                recipe -> true,
                2, 3, 1, 2);
        ReiMachineRecipes.registerMachineClickArea(MIB.id("small_roaster"), smallProgressRect);
        ReiMachineRecipes.registerRecipeCategoryForMachine(MIB.id("small_roaster"), MIB.id("small_roaster"));
        ReiMachineRecipes.registerWorkstation(MIB.id("small_roaster"), MIBMachines.LARGE_INDUSTRIAL_BLAST_FURNACE.block().getId());
        ReiMachineRecipes.registerRecipeCategoryForMachine(
                MIBMachines.LARGE_INDUSTRIAL_BLAST_FURNACE.block().getId(),
                MIB.id("small_roaster"),
                ReiMachineRecipes.MachineScreenPredicate.MULTIBLOCK);

        registerPredicatedCategory(
                "small_leaching_reactor",
                "Leaching Reactor",
                MIB.id("small_leaching_reactor"),
                MIBRecipeTypes.LEACHING_REACTOR,
                recipe -> true,
                2, 3, 2, 2);
        ReiMachineRecipes.registerMachineClickArea(MIB.id("small_leaching_reactor"), smallProgressRect);
        ReiMachineRecipes.registerRecipeCategoryForMachine(MIB.id("small_leaching_reactor"), MIB.id("small_leaching_reactor"));
        ReiMachineRecipes.registerWorkstation(MIB.id("small_leaching_reactor"), MIBMachines.LARGE_INDUSTRIAL_CHEMICAL_REACTOR.block().getId());
        ReiMachineRecipes.registerWorkstation(MIB.id("small_leaching_reactor"), MIBMachines.LARGE_INDUSTRIAL_FILTER_PRESS.block().getId());
        ReiMachineRecipes.registerRecipeCategoryForMachine(
                MIBMachines.LARGE_INDUSTRIAL_CHEMICAL_REACTOR.block().getId(),
                MIB.id("small_leaching_reactor"),
                ReiMachineRecipes.MachineScreenPredicate.MULTIBLOCK);
        ReiMachineRecipes.registerRecipeCategoryForMachine(
                MIBMachines.LARGE_INDUSTRIAL_FILTER_PRESS.block().getId(),
                MIB.id("small_leaching_reactor"),
                ReiMachineRecipes.MachineScreenPredicate.MULTIBLOCK);

        // 0.2.3 High-Temperature Blast Furnace category (eu > 128) — required so GuideME & JEI
        // match high-EU vanilla BLAST_FURNACE recipes like blast_furnace/niobium_titanium_superalloy (eu=256)!
        registerPredicatedCategory(
                "large_industrial_blast_furnace_high_temp",
                "Large Industrial Blast Furnace (High-Temp)",
                MIBMachines.LARGE_INDUSTRIAL_BLAST_FURNACE.block().getId(),
                MIMachineRecipeTypes.BLAST_FURNACE,
                recipe -> recipe.eu > 128,
                4, 2, 2, 2);

        // 2. Attach all 11 vanilla-recipe-type MIB large machines as workstations on matching vanilla MI categories
        Map<ResourceLocation, MachineRecipeType> vanillaTypeMachines = Map.ofEntries(
                Map.entry(MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().getId(), MIMachineRecipeTypes.ASSEMBLER),
                Map.entry(MIBMachines.LARGE_INDUSTRIAL_MACERATOR.block().getId(), MIMachineRecipeTypes.MACERATOR),
                Map.entry(MIBMachines.LARGE_INDUSTRIAL_COMPRESSOR.block().getId(), MIMachineRecipeTypes.COMPRESSOR),
                Map.entry(MIBMachines.LARGE_INDUSTRIAL_CUTTING_MACHINE.block().getId(), MIMachineRecipeTypes.CUTTING_MACHINE),
                Map.entry(MIBMachines.LARGE_INDUSTRIAL_MIXER.block().getId(), MIMachineRecipeTypes.MIXER),
                Map.entry(MIBMachines.LARGE_INDUSTRIAL_ELECTROLYZER.block().getId(), MIMachineRecipeTypes.ELECTROLYZER),
                Map.entry(MIBMachines.LARGE_INDUSTRIAL_CENTRIFUGE.block().getId(), MIMachineRecipeTypes.CENTRIFUGE),
                Map.entry(MIBMachines.LARGE_INDUSTRIAL_CHEMICAL_REACTOR.block().getId(), MIMachineRecipeTypes.CHEMICAL_REACTOR),
                Map.entry(MIBMachines.LARGE_INDUSTRIAL_BLAST_FURNACE.block().getId(), MIMachineRecipeTypes.BLAST_FURNACE),
                Map.entry(MIBMachines.LARGE_VACUUM_FREEZER.block().getId(), MIMachineRecipeTypes.VACUUM_FREEZER),
                Map.entry(MIBMachines.LARGE_DISTILLATION_TOWER.block().getId(), MIMachineRecipeTypes.DISTILLATION_TOWER));

        for (MachineCategoryParams params : ReiMachineRecipes.categories.values()) {
            for (Map.Entry<ResourceLocation, MachineRecipeType> entry : vanillaTypeMachines.entrySet()) {
                if (params.recipeType == entry.getValue() && !params.workstations.contains(entry.getKey())) {
                    params.workstations.add(entry.getKey());
                    ReiMachineRecipes.registerRecipeCategoryForMachine(
                            entry.getKey(),
                            params.category,
                            ReiMachineRecipes.MachineScreenPredicate.MULTIBLOCK);
                }
            }
        }

        // 3. Populate UnifiedStructureRegistry with all vanilla MI & third-party MI addon multiblocks
        UnifiedStructureRegistry.syncVanillaMIMultiblocks();
    }

    private static void registerCustomCategory(
            String machinePath,
            String englishName,
            MachineRecipeType recipeType,
            int itemInCount,
            int itemOutCount,
            int fluidInCount,
            int fluidOutCount) {
        ResourceLocation id = MIB.id(machinePath);

        SlotPositions.Builder itemIn = new SlotPositions.Builder();
        for (int i = 0; i < itemInCount; i++) {
            itemIn.addSlot(28 + (i % 2) * 18, 22 + (i / 2) * 18);
        }
        SlotPositions.Builder fluidIn = new SlotPositions.Builder();
        for (int i = 0; i < fluidInCount; i++) {
            fluidIn.addSlot(28 + i * 18, 58);
        }
        SlotPositions.Builder itemOut = new SlotPositions.Builder();
        for (int i = 0; i < itemOutCount; i++) {
            itemOut.addSlot(108 + (i % 2) * 18, 22 + (i / 2) * 18);
        }
        SlotPositions.Builder fluidOut = new SlotPositions.Builder();
        for (int i = 0; i < fluidOutCount; i++) {
            fluidOut.addSlot(108 + i * 18, 58);
        }

        MachineCategoryParams params = new MachineCategoryParams(
                englishName,
                id,
                itemIn.build(),
                itemOut.build(),
                fluidIn.build(),
                fluidOut.build(),
                new ProgressBar.Params(77, 33, "arrow"),
                recipeType,
                recipe -> true,
                true,
                SteamMode.ELECTRIC_ONLY);

        ReiMachineRecipes.registerCategory(id, params);
        ReiMachineRecipes.registerWorkstation(id, id);
        ReiMachineRecipes.registerRecipeCategoryForMachine(id, id, ReiMachineRecipes.MachineScreenPredicate.MULTIBLOCK);
    }

    private static void registerPredicatedCategory(
            String categoryPath,
            String englishName,
            ResourceLocation workstationId,
            MachineRecipeType recipeType,
            java.util.function.Predicate<aztech.modern_industrialization.machines.recipe.MachineRecipe> predicate,
            int itemInCount,
            int itemOutCount,
            int fluidInCount,
            int fluidOutCount) {
        ResourceLocation categoryId = MIB.id(categoryPath);

        SlotPositions.Builder itemIn = new SlotPositions.Builder();
        for (int i = 0; i < itemInCount; i++) {
            itemIn.addSlot(28 + (i % 2) * 18, 22 + (i / 2) * 18);
        }
        SlotPositions.Builder fluidIn = new SlotPositions.Builder();
        for (int i = 0; i < fluidInCount; i++) {
            fluidIn.addSlot(28 + i * 18, 58);
        }
        SlotPositions.Builder itemOut = new SlotPositions.Builder();
        for (int i = 0; i < itemOutCount; i++) {
            itemOut.addSlot(108 + (i % 2) * 18, 22 + (i / 2) * 18);
        }
        SlotPositions.Builder fluidOut = new SlotPositions.Builder();
        for (int i = 0; i < fluidOutCount; i++) {
            fluidOut.addSlot(108 + i * 18, 58);
        }

        MachineCategoryParams params = new MachineCategoryParams(
                englishName,
                categoryId,
                itemIn.build(),
                itemOut.build(),
                fluidIn.build(),
                fluidOut.build(),
                new ProgressBar.Params(77, 33, "arrow"),
                recipeType,
                predicate,
                true,
                SteamMode.ELECTRIC_ONLY);

        ReiMachineRecipes.registerCategory(categoryId, params);
        ReiMachineRecipes.registerWorkstation(categoryId, workstationId);
        ReiMachineRecipes.registerRecipeCategoryForMachine(
                workstationId, categoryId, ReiMachineRecipes.MachineScreenPredicate.MULTIBLOCK);
    }

    private static void registerSmallWorkstationAndClickArea(
            String smallMachinePath,
            String categoryPath,
            aztech.modern_industrialization.util.Rectangle clickArea) {
        ResourceLocation smallId = MIB.id(smallMachinePath);
        ResourceLocation catId = MIB.id(categoryPath);
        ReiMachineRecipes.registerWorkstation(catId, smallId);
        ReiMachineRecipes.registerMachineClickArea(smallId, clickArea);
        ReiMachineRecipes.registerRecipeCategoryForMachine(smallId, catId);
    }
}
