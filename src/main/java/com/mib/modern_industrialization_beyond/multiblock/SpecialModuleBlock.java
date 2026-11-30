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
 * Modular special function block (heating coils, superconducting coolers, cleanroom filters,
 * dimensional anchors) installed into specialized MIB multiblock slots.
 */
public class SpecialModuleBlock extends Block {
    private final SpecialModuleType moduleType;
    private final TechTier tier;
    private final int levelValue;

    public SpecialModuleBlock(SpecialModuleType moduleType, TechTier tier, int levelValue, Properties properties) {
        super(properties);
        this.moduleType = moduleType;
        this.tier = tier;
        this.levelValue = levelValue;
    }

    public SpecialModuleType getModuleType() {
        return moduleType;
    }

    public TechTier getTier() {
        return tier;
    }

    public int getLevelValue() {
        return levelValue;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            List<Component> tooltipComponents,
            TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        String key = switch (moduleType) {
            case HEATING_COIL -> "tooltip." + MIB.ID + ".special_module.heating_coil";
            case COOLING_MODULE -> "tooltip." + MIB.ID + ".special_module.cooling_module";
            case CLEANROOM_FILTER -> "tooltip." + MIB.ID + ".special_module.cleanroom_filter";
            case DIMENSIONAL_ANCHOR -> "tooltip." + MIB.ID + ".special_module.dimensional_anchor";
        };
        tooltipComponents.add(Component.translatable(key, tier.displayName(), levelValue)
                .withStyle(ChatFormatting.AQUA));
        if (tooltipFlag.hasShiftDown()) {
            tooltipComponents.add(Component.translatable("tooltip." + MIB.ID + ".special_module.shift")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltipComponents.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
