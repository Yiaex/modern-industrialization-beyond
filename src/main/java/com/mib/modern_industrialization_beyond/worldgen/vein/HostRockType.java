package com.mib.modern_industrialization_beyond.worldgen.vein;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Supported natural host rock strata for industrial ore veins.
 * Strictly avoids overwriting air, liquids, bedrock, structures, or player-built blocks.
 */
public enum HostRockType {
    OVERWORLD_STONE_AND_DEEPSLATE,
    NETHER_ROCK,
    END_STONE;

    public boolean matches(BlockState state) {
        return switch (this) {
            case OVERWORLD_STONE_AND_DEEPSLATE ->
                    state.is(BlockTags.STONE_ORE_REPLACEABLES) || state.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES);
            case NETHER_ROCK ->
                    state.is(BlockTags.BASE_STONE_NETHER) || state.is(Blocks.NETHERRACK)
                            || state.is(Blocks.BASALT) || state.is(Blocks.BLACKSTONE);
            case END_STONE -> state.is(Blocks.END_STONE);
        };
    }

    public boolean isDeepslate(BlockState state) {
        return state.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES);
    }
}
