package com.mib.modern_industrialization_beyond.material;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Audited non-duplicate industrial ores and complete mineral processing intermediates (P0-5).
 * Verified against Modern Industrialization 2.5.13 to ensure zero duplication with MI's existing
 * monazite, tungsten, titanium, nickel, bauxite, antimony, lead, tin, salt, uranium, platinum, and iridium ores.
 */
public final class MIBOres {
    public static class IndustrialOreBlock extends DropExperienceBlock {
        private final String stageCode;
        private final String familyKey;

        public IndustrialOreBlock(String stageCode, String familyKey, UniformInt xp, Properties props) {
            super(xp, props);
            this.stageCode = stageCode;
            this.familyKey = familyKey;
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
            super.appendHoverText(stack, ctx, tips, flag);
            tips.add(Component.translatable("tooltip." + MIB.ID + ".ore.stage", stageCode)
                    .withStyle(ChatFormatting.GOLD));
            if (flag.hasShiftDown()) {
                tips.add(Component.translatable("tooltip." + MIB.ID + ".ore." + familyKey)
                        .withStyle(ChatFormatting.AQUA));
            } else {
                tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    public static class MineralItem extends Item {
        private final String stageCode;
        private final String detailKey;

        public MineralItem(String stageCode, String detailKey, Properties props) {
            super(props);
            this.stageCode = stageCode;
            this.detailKey = detailKey;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
            super.appendHoverText(stack, ctx, tips, flag);
            tips.add(Component.translatable("tooltip." + MIB.ID + ".material.stage", stageCode)
                    .withStyle(ChatFormatting.AQUA));
            if (flag.hasShiftDown()) {
                tips.add(Component.translatable("tooltip." + MIB.ID + ".mineral." + detailKey)
                        .withStyle(ChatFormatting.GRAY));
            } else {
                tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    private static final List<DeferredBlock<Block>> ORE_BLOCKS = new ArrayList<>();
    private static final List<DeferredItem<Item>> MINERAL_ITEMS = new ArrayList<>();

    // --- 11 Audited New Ore Families (25 Blocks: Stone / Deepslate / Nether / End) ---
    public static final DeferredBlock<Block> SPODUMENE_ORE = ore("spodumene_ore", "EV", "spodumene", false, false, false);
    public static final DeferredBlock<Block> DEEPSLATE_SPODUMENE_ORE = ore("deepslate_spodumene_ore", "EV", "spodumene", true, false, false);

    public static final DeferredBlock<Block> BASTNASITE_ORE = ore("bastnasite_ore", "IV", "bastnasite", false, false, false);
    public static final DeferredBlock<Block> DEEPSLATE_BASTNASITE_ORE = ore("deepslate_bastnasite_ore", "IV", "bastnasite", true, false, false);

    public static final DeferredBlock<Block> COLTAN_ORE = ore("coltan_ore", "IV", "coltan", false, false, false);
    public static final DeferredBlock<Block> DEEPSLATE_COLTAN_ORE = ore("deepslate_coltan_ore", "IV", "coltan", true, false, false);

    public static final DeferredBlock<Block> SCHEELITE_ORE = ore("scheelite_ore", "HV", "scheelite", false, false, false);
    public static final DeferredBlock<Block> DEEPSLATE_SCHEELITE_ORE = ore("deepslate_scheelite_ore", "HV", "scheelite", true, false, false);
    public static final DeferredBlock<Block> NETHER_SCHEELITE_ORE = ore("nether_scheelite_ore", "HV", "scheelite", false, true, false);

    public static final DeferredBlock<Block> CHROMITE_ORE = ore("chromite_ore", "MV", "chromite", false, false, false);
    public static final DeferredBlock<Block> DEEPSLATE_CHROMITE_ORE = ore("deepslate_chromite_ore", "MV", "chromite", true, false, false);
    public static final DeferredBlock<Block> NETHER_CHROMITE_ORE = ore("nether_chromite_ore", "HV", "chromite", false, true, false);

    public static final DeferredBlock<Block> MOLYBDENITE_ORE = ore("molybdenite_ore", "HV", "molybdenite", false, false, false);
    public static final DeferredBlock<Block> DEEPSLATE_MOLYBDENITE_ORE = ore("deepslate_molybdenite_ore", "HV", "molybdenite", true, false, false);
    public static final DeferredBlock<Block> NETHER_MOLYBDENITE_ORE = ore("nether_molybdenite_ore", "HV", "molybdenite", false, true, false);

    public static final DeferredBlock<Block> ZIRCON_ORE = ore("zircon_ore", "EV", "zircon", false, false, false);
    public static final DeferredBlock<Block> DEEPSLATE_ZIRCON_ORE = ore("deepslate_zircon_ore", "EV", "zircon", true, false, false);

    public static final DeferredBlock<Block> APATITE_ORE = ore("apatite_ore", "LV", "apatite", false, false, false);
    public static final DeferredBlock<Block> DEEPSLATE_APATITE_ORE = ore("deepslate_apatite_ore", "LV", "apatite", true, false, false);

    public static final DeferredBlock<Block> FLUORITE_ORE = ore("fluorite_ore", "MV", "fluorite", false, false, false);
    public static final DeferredBlock<Block> DEEPSLATE_FLUORITE_ORE = ore("deepslate_fluorite_ore", "MV", "fluorite", true, false, false);
    public static final DeferredBlock<Block> NETHER_FLUORITE_ORE = ore("nether_fluorite_ore", "HV", "fluorite", false, true, false);

    public static final DeferredBlock<Block> GRAPHITE_ORE = ore("graphite_ore", "MV", "graphite", false, false, false);
    public static final DeferredBlock<Block> DEEPSLATE_GRAPHITE_ORE = ore("deepslate_graphite_ore", "MV", "graphite", true, false, false);

    public static final DeferredBlock<Block> DIMENSIONAL_CRYSTAL_ORE = ore("dimensional_crystal_ore", "QT", "dimensional_crystal", false, false, true);

    // --- Raw Ores & Mineral Crystals (11) ---
    public static final DeferredItem<Item> RAW_SPODUMENE = item("raw_spodumene", "EV", "spodumene");
    public static final DeferredItem<Item> RAW_BASTNASITE = item("raw_bastnasite", "IV", "bastnasite");
    public static final DeferredItem<Item> RAW_COLTAN = item("raw_coltan", "IV", "coltan");
    public static final DeferredItem<Item> RAW_SCHEELITE = item("raw_scheelite", "HV", "scheelite");
    public static final DeferredItem<Item> RAW_CHROMITE = item("raw_chromite", "MV", "chromite");
    public static final DeferredItem<Item> RAW_MOLYBDENITE = item("raw_molybdenite", "HV", "molybdenite");
    public static final DeferredItem<Item> RAW_ZIRCON = item("raw_zircon", "EV", "zircon");
    public static final DeferredItem<Item> RAW_GRAPHITE = item("raw_graphite", "MV", "graphite");
    public static final DeferredItem<Item> APATITE_CRYSTAL = item("apatite_crystal", "LV", "apatite");
    public static final DeferredItem<Item> FLUORITE_CRYSTAL = item("fluorite_crystal", "MV", "fluorite");
    public static final DeferredItem<Item> DIMENSIONAL_CRYSTAL_SHARD = item("dimensional_crystal_shard", "QT", "dimensional_crystal");

    // --- Crushed & Refined Mineral Dusts (20) ---
    public static final DeferredItem<Item> SPODUMENE_DUST = item("spodumene_dust", "EV", "spodumene");
    public static final DeferredItem<Item> LITHIUM_CARBONATE_DUST = item("lithium_carbonate_dust", "EV", "lithium");
    public static final DeferredItem<Item> LITHIUM_DUST = item("lithium_dust", "EV", "lithium");
    public static final DeferredItem<Item> BASTNASITE_DUST = item("bastnasite_dust", "IV", "bastnasite");
    public static final DeferredItem<Item> RARE_EARTH_CONCENTRATE_DUST = item("rare_earth_concentrate_dust", "IV", "rare_earth");
    public static final DeferredItem<Item> CERIUM_DUST = item("cerium_dust", "IV", "cerium");
    public static final DeferredItem<Item> COLTAN_DUST = item("coltan_dust", "IV", "coltan");
    public static final DeferredItem<Item> NIOBIUM_DUST = item("niobium_dust", "IV", "niobium");
    public static final DeferredItem<Item> TANTALUM_DUST = item("tantalum_dust", "IV", "tantalum");
    public static final DeferredItem<Item> SCHEELITE_DUST = item("scheelite_dust", "HV", "scheelite");
    public static final DeferredItem<Item> CHROMITE_DUST = item("chromite_dust", "MV", "chromite");
    public static final DeferredItem<Item> MOLYBDENITE_DUST = item("molybdenite_dust", "HV", "molybdenite");
    public static final DeferredItem<Item> MOLYBDENUM_DUST = item("molybdenum_dust", "HV", "molybdenum");
    public static final DeferredItem<Item> ZIRCON_DUST = item("zircon_dust", "EV", "zircon");
    public static final DeferredItem<Item> ZIRCONIUM_DUST = item("zirconium_dust", "EV", "zirconium");
    public static final DeferredItem<Item> APATITE_DUST = item("apatite_dust", "LV", "apatite");
    public static final DeferredItem<Item> PHOSPHORUS_DUST = item("phosphorus_dust", "MV", "phosphorus");
    public static final DeferredItem<Item> FLUORITE_DUST = item("fluorite_dust", "MV", "fluorite");
    public static final DeferredItem<Item> GRAPHITE_DUST = item("graphite_dust", "MV", "graphite");
    public static final DeferredItem<Item> DIMENSIONAL_SHARD_DUST = item("dimensional_shard_dust", "QT", "dimensional_crystal");

    // --- Refined Industrial Metal & Superconductor Alloy Ingots (7) ---
    public static final DeferredItem<Item> LITHIUM_INGOT = item("lithium_ingot", "EV", "lithium");
    public static final DeferredItem<Item> CERIUM_INGOT = item("cerium_ingot", "IV", "cerium");
    public static final DeferredItem<Item> NIOBIUM_INGOT = item("niobium_ingot", "IV", "niobium");
    public static final DeferredItem<Item> TANTALUM_INGOT = item("tantalum_ingot", "IV", "tantalum");
    public static final DeferredItem<Item> MOLYBDENUM_INGOT = item("molybdenum_ingot", "HV", "molybdenum");
    public static final DeferredItem<Item> ZIRCONIUM_INGOT = item("zirconium_ingot", "EV", "zirconium");
    public static final DeferredItem<Item> NIOBIUM_TITANIUM_INGOT = item("niobium_titanium_ingot", "LuV", "niobium_titanium");

    // --- 0.2.2 Mineral Beneficiation Intermediates (Washed Dusts, Concentrates, Recyclable Tailings) ---
    public static final DeferredItem<Item> WASHED_CHROMITE_DUST = item("washed_chromite_dust", "MV", "chromite");
    public static final DeferredItem<Item> WASHED_SCHEELITE_DUST = item("washed_scheelite_dust", "HV", "scheelite");
    public static final DeferredItem<Item> WASHED_MOLYBDENITE_DUST = item("washed_molybdenite_dust", "HV", "molybdenite");
    public static final DeferredItem<Item> WASHED_SPODUMENE_DUST = item("washed_spodumene_dust", "EV", "spodumene");
    public static final DeferredItem<Item> WASHED_ZIRCON_DUST = item("washed_zircon_dust", "EV", "zircon");
    public static final DeferredItem<Item> CHROMITE_CONCENTRATE_DUST = item("chromite_concentrate_dust", "HV", "chromite");
    public static final DeferredItem<Item> MOLYBDENITE_CONCENTRATE_DUST = item("molybdenite_concentrate_dust", "HV", "molybdenite");
    public static final DeferredItem<Item> BASTNASITE_CONCENTRATE_DUST = item("bastnasite_concentrate_dust", "IV", "bastnasite");
    public static final DeferredItem<Item> COLTAN_CONCENTRATE_DUST = item("coltan_concentrate_dust", "IV", "coltan");
    public static final DeferredItem<Item> MINERAL_TAILINGS_DUST = item("mineral_tailings_dust", "MV", "tailings");

    private MIBOres() {}

    private static DeferredBlock<Block> ore(
            String name, String stageCode, String familyKey,
            boolean deepslate, boolean nether, boolean end) {
        BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                .mapColor(deepslate ? MapColor.DEEPSLATE : nether ? MapColor.NETHER : end ? MapColor.SAND : MapColor.STONE)
                .strength(deepslate ? 4.5f : end ? 5.0f : 3.2f, 3.5f)
                .sound(deepslate ? SoundType.DEEPSLATE : nether ? SoundType.NETHER_ORE : SoundType.STONE)
                .requiresCorrectToolForDrops();
        if (end) {
            props = props.lightLevel(s -> 5);
        }
        BlockBehaviour.Properties finalProps = props;
        DeferredBlock<Block> block = MIBRegistries.BLOCKS.register(
                name, () -> new IndustrialOreBlock(stageCode, familyKey, UniformInt.of(1, end ? 6 : 3), finalProps));
        MIBRegistries.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        ORE_BLOCKS.add(block);
        return block;
    }

    private static DeferredItem<Item> item(String name, String stageCode, String detailKey) {
        DeferredItem<Item> it = MIBRegistries.ITEMS.register(
                name, () -> new MineralItem(stageCode, detailKey, new Item.Properties()));
        MINERAL_ITEMS.add(it);
        return it;
    }

    public static List<DeferredBlock<Block>> allOreBlocks() {
        return Collections.unmodifiableList(ORE_BLOCKS);
    }

    public static List<DeferredItem<Item>> allItems() {
        return Collections.unmodifiableList(MINERAL_ITEMS);
    }

    public static void init() {
        // Trigger static registration
    }
}
