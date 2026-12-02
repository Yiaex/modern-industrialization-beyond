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
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Custom MachineBlock subclass for MIB Beyond multiblock controllers.
 * - Preserves process memory in a single-use DataComponent when mined in survival.
 * - Strips process memory on creative middle-click pick to prevent duplication.
 */
public class BeyondMachineBlock extends MachineBlock {
    private static final TagKey<Item> TIME_WANDS = TagKey.create(Registries.ITEM, MIB.id("controller_time_wands"));

    public BeyondMachineBlock(
            BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> blockEntityConstructor,
            Properties properties) {
        super(blockEntityConstructor, properties);
    }

    @Override
    public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        // Let the held wand run its own targeting, resource checks and block-entity ticker.
        if (stack.is(TIME_WANDS)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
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
