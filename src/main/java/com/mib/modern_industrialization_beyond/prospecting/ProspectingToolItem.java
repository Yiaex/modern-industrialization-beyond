package com.mib.modern_industrialization_beyond.prospecting;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.config.MIBWorldgenConfig;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import com.mib.modern_industrialization_beyond.worldgen.fluid.FluidReservoirRegistry;
import com.mib.modern_industrialization_beyond.worldgen.fluid.UndergroundResourceSavedData;
import com.mib.modern_industrialization_beyond.worldgen.vein.GeneratedVeinInstance;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinDefinition;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinOreEntry;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegionCoord;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegistry;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * Progressive 4-tier industrial prospecting tools integrated with MIB's 3x3-chunk
 * ore vein and underground fluid reservoir systems:
 * - Tier 1 (Basic Prospector): Presence, rough direction, coarse distance & depth band.
 * - Tier 2 (Advanced Scanner): Exact vein name, primary ore, 48x48 region footprint, Y range & fluid presence.
 * - Tier 3 (Geological Analyzer): Full mineral breakdown (primary/secondary/byproduct/rare), richness,
 *   exact fluid reservoir analytics + 5-region cross scan + Shift-click logging to Survey Report.
 * - Tier 4 (Regional Surveyor): 3x3 regional grid (144x144 blocks) survey matrix + batch logging to Survey Report.
 */
public class ProspectingToolItem extends Item {
    public enum Tier {
        BASIC(1, "basic", "Bronze/LV", 64, 20),
        ADVANCED(2, "advanced", "MV", 192, 30),
        ANALYZER(3, "analyzer", "HV/EV", 512, 40),
        SURVEYOR(4, "surveyor", "IV/LuV", 1024, 60);

        public final int level;
        public final String key;
        public final String stageCode;
        public final int durability;
        public final int cooldownTicks;

        Tier(int level, String key, String stageCode, int durability, int cooldownTicks) {
            this.level = level;
            this.key = key;
            this.stageCode = stageCode;
            this.durability = durability;
            this.cooldownTicks = cooldownTicks;
        }
    }

    private final Tier tier;

    public ProspectingToolItem(Tier tier, Properties props) {
        super(props.stacksTo(1).durability(tier.durability));
        this.tier = tier;
    }

    public Tier getProspectingTier() {
        return tier;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!MIBWorldgenConfig.INSTANCE.isProspectingEnabled()) {
            if (!level.isClientSide) {
                player.sendSystemMessage(Component.translatable("message." + MIB.ID + ".prospector.disabled")
                        .withStyle(ChatFormatting.RED));
            }
            return InteractionResultHolder.fail(stack);
        }

