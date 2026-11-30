package com.mib.modern_industrialization_beyond.multiblock.machines;

import static aztech.modern_industrialization.machines.multiblocks.HatchTypes.*;

import aztech.modern_industrialization.machines.multiblocks.HatchFlags;
import aztech.modern_industrialization.machines.multiblocks.ShapeTemplate;
import aztech.modern_industrialization.machines.multiblocks.SimpleMember;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.multiblock.MIBHatchTypes;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleSpec;
import com.mib.modern_industrialization_beyond.multiblock.SpecialModuleType;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * Reusable modular multiblock shape templates with distinct industrial silhouettes.
 * Every template includes uniform tier-gated CASING, a PARALLEL_CORE slot, a PROCESSOR slot,
 * universal hatch slots (including ME Pattern Hatch & Lubricant Hatch), and optional SPECIAL_MODULE slots.
 */
public final class BeyondShapeFactory {
    public enum Layout {
        COMPACT_3X3X3,
        TALL_3X4X3,
        RING_MODULE_3X4X3,
        TOWER_3X5X3,
        ASSEMBLY_LINE_5X3X3
    }

    public record BuiltShape(
            ShapeTemplate template,
            BlockPos parallelCorePos,
            BlockPos processorPos,
            @Nullable SpecialModuleSpec specialModuleSpec) {}

    private BeyondShapeFactory() {}

    public static BuiltShape build(
            Layout layout,
            TechTier minTier,
            @Nullable SpecialModuleType specialModuleType,
            int minSpecialLevel) {
        MIBHatchTypes.init();
        HatchFlags allHatches = new HatchFlags.Builder()
                .with(ITEM_INPUT, ITEM_OUTPUT, FLUID_INPUT, FLUID_OUTPUT, ENERGY_INPUT, ENERGY_OUTPUT)
                .with(MIBHatchTypes.ME_PATTERN_HATCH, MIBHatchTypes.LUBRICANT_HATCH)
                .build();

        SimpleMember casing = ModuleBlocks.tieredCasingMember(minTier);
        SimpleMember parallelCore = ModuleBlocks.parallelCoreMember(minTier);
        SimpleMember processorSlot = ModuleBlocks.processorOrCasingMember(minTier);
        ShapeTemplate.Builder builder = new ShapeTemplate.Builder(MIBCableTiers.of(minTier).casing);

        return switch (layout) {
            case COMPACT_3X3X3 -> {
                BlockPos corePos = new BlockPos(0, 1, 1);
                BlockPos procPos = new BlockPos(0, 0, 2);
                builder.add3by3(-1, casing, false, allHatches);
                builder.add3by3(0, casing, true, allHatches);
                builder.add(procPos.getX(), procPos.getY(), procPos.getZ(), processorSlot, null);
                builder.add3by3(1, casing, false, allHatches);
                builder.add(corePos.getX(), corePos.getY(), corePos.getZ(), parallelCore, null);
                yield new BuiltShape(builder.build(), corePos, procPos, null);
            }
            case TALL_3X4X3 -> {
                BlockPos corePos = new BlockPos(0, 2, 1);
                BlockPos procPos = new BlockPos(0, 0, 2);
                builder.add3by3(-1, casing, false, allHatches);
                builder.add3by3(0, casing, true, allHatches);
                builder.add(procPos.getX(), procPos.getY(), procPos.getZ(), processorSlot, null);
                builder.add3by3(1, casing, true, allHatches);
                builder.add3by3(2, casing, false, allHatches);
                builder.add(corePos.getX(), corePos.getY(), corePos.getZ(), parallelCore, null);
                yield new BuiltShape(builder.build(), corePos, procPos, null);
            }
            case RING_MODULE_3X4X3 -> {
                BlockPos corePos = new BlockPos(0, 2, 1);
                BlockPos procPos = new BlockPos(0, 0, 2);
                builder.add3by3(-1, casing, false, allHatches);
                builder.add3by3(0, casing, true, allHatches);
                builder.add(procPos.getX(), procPos.getY(), procPos.getZ(), processorSlot, null);

                SpecialModuleSpec spec = null;
                if (specialModuleType != null) {
                    SimpleMember moduleMember = ModuleBlocks.specialModuleMember(specialModuleType, minSpecialLevel);
                    builder.add3by3(1, moduleMember, true, null);
                    List<BlockPos> ringPositions = new ArrayList<>();
                    for (int x = -1; x <= 1; x++) {
                        for (int z = 0; z <= 2; z++) {
                            if (x == 0 && z == 1) {
                                continue;
                            }
                            ringPositions.add(new BlockPos(x, 1, z));
                        }
                    }
                    spec = new SpecialModuleSpec(specialModuleType, List.copyOf(ringPositions), minSpecialLevel);
                } else {
                    builder.add3by3(1, casing, true, allHatches);
                }

                builder.add3by3(2, casing, false, allHatches);
                builder.add(corePos.getX(), corePos.getY(), corePos.getZ(), parallelCore, null);
                yield new BuiltShape(builder.build(), corePos, procPos, spec);
            }
            case TOWER_3X5X3 -> {
                BlockPos corePos = new BlockPos(0, 3, 1);
                BlockPos procPos = new BlockPos(0, 0, 2);
                builder.add3by3(-1, casing, false, allHatches);
                builder.add3by3(0, casing, true, allHatches);
                builder.add(procPos.getX(), procPos.getY(), procPos.getZ(), processorSlot, null);
                builder.add3by3(1, casing, true, allHatches);
                builder.add3by3(2, casing, true, allHatches);
                builder.add3by3(3, casing, false, allHatches);
                builder.add(corePos.getX(), corePos.getY(), corePos.getZ(), parallelCore, null);
                yield new BuiltShape(builder.build(), corePos, procPos, null);
            }
            case ASSEMBLY_LINE_5X3X3 -> {
                BlockPos corePos = new BlockPos(0, 1, 1);
                BlockPos procPos = new BlockPos(0, 0, 2);
                for (int x = -2; x <= 2; x++) {
                    for (int z = 0; z <= 2; z++) {
                        // Bottom layer y = -1 (solid 5x3)
                        builder.add(x, -1, z, casing, allHatches);
                        // Middle layer y = 0 (hollow interior x in [-1..1], z == 1; controller at (0,0,0))
                        if (!(x >= -1 && x <= 1 && z == 1) && !(x == 0 && z == 0)) {
                            if (x == procPos.getX() && z == procPos.getZ()) {
                                builder.add(x, 0, z, processorSlot, null);
                            } else {
                                builder.add(x, 0, z, casing, allHatches);
                            }
                        }
                        // Top layer y = +1 (solid 5x3, parallel core at (0,1,1))
                        if (x == corePos.getX() && z == corePos.getZ()) {
                            builder.add(x, 1, z, parallelCore, null);
                        } else {
                            builder.add(x, 1, z, casing, allHatches);
                        }
                    }
                }
                yield new BuiltShape(builder.build(), corePos, procPos, null);
            }
        };
    }
}
