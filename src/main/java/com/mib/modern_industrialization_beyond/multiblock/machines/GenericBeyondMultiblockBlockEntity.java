package com.mib.modern_industrialization_beyond.multiblock.machines;

import aztech.modern_industrialization.machines.BEP;
import aztech.modern_industrialization.machines.multiblocks.ShapeTemplate;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleSpec;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * Reusable controller BlockEntity parameterized by {@link BeyondMachineSpec}.
 * Provides full MIB permanent memory, modular in-place upgrades, 1..32 logical threads,
 * v2 architectural structures + v1 legacy compatibility, and optional AE2 pattern hatch integration.
 */
public class GenericBeyondMultiblockBlockEntity extends BeyondMultiblockBlockEntity {
    private final BeyondMachineSpec spec;

    public GenericBeyondMultiblockBlockEntity(BEP bep, BeyondMachineSpec spec) {
        super(bep, spec.blockId());
        this.spec = spec;
    }

    public BeyondMachineSpec getSpec() {
        return spec;
    }

    @Override
    public UnifiedMultiblockDefinition getMultiblockDefinition() {
        return spec.definition();
    }

    @Override
    public ShapeTemplate getActiveShape() {
        return spec.shapeTemplate();
    }

    @Override
    public MachineRecipeType getRecipeType() {
        return spec.recipeType();
    }

    @Override
    public java.util.List<MachineRecipeType> getSupportedRecipeTypes() {
        return spec.supportedRecipeTypes();
    }

    @Override
    public TechTier getMinMachineTier() {
        return spec.minTier();
    }

    @Override
    public BlockPos getParallelCoreTemplatePos() {
        return spec.parallelCorePos();
    }

    @Override
    public BlockPos getProcessorTemplatePos() {
        return spec.processorPos();
    }

    @Override
    @Nullable
    public SpecialModuleSpec getSpecialModuleSpec() {
        return spec.specialModuleSpec();
    }
}
