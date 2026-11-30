package com.mib.modern_industrialization_beyond.machine;

import aztech.modern_industrialization.machines.BEP;
import aztech.modern_industrialization.machines.MachineBlockEntity;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Registers MIB Beyond multiblock controllers under MIB's own DeferredRegisters
 * while keeping full compatibility with Modern Industrialization's BEP/MachineBlock lifecycle.
 */
public final class MIBMachineRegistration {
    private MIBMachineRegistration() {}

    public record RegisteredMachine<T extends MachineBlockEntity>(
            DeferredBlock<BeyondMachineBlock> block,
            DeferredItem<BlockItem> item,
            DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> blockEntityType) {}

    @SuppressWarnings("unchecked")
    public static <T extends MachineBlockEntity> RegisteredMachine<T> registerBeyondMultiblock(
            String id,
            Function<BEP, T> factory) {
        BlockEntityType<T>[] betHolder = new BlockEntityType[1];
        BiFunction<BlockPos, BlockState, T> ctor = (pos, state) -> factory.apply(new BEP(betHolder[0], pos, state));

        DeferredBlock<BeyondMachineBlock> block = MIBRegistries.BLOCKS.registerBlock(
                id,
                props -> new BeyondMachineBlock(ctor, props),
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .strength(6.0f, 12.0f)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops()
                        .isValidSpawn((state, getter, pos, type) -> false)
                        .isRedstoneConductor((state, getter, pos) -> false));

        DeferredItem<BlockItem> item = MIBRegistries.ITEMS.registerSimpleBlockItem(id, block);

        DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> bet = MIBRegistries.BLOCK_ENTITIES.register(
                id,
                () -> {
                    betHolder[0] = BlockEntityType.Builder.of(ctor::apply, block.get()).build(null);
                    return betHolder[0];
                });

        return new RegisteredMachine<>(block, item, bet);
    }
}
