package com.mib.modern_industrialization_beyond.structure;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.PinkPetalsBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.TurtleEggBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

/** Counts explicit blueprint placements, not liquid surfaces inferred by the renderer. */
public record PreviewMaterialPlan(Map<Item, Integer> items, Map<Fluid, Integer> sources, Map<Fluid, Integer> flowing) {
    public static PreviewMaterialPlan create(UnifiedMultiblockDefinition def, StructureVariant variant,
                                             Function<StructureCell, BlockState> resolveState) {
        var states = new LinkedHashMap<BlockPos, BlockState>();
        variant.cells().forEach((pos, cell) -> {
            if (!cell.requiredAir()) {
                var state = resolveState.apply(cell);
                if (!state.isAir()) states.put(pos, state);
            }
        });
        var controller = BuiltInRegistries.BLOCK.get(def.machineId());
        if (controller.asItem() != Items.AIR) states.putIfAbsent(BlockPos.ZERO, controller.defaultBlockState());
        return count(states);
    }

    public static PreviewMaterialPlan count(Map<BlockPos, BlockState> states) {
        var items = new LinkedHashMap<Item, Integer>();
        var sources = new LinkedHashMap<Fluid, Integer>();
        var flowing = new LinkedHashMap<Fluid, Integer>();
        var paired = new HashSet<BlockPos>();

        // Pair only proven complementary halves, one-to-one, so malformed templates don't undercount.
        states.forEach((pos, state) -> {
            var item = state.getBlock().asItem();
            if (item != Items.AIR && !paired.contains(pos)) {
                var other = otherHalf(pos, state);
                if (other != null && !paired.contains(other) && complements(state, states.get(other))) {
                    paired.add(other);
                }
                items.merge(item, quantity(state), Integer::sum);
                paired.add(pos);
            }
            var fluid = state.getFluidState();
            if (!fluid.isEmpty()) {
                (fluid.isSource() ? sources : flowing).merge(sourceType(fluid.getType()), 1, Integer::sum);
            }
        });
        return new PreviewMaterialPlan(Collections.unmodifiableMap(items), Collections.unmodifiableMap(sources),
                Collections.unmodifiableMap(flowing));
    }

    public static Fluid sourceType(Fluid fluid) {
        return fluid instanceof FlowingFluid type ? type.getSource() : fluid;
    }

    private static @Nullable BlockPos otherHalf(BlockPos pos, BlockState state) {
        if (state.hasProperty(BED_PART) && state.hasProperty(HORIZONTAL_FACING)) {
            var facing = state.getValue(HORIZONTAL_FACING);
            return pos.relative(state.getValue(BED_PART) == BedPart.FOOT ? facing : facing.getOpposite());
        }
        if (state.hasProperty(DOUBLE_BLOCK_HALF)
                && (!(state.getBlock() instanceof PitcherCropBlock) || state.getValue(PitcherCropBlock.AGE) >= 3)) {
            return state.getValue(DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
        }
        return null;
    }

    private static boolean complements(BlockState state, @Nullable BlockState other) {
        if (other == null || !other.is(state.getBlock())) return false;
        if (state.hasProperty(BED_PART) && state.hasProperty(HORIZONTAL_FACING)) {
            return state.getValue(BED_PART) != other.getValue(BED_PART)
                    && state.getValue(HORIZONTAL_FACING) == other.getValue(HORIZONTAL_FACING);
        }
        return other.hasProperty(DOUBLE_BLOCK_HALF)
                && state.getValue(DOUBLE_BLOCK_HALF) != other.getValue(DOUBLE_BLOCK_HALF)
                && (!(other.getBlock() instanceof PitcherCropBlock) || other.getValue(PitcherCropBlock.AGE) >= 3);
    }

    private static int quantity(BlockState state) {
        return switch (state.getBlock()) {
            case CandleBlock ignored -> state.getValue(CandleBlock.CANDLES);
            case SeaPickleBlock ignored -> state.getValue(SeaPickleBlock.PICKLES);
            case TurtleEggBlock ignored -> state.getValue(TurtleEggBlock.EGGS);
            case PinkPetalsBlock ignored -> state.getValue(PinkPetalsBlock.AMOUNT);
            case SnowLayerBlock ignored -> state.getValue(SnowLayerBlock.LAYERS);
            default -> state.hasProperty(SLAB_TYPE) && state.getValue(SLAB_TYPE) == SlabType.DOUBLE ? 2 : 1;
        };
    }
}
