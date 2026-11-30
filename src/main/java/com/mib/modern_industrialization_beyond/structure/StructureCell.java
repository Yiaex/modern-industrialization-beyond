package com.mib.modern_industrialization_beyond.structure;

import aztech.modern_industrialization.machines.multiblocks.HatchFlags;
import aztech.modern_industrialization.machines.multiblocks.SimpleMember;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Single structural cell specification in canonical controller-relative coordinates.
 */
public record StructureCell(
        BlockPos relativePos,
        StructureSlotRole role,
        @Nullable SimpleMember member,
        @Nullable HatchFlags hatchFlags,
        Supplier<List<Block>> candidateBlocks,
        boolean requiredAir,
        String roleHintKey) {

    public boolean allowsHatch() {
        return hatchFlags != null && !hatchFlags.values().isEmpty();
    }

    public BlockState previewState() {
        if (member != null) {
            return member.getPreviewState();
        }
        List<Block> blocks = candidateBlocks.get();
        return blocks.isEmpty() ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : blocks.getFirst().defaultBlockState();
    }

    public List<Block> resolvedCandidates() {
        List<Block> list = candidateBlocks.get();
        if (!list.isEmpty()) {
            return list;
        }
        if (member != null) {
            return List.of(member.getPreviewState().getBlock());
        }
        return List.of();
    }
}
