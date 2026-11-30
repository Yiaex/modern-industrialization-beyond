package com.mib.modern_industrialization_beyond.multiblock;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIBlockKeys;
import aztech.modern_industrialization.machines.multiblocks.SimpleMember;
import com.mib.modern_industrialization_beyond.core.MIBBlocks;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.visual.IndustrialCasingBlock;
import com.mib.modern_industrialization_beyond.visual.MIBIndustrialCasings;
import com.mib.modern_industrialization_beyond.visual.MIBVisualFrames;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import org.jetbrains.annotations.Nullable;

/**
 * Registers modular upgrade blocks (Parallel Cores LV..ST, Multicore Processors IV..ST,
 * and specialized functional modules: Coils, Coolers, Cleanroom Filters, Dimensional Anchors)
 * and resolves the unified 9-tier casing block mapping across vanilla MI and MIB hulls.
 */
public final class ModuleBlocks {
    private static final Map<TechTier, DeferredBlock<ParallelCoreBlock>> PARALLEL_CORES = new EnumMap<>(TechTier.class);
    private static final Map<TechTier, DeferredBlock<MulticoreProcessorBlock>> MULTICORE_PROCESSORS = new EnumMap<>(TechTier.class);
    private static final Map<TechTier, ResourceLocation> CASING_IDS = new EnumMap<>(TechTier.class);
    private static final Map<TechTier, ResourceLocation> LEGACY_HULL_IDS = new EnumMap<>(TechTier.class);
    private static final List<DeferredBlock<SpecialModuleBlock>> SPECIAL_MODULES = new ArrayList<>();

    public static final ResourceLocation VANILLA_CUPRONICKEL_COIL = MI.id("cupronickel_coil");
    public static final ResourceLocation VANILLA_KANTHAL_COIL = MI.id("kanthal_coil");

    public static final DeferredBlock<SpecialModuleBlock> NICHROME_COIL;
    public static final DeferredBlock<SpecialModuleBlock> SUPERALLOY_COIL;
    public static final DeferredBlock<SpecialModuleBlock> PLASMA_COIL;
    public static final DeferredBlock<SpecialModuleBlock> SUPERCONDUCTING_COOLING_MODULE;
    public static final DeferredBlock<SpecialModuleBlock> CRYOGENIC_FLUX_COOLING_MODULE;
    public static final DeferredBlock<SpecialModuleBlock> CLEANROOM_FILTER_MODULE;
    public static final DeferredBlock<SpecialModuleBlock> DIMENSIONAL_ANCHOR_MODULE;

