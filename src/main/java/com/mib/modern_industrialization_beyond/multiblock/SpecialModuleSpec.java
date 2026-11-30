package com.mib.modern_industrialization_beyond.multiblock;

import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * Declares an optional specialized module slot group in a modular multiblock template.
 */
public record SpecialModuleSpec(
        SpecialModuleType type,
        List<BlockPos> templatePositions,
        int minLevel) {}
