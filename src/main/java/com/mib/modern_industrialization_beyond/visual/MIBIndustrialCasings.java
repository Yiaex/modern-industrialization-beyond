package com.mib.modern_industrialization_beyond.visual;

import aztech.modern_industrialization.machines.models.MachineCasing;
import aztech.modern_industrialization.machines.models.MachineCasings;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import org.jetbrains.annotations.Nullable;

/**
 * Central registry for MIB's 9 independent Tiered Industrial Machine Casings (LV..ST)
 * and their native MI {@link MachineCasing} registrations ({@code modern_industrialization_beyond:casing_<tier>}).
 *
 * Completely decouples MIB's primary multiblock outer surface (Machine Casing) from both
 * MI/MIB Machine Hulls and Load-Bearing Machine Frames while preserving 100% hatch casing
 * inheritance and 47-state CTM without tier convergence.
 */
public final class MIBIndustrialCasings {
    private static final Map<TechTier, DeferredBlock<IndustrialCasingBlock>> BLOCKS = new EnumMap<>(TechTier.class);
    private static final Map<TechTier, MachineCasing> CASINGS = new EnumMap<>(TechTier.class);
    private static boolean initialized = false;

    static {
        for (TechTier tier : TechTier.values()) {
            String blockPath = blockPathFor(tier);
            DeferredBlock<IndustrialCasingBlock> block = MIBRegistries.BLOCKS.registerBlock(
                    blockPath,
                    props -> new IndustrialCasingBlock(tier, props),
                    BlockBehaviour.Properties.of()
                            .mapColor(mapColorFor(tier))
                            .strength(5.0f + tier.tierNumber() * 0.65f, resistanceFor(tier))
                            .sound(SoundType.METAL)
                            .requiresCorrectToolForDrops());
            MIBRegistries.ITEMS.registerSimpleBlockItem(blockPath, block);
            BLOCKS.put(tier, block);
        }
    }

    private MIBIndustrialCasings() {}

    public static String blockPathFor(TechTier tier) {
        return tier.idName() + "_industrial_casing";
    }

    public static ResourceLocation blockIdFor(TechTier tier) {
        return MIB.id(blockPathFor(tier));
    }

    public static ResourceLocation casingKeyFor(TechTier tier) {
        return MIB.id("casing_" + tier.idName());
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        for (TechTier tier : TechTier.values()) {
            ResourceLocation key = casingKeyFor(tier);
            MachineCasing existing = MachineCasings.registeredCasings.get(key);
            MachineCasing casing = existing != null
                    ? existing
                    : MachineCasings.createBlockImitation(key, () -> BLOCKS.get(tier).get());
            CASINGS.put(tier, casing);
        }
    }

    public static DeferredBlock<IndustrialCasingBlock> blockOf(TechTier tier) {
        return BLOCKS.get(tier);
    }

    public static Collection<DeferredBlock<IndustrialCasingBlock>> allBlocks() {
        return Collections.unmodifiableCollection(BLOCKS.values());
    }

    public static MachineCasing casingOf(TechTier tier) {
        MachineCasing casing = CASINGS.get(tier);
        if (casing == null) {
            init();
            casing = CASINGS.get(tier);
        }
        return casing;
    }

    @Nullable
    public static TechTier tierOfBlock(@Nullable Block block) {
        if (block instanceof IndustrialCasingBlock icb) {
            return icb.getTier();
        }
        return null;
    }

    private static MapColor mapColorFor(TechTier tier) {
        return switch (tier) {
            case LV -> MapColor.METAL;
            case MV -> MapColor.COLOR_LIGHT_GRAY;
            case HV -> MapColor.COLOR_GRAY;
            case EV -> MapColor.TERRACOTTA_WHITE;
            case IV -> MapColor.COLOR_BLUE;
            case LUV -> MapColor.COLOR_CYAN;
            case ZPM -> MapColor.COLOR_MAGENTA;
            case QT -> MapColor.COLOR_PURPLE;
            case ST -> MapColor.COLOR_BLACK;
        };
    }

    private static float resistanceFor(TechTier tier) {
        return switch (tier) {
            case LV -> 10.0f;
            case MV -> 12.0f;
            case HV -> 16.0f;
            case EV -> 20.0f;
            case IV -> 28.0f;
            case LUV -> 40.0f;
            case ZPM -> 64.0f;
            case QT -> 1200.0f;
            case ST -> 6000.0f;
        };
    }
}
