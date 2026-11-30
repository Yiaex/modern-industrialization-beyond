package com.mib.modern_industrialization_beyond.mining;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.worldgen.fluid.FluidReservoirRegistry;
import com.mib.modern_industrialization_beyond.worldgen.fluid.UndergroundResourceSavedData;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegionCoord;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

public class IndustrialFluidDerrickBlock extends Block implements EntityBlock {
    public IndustrialFluidDerrickBlock(Properties props) {
        super(props);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IndustrialFluidDerrickBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return type == MIBMiningAndProspecting.INDUSTRIAL_FLUID_DERRICK_BE.get()
                ? (lvl, p, st, be) -> IndustrialFluidDerrickBlockEntity.serverTick(lvl, p, st, (IndustrialFluidDerrickBlockEntity) be)
                : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof IndustrialFluidDerrickBlockEntity derrick)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, derrick.getFluidHandler())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (DeepVeinMinerBlockEntity.isDrillConsumable(stack)) {
            if (!level.isClientSide) {
                ItemStack rem = derrick.getItemHandler().insertItem(0, stack.copy(), false);
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(hand, rem);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel
                && level.getBlockEntity(pos) instanceof IndustrialFluidDerrickBlockEntity derrick) {
            VeinRegionCoord region = VeinRegionCoord.fromBlock(pos.getX(), pos.getZ());
            var reservoir = FluidReservoirRegistry.resolve(serverLevel.getSeed(), serverLevel.dimension().location(), region);
            UndergroundResourceSavedData saved = UndergroundResourceSavedData.get(serverLevel);
            long extracted = saved.getFluidExtractedMb(region);

            Component resName = (reservoir.isEmpty() || reservoir.type() == null)
                    ? Component.translatable("message." + MIB.ID + ".prospector.none")
                    : Component.translatable(reservoir.type().displayNameKey());
            player.sendSystemMessage(Component.translatable(
                    "message." + MIB.ID + ".fluid_derrick.status",
                    resName,
                    reservoir.remainingPercent(extracted),
                    reservoir.effectiveYieldMb(extracted),
                    derrick.getStoredEu(),
                    IndustrialFluidDerrickBlockEntity.ENERGY_CAPACITY,
                    derrick.getStoredFluid().getAmount(),
                    derrick.getDrillHeadCount(),
                    derrick.getMaintenanceCycles())
                    .withStyle(ChatFormatting.BLUE));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof IndustrialFluidDerrickBlockEntity derrick) {
            ItemStack s = derrick.getItemHandler().getStackInSlot(0);
            if (!s.isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tips, flag);
        tips.add(Component.translatable("tooltip." + MIB.ID + ".fluid_derrick.short").withStyle(ChatFormatting.BLUE));
        if (flag.hasShiftDown()) {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".fluid_derrick.shift").withStyle(ChatFormatting.AQUA));
        } else {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
