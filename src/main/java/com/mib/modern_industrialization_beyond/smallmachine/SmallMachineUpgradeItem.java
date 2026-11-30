package com.mib.modern_industrialization_beyond.smallmachine;

import com.mib.modern_industrialization_beyond.MIB;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Late-game single-block upgrade module for MIB's 7 small mineral processing machines.
 * Strictly preserves single-thread single-block architecture while unlocking outpost, auxiliary,
 * and closed-loop byproduct recovery roles in endgame industrial parks.
 */
public final class SmallMachineUpgradeItem extends Item {
    private final SmallMachineUpgradeType upgradeType;

    public SmallMachineUpgradeItem(SmallMachineUpgradeType upgradeType, Properties properties) {
        super(properties.stacksTo(16));
        this.upgradeType = upgradeType;
    }

    public SmallMachineUpgradeType getUpgradeType() {
        return upgradeType;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tips, flag);
        String keyBase = "tooltip." + MIB.ID + "." + upgradeType.id();
        tips.add(Component.translatable("tooltip." + MIB.ID + ".small_upgrade.stage", upgradeType.stageCode())
                .withStyle(ChatFormatting.GOLD));
        tips.add(Component.translatable(keyBase + ".summary").withStyle(ChatFormatting.AQUA));
        if (Screen.hasShiftDown()) {
            tips.add(Component.translatable(keyBase + ".detail").withStyle(ChatFormatting.GRAY));
            tips.add(Component.translatable("tooltip." + MIB.ID + ".small_upgrade.boundary")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
