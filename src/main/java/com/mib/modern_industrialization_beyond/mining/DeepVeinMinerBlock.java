package com.mib.modern_industrialization_beyond.mining;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.worldgen.vein.GeneratedVeinInstance;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegionCoord;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegistry;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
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
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

public class DeepVeinMinerBlock extends Block implements EntityBlock {
    public DeepVeinMinerBlock(Properties props) {
        super(props);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DeepVeinMinerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return type == MIBMiningAndProspecting.DEEP_VEIN_MINER_BE.get()
                ? (lvl, p, st, be) -> DeepVeinMinerBlockEntity.serverTick(lvl, p, st, (DeepVeinMinerBlockEntity) be)
                : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof DeepVeinMinerBlockEntity miner)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, miner.getFluidHandler())) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (DeepVeinMinerBlockEntity.isDrillConsumable(stack)) {
            if (!level.isClientSide) {
                ItemStack rem = miner.getItemHandler().insertItem(0, stack.copy(), false);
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
                && level.getBlockEntity(pos) instanceof DeepVeinMinerBlockEntity miner) {
            if (player.isShiftKeyDown()) {
                ItemStack extracted = miner.extractFirstOutput();
                if (!extracted.isEmpty()) {
                    if (!player.getInventory().add(extracted)) {
                        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, extracted);
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            VeinRegionCoord region = VeinRegionCoord.fromBlock(pos.getX(), pos.getZ());
            Holder<Biome> b = serverLevel.getUncachedNoiseBiome(region.centerBlockX() >> 2, 16, region.centerBlockZ() >> 2);
            GeneratedVeinInstance vein = VeinRegistry.resolveRegion(serverLevel.getSeed(), serverLevel.dimension().location(), region, b);
            Component veinName = (vein.isEmpty() || vein.definition() == null)
                    ? Component.translatable("message." + MIB.ID + ".prospector.none")
                    : Component.translatable(vein.definition().displayNameKey());
            player.sendSystemMessage(Component.translatable(
                    "message." + MIB.ID + ".deep_vein_miner.status",
                    veinName,
                    miner.getRemainingReservePercent(serverLevel),
                    miner.getStoredEu(),
                    DeepVeinMinerBlockEntity.ENERGY_CAPACITY,
                    miner.getStoredFluid().getAmount(),
                    miner.getDrillHeadCount(),
                    miner.getDrillCyclesRemaining(),
                    miner.getTotalOutputCount())
                    .withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof DeepVeinMinerBlockEntity miner) {
            var inv = miner.getItemHandler();
            for (int i = 0; i < inv.getSlots(); i++) {
                ItemStack s = inv.getStackInSlot(i);
                if (!s.isEmpty()) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tips, flag);
        tips.add(Component.translatable("tooltip." + MIB.ID + ".deep_vein_miner.short").withStyle(ChatFormatting.GOLD));
        if (flag.hasShiftDown()) {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".deep_vein_miner.shift").withStyle(ChatFormatting.AQUA));
        } else {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
