package com.mib.modern_industrialization_beyond.unit;

import static org.junit.jupiter.api.Assertions.*;

import aztech.modern_industrialization.machines.models.MachineCasings;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class StructureFrameworkTest {
    @Test
    void variantComputesExactBoundingBoxAndModernVersionSelection() {
        Map<BlockPos, StructureCell> v1Cells = new LinkedHashMap<>();
        v1Cells.put(BlockPos.ZERO, new StructureCell(BlockPos.ZERO, StructureSlotRole.CONTROLLER, null, null, List::of, false, "ctrl"));
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = 0; z <= 2; z++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (p.equals(BlockPos.ZERO)) continue;
                    v1Cells.put(p, new StructureCell(p, StructureSlotRole.CASING, null, null, List::of, false, "casing"));
                }
            }
        }
        StructureVariant v1 = new StructureVariant("legacy_v1", 1, "v1", 1, v1Cells,
                new BlockPos(0, 1, 1), new BlockPos(0, 0, 2), null, MachineCasings.STEEL);

        Map<BlockPos, StructureCell> v2Cells = new LinkedHashMap<>();
        v2Cells.put(BlockPos.ZERO, new StructureCell(BlockPos.ZERO, StructureSlotRole.CONTROLLER, null, null, List::of, false, "ctrl"));
        for (int x = -2; x <= 2; x++) {
            for (int y = -1; y <= 2; y++) {
                for (int z = 0; z <= 4; z++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (p.equals(BlockPos.ZERO)) continue;
                    boolean air = (x >= -1 && x <= 1 && y >= 0 && y <= 1 && z >= 1 && z <= 3);
                    v2Cells.put(p, new StructureCell(p, air ? StructureSlotRole.REQUIRED_AIR : StructureSlotRole.CASING,
                            null, null, List::of, air, air ? "air" : "casing"));
                }
            }
        }
        StructureVariant v2 = new StructureVariant("architectural_v2", 2, "v2", 2, v2Cells,
                new BlockPos(0, 2, 2), new BlockPos(0, 0, 4), null, MachineCasings.STEEL);

        assertEquals(3, v1.width());
        assertEquals(3, v1.height());
        assertEquals(3, v1.depth());
        assertEquals(26, v1.nonAirBlockCount());

        assertEquals(5, v2.width());
        assertEquals(4, v2.height());
        assertEquals(5, v2.depth());
        assertEquals(100 - 1 - 18, v2.nonAirBlockCount());

        UnifiedMultiblockDefinition def = new UnifiedMultiblockDefinition(
                MIB.id("test_machine"), TechTier.MV, false, List.of(v1, v2));
        assertEquals("architectural_v2", def.defaultVariant().variantId());
        assertEquals(2, def.defaultVariant().structureVersion());
        assertNotNull(def.legacyV1Variant());
        assertEquals("legacy_v1", def.legacyV1Variant().variantId());
    }
}
