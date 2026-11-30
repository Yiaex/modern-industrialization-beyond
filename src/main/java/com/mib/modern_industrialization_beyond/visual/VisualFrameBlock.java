package com.mib.modern_industrialization_beyond.visual;

import com.mib.modern_industrialization_beyond.MIB;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/**
 * Placeable industrial visual frame block participating in connected textures and tiered multiblock
 * casing validation at its registered {@link VisualFrameProfile#structuralTier()}.
 */
public final class VisualFrameBlock extends Block {
    private final VisualFrameProfile profile;

    public VisualFrameBlock(VisualFrameProfile profile, Properties properties) {
        super(properties);
        this.profile = profile;
    }

    public VisualFrameProfile getProfile() {
        return profile;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tips, flag);
        tips.add(Component.translatable("tooltip." + MIB.ID + ".visual_frame.group",
                profile.connectionGroup().displayName(), profile.structuralTier().code())
                .withStyle(ChatFormatting.AQUA));
        tips.add(Component.translatable("tooltip." + MIB.ID + ".visual_frame.usage")
                .withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable("tooltip." + MIB.ID + ".visual_frame.reset_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
