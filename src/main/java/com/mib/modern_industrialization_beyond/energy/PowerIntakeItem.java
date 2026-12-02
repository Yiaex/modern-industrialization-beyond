package com.mib.modern_industrialization_beyond.energy;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

final class PowerIntakeItem extends BlockItem {
    private final PowerIntake kind;
    private final TechTier tier;

    PowerIntakeItem(Block block, Properties properties, TechTier tier, PowerIntake kind) {
        super(block, properties);
        this.kind = kind;
        this.tier = tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        var numbers = NumberFormat.getIntegerInstance(Locale.ROOT);
        String key = "tooltip." + MIB.ID + ".power_intake.";
        lines.add(Component.translatable(key + "rating", numbers.format(kind.rate(tier)), numbers.format(kind.capacity(tier)))
                .withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(key + "wiring", tier.code()).withStyle(ChatFormatting.GRAY));
        if (kind == PowerIntake.COUPLER) {
            lines.add(Component.translatable(key + "aim", PowerIntake.LINK_RANGE).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(key + "feeder").withStyle(ChatFormatting.GRAY));
        }
    }
}
