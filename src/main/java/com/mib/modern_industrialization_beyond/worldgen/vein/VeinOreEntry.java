package com.mib.modern_industrialization_beyond.worldgen.vein;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * One mineral ore constituent inside a {@link VeinDefinition}, resolving cleanly to
 * Stone, Deepslate, Nether, or End host-matched ore blocks at placement time.
 */
public record VeinOreEntry(
        ResourceLocation stoneOreId,
        @Nullable ResourceLocation deepslateOreId,
        @Nullable ResourceLocation netherOreId,
        @Nullable ResourceLocation endOreId,
        int weight) {

    public static VeinOreEntry overworld(String stoneId, @Nullable String deepslateId, int weight) {
        return new VeinOreEntry(
                ResourceLocation.parse(stoneId),
                deepslateId != null ? ResourceLocation.parse(deepslateId) : null,
                null,
                null,
                Math.max(1, weight));
    }

    public static VeinOreEntry nether(String netherId, int weight) {
        ResourceLocation id = ResourceLocation.parse(netherId);
        return new VeinOreEntry(id, id, id, null, Math.max(1, weight));
    }

    public static VeinOreEntry end(String endId, int weight) {
        ResourceLocation id = ResourceLocation.parse(endId);
        return new VeinOreEntry(id, id, null, id, Math.max(1, weight));
    }

    @Nullable
    public BlockState resolveState(HostRockType hostType, BlockState replacedState) {
        ResourceLocation targetId = switch (hostType) {
            case OVERWORLD_STONE_AND_DEEPSLATE ->
                    (hostType.isDeepslate(replacedState) && deepslateOreId != null) ? deepslateOreId : stoneOreId;
            case NETHER_ROCK -> netherOreId != null ? netherOreId : stoneOreId;
            case END_STONE -> endOreId != null ? endOreId : stoneOreId;
        };
        if (!BuiltInRegistries.BLOCK.containsKey(targetId)) {
            return null;
        }
        Block block = BuiltInRegistries.BLOCK.get(targetId);
        return block == Blocks.AIR ? null : block.defaultBlockState();
    }

    public ResourceLocation primaryDisplayId() {
        return stoneOreId;
    }
}