        if (level instanceof ServerLevel serverLevel) {
            BlockPos pos = player.blockPosition();
            VeinRegionCoord center = VeinRegionCoord.fromBlock(pos.getX(), pos.getZ());
            ResourceLocation dimId = serverLevel.dimension().location();

            if (player.isShiftKeyDown() && tier.level >= 3) {
                int logged = saveCurrentAreaToReport(serverLevel, player, tier == Tier.SURVEYOR);
                if (logged > 0) {
                    player.displayClientMessage(
                            Component.translatable("message." + MIB.ID + ".prospector.logged_batch", logged)
                                    .withStyle(ChatFormatting.GREEN),
                            true);
                }
            }

            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer && serverPlayer.connection != null) {
                VeinMapSnapshot snap = VeinMapScanner.scan(
                        serverLevel, serverPlayer, tier, 0, VeinMapSnapshot.Y_MODE_PROJECTION, 0);
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
                        serverPlayer, new com.mib.modern_industrialization_beyond.network.S2COpenVeinMapPacket(snap));
            } else {
                // Non-player / fallback text summary
                UndergroundResourceSavedData saved = UndergroundResourceSavedData.get(serverLevel);
                switch (tier) {
                    case BASIC -> runBasicScan(serverLevel, player, pos, center, dimId);
                    case ADVANCED -> runAdvancedScan(serverLevel, player, center, dimId);
                    case ANALYZER -> runAnalyzerScan(serverLevel, player, center, dimId, saved, player.isShiftKeyDown());
                    case SURVEYOR -> runRegionalSurvey(serverLevel, player, center, dimId, saved, player.isShiftKeyDown());
                }
            }

            player.getCooldowns().addCooldown(this, tier.cooldownTicks);
            if (!player.getAbilities().instabuild) {
                stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public static int saveCurrentAreaToReport(ServerLevel level, Player player, boolean batchRegional) {
        BlockPos pos = player.blockPosition();
        VeinRegionCoord center = VeinRegionCoord.fromBlock(pos.getX(), pos.getZ());
        ResourceLocation dimId = level.dimension().location();
        int logged = 0;
        int radius = batchRegional ? 1 : 0;
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                VeinRegionCoord rc = new VeinRegionCoord(center.regionX() + dx, center.regionZ() + dz);
                GeneratedVeinInstance vein = resolveVein(level, dimId, rc);
                var fluid = FluidReservoirRegistry.resolve(level.getSeed(), dimId, rc);
                if (!vein.isEmpty() || !fluid.isEmpty()) {
                    if (recordIntoPlayerSurveyReport(player, dimId, rc, vein, fluid)) {
                        logged++;
                    }
                }
            }
        }
        return logged;
    }

    private static GeneratedVeinInstance resolveVein(ServerLevel level, ResourceLocation dimId, VeinRegionCoord rc) {
        Holder<Biome> biome = level.getUncachedNoiseBiome(rc.centerBlockX() >> 2, 16, rc.centerBlockZ() >> 2);
        return VeinRegistry.resolveRegion(level.getSeed(), dimId, rc, biome);
    }

    private static void runBasicScan(ServerLevel level, Player player, BlockPos pos, VeinRegionCoord rc, ResourceLocation dimId) {
        GeneratedVeinInstance vein = resolveVein(level, dimId, rc);
        if (vein.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message." + MIB.ID + ".prospector.basic.empty")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        int dx = vein.centerX() - pos.getX();
        int dz = vein.centerZ() - pos.getZ();
        int dist = (int) Math.round(Math.hypot(dx, dz));
        String dir = compassDirection(dx, dz);
        String distBand = dist < 16 ? "<16m" : dist < 32 ? "16-32m" : ">32m";
        String depthKey = vein.centerY() >= 20 ? "shallow" : vein.centerY() >= -20 ? "mid" : "deep";

        player.sendSystemMessage(Component.translatable(
                "message." + MIB.ID + ".prospector.basic.found",
                dir, distBand, Component.translatable("message." + MIB.ID + ".prospector.depth." + depthKey))
                .withStyle(ChatFormatting.YELLOW));
    }

    private static void runAdvancedScan(ServerLevel level, Player player, VeinRegionCoord rc, ResourceLocation dimId) {
        GeneratedVeinInstance vein = resolveVein(level, dimId, rc);
        var fluid = FluidReservoirRegistry.resolve(level.getSeed(), dimId, rc);

        if (vein.isEmpty() || vein.definition() == null) {
            player.sendSystemMessage(Component.translatable(
                    "message." + MIB.ID + ".prospector.advanced.empty", rc.regionX(), rc.regionZ())
                    .withStyle(ChatFormatting.GRAY));
        } else {
            VeinDefinition def = vein.definition();
            player.sendSystemMessage(Component.translatable(
                    "message." + MIB.ID + ".prospector.advanced.header",
                    Component.translatable(def.displayNameKey()),
                    rc.regionX(), rc.regionZ(),
                    rc.minBlockX(), rc.maxBlockX(), rc.minBlockZ(), rc.maxBlockZ())
                    .withStyle(ChatFormatting.GOLD));
            player.sendSystemMessage(Component.translatable(
                    "message." + MIB.ID + ".prospector.advanced.detail",
                    formatOreList(def.primaryOres()), vein.minY(), vein.maxY())
                    .withStyle(ChatFormatting.AQUA));
        }
        player.sendSystemMessage(Component.translatable(
                fluid.isEmpty()
                        ? "message." + MIB.ID + ".prospector.fluid_absent"
                        : "message." + MIB.ID + ".prospector.fluid_detected")
                .withStyle(fluid.isEmpty() ? ChatFormatting.DARK_GRAY : ChatFormatting.BLUE));
    }

    private static void runAnalyzerScan(
            ServerLevel level, Player player, VeinRegionCoord rc, ResourceLocation dimId,
            UndergroundResourceSavedData saved, boolean logToReport) {
        GeneratedVeinInstance vein = resolveVein(level, dimId, rc);
        var fluid = FluidReservoirRegistry.resolve(level.getSeed(), dimId, rc);

        if (vein.isEmpty() || vein.definition() == null) {
            player.sendSystemMessage(Component.translatable(
                    "message." + MIB.ID + ".prospector.advanced.empty", rc.regionX(), rc.regionZ())
                    .withStyle(ChatFormatting.GRAY));
        } else {
            VeinDefinition def = vein.definition();
            int richPct = (int) Math.round(vein.richness() * 100.0);
            player.sendSystemMessage(Component.translatable(
                    "message." + MIB.ID + ".prospector.analyzer.header",
                    Component.translatable(def.displayNameKey()), def.stageCode(), richPct, rc.regionX(), rc.regionZ())
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            player.sendSystemMessage(Component.translatable(
                    "message." + MIB.ID + ".prospector.analyzer.ores",
                    formatOreList(def.primaryOres()),
                    formatOreList(def.secondaryOres()),
                    formatOreList(def.byproductOres()),
                    formatOreList(def.rareOres()))
                    .withStyle(ChatFormatting.AQUA));
            player.sendSystemMessage(Component.translatable(
                    "message." + MIB.ID + ".prospector.analyzer.bounds",
                    vein.centerX(), vein.centerY(), vein.centerZ(), vein.minY(), vein.maxY(), vein.lobes().size())
                    .withStyle(ChatFormatting.GRAY));
        }

        if (!fluid.isEmpty() && fluid.type() != null) {
            long extracted = saved.getFluidExtractedMb(rc);
            player.sendSystemMessage(Component.translatable(
                    "message." + MIB.ID + ".prospector.analyzer.fluid",
                    Component.translatable(fluid.type().displayNameKey()),
                    fluid.remainingPercent(extracted),
                    fluid.effectiveYieldMb(extracted))
                    .withStyle(ChatFormatting.BLUE));
        }

        // Report orthogonal adjacent regions briefly
        StringBuilder adj = new StringBuilder();
        int[][] dirs = {{0, -1, 'N'}, {1, 0, 'E'}, {0, 1, 'S'}, {-1, 0, 'W'}};
        for (int[] d : dirs) {
            VeinRegionCoord nr = new VeinRegionCoord(rc.regionX() + d[0], rc.regionZ() + d[1]);
            GeneratedVeinInstance nv = resolveVein(level, dimId, nr);
            if (!adj.isEmpty()) adj.append(" | ");
            adj.append((char) d[2]).append(":");
            adj.append(nv.isEmpty() || nv.definition() == null
                    ? "-"
                    : Component.translatable(nv.definition().displayNameKey()).getString());
        }
        player.sendSystemMessage(Component.translatable("message." + MIB.ID + ".prospector.analyzer.neighbors", adj.toString())
                .withStyle(ChatFormatting.DARK_AQUA));

        if (logToReport) {
            recordIntoPlayerSurveyReport(player, dimId, rc, vein, fluid);
        }
    }

    private static void runRegionalSurvey(
            ServerLevel level, Player player, VeinRegionCoord center, ResourceLocation dimId,
            UndergroundResourceSavedData saved, boolean logAllToReport) {
        player.sendSystemMessage(Component.translatable(
                "message." + MIB.ID + ".prospector.surveyor.header",
                center.regionX(), center.regionZ())
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));

        int logged = 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                VeinRegionCoord rc = new VeinRegionCoord(center.regionX() + dx, center.regionZ() + dz);
                GeneratedVeinInstance vein = resolveVein(level, dimId, rc);
                var fluid = FluidReservoirRegistry.resolve(level.getSeed(), dimId, rc);
                Component vName = (vein.isEmpty() || vein.definition() == null)
                        ? Component.translatable("message." + MIB.ID + ".prospector.none")
                        : Component.translatable(vein.definition().displayNameKey());
                Component fName = (fluid.isEmpty() || fluid.type() == null)
                        ? Component.translatable("message." + MIB.ID + ".prospector.none")
                        : Component.translatable(fluid.type().displayNameKey());
                int richPct = vein.isEmpty() ? 0 : (int) Math.round(vein.richness() * 100.0);
                player.sendSystemMessage(Component.translatable(
                        "message." + MIB.ID + ".prospector.surveyor.row",
                        rc.regionX(), rc.regionZ(), vName, vein.minY(), vein.maxY(), richPct, fName)
                        .withStyle(dx == 0 && dz == 0 ? ChatFormatting.GOLD : ChatFormatting.AQUA));
                if (logAllToReport && (!vein.isEmpty() || !fluid.isEmpty())) {
                    if (recordIntoPlayerSurveyReport(player, dimId, rc, vein, fluid)) {
                        logged++;
                    }
                }
            }
        }
        if (logAllToReport && logged > 0) {
            player.sendSystemMessage(Component.translatable("message." + MIB.ID + ".prospector.logged_batch", logged)
                    .withStyle(ChatFormatting.GREEN));
        }
    }

    private static boolean recordIntoPlayerSurveyReport(
            Player player, ResourceLocation dimId, VeinRegionCoord rc,
            GeneratedVeinInstance vein, FluidReservoirRegistry.ReservoirInstance fluid) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.getItem() instanceof GeologicalSurveyReportItem) {
                GeologicalSurveyData data = s.getOrDefault(MIBDataComponents.GEOLOGICAL_SURVEY_DATA.get(), GeologicalSurveyData.EMPTY);
                GeologicalSurveyData.SurveyEntry entry = new GeologicalSurveyData.SurveyEntry(
                        dimId.toString(),
                        rc.regionX(),
                        rc.regionZ(),
                        vein.definition() != null ? vein.definition().veinId().toString() : "",
                        vein.isEmpty() ? 0 : vein.minY(),
                        vein.isEmpty() ? 0 : vein.maxY(),
                        vein.isEmpty() ? 0 : (int) Math.round(vein.richness() * 100.0),
                        fluid.type() != null ? fluid.type().id : "");
                s.set(MIBDataComponents.GEOLOGICAL_SURVEY_DATA.get(), data.withUpserted(entry));
                return true;
            }
        }
        return false;
    }

    private static String formatOreList(List<VeinOreEntry> ores) {
        if (ores.isEmpty()) return "-";
        return ores.stream()
                .map(e -> {
                    var b = BuiltInRegistries.BLOCK.get(e.primaryDisplayId());
                    return b != null ? b.getName().getString() : e.primaryDisplayId().getPath();
                })
                .collect(Collectors.joining(", "));
    }

    private static String compassDirection(int dx, int dz) {
        if (Math.abs(dx) < 4 && Math.abs(dz) < 4) return "HERE";
        double angle = Math.toDegrees(Math.atan2(dz, dx)); // 0=E, 90=S, -90=N
        if (angle >= -22.5 && angle < 22.5) return "E";
        if (angle >= 22.5 && angle < 67.5) return "SE";
        if (angle >= 67.5 && angle < 112.5) return "S";
        if (angle >= 112.5 && angle < 157.5) return "SW";
        if (angle >= -67.5 && angle < -22.5) return "NE";
        if (angle >= -112.5 && angle < -67.5) return "N";
        if (angle >= -157.5 && angle < -112.5) return "NW";
        return "W";
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tips, flag);
        tips.add(Component.translatable("tooltip." + MIB.ID + ".prospector.stage", tier.stageCode)
                .withStyle(ChatFormatting.GOLD));
        tips.add(Component.translatable("tooltip." + MIB.ID + ".prospector." + tier.key + ".short")
                .withStyle(ChatFormatting.WHITE));
        if (flag.hasShiftDown()) {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".prospector." + tier.key + ".shift")
                    .withStyle(ChatFormatting.AQUA));
        } else {
            tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
