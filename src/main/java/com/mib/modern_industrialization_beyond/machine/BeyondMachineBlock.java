package com.mib.modern_industrialization_beyond.machine;

import aztech.modern_industrialization.machines.MachineBlock;
import aztech.modern_industrialization.machines.MachineBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import com.mib.modern_industrialization_beyond.memory.MemorySnapshotData;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.HitResult;

/**
 * Custom MachineBlock subclass for MIB Beyond multiblock controllers.
 * - Preserves process memory in a single-use DataComponent when mined in survival.
 * - Strips process memory on creative middle-click pick to prevent duplication.
 */
public class BeyondMachineBlock extends MachineBlock {
    public BeyondMachineBlock(
            BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> blockEntityConstructor,
            Properties properties) {
        super(blockEntityConstructor, properties);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        BlockEntity be = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (be instanceof BeyondMultiblockBlockEntity beyond && !beyond.getMemoryDatabase().isEmpty()) {
            MemorySnapshotData snapshot = beyond.getMemoryDatabase().createSnapshot();
            for (ItemStack drop : drops) {
                if (drop.is(this.asItem())) {
                    drop.set(MIBDataComponents.MEMORY_SNAPSHOT.get(), snapshot);
                    break;
                }
            }
        }
        return drops;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        // Explicitly strip MEMORY_SNAPSHOT so creative middle-click pick can never duplicate process memory.
        return new ItemStack(this);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this);
        com.mib.modern_industrialization_beyond.machine.tooltip.MachineTooltipRegistry.appendMachineTooltip(
                id, tooltipComponents, tooltipFlag);
        MemorySnapshotData snapshot = stack.get(MIBDataComponents.MEMORY_SNAPSHOT.get());
        if (snapshot != null && !snapshot.isEmpty()) {
            tooltipComponents.add(Component.translatable("tooltip." + MIB.ID + ".controller.memory_snapshot", snapshot.size())
                    .withStyle(ChatFormatting.AQUA));
        }
    }
}
