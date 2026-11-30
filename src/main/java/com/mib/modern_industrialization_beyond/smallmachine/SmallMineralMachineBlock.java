package com.mib.modern_industrialization_beyond.smallmachine;

import aztech.modern_industrialization.machines.MachineBlock;
import aztech.modern_industrialization.machines.MachineBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Native Modern Industrialization {@link MachineBlock} subclass for MIB's 7 small single-block
 * mineral processing machines. Inherits full MI wrench orientation, auto-extract output face,
 * bucket fluid interaction, hull/upgrade/redstone right-click, comparator, and native MachineScreen.
 */
public final class SmallMineralMachineBlock extends MachineBlock {
    private final SmallMachineType machineType;

    public SmallMineralMachineBlock(
            SmallMachineType machineType,
            BiFunction<BlockPos, BlockState, ? extends MachineBlockEntity> blockEntityConstructor,
            Properties properties) {
        super(blockEntityConstructor, properties);
        this.machineType = machineType;
    }

    public SmallMachineType getMachineType() {
        return machineType;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tips, flag);
        String keyBase = "tooltip." + MIB.ID + "." + machineType.id();
        tips.add(Component.translatable("tooltip." + MIB.ID + ".small_machine.header",
                machineType.stageCode(), machineType.baseMaxRecipeEu()).withStyle(ChatFormatting.GOLD));
        tips.add(Component.translatable(keyBase + ".role").withStyle(ChatFormatting.AQUA));
        Component largeName = Component.translatable("block." + MIB.ID + "." + machineType.pairedLargeMachinePath());
        tips.add(Component.translatable("tooltip." + MIB.ID + ".small_machine.paired_large", largeName)
                .withStyle(ChatFormatting.GREEN));
        if (Screen.hasShiftDown()) {
            tips.add(Component.translatable(keyBase + ".detail").withStyle(ChatFormatting.GRAY));
            tips.add(Component.translatable("tooltip." + MIB.ID + ".small_machine.single_thread_note")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
