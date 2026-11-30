package com.mib.modern_industrialization_beyond.prospecting;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * Persistent read-only player prospecting log storing up to 32 surveyed 3x3-chunk regions
 * (vein type, Y bounds, richness, and underground fluid reservoir).
 */
public class GeologicalSurveyReportItem extends Item {
    public GeologicalSurveyReportItem(Properties props) {
        super(props.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            GeologicalSurveyData data = stack.getOrDefault(MIBDataComponents.GEOLOGICAL_SURVEY_DATA.get(), GeologicalSurveyData.EMPTY);
            if (data.entries().isEmpty()) {
                player.sendSystemMessage(Component.translatable("message." + MIB.ID + ".survey_report.empty")
                        .withStyle(ChatFormatting.GRAY));
            } else {
                player.sendSystemMessage(Component.translatable("message." + MIB.ID + ".survey_report.header",
                        data.entries().size(), GeologicalSurveyData.MAX_ENTRIES)
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                for (GeologicalSurveyData.SurveyEntry e : data.entries()) {
                    int cx = e.regionX() * 48 + 24;
                    int cz = e.regionZ() * 48 + 24;
                    Component veinName = e.veinId().isEmpty()
                            ? Component.translatable("message." + MIB.ID + ".prospector.none")
                            : Component.translatable("vein." + MIB.ID + "." + stripNs(e.veinId()));
                    Component fluidName = e.fluidId().isEmpty()
                            ? Component.translatable("message." + MIB.ID + ".prospector.none")
                            : Component.translatable("reservoir." + MIB.ID + "." + e.fluidId());
                    player.sendSystemMessage(Component.translatable(
                            "message." + MIB.ID + ".survey_report.entry",
                            e.regionX(), e.regionZ(), cx, cz, veinName, e.minY(), e.maxY(), e.richnessPct(), fluidName)
                            .withStyle(ChatFormatting.AQUA));
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tips, flag);
        GeologicalSurveyData data = stack.getOrDefault(MIBDataComponents.GEOLOGICAL_SURVEY_DATA.get(), GeologicalSurveyData.EMPTY);
        tips.add(Component.translatable("tooltip." + MIB.ID + ".survey_report.count",
                data.entries().size(), GeologicalSurveyData.MAX_ENTRIES).withStyle(ChatFormatting.GOLD));
        if (flag.hasShiftDown()) {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".survey_report.shift")
                    .withStyle(ChatFormatting.GRAY));
            int shown = 0;
            for (GeologicalSurveyData.SurveyEntry e : data.entries()) {
                if (shown++ >= 6) {
                    tips.add(Component.literal("  ... +" + (data.entries().size() - 6)).withStyle(ChatFormatting.DARK_GRAY));
                    break;
                }
                String vShort = stripNs(e.veinId());
                Component vn = vShort.isEmpty()
                        ? Component.translatable("message." + MIB.ID + ".prospector.none")
                        : Component.translatable("vein." + MIB.ID + "." + vShort);
                tips.add(Component.literal("  [" + e.regionX() + "," + e.regionZ() + "] ")
                        .withStyle(ChatFormatting.DARK_AQUA)
                        .append(vn.copy().withStyle(ChatFormatting.WHITE))
                        .append(Component.literal(" Y:" + e.minY() + ".." + e.maxY()).withStyle(ChatFormatting.GRAY)));
            }
        } else {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static String stripNs(String id) {
        if (id == null || id.isEmpty()) return "";
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null ? rl.getPath() : id;
    }
}
