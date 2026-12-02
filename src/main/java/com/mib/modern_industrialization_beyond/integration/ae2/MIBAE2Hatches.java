package com.mib.modern_industrialization_beyond.integration.ae2;

import appeng.api.AECapabilities;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import aztech.modern_industrialization.machines.BEP;
import aztech.modern_industrialization.machines.MachineBlock;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Registers the 4 tiered ME Industrial Pattern Hatches strictly inside the isolated AE2 package:
 * - MV: 18 pattern slots / 32 queued operations buffer
 * - EV: 36 pattern slots / 128 queued operations buffer
 * - IV: 54 pattern slots / 256 queued operations buffer
 * - ZPM: 72 pattern slots / 1024 queued operations buffer
 */
public final class MIBAE2Hatches {
    public record RegisteredPatternHatch(
            DeferredBlock<MachineBlock> block,
            DeferredItem<BlockItem> item,
            DeferredHolder<BlockEntityType<?>, BlockEntityType<MEPatternHatchBlockEntity>> bet) {}

    private static final List<RegisteredPatternHatch> ALL = new ArrayList<>();

    public static RegisteredPatternHatch MV_ME_PATTERN_HATCH;
    public static RegisteredPatternHatch EV_ME_PATTERN_HATCH;
    public static RegisteredPatternHatch IV_ME_PATTERN_HATCH;
    public static RegisteredPatternHatch ZPM_ME_PATTERN_HATCH;
    public static DeferredHolder<MenuType<?>, MenuType<MEPatternHatchMenu>> ME_PATTERN_HATCH_MENU;

    private static boolean initialized = false;
    private static final boolean ECO_BATCH_AVAILABLE = hasEcoBatchApi();

    private static boolean hasEcoBatchApi() {
        if (!ModList.get().isLoaded("neoecoae")) return false;
        try {
            Class.forName("cn.dancingsnow.neoecoae.api.me.provider.ECOParallelCraftingProvider", false,
                    MIBAE2Hatches.class.getClassLoader()).getMethod("eco$pushPatternBatch",
                    IPatternDetails.class, KeyCounter[].class, long.class, UUID.class);
            return true;
        } catch (ReflectiveOperationException unavailable) {
            return false;
        }
    }

    private MIBAE2Hatches() {}

    // The common factory must be verifiable even on installations without the ECO interface.
    private static final class EcoFactory {
        static MEPatternHatchBlockEntity create(BEP bep, ResourceLocation id, TechTier tier, int slots, int capacity) {
            return new EcoPatternHatchBlockEntity(bep, id, tier, slots, capacity);
        }
    }

    public static synchronized void init(IEventBus modBus) {
        if (initialized) {
            return;
        }
        initialized = true;

        MV_ME_PATTERN_HATCH = register("mv_me_pattern_hatch", TechTier.MV, 18, 32);
        EV_ME_PATTERN_HATCH = register("ev_me_pattern_hatch", TechTier.EV, 36, 128);
        IV_ME_PATTERN_HATCH = register("iv_me_pattern_hatch", TechTier.IV, 54, 256);
        ZPM_ME_PATTERN_HATCH = register("zpm_me_pattern_hatch", TechTier.ZPM, 72, 1024);
        ME_PATTERN_HATCH_MENU = MIBRegistries.MENUS.register(
                "me_pattern_hatch",
                () -> IMenuTypeExtension.create(MEPatternHatchMenu::new));

        modBus.addListener(RegisterCapabilitiesEvent.class, MIBAE2Hatches::registerCapabilities);
    }

    @SuppressWarnings("unchecked")
    private static RegisteredPatternHatch register(String id, TechTier tier, int patternSlots, int queueCapacity) {
        BlockEntityType<MEPatternHatchBlockEntity>[] betHolder = new BlockEntityType[1];
        BiFunction<BlockPos, BlockState, MEPatternHatchBlockEntity> ctor = (pos, state) -> {
            var bep = new BEP(betHolder[0], pos, state);
            return ECO_BATCH_AVAILABLE ? EcoFactory.create(bep, MIB.id(id), tier, patternSlots, queueCapacity)
                    : new MEPatternHatchBlockEntity(bep, MIB.id(id), tier, patternSlots, queueCapacity);
        };

        DeferredBlock<MachineBlock> block = MIBRegistries.BLOCKS.registerBlock(
                id,
                props -> new MachineBlock(ctor, props),
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_LIGHT_BLUE)
                        .strength(6.0f, 12.0f)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops()
                        .isValidSpawn((state, getter, pos, type) -> false)
                        .isRedstoneConductor((state, getter, pos) -> false));

        DeferredItem<BlockItem> item = MIBRegistries.ITEMS.registerSimpleBlockItem(id, block);
        DeferredHolder<BlockEntityType<?>, BlockEntityType<MEPatternHatchBlockEntity>> bet =
                MIBRegistries.BLOCK_ENTITIES.register(id, () -> {
                    betHolder[0] = BlockEntityType.Builder.of(ctor::apply, block.get()).build(null);
                    return betHolder[0];
                });

        RegisteredPatternHatch registered = new RegisteredPatternHatch(block, item, bet);
        ALL.add(registered);
        return registered;
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (RegisteredPatternHatch hatch : ALL) {
            event.registerBlockEntity(
                    AECapabilities.IN_WORLD_GRID_NODE_HOST,
                    hatch.bet().get(),
                    (be, ctx) -> be);
        }
    }

    public static List<RegisteredPatternHatch> all() {
        return java.util.Collections.unmodifiableList(ALL);
    }
}
