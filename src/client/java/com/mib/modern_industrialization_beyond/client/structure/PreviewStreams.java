package com.mib.modern_industrialization_beyond.client.structure;

// Adapted from Yiaex/multiblock-viewer v0.2.9 (MIT); see META-INF/LICENSE-Multiblock-Viewer.txt.
import com.mib.modern_industrialization_beyond.client.mixin.PreviewFlowingFluidAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;

/** Derives display fluid inside a channel whose floor and side walls are part of the blueprint. */
final class PreviewStreams {
    record Segment(FluidState fluid, HashSet<BlockPos> sources) {}

    private record Front(BlockPos pos, FlowingFluid type, BlockPos source, FluidState fluid, int decay) {
        Front spread(BlockPos target, int amount, boolean falling) {
            return new Front(target, type, source, type.getFlowing(amount, falling), decay);
        }
    }

    static Map<BlockPos, Segment> find(PreviewWorld world, Set<BlockPos> cells) {
        var blocked = new HashSet<>(cells);
        var result = new HashMap<BlockPos, Segment>();
        var decayByType = new HashMap<FlowingFluid, Integer>();
        var active = new ArrayList<Front>();
        for (var cell : cells) {
            var pos = cell;
            var state = world.getBlockState(pos);
            try {
                var fluid = world.getFluidState(pos);
                if (!fluid.isSource() || !(fluid.getType() instanceof FlowingFluid type)) continue;
                if (!state.is(fluid.createLegacyBlock().getBlock())) continue;
                int decay = decayByType.computeIfAbsent(type, key -> ((PreviewFlowingFluidAccessor) key).mib$getDropOff(world));
                if (decay > 0) active.add(new Front(pos, type, pos, fluid, decay));
            } catch (RuntimeException | LinkageError error) {
                Multiblock3DRenderer.reportModel(state, "fluid channel source", error);
            }
        }
        var reached = new HashMap<BlockPos, Map<BlockPos, Integer>>();
        while (!active.isEmpty()) {
            var candidates = new ArrayList<Front>();
            for (var front : active) {
                try {
                    spread(world, front, blocked, candidates);
                } catch (RuntimeException | LinkageError error) {
                    Multiblock3DRenderer.reportModel(world.getBlockState(front.pos()), "fluid channel spread", error);
                }
            }
            // Do not mix unlike fluids or create imaginary reaction products. Leave a simultaneous contact empty.
            var firstArrival = new HashMap<BlockPos, FlowingFluid>();
            for (var candidate : candidates) {
                if (!result.containsKey(candidate.pos())) {
                    var prior = firstArrival.putIfAbsent(candidate.pos(), candidate.type());
                    if (prior != null && !prior.isSame(candidate.type())) blocked.add(candidate.pos());
                }
            }
            active.clear();
            for (var candidate : candidates) {
                var pos = candidate.pos();
                var existing = result.get(pos);
                if (blocked.contains(pos) || (existing != null && !existing.fluid().getType().isSame(candidate.type()))) continue;
                var byRole = reached.computeIfAbsent(candidate.source(), source -> new HashMap<>());
                int amount = candidate.fluid().getAmount();
                if (amount <= byRole.getOrDefault(pos, 0)) continue;
                byRole.put(pos, amount);
                var sources = existing == null ? new HashSet<>(Set.of(candidate.source())) : existing.sources();
                sources.add(candidate.source());
                result.put(pos, new Segment(existing == null || existing.fluid().getAmount() < amount ? candidate.fluid() : existing.fluid(), sources));
                active.add(candidate);
            }
        }
        return result;
    }

    private static void spread(PreviewWorld world, Front front, Set<BlockPos> blocked, List<Front> candidates) {
        var below = front.pos().below();
        if (world.getBlockState(below).isAir()) {
            if (!blocked.contains(below) && (hasBanks(world, below, Direction.NORTH) || hasBanks(world, below, Direction.EAST))) {
                candidates.add(front.spread(below, 8, true));
            }
            return;
        }
        int remaining = front.fluid().getAmount() - front.decay();
        if (remaining <= 0 || !solid(world, below)) return;
        for (var direction : Direction.Plane.HORIZONTAL) {
            var target = front.pos().relative(direction);
            if (!blocked.contains(target) && hasBanks(world, target, direction.getClockWise())) {
                candidates.add(front.spread(target, remaining, false));
            }
        }
    }

    private static boolean hasBanks(PreviewWorld world, BlockPos pos, Direction across) {
        return solid(world, pos.relative(across)) && solid(world, pos.relative(across.getOpposite()));
    }

    private static boolean solid(PreviewWorld world, BlockPos pos) {
        var state = world.getBlockState(pos);
        if (state.isAir()) return false;
        try {
            return !state.getCollisionShape(world, pos).isEmpty();
        } catch (RuntimeException | LinkageError error) {
            Multiblock3DRenderer.reportModel(state, "fluid channel collision shape", error);
            return false;
        }
    }

    private PreviewStreams() {}
}