    static {
        // Primary multiblock outer surface: MIB's 9 dedicated Tiered Industrial Machine Casings (LV..ST)
        for (TechTier tier : TechTier.values()) {
            CASING_IDS.put(tier, MIBIndustrialCasings.blockIdFor(tier));
        }

        // Legacy MI/MIB Machine Hulls retained strictly for lossless existing-save compatibility
        LEGACY_HULL_IDS.put(TechTier.LV, MIBlockKeys.BASIC_MACHINE_HULL.location());
        LEGACY_HULL_IDS.put(TechTier.MV, MIBlockKeys.ADVANCED_MACHINE_HULL.location());
        LEGACY_HULL_IDS.put(TechTier.HV, MIBlockKeys.TURBO_MACHINE_HULL.location());
        LEGACY_HULL_IDS.put(TechTier.EV, MIBlockKeys.HIGHLY_ADVANCED_MACHINE_HULL.location());
        LEGACY_HULL_IDS.put(TechTier.IV, MIBBlocks.IV_MACHINE_HULL.getId());
        LEGACY_HULL_IDS.put(TechTier.LUV, MIBBlocks.LUV_MACHINE_HULL.getId());
        LEGACY_HULL_IDS.put(TechTier.ZPM, MIBBlocks.ZPM_MACHINE_HULL.getId());
        LEGACY_HULL_IDS.put(TechTier.QT, MIBlockKeys.QUANTUM_MACHINE_HULL.location());
        LEGACY_HULL_IDS.put(TechTier.ST, MIBBlocks.ST_MACHINE_HULL.getId());

        for (TechTier tier : TechTier.values()) {
            String coreName = tier.idName() + "_parallel_core";
            DeferredBlock<ParallelCoreBlock> coreBlock = MIBRegistries.BLOCKS.registerBlock(
                    coreName,
                    props -> new ParallelCoreBlock(tier, props),
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(5.0f + tier.tierNumber() * 0.5f, 10.0f + tier.tierNumber() * 2.0f)
                            .sound(SoundType.METAL)
                            .requiresCorrectToolForDrops());
            MIBRegistries.ITEMS.registerSimpleBlockItem(coreName, coreBlock);
            PARALLEL_CORES.put(tier, coreBlock);

            if (tier.isMultithreadingAllowed()) {
                String procName = tier.idName() + "_multicore_processor";
                DeferredBlock<MulticoreProcessorBlock> procBlock = MIBRegistries.BLOCKS.registerBlock(
                        procName,
                        props -> new MulticoreProcessorBlock(tier, props),
                        BlockBehaviour.Properties.of()
                                .mapColor(MapColor.DIAMOND)
                                .strength(6.0f + tier.tierNumber() * 0.5f, 12.0f + tier.tierNumber() * 3.0f)
                                .sound(SoundType.METAL)
                                .requiresCorrectToolForDrops());
                MIBRegistries.ITEMS.registerSimpleBlockItem(procName, procBlock);
                MULTICORE_PROCESSORS.put(tier, procBlock);
            }
        }

        NICHROME_COIL = registerSpecial("nichrome_coil", SpecialModuleType.HEATING_COIL, TechTier.EV, 3600, MapColor.COLOR_ORANGE);
        SUPERALLOY_COIL = registerSpecial("superalloy_coil", SpecialModuleType.HEATING_COIL, TechTier.IV, 5400, MapColor.COLOR_RED);
        PLASMA_COIL = registerSpecial("plasma_coil", SpecialModuleType.HEATING_COIL, TechTier.ZPM, 9000, MapColor.COLOR_MAGENTA);
        SUPERCONDUCTING_COOLING_MODULE = registerSpecial(
                "superconducting_cooling_module", SpecialModuleType.COOLING_MODULE, TechTier.HV, 1, MapColor.ICE);
        CRYOGENIC_FLUX_COOLING_MODULE = registerSpecial(
                "cryogenic_flux_cooling_module", SpecialModuleType.COOLING_MODULE, TechTier.ZPM, 2, MapColor.COLOR_CYAN);
        CLEANROOM_FILTER_MODULE = registerSpecial(
                "cleanroom_filter_module", SpecialModuleType.CLEANROOM_FILTER, TechTier.IV, 1, MapColor.SNOW);
        DIMENSIONAL_ANCHOR_MODULE = registerSpecial(
                "dimensional_anchor_module", SpecialModuleType.DIMENSIONAL_ANCHOR, TechTier.ST, 1, MapColor.COLOR_PURPLE);
    }

    private static DeferredBlock<SpecialModuleBlock> registerSpecial(
            String name,
            SpecialModuleType type,
            TechTier tier,
            int levelValue,
            MapColor color) {
        DeferredBlock<SpecialModuleBlock> block = MIBRegistries.BLOCKS.registerBlock(
                name,
                props -> new SpecialModuleBlock(type, tier, levelValue, props),
                BlockBehaviour.Properties.of()
                        .mapColor(color)
                        .strength(6.0f + tier.tierNumber() * 0.5f, 12.0f + tier.tierNumber() * 2.0f)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops());
        MIBRegistries.ITEMS.registerSimpleBlockItem(name, block);
        SPECIAL_MODULES.add(block);
        return block;
    }

    private ModuleBlocks() {}

    public static void init() {
        // Trigger static registration
    }

    public static DeferredBlock<ParallelCoreBlock> getParallelCore(TechTier tier) {
        return PARALLEL_CORES.get(tier);
    }

    @Nullable
    public static DeferredBlock<MulticoreProcessorBlock> getMulticoreProcessor(TechTier tier) {
        return MULTICORE_PROCESSORS.get(tier);
    }

    public static Map<TechTier, DeferredBlock<ParallelCoreBlock>> allParallelCores() {
        return PARALLEL_CORES;
    }

    public static Map<TechTier, DeferredBlock<MulticoreProcessorBlock>> allMulticoreProcessors() {
        return MULTICORE_PROCESSORS;
    }

    public static List<DeferredBlock<SpecialModuleBlock>> allSpecialModules() {
        return Collections.unmodifiableList(SPECIAL_MODULES);
    }

    public static ResourceLocation getCasingBlockId(TechTier tier) {
        return CASING_IDS.get(tier);
    }

    public static Block getCasingBlock(TechTier tier) {
        return BuiltInRegistries.BLOCK.get(CASING_IDS.get(tier));
    }

    public static ResourceLocation getLegacyHullBlockId(TechTier tier) {
        return LEGACY_HULL_IDS.get(tier);
    }

