package com.mib.modern_industrialization_beyond.structure;

import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Per-cell and aggregate diagnostic results produced by {@link StructureScanner}.
 * Drives GUI 3D preview highlights, In-World Hologram 5-state coloring, and Terminal diagnostics.
 */
public final class StructureDiagnostic {
    public enum CellStatus {
        CORRECT,
        MISSING,
        WRONG_BLOCK,
        WRONG_TIER,
        WRONG_ORIENTATION,
        OPTIONAL_MODULE,
        AIR_BLOCKED
    }

    public record CellResult(
            BlockPos worldPos,
            BlockPos relativePos,
            StructureSlotRole role,
            CellStatus status,
            BlockState actualState,
            List<Block> expectedBlocks,
            String reasonKey) {

        public boolean isProblem() {
            return status == CellStatus.MISSING
                    || status == CellStatus.WRONG_BLOCK
                    || status == CellStatus.WRONG_TIER
                    || status == CellStatus.WRONG_ORIENTATION
                    || status == CellStatus.AIR_BLOCKED;
        }
    }

    public record ScanResult(
            ResourceLocation machineId,
            String variantId,
            boolean valid,
            boolean unloadedChunkEncountered,
            int totalRequired,
            int correctCount,
            int missingCount,
            int wrongCount,
            List<CellResult> allCells,
            List<CellResult> problems) {

        public float completionRatio() {
            return totalRequired <= 0 ? 1.0f : (float) correctCount / (float) totalRequired;
        }

        public List<CellResult> problems() {
            return Collections.unmodifiableList(problems);
        }
    }

    private StructureDiagnostic() {}
}
