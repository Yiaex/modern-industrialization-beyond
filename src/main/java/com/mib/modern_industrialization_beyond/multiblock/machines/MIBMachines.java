package com.mib.modern_industrialization_beyond.multiblock.machines;

import aztech.modern_industrialization.compat.rei.machines.ReiMachineRecipes;
import aztech.modern_industrialization.machines.init.MIMachineRecipeTypes;
import aztech.modern_industrialization.machines.multiblocks.ShapeTemplate;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMachineBlock;
import com.mib.modern_industrialization_beyond.machine.MIBMachineRegistration;
import com.mib.modern_industrialization_beyond.machine.MIBMachineRegistration.RegisteredMachine;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleType;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.recipe.MIBRecipeTypes;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;
import org.jetbrains.annotations.Nullable;

/**
 * Central registry for all 20 MIB large modular multiblock machines (v2 architectural + v1 legacy).
 */
public final class MIBMachines {
    private record DefEntry(ResourceLocation id, Supplier<UnifiedMultiblockDefinition> def) {}

    private static final List<DeferredBlock<BeyondMachineBlock>> ALL_CONTROLLERS = new ArrayList<>();
    private static final List<net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, ? extends net.minecraft.world.level.block.entity.BlockEntityType<? extends aztech.modern_industrialization.machines.MachineBlockEntity>>> ALL_BLOCK_ENTITY_TYPES = new ArrayList<>();
    private static final List<DefEntry> ALL_DEFINITIONS = new ArrayList<>();

    // Phase 2 Core Prototype (MV..ST)
    public static final RegisteredMachine<LargeAssemblerBlockEntity> LARGE_INDUSTRIAL_ASSEMBLER;

    // Phase 5 MV General Large Machines
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_INDUSTRIAL_MACERATOR;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_INDUSTRIAL_COMPRESSOR;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_INDUSTRIAL_CUTTING_MACHINE;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_INDUSTRIAL_MIXER;

    // Phase 5 HV General Large Machines
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_INDUSTRIAL_ELECTROLYZER;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_INDUSTRIAL_CENTRIFUGE;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_INDUSTRIAL_CHEMICAL_REACTOR;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_FLUID_SOLIDIFIER;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_INDUSTRIAL_BLAST_FURNACE;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_VACUUM_FREEZER;

    // Phase 5 EV General Large Machines
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_DISTILLATION_TOWER;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> INDUSTRIAL_ASSEMBLY_LINE;

    // Phase 6 IV..ST Tier-Specific Large Manufacturing Centers & Endgame Multiblocks
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> PRECISION_MANUFACTURING_CENTER;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> NANO_MANUFACTURING_CENTER;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> PLASMA_PROCESSING_CENTER;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_FUSION_REACTOR;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> QUANTUM_MANUFACTURING_CENTER;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_MATTER_REPLICATOR;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> SPACETIME_MANUFACTURING_CENTER;

    // 0.2.2 Industrial Mineral Beneficiation & Hydro-Metallurgy Large Machines
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_INDUSTRIAL_SIFTER;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_INDUSTRIAL_ORE_WASHER;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_INDUSTRIAL_FLOTATION_CELL;
    public static final RegisteredMachine<GenericBeyondMultiblockBlockEntity> LARGE_INDUSTRIAL_FILTER_PRESS;

