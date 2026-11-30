package com.mib.modern_industrialization_beyond.multiblock.machines;

import aztech.modern_industrialization.machines.multiblocks.ShapeTemplate;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleSpec;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleType;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Lazy-cached specification for a data-driven MIB large modular multiblock machine.
 * Backed by {@link ArchitecturalShapeFactory} v2 architectural structure + v1 legacy migration variant.
 */
public final class BeyondMachineSpec {
    private final ResourceLocation blockId;
    private final TechTier minTier;
    private final Supplier<MachineRecipeType> recipeTypeSupplier;
    private final BeyondShapeFactory.Layout layout;
    @Nullable
    private final SpecialModuleType specialModuleType;
    private final int minSpecialLevel;

    private final java.util.List<Supplier<MachineRecipeType>> extraRecipeTypes;

    private volatile UnifiedMultiblockDefinition cachedDefinition;

    public BeyondMachineSpec(
            ResourceLocation blockId,
            TechTier minTier,
            Supplier<MachineRecipeType> recipeTypeSupplier,
            BeyondShapeFactory.Layout layout,
            @Nullable SpecialModuleType specialModuleType,
            int minSpecialLevel) {
        this(blockId, minTier, recipeTypeSupplier, java.util.List.of(), layout, specialModuleType, minSpecialLevel);
    }

    public BeyondMachineSpec(
            ResourceLocation blockId,
            TechTier minTier,
            Supplier<MachineRecipeType> recipeTypeSupplier,
            java.util.List<Supplier<MachineRecipeType>> extraRecipeTypes,
            BeyondShapeFactory.Layout layout,
            @Nullable SpecialModuleType specialModuleType,
            int minSpecialLevel) {
        this.blockId = blockId;
        this.minTier = minTier;
        this.recipeTypeSupplier = recipeTypeSupplier;
        this.extraRecipeTypes = extraRecipeTypes == null ? java.util.List.of() : java.util.List.copyOf(extraRecipeTypes);
        this.layout = layout;
        this.specialModuleType = specialModuleType;
        this.minSpecialLevel = minSpecialLevel;
    }

    public ResourceLocation blockId() {
        return blockId;
    }

    public TechTier minTier() {
        return minTier;
    }

    public MachineRecipeType recipeType() {
        return recipeTypeSupplier.get();
    }

    public java.util.List<MachineRecipeType> supportedRecipeTypes() {
        if (extraRecipeTypes.isEmpty()) {
            return java.util.List.of(recipeTypeSupplier.get());
        }
        java.util.List<MachineRecipeType> all = new java.util.ArrayList<>(1 + extraRecipeTypes.size());
        all.add(recipeTypeSupplier.get());
        for (Supplier<MachineRecipeType> sup : extraRecipeTypes) {
            all.add(sup.get());
        }
        return java.util.Collections.unmodifiableList(all);
    }

    public BeyondShapeFactory.Layout layout() {
        return layout;
    }

    public UnifiedMultiblockDefinition definition() {
        UnifiedMultiblockDefinition def = cachedDefinition;
        if (def == null) {
            synchronized (this) {
                def = cachedDefinition;
                if (def == null) {
                    def = ArchitecturalShapeFactory.buildDefinition(
                            blockId, minTier, layout, specialModuleType, minSpecialLevel);
                    cachedDefinition = def;
                }
            }
        }
        return def;
    }

    public ShapeTemplate shapeTemplate() {
        return definition().defaultVariant().toMIShapeTemplate();
    }

    public BlockPos parallelCorePos() {
        return definition().defaultVariant().parallelCorePos();
    }

    public BlockPos processorPos() {
        return definition().defaultVariant().processorPos();
    }

    @Nullable
    public SpecialModuleSpec specialModuleSpec() {
        return definition().defaultVariant().specialModuleSpec();
    }
}
