package com.mib.modern_industrialization_beyond.multiblock.machines;

import aztech.modern_industrialization.machines.BEP;
import aztech.modern_industrialization.machines.init.MIMachineRecipeTypes;
import aztech.modern_industrialization.machines.multiblocks.ShapeTemplate;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * Large Industrial Assembler (MV..ST modular upgradeable).
 * v2 architecture: 5x4x5 open gantry robot bay with side industrial viewing windows,
 * precision conveyor floor, overhead cross-gantry parallel core, and legacy v1 3x3x3 fallback.
 */
public class LargeAssemblerBlockEntity extends BeyondMultiblockBlockEntity {
    public static final ResourceLocation BLOCK_ID = MIB.id("large_industrial_assembler");
    public static final BlockPos PARALLEL_CORE_TEMPLATE_POS = new BlockPos(0, 2, 2);
    public static final BlockPos PROCESSOR_TEMPLATE_POS = new BlockPos(0, 0, 4);

    private static volatile UnifiedMultiblockDefinition cachedDefinition;

    public LargeAssemblerBlockEntity(BEP bep) {
        super(bep, BLOCK_ID);
    }

    public static UnifiedMultiblockDefinition getSharedDefinition() {
        UnifiedMultiblockDefinition def = cachedDefinition;
        if (def == null) {
            synchronized (LargeAssemblerBlockEntity.class) {
                def = cachedDefinition;
                if (def == null) {
                    def = ArchitecturalShapeFactory.buildDefinition(
                            BLOCK_ID, TechTier.MV, BeyondShapeFactory.Layout.COMPACT_3X3X3, null, 0);
                    cachedDefinition = def;
                }
            }
        }
        return def;
    }

    public static ShapeTemplate getSharedShape() {
        return getSharedDefinition().defaultVariant().toMIShapeTemplate();
    }

    @Override
    public UnifiedMultiblockDefinition getMultiblockDefinition() {
        return getSharedDefinition();
    }

    @Override
    public ShapeTemplate getActiveShape() {
        return getSharedShape();
    }

    @Override
    public MachineRecipeType getRecipeType() {
        return MIMachineRecipeTypes.ASSEMBLER;
    }

    @Override
    public TechTier getMinMachineTier() {
        return TechTier.MV;
    }

    @Override
    public BlockPos getParallelCoreTemplatePos() {
        return PARALLEL_CORE_TEMPLATE_POS;
    }

    @Override
    public BlockPos getProcessorTemplatePos() {
        return PROCESSOR_TEMPLATE_POS;
    }
}
