package com.mib.modern_industrialization_beyond.multiblock;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Registers the 11 industrial architectural & functional mechanical blocks used across
 * all 20 redesigned v2 large multiblock machines.
 */
public final class IndustrialArchBlocks {
    public static class ArchBlock extends Block {
        private final TechTier unlockTier;
        private final String propertyKey;
        private final int propertyValue;
        private final String detailKey;

        public ArchBlock(TechTier unlockTier, String propertyKey, int propertyValue, String detailKey, Properties props) {
            super(props);
            this.unlockTier = unlockTier;
            this.propertyKey = propertyKey;
            this.propertyValue = propertyValue;
            this.detailKey = detailKey;
        }

        public TechTier getUnlockTier() { return unlockTier; }
        public String getPropertyKey() { return propertyKey; }
        public int getPropertyValue() { return propertyValue; }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
            super.appendHoverText(stack, ctx, tips, flag);
            tips.add(Component.translatable("tooltip." + MIB.ID + ".arch.tier", unlockTier.displayName())
                    .withStyle(ChatFormatting.AQUA));
            if (flag.hasShiftDown()) {
                tips.add(Component.translatable("tooltip." + MIB.ID + ".arch." + detailKey)
                        .withStyle(ChatFormatting.GRAY));
            } else {
                tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    public static class ArchGlassBlock extends TransparentBlock {
        private final TechTier unlockTier;
        private final String detailKey;

        public ArchGlassBlock(TechTier unlockTier, String detailKey, Properties props) {
            super(props);
            this.unlockTier = unlockTier;
            this.detailKey = detailKey;
        }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
            super.appendHoverText(stack, ctx, tips, flag);
            tips.add(Component.translatable("tooltip." + MIB.ID + ".arch.tier", unlockTier.displayName())
                    .withStyle(ChatFormatting.AQUA));
            if (flag.hasShiftDown()) {
                tips.add(Component.translatable("tooltip." + MIB.ID + ".arch." + detailKey)
                        .withStyle(ChatFormatting.GRAY));
            } else {
                tips.add(Component.translatable("tooltip." + MIB.ID + ".hold_shift")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    private static final List<DeferredBlock<? extends Block>> ALL = new ArrayList<>();

    public static final DeferredBlock<ArchGlassBlock> INDUSTRIAL_GLASS = registerGlass(
            "industrial_glass", TechTier.MV, "industrial_glass", MapColor.COLOR_LIGHT_BLUE);
    public static final DeferredBlock<ArchGlassBlock> REACTION_VESSEL_GLASS = registerGlass(
            "reaction_vessel_glass", TechTier.HV, "reaction_vessel_glass", MapColor.COLOR_CYAN);

    public static final DeferredBlock<ArchBlock> STRUCTURAL_FRAME = registerSolid(
            "structural_frame", TechTier.MV, "structural", 1, "structural_frame", MapColor.METAL);
    public static final DeferredBlock<ArchBlock> PRECISION_CONVEYOR_FRAME = registerSolid(
            "precision_conveyor_frame", TechTier.MV, "assembly_precision", 1, "precision_conveyor_frame", MapColor.COLOR_GRAY);
    public static final DeferredBlock<ArchBlock> GRINDING_GEARBOX = registerSolid(
            "grinding_gearbox", TechTier.MV, "grinding_tier", 1, "grinding_gearbox", MapColor.COLOR_ORANGE);
    public static final DeferredBlock<ArchBlock> HYDRAULIC_PRESS_CYLINDER = registerSolid(
            "hydraulic_press_cylinder", TechTier.MV, "pressure_tier", 1, "hydraulic_press_cylinder", MapColor.COLOR_YELLOW);
    public static final DeferredBlock<ArchBlock> ELECTRODE_ARRAY = registerSolid(
            "electrode_array", TechTier.HV, "electrode_tier", 1, "electrode_array", MapColor.GOLD);
    public static final DeferredBlock<ArchBlock> CENTRIFUGE_ROTOR_CASING = registerSolid(
            "centrifuge_rotor_casing", TechTier.HV, "rotor_tier", 1, "centrifuge_rotor_casing", MapColor.COLOR_LIGHT_GRAY);
    public static final DeferredBlock<ArchBlock> VACUUM_CHAMBER_MODULE = registerSolid(
            "vacuum_chamber_module", TechTier.LUV, "vacuum_tier", 1, "vacuum_chamber_module", MapColor.COLOR_PURPLE);
    public static final DeferredBlock<ArchBlock> MAGNETIC_CONFINEMENT_COIL = registerSolid(
            "magnetic_confinement_coil", TechTier.ZPM, "magnetic_confinement", 1, "magnetic_confinement_coil", MapColor.COLOR_MAGENTA);
    public static final DeferredBlock<ArchBlock> QUANTUM_COMPUTE_MATRIX = registerSolid(
            "quantum_compute_matrix", TechTier.QT, "quantum_compute_tier", 1, "quantum_compute_matrix", MapColor.DIAMOND);

    private IndustrialArchBlocks() {}

    private static DeferredBlock<ArchBlock> registerSolid(
            String id, TechTier tier, String propKey, int propVal, String detailKey, MapColor color) {
        DeferredBlock<ArchBlock> block = MIBRegistries.BLOCKS.registerBlock(
                id,
                props -> new ArchBlock(tier, propKey, propVal, detailKey, props),
                BlockBehaviour.Properties.of()
                        .mapColor(color)
                        .strength(5.5f + tier.tierNumber() * 0.4f, 12.0f)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops());
        MIBRegistries.ITEMS.registerSimpleBlockItem(id, block);
        ALL.add(block);
        return block;
    }

    private static DeferredBlock<ArchGlassBlock> registerGlass(
            String id, TechTier tier, String detailKey, MapColor color) {
        DeferredBlock<ArchGlassBlock> block = MIBRegistries.BLOCKS.registerBlock(
                id,
                props -> new ArchGlassBlock(tier, detailKey, props),
                BlockBehaviour.Properties.of()
                        .mapColor(color)
                        .strength(4.0f, 10.0f)
                        .sound(SoundType.GLASS)
                        .noOcclusion()
                        .isValidSpawn((s, g, p, t) -> false)
                        .isRedstoneConductor((s, g, p) -> false)
                        .isSuffocating((s, g, p) -> false)
                        .isViewBlocking((s, g, p) -> false)
                        .requiresCorrectToolForDrops());
        MIBRegistries.ITEMS.registerSimpleBlockItem(id, block);
        ALL.add(block);
        return block;
    }

    public static List<DeferredBlock<? extends Block>> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static void init() {
        // Trigger static registration
    }
}
