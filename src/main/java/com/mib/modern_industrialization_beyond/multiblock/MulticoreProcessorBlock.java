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
 * Modular Industrial Multicore Processor block unlocking independent logical threads
 * starting at IV (2) through ST (32), strictly clamped by the multiblock casing tier.
 */
public class MulticoreProcessorBlock extends Block {
    private final TechTier tier;

    public MulticoreProcessorBlock(TechTier tier, Properties properties) {
        super(properties);
        if (!tier.isMultithreadingAllowed()) {
            throw new IllegalArgumentException("MulticoreProcessorBlock requires IV+ tier, got " + tier);
        }
        this.tier = tier;
    }

    public TechTier getTier() {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.translatable(
                        "tooltip." + MIB.ID + ".multicore_processor",
                        tier.code(),
                        tier.configuredMaxThreads())
                .withStyle(ChatFormatting.GOLD));
        if (tooltipFlag.hasShiftDown()) {
            tooltipComponents.add(Component.translatable("tooltip." + MIB.ID + ".multicore_processor.shift")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltipComponents.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