    public static Block getLegacyHullBlock(TechTier tier) {
        return BuiltInRegistries.BLOCK.get(LEGACY_HULL_IDS.get(tier));
    }

    public static boolean isDedicatedIndustrialCasing(@Nullable Block block) {
        return block instanceof IndustrialCasingBlock;
    }

    public static boolean isLegacyHull(@Nullable Block block) {
        if (block == null) {
            return false;
        }
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
        return LEGACY_HULL_IDS.containsValue(key);
    }

    @Nullable
    public static TechTier tierOfCasing(Block block) {
        TechTier industrialCasingTier = MIBIndustrialCasings.tierOfBlock(block);
        if (industrialCasingTier != null) {
            return industrialCasingTier;
        }
        TechTier visualFrameTier = MIBVisualFrames.structuralTierOfFrameBlock(block);
        if (visualFrameTier != null) {
            return visualFrameTier;
        }
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
        for (Map.Entry<TechTier, ResourceLocation> entry : CASING_IDS.entrySet()) {
            if (entry.getValue().equals(key)) {
                return entry.getKey();
            }
        }
        for (Map.Entry<TechTier, ResourceLocation> entry : LEGACY_HULL_IDS.entrySet()) {
            if (entry.getValue().equals(key)) {
                return entry.getKey();
            }
        }
        return null;
    }

    /**
     * Resolves the rating level of a special functional module block (returns 0 if incompatible).
     * Recognizes both MIB SpecialModuleBlocks and vanilla MI cupronickel/kanthal coils.
     */
    public static int specialModuleLevelOf(SpecialModuleType expectedType, Block block) {
        if (block instanceof SpecialModuleBlock smb && smb.getModuleType() == expectedType) {
            return smb.getLevelValue();
        }
        if (expectedType == SpecialModuleType.HEATING_COIL) {
            ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
            if (VANILLA_CUPRONICKEL_COIL.equals(key)) {
                return 1800;
            }
            if (VANILLA_KANTHAL_COIL.equals(key)) {
                return 2700;
            }
        }
        return 0;
    }

    public static Block getDefaultSpecialModulePreviewBlock(SpecialModuleType type) {
        return switch (type) {
            case HEATING_COIL -> {
                Block kanthal = BuiltInRegistries.BLOCK.get(VANILLA_KANTHAL_COIL);
                yield kanthal != null ? kanthal : NICHROME_COIL.get();
            }
            case COOLING_MODULE -> SUPERCONDUCTING_COOLING_MODULE.get();
            case CLEANROOM_FILTER -> CLEANROOM_FILTER_MODULE.get();
            case DIMENSIONAL_ANCHOR -> DIMENSIONAL_ANCHOR_MODULE.get();
        };
    }

    public static SimpleMember tieredCasingMember(TechTier minTier) {
        return new SimpleMember() {
            @Override
            public boolean matchesState(BlockState state, @Nullable BlockEntity blockEntity) {
                TechTier tier = tierOfCasing(state.getBlock());
                return tier != null && tier.isAtLeast(minTier);
            }

            @Override
            public BlockState getPreviewState() {
                return getCasingBlock(minTier).defaultBlockState();
            }
        };
    }

    public static SimpleMember parallelCoreMember(TechTier previewTier) {
        return new SimpleMember() {
            @Override
            public boolean matchesState(BlockState state, @Nullable BlockEntity blockEntity) {
                return state.getBlock() instanceof ParallelCoreBlock;
            }

            @Override
            public BlockState getPreviewState() {
                return getParallelCore(previewTier).get().defaultBlockState();
            }
        };
    }

    public static SimpleMember processorOrCasingMember(TechTier minTier) {
        return new SimpleMember() {
            @Override
            public boolean matchesState(BlockState state, @Nullable BlockEntity blockEntity) {
                if (state.getBlock() instanceof MulticoreProcessorBlock) {
                    return true;
                }
                TechTier tier = tierOfCasing(state.getBlock());
                return tier != null && tier.isAtLeast(minTier);
            }

            @Override
            public BlockState getPreviewState() {
                return getCasingBlock(minTier).defaultBlockState();
            }
        };
    }

    public static SimpleMember specialModuleMember(SpecialModuleType type, int minLevel) {
        return new SimpleMember() {
            @Override
            public boolean matchesState(BlockState state, @Nullable BlockEntity blockEntity) {
                return specialModuleLevelOf(type, state.getBlock()) >= minLevel;
            }

            @Override
            public BlockState getPreviewState() {
                return getDefaultSpecialModulePreviewBlock(type).defaultBlockState();
            }
        };
    }
}