    static {
        LARGE_INDUSTRIAL_ASSEMBLER = MIBMachineRegistration.registerBeyondMultiblock(
                "large_industrial_assembler",
                LargeAssemblerBlockEntity::new);
        ALL_CONTROLLERS.add(LARGE_INDUSTRIAL_ASSEMBLER.block());
        ALL_BLOCK_ENTITY_TYPES.add(LARGE_INDUSTRIAL_ASSEMBLER.blockEntityType());
        ALL_DEFINITIONS.add(new DefEntry(LargeAssemblerBlockEntity.BLOCK_ID, LargeAssemblerBlockEntity::getSharedDefinition));

        // MV General Large Machines (3x3x3 compact core)
        LARGE_INDUSTRIAL_MACERATOR = registerGeneric(
                "large_industrial_macerator", TechTier.MV, () -> MIMachineRecipeTypes.MACERATOR,
                BeyondShapeFactory.Layout.COMPACT_3X3X3, null, 0);
        LARGE_INDUSTRIAL_COMPRESSOR = registerGeneric(
                "large_industrial_compressor", TechTier.MV, () -> MIMachineRecipeTypes.COMPRESSOR,
                BeyondShapeFactory.Layout.COMPACT_3X3X3, null, 0);
        LARGE_INDUSTRIAL_CUTTING_MACHINE = registerGeneric(
                "large_industrial_cutting_machine", TechTier.MV, () -> MIMachineRecipeTypes.CUTTING_MACHINE,
                BeyondShapeFactory.Layout.COMPACT_3X3X3, null, 0);
        LARGE_INDUSTRIAL_MIXER = registerGeneric(
                "large_industrial_mixer", TechTier.MV, () -> MIMachineRecipeTypes.MIXER,
                BeyondShapeFactory.Layout.COMPACT_3X3X3, null, 0);

        // HV General Large Machines (3x4x3 reactor / coil / cooler silhouettes)
        LARGE_INDUSTRIAL_ELECTROLYZER = registerGeneric(
                "large_industrial_electrolyzer", TechTier.HV, () -> MIMachineRecipeTypes.ELECTROLYZER,
                BeyondShapeFactory.Layout.TALL_3X4X3, null, 0);
        LARGE_INDUSTRIAL_CENTRIFUGE = registerGeneric(
                "large_industrial_centrifuge", TechTier.HV, () -> MIMachineRecipeTypes.CENTRIFUGE,
                BeyondShapeFactory.Layout.TALL_3X4X3, null, 0);
        LARGE_INDUSTRIAL_CHEMICAL_REACTOR = registerGeneric(
                "large_industrial_chemical_reactor", TechTier.HV, () -> MIMachineRecipeTypes.CHEMICAL_REACTOR,
                List.of(() -> MIBRecipeTypes.LEACHING_REACTOR),
                BeyondShapeFactory.Layout.TALL_3X4X3, null, 0);
        LARGE_FLUID_SOLIDIFIER = registerGeneric(
                "large_fluid_solidifier", TechTier.HV, () -> MIBRecipeTypes.FLUID_SOLIDIFIER,
                BeyondShapeFactory.Layout.TALL_3X4X3, null, 0);
        LARGE_INDUSTRIAL_BLAST_FURNACE = registerGeneric(
                "large_industrial_blast_furnace", TechTier.HV, () -> MIMachineRecipeTypes.BLAST_FURNACE,
                List.of(() -> MIBRecipeTypes.INDUSTRIAL_ROASTER),
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, SpecialModuleType.HEATING_COIL, 1800);
        LARGE_VACUUM_FREEZER = registerGeneric(
                "large_vacuum_freezer", TechTier.HV, () -> MIMachineRecipeTypes.VACUUM_FREEZER,
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, SpecialModuleType.COOLING_MODULE, 1);

        // EV General Large Machines (3x5x3 tower & 5x3x3 gantry line)
        LARGE_DISTILLATION_TOWER = registerGeneric(
                "large_distillation_tower", TechTier.EV, () -> MIMachineRecipeTypes.DISTILLATION_TOWER,
                BeyondShapeFactory.Layout.TOWER_3X5X3, null, 0);
        INDUSTRIAL_ASSEMBLY_LINE = registerGeneric(
                "industrial_assembly_line", TechTier.EV, () -> MIBRecipeTypes.INDUSTRIAL_ASSEMBLY_LINE,
                BeyondShapeFactory.Layout.ASSEMBLY_LINE_5X3X3, null, 0);

        // Phase 6 IV..ST Tier-Specific Large Manufacturing Centers & Endgame Multiblocks
        PRECISION_MANUFACTURING_CENTER = registerGeneric(
                "precision_manufacturing_center", TechTier.IV, () -> MIBRecipeTypes.PRECISION_MANUFACTURING,
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, SpecialModuleType.CLEANROOM_FILTER, 1);
        NANO_MANUFACTURING_CENTER = registerGeneric(
                "nano_manufacturing_center", TechTier.LUV, () -> MIBRecipeTypes.NANO_MANUFACTURING,
                BeyondShapeFactory.Layout.TALL_3X4X3, null, 0);
        PLASMA_PROCESSING_CENTER = registerGeneric(
                "plasma_processing_center", TechTier.ZPM, () -> MIBRecipeTypes.PLASMA_PROCESSING,
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, SpecialModuleType.HEATING_COIL, 5400);
        LARGE_FUSION_REACTOR = registerGeneric(
                "large_fusion_reactor", TechTier.ZPM, () -> MIBRecipeTypes.LARGE_FUSION,
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, SpecialModuleType.COOLING_MODULE, 2);
        QUANTUM_MANUFACTURING_CENTER = registerGeneric(
                "quantum_manufacturing_center", TechTier.QT, () -> MIBRecipeTypes.QUANTUM_MANUFACTURING,
                BeyondShapeFactory.Layout.ASSEMBLY_LINE_5X3X3, null, 0);
        LARGE_MATTER_REPLICATOR = registerGeneric(
                "large_matter_replicator", TechTier.QT, () -> MIBRecipeTypes.MATTER_REPLICATION,
                BeyondShapeFactory.Layout.TALL_3X4X3, null, 0);
        SPACETIME_MANUFACTURING_CENTER = registerGeneric(
                "spacetime_manufacturing_center", TechTier.ST, () -> MIBRecipeTypes.SPACETIME_MANUFACTURING,
                BeyondShapeFactory.Layout.RING_MODULE_3X4X3, SpecialModuleType.DIMENSIONAL_ANCHOR, 1);

        // 0.2.2 Mineral Beneficiation & Hydro-Metallurgy Large Machines (LV..EV+)
        LARGE_INDUSTRIAL_SIFTER = registerGeneric(
                "large_industrial_sifter", TechTier.LV, () -> MIBRecipeTypes.INDUSTRIAL_SIFTER,
                BeyondShapeFactory.Layout.COMPACT_3X3X3, null, 0);
        LARGE_INDUSTRIAL_ORE_WASHER = registerGeneric(
                "large_industrial_ore_washer", TechTier.MV, () -> MIBRecipeTypes.ORE_WASHER,
                BeyondShapeFactory.Layout.COMPACT_3X3X3, null, 0);
        LARGE_INDUSTRIAL_FLOTATION_CELL = registerGeneric(
                "large_industrial_flotation_cell", TechTier.HV, () -> MIBRecipeTypes.FLOTATION_CELL,
                List.of(() -> MIBRecipeTypes.MAGNETIC_SEPARATOR),
                BeyondShapeFactory.Layout.TALL_3X4X3, null, 0);
        LARGE_INDUSTRIAL_FILTER_PRESS = registerGeneric(
                "large_industrial_filter_press", TechTier.EV, () -> MIBRecipeTypes.FILTER_PRESS,
                List.of(() -> MIBRecipeTypes.LEACHING_REACTOR),
                BeyondShapeFactory.Layout.TALL_3X4X3, null, 0);
    }

