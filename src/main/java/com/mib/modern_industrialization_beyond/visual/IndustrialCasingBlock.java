package com.mib.modern_industrialization_beyond.visual;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/**
 * Dedicated Industrial Machine Casing block for MIB large modular multiblocks (LV..ST).
 * Completely separated from Machine Hulls and Structural Machine Frames:
 * - Serves as the primary continuous outer surface of MIB large multiblocks.
 * - Carries an explicit {@link TechTier} rating with its own independent 5-tile CTM texture set.
 * - Forms clean industrial transitions against structural frames, glass viewports, hatches,
 *   functional modules, and compatible MI native multiblock casings.
 */
public class IndustrialCasingBlock extends Block {
    private final TechTier tier;

    public IndustrialCasingBlock(TechTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public TechTier getTier() {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tips, flag);
        tips.add(Component.translatable("tooltip." + MIB.ID + ".industrial_casing.tier", tier.displayName())
                .withStyle(ChatFormatting.AQUA));
        tips.add(Component.translatable("tooltip." + MIB.ID + ".industrial_casing.role")
                .withStyle(ChatFormatting.GRAY));
        if (flag.hasShiftDown()) {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".industrial_casing.ctm")
                    .withStyle(ChatFormatting.DARK_AQUA));
        } else {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
