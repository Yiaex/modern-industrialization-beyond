package com.mib.modern_industrialization_beyond.visual;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIBlockKeys;
import aztech.modern_industrialization.machines.MachineBlockEntity;
import aztech.modern_industrialization.machines.models.MachineCasing;
import aztech.modern_industrialization.machines.models.MachineCasings;
import aztech.modern_industrialization.machines.models.MachineModelClientData;
import com.mib.modern_industrialization_beyond.core.MIBBlocks;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.Nullable;

/**
 * Central registry for MIB's 6 replaceable Visual Frame blocks/items, their native MI
 * {@link MachineCasing} registrations, and unified {@link ConnectionGroup} lookup across
 * MIB Visual Frames, vanilla MI hulls/casings, MIB hulls, small machines, large controllers,
 * and multiblock hatches.
 */
public final class MIBVisualFrames {
    private static final Map<VisualFrameProfile, DeferredBlock<VisualFrameBlock>> BLOCKS =
            new EnumMap<>(VisualFrameProfile.class);
    private static final Map<VisualFrameProfile, DeferredItem<VisualFrameBlockItem>> ITEMS =
            new EnumMap<>(VisualFrameProfile.class);
    private static final Map<VisualFrameProfile, MachineCasing> CASINGS =
            new EnumMap<>(VisualFrameProfile.class);

    private static final Map<ResourceLocation, VisualFrameProfile> BLOCK_ID_TO_PROFILE = new HashMap<>();
    private static final Map<ResourceLocation, VisualFrameProfile> CASING_KEY_TO_PROFILE = new HashMap<>();

    private static boolean initialized = false;

    static {
        for (VisualFrameProfile profile : VisualFrameProfile.values()) {
            DeferredBlock<VisualFrameBlock> block = MIBRegistries.BLOCKS.registerBlock(
                    profile.blockPath(),
                    props -> new VisualFrameBlock(profile, props),
                    BlockBehaviour.Properties.of()
                            .mapColor(profile.mapColor())
                            .strength(profile.destroyTime(), profile.explosionResistance())
                            .sound(SoundType.METAL)
                            .requiresCorrectToolForDrops());
            DeferredItem<VisualFrameBlockItem> item = MIBRegistries.ITEMS.register(
                    profile.blockPath(),
                    () -> new VisualFrameBlockItem(block.get(), profile, new Item.Properties()));
            BLOCKS.put(profile, block);
            ITEMS.put(profile, item);
            BLOCK_ID_TO_PROFILE.put(profile.blockId(), profile);
            CASING_KEY_TO_PROFILE.put(profile.casingKey(), profile);
        }

        // Map existing MI electric hulls & casings to their cohesive VisualFrameProfile / ConnectionGroup
        mapBlockAndCasing(MIBlockKeys.BASIC_MACHINE_HULL.location(), MI.id("lv"), VisualFrameProfile.STANDARD_INDUSTRIAL);
        mapBlockAndCasing(MIBlockKeys.ADVANCED_MACHINE_HULL.location(), MI.id("mv"), VisualFrameProfile.STANDARD_INDUSTRIAL);
        mapBlockAndCasing(MIBlockKeys.TURBO_MACHINE_HULL.location(), MI.id("hv"), VisualFrameProfile.REINFORCED_INDUSTRIAL);
        mapBlockAndCasing(MIBlockKeys.HIGHLY_ADVANCED_MACHINE_HULL.location(), MI.id("ev"), VisualFrameProfile.HITECH_INDUSTRIAL);
        mapBlockAndCasing(MIBlockKeys.QUANTUM_MACHINE_HULL.location(), MI.id("superconductor"), VisualFrameProfile.QUANTUM_INDUSTRIAL);

        // Map MIB's 4 custom tier hulls (IV, LuV, ZPM, ST)
        mapBlockAndCasing(MIBBlocks.IV_MACHINE_HULL.getId(), MI.id("iv"), VisualFrameProfile.HITECH_INDUSTRIAL);
        mapBlockAndCasing(MIBBlocks.LUV_MACHINE_HULL.getId(), MI.id("luv"), VisualFrameProfile.PRECISION_INDUSTRIAL);
        mapBlockAndCasing(MIBBlocks.ZPM_MACHINE_HULL.getId(), MI.id("zpm"), VisualFrameProfile.PRECISION_INDUSTRIAL);
        mapBlockAndCasing(MIBBlocks.ST_MACHINE_HULL.getId(), MI.id("st"), VisualFrameProfile.SPACETIME_INDUSTRIAL);

        // Map MIB's 9 dedicated Tiered Industrial Machine Casings (LV..ST)
        for (TierMaterialProfile tp : TierMaterialProfile.values()) {
            mapBlockAndCasing(tp.industrialCasingBlockId(), tp.industrialCasingKey(), tp.defaultFrameProfile());
        }
    }

