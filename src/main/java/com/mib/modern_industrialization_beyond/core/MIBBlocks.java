package com.mib.modern_industrialization_beyond.core;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

public final class MIBBlocks {
    public static final DeferredBlock<Block> IV_MACHINE_HULL = registerHull("iv_machine_hull", MapColor.COLOR_BLUE, 6.0f, 12.0f);
    public static final DeferredBlock<Block> LUV_MACHINE_HULL = registerHull("luv_machine_hull", MapColor.COLOR_CYAN, 7.0f, 20.0f);
    public static final DeferredBlock<Block> ZPM_MACHINE_HULL = registerHull("zpm_machine_hull", MapColor.COLOR_LIGHT_BLUE, 8.0f, 40.0f);
    public static final DeferredBlock<Block> ST_MACHINE_HULL = registerHull("st_machine_hull", MapColor.COLOR_BLACK, 12.0f, 6000.0f);

    private MIBBlocks() {}

    private static DeferredBlock<Block> registerHull(String name, MapColor color, float destroyTime, float explosionResistance) {
        DeferredBlock<Block> block = MIBRegistries.BLOCKS.registerSimpleBlock(
                name,
                BlockBehaviour.Properties.of()
                        .mapColor(color)
                        .strength(destroyTime, explosionResistance)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops());
        MIBRegistries.ITEMS.registerSimpleBlockItem(name, block);
        return block;
    }

    public static void init() {
        // Trigger static registration
    }
}
