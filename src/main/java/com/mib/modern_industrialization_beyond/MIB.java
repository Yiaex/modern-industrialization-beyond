package com.mib.modern_industrialization_beyond;

import aztech.modern_industrialization.MIItem;
import com.mib.modern_industrialization_beyond.config.MIBClientConfig;
import com.mib.modern_industrialization_beyond.config.MIBServerConfig;
import com.mib.modern_industrialization_beyond.config.MIBStartupConfig;
import com.mib.modern_industrialization_beyond.config.MIBWorldgenConfig;
import com.mib.modern_industrialization_beyond.core.MIBBlocks;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import com.mib.modern_industrialization_beyond.core.MIBItems;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.energy.MIBEnergyHatches;
import com.mib.modern_industrialization_beyond.energy.MIBSpacetimePower;
import com.mib.modern_industrialization_beyond.engineering.ConstructionTaskManager;
import com.mib.modern_industrialization_beyond.gametest.MIBGameTests;
import com.mib.modern_industrialization_beyond.gametest.MIBOverhaulPhase3GameTests;
import com.mib.modern_industrialization_beyond.gametest.MIBOverhaulPhase4GameTests;
import com.mib.modern_industrialization_beyond.gametest.MIBOverhaulPhase5GameTests;
import com.mib.modern_industrialization_beyond.gametest.MIBOverhaulPhase678GameTests;
import com.mib.modern_industrialization_beyond.gametest.MIBOverhaulSupplementGameTests;
import com.mib.modern_industrialization_beyond.gametest.MIBPhase5GameTests;
import com.mib.modern_industrialization_beyond.gametest.MIBPhase6GameTests;
import com.mib.modern_industrialization_beyond.gametest.MIBPhase7StressGameTests;
import com.mib.modern_industrialization_beyond.gametest.MIBSmallMachineGameTests;
import com.mib.modern_industrialization_beyond.gametest.MIBVisualFrameGameTests;
import com.mib.modern_industrialization_beyond.integration.viewer.MIBViewerIntegration;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.material.MIBMaterials;
import com.mib.modern_industrialization_beyond.material.MIBOres;
import com.mib.modern_industrialization_beyond.mining.MIBMiningAndProspecting;
import com.mib.modern_industrialization_beyond.multiblock.IndustrialArchBlocks;
import com.mib.modern_industrialization_beyond.multiblock.MIBHatchTypes;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.network.MIBPackets;
import com.mib.modern_industrialization_beyond.recipe.MIBProcessConditions;
import com.mib.modern_industrialization_beyond.recipe.MIBRecipeTypes;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import com.mib.modern_industrialization_beyond.smallmachine.MIBSmallMachines;
import com.mib.modern_industrialization_beyond.visual.MIBIndustrialCasings;
import com.mib.modern_industrialization_beyond.visual.MIBVisualFrames;
import com.mib.modern_industrialization_beyond.visual.MIBVisualRegistry;
import com.mib.modern_industrialization_beyond.worldgen.MIBWorldgen;
import com.mib.modern_industrialization_beyond.worldgen.retrogen.VeinRetrogenCommand;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(MIB.ID)
public final class MIB {
    public static final String ID = "modern_industrialization_beyond";
    public static final Logger LOGGER = LoggerFactory.getLogger("Modern Industrialization: Beyond");

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    public MIB(ModContainer modContainer, IEventBus modBus) {
        modContainer.registerConfig(ModConfig.Type.STARTUP, MIBStartupConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.COMMON, MIBWorldgenConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.SERVER, MIBServerConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, MIBClientConfig.SPEC);

        MIBRegistries.init(modBus);
        MIBWorldgen.init(modBus);
        MIBDataComponents.init();
        modBus.addListener(ModifyDefaultComponentsEvent.class, event -> event.modify(MIItem.QUANTUM_UPGRADE.asItem(),
                components -> components.set(DataComponents.MAX_STACK_SIZE, 64)));
        MIBBlocks.init();
        MIBItems.init();
        MIBMaterials.init();
        MIBOres.init();
        MIBFluids.init();
        MIBMiningAndProspecting.init(modBus);
        MIBCableTiers.init();
        MIBIndustrialCasings.init();
        MIBVisualFrames.init();
        MIBEnergyHatches.init(modBus);
        MIBSpacetimePower.init(modBus);
        MIBHatchTypes.init();
        IndustrialArchBlocks.init();
        ModuleBlocks.init();
        MIBVisualRegistry.init();
        MIBRecipeTypes.init();
        MIBProcessConditions.init();
        MIBMachines.init();
        MIBSmallMachines.init(modBus);

        NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent.class, event -> RecipeLookupCache.invalidateAll());
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.RegisterCommandsEvent.class,
                event -> {
                    VeinRetrogenCommand.register(event.getDispatcher());
                    com.mib.modern_industrialization_beyond.integration.PatternQueueRefundCommand.register(event.getDispatcher());
                });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.LevelTickEvent.Post.class, event -> {
            if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                ConstructionTaskManager.get(serverLevel).tickLevel(serverLevel);
                if ((serverLevel.getGameTime() % 10L) == 0L) {
                    com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipTracker.tickTrackedControllers(serverLevel);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipTracker::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipTracker::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipTracker::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipTracker::onBlockPlaced);
        NeoForge.EVENT_BUS.addListener(com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipTracker::onBlockBroken);
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(MIBViewerIntegration::init));
        modBus.addListener(RegisterPayloadHandlersEvent.class, MIBPackets::register);
        modBus.addListener(RegisterGameTestsEvent.class, event -> {
            event.register(MIBGameTests.class);
            event.register(MIBPhase5GameTests.class);
            event.register(MIBPhase6GameTests.class);
            event.register(MIBPhase7StressGameTests.class);
            event.register(MIBOverhaulPhase3GameTests.class);
            event.register(MIBOverhaulPhase4GameTests.class);
            event.register(MIBOverhaulPhase5GameTests.class);
            event.register(MIBOverhaulPhase678GameTests.class);
            event.register(MIBOverhaulSupplementGameTests.class);
            event.register(MIBSmallMachineGameTests.class);
            event.register(MIBVisualFrameGameTests.class);
        });

        if (ModList.get().isLoaded("ae2") && MIBStartupConfig.INSTANCE.enableAe2Compat.getAsBoolean()) {
            try {
                Class<?> bootstrap = Class.forName("com.mib.modern_industrialization_beyond.integration.ae2.MIBAE2Bootstrap");
                bootstrap.getMethod("init", IEventBus.class).invoke(null, modBus);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException("Failed to initialize optional AE2 integration for MIB", e);
            }
        } else {
            LOGGER.info("AE2 integration skipped (ae2Loaded={})", ModList.get().isLoaded("ae2"));
        }

        LOGGER.info("Modern Industrialization: Beyond initialized (9-tier progression, 24 modular multiblocks, 1..32 logical threads ready).");
    }
}
