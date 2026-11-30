package com.mib.modern_industrialization_beyond.multiblock;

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
 * Modular Industrial Parallel Core block providing single-thread parallelism up to its tier cap
 * (further clamped by the enclosing multiblock casing tier).
 */
public class ParallelCoreBlock extends Block {
    private final TechTier tier;

    public ParallelCoreBlock(TechTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public TechTier getTier() {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.translatable(
                        "tooltip." + MIB.ID + ".parallel_core",
                        tier.code(),
                        tier.configuredMaxParallel())
                .withStyle(ChatFormatting.AQUA));
        if (tooltipFlag.hasShiftDown()) {
            tooltipComponents.add(Component.translatable("tooltip." + MIB.ID + ".parallel_core.shift")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltipComponents.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