    private static void mapBlockAndCasing(ResourceLocation blockId, ResourceLocation casingKey, VisualFrameProfile profile) {
        BLOCK_ID_TO_PROFILE.put(blockId, profile);
        CASING_KEY_TO_PROFILE.put(casingKey, profile);
    }

    private MIBVisualFrames() {}

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        for (VisualFrameProfile profile : VisualFrameProfile.values()) {
            MachineCasing casing = registerOrLookupCasing(profile);
            CASINGS.put(profile, casing);
        }
    }

    private static MachineCasing registerOrLookupCasing(VisualFrameProfile profile) {
        ResourceLocation key = profile.casingKey();
        MachineCasing existing = MachineCasings.registeredCasings.get(key);
        if (existing != null) {
            return existing;
        }
        return MachineCasings.createBlockImitation(key, () -> BLOCKS.get(profile).get());
    }

    public static DeferredBlock<VisualFrameBlock> blockOf(VisualFrameProfile profile) {
        return BLOCKS.get(profile);
    }

    public static DeferredItem<VisualFrameBlockItem> itemOf(VisualFrameProfile profile) {
        return ITEMS.get(profile);
    }

    public static Collection<DeferredBlock<VisualFrameBlock>> allBlocks() {
        return Collections.unmodifiableCollection(BLOCKS.values());
    }

    public static Set<ResourceLocation> allConnectedBlockIds() {
        return Collections.unmodifiableSet(BLOCK_ID_TO_PROFILE.keySet());
    }

    public static MachineCasing casingOf(VisualFrameProfile profile) {
        MachineCasing casing = CASINGS.get(profile);
        if (casing == null) {
            init();
            casing = CASINGS.get(profile);
        }
        return casing;
    }

    @Nullable
    public static VisualFrameProfile profileOfItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.getItem() instanceof VisualFrameBlockItem vfi) {
            return vfi.getProfile();
        }
        return null;
    }

    @Nullable
    public static VisualFrameProfile profileOfBlock(@Nullable Block block) {
        if (block == null) {
            return null;
        }
        if (block instanceof VisualFrameBlock vfb) {
            return vfb.getProfile();
        }
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
        return BLOCK_ID_TO_PROFILE.get(key);
    }

    @Nullable
    public static VisualFrameProfile profileOfBlockId(@Nullable ResourceLocation blockId) {
        return blockId != null ? BLOCK_ID_TO_PROFILE.get(blockId) : null;
    }

    @Nullable
    public static VisualFrameProfile profileOfCasing(@Nullable MachineCasing casing) {
        return casing != null ? CASING_KEY_TO_PROFILE.get(casing.key) : null;
    }

    @Nullable
    public static VisualFrameProfile profileOfCasingKey(@Nullable ResourceLocation casingKey) {
        return casingKey != null ? CASING_KEY_TO_PROFILE.get(casingKey) : null;
    }

    /**
     * Resolves the active {@link ConnectionGroup} for any world position:
     * 1. If the block is a {@link MachineBlockEntity} (small machine, large controller, MIB or MI hatch,
     *    or vanilla MI electric machine), inspects its live {@link MachineModelClientData#casing}.
     * 2. Otherwise checks whether the block itself is a registered Visual Frame or MI/MIB machine hull.
     */
    @Nullable
    public static ConnectionGroup connectionGroupAt(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof MachineBlockEntity mbe) {
            MachineModelClientData data = mbe.getMachineModelData();
            if (data != null && data.casing != null) {
                VisualFrameProfile fromCasing = profileOfCasing(data.casing);
                if (fromCasing != null) {
                    return fromCasing.connectionGroup();
                }
            }
        }
        VisualFrameProfile fromBlock = profileOfBlock(state.getBlock());
        return fromBlock != null ? fromBlock.connectionGroup() : null;
    }

    /**
     * Resolves the structural {@link TechTier} if {@code block} is one of the 6 MIB Visual Frame blocks.
     */
    @Nullable
    public static TechTier structuralTierOfFrameBlock(Block block) {
        if (block instanceof VisualFrameBlock vfb) {
            return vfb.getProfile().structuralTier();
        }
        return null;
    }
}
