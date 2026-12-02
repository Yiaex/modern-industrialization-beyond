package com.mib.modern_industrialization_beyond.gametest;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.Fluids;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.structure.PreviewMaterialPlan;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

@GameTestHolder(MIB.ID)
@PrefixGameTestTemplate(false)
public final class MIBPreviewMaterialGameTests {
    @GameTest(template = "empty_large")
    public static void countsPairedDoorsBedsAndDoubleSlabs(GameTestHelper helper) {
        var door = Blocks.OAK_DOOR.defaultBlockState();
        var bed = Blocks.RED_BED.defaultBlockState().setValue(HORIZONTAL_FACING, Direction.EAST);
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        // Upper and head are intentionally before their counterparts.
        cells.put(new BlockPos(0, 1, 0), door.setValue(DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        cells.put(new BlockPos(0, 0, 0), door.setValue(DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
        cells.put(new BlockPos(2, 0, 0), bed.setValue(BED_PART, BedPart.HEAD));
        cells.put(new BlockPos(1, 0, 0), bed.setValue(BED_PART, BedPart.FOOT));
        cells.put(new BlockPos(4, 0, 0), door);
        cells.put(new BlockPos(5, 0, 0), Blocks.OAK_SLAB.defaultBlockState().setValue(SLAB_TYPE, SlabType.DOUBLE));
        helper.assertTrue(PreviewMaterialPlan.count(cells).items().equals(Map.of(Items.OAK_DOOR, 2, Items.RED_BED, 1, Items.OAK_SLAB, 2)),
                "Only complementary pairs consume a single item; double slabs consume two");
        helper.succeed();
    }

    @GameTest(template = "empty_large")
    public static void separatesExplicitFlowFromSources(GameTestHelper helper) {
        var materials = PreviewMaterialPlan.count(Map.of(
                new BlockPos(0, 0, 0), Blocks.WATER.defaultBlockState(),
                new BlockPos(1, 0, 0), Fluids.WATER.getFlowing(6, false).createLegacyBlock(),
                new BlockPos(2, 0, 0), Blocks.GLASS_PANE.defaultBlockState().setValue(WATERLOGGED, true),
                new BlockPos(3, 0, 0), Blocks.LAVA.defaultBlockState()));
        helper.assertTrue(materials.items().equals(Map.of(Items.GLASS_PANE, 1)), "The waterlogged pane is still an item");
        helper.assertTrue(materials.sources().equals(Map.of(Fluids.WATER, 2, Fluids.LAVA, 1)), "Source buckets include contained fluid");
        helper.assertTrue(materials.flowing().equals(Map.of(Fluids.WATER, 1)), "Explicit flowing water is not a third source");
        helper.succeed();
    }
}