    private static boolean reiRegistered = false;

    private MIBMachines() {}

    public static RegisteredMachine<GenericBeyondMultiblockBlockEntity> registerGeneric(
            String path,
            TechTier minTier,
            Supplier<MachineRecipeType> recipeType,
            BeyondShapeFactory.Layout layout,
            @Nullable SpecialModuleType specialModuleType,
            int minSpecialLevel) {
        return registerGeneric(path, minTier, recipeType, List.of(), layout, specialModuleType, minSpecialLevel);
    }

    public static RegisteredMachine<GenericBeyondMultiblockBlockEntity> registerGeneric(
            String path,
            TechTier minTier,
            Supplier<MachineRecipeType> recipeType,
            List<Supplier<MachineRecipeType>> extraRecipeTypes,
            BeyondShapeFactory.Layout layout,
            @Nullable SpecialModuleType specialModuleType,
            int minSpecialLevel) {
        BeyondMachineSpec spec = new BeyondMachineSpec(
                MIB.id(path),
                minTier,
                recipeType,
                extraRecipeTypes,
                layout,
                specialModuleType,
                minSpecialLevel);
        RegisteredMachine<GenericBeyondMultiblockBlockEntity> reg =
                MIBMachineRegistration.registerBeyondMultiblock(path, bep -> new GenericBeyondMultiblockBlockEntity(bep, spec));
        ALL_CONTROLLERS.add(reg.block());
        ALL_BLOCK_ENTITY_TYPES.add(reg.blockEntityType());
        ALL_DEFINITIONS.add(new DefEntry(spec.blockId(), spec::definition));
        return reg;
    }

    public static List<DeferredBlock<BeyondMachineBlock>> allControllerBlocks() {
        return Collections.unmodifiableList(ALL_CONTROLLERS);
    }

    public static List<net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, ? extends net.minecraft.world.level.block.entity.BlockEntityType<? extends aztech.modern_industrialization.machines.MachineBlockEntity>>> allBlockEntityTypes() {
        return Collections.unmodifiableList(ALL_BLOCK_ENTITY_TYPES);
    }

    public static void init() {
        if (!reiRegistered) {
            reiRegistered = true;
            for (DefEntry entry : ALL_DEFINITIONS) {
                UnifiedMultiblockDefinition def = entry.def().get();
                List<StructureVariant> modern = def.modernVariants();
                if (modern.size() <= 1) {
                    ReiMachineRecipes.registerMultiblockShape(entry.id(), def.defaultVariant().toMIShapeTemplate());
                } else {
                    for (StructureVariant v : modern) {
                        ReiMachineRecipes.registerMultiblockShape(entry.id(), v.toMIShapeTemplate(), v.variantId());
                    }
                }
            }
        }
    }
}
