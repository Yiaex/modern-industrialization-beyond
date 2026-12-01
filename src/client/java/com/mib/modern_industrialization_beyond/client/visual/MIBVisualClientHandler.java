package com.mib.modern_industrialization_beyond.client.visual;

import aztech.modern_industrialization.client.machines.models.MachineBakedModel;
import aztech.modern_industrialization.client.machines.models.UseBlockModelBakedModel;
import aztech.modern_industrialization.machines.MachineBlock;
import aztech.modern_industrialization.machines.models.MachineCasing;
import aztech.modern_industrialization.machines.models.MachineCasings;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.config.MIBClientConfig;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.visual.MIBIndustrialCasings;
import com.mib.modern_industrialization_beyond.visual.MIBVisualFrames;
import com.mib.modern_industrialization_beyond.visual.MIBVisualRegistry;
import com.mib.modern_industrialization_beyond.visual.MultiblockOwnershipTracker;
import com.mib.modern_industrialization_beyond.visual.SurfaceMaterialProfile;
import com.mib.modern_industrialization_beyond.visual.TransitionGroup;
import com.mib.modern_industrialization_beyond.visual.VisualClientBridge;
import com.mib.modern_industrialization_beyond.visual.VisualFrameProfile;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Registers MIB's client-side CTM + Transition BakedModel wrappers for ALL explicitly registered
 * MIB structural blocks AND verified MI 2.5.13 native multiblock structural blocks, plus standalone
 * MachineCasing models, resource/world-unload cache cleanup, and neighbor remesh hooks.
 */
public final class MIBVisualClientHandler {
    private static final int MAX_REMESH_EXTENT = 32;

    private MIBVisualClientHandler() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(ModelEvent.RegisterAdditional.class, MIBVisualClientHandler::onRegisterAdditional);
        modBus.addListener(ModelEvent.ModifyBakingResult.class, MIBVisualClientHandler::onModifyBakingResult);
        modBus.addListener(ModelEvent.BakingCompleted.class, MIBVisualClientHandler::onBakingCompleted);
        modBus.addListener(ModConfigEvent.Loading.class, event -> {
            if (event.getConfig().getSpec() == MIBClientConfig.SPEC) {
                ConnectedFrameBakedModel.clearCache();
            }
        });
        modBus.addListener(ModConfigEvent.Reloading.class, event -> {
            if (event.getConfig().getSpec() == MIBClientConfig.SPEC) {
                ConnectedFrameBakedModel.clearCache();
                Minecraft mc = Minecraft.getInstance();
                if (mc != null && mc.level != null) {
                    mc.execute(() -> mc.levelRenderer.allChanged());
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> {
            ConnectedFrameBakedModel.clearCache();
            MultiblockOwnershipTracker.clearAllClient();
            com.mib.modern_industrialization_beyond.client.structure.Multiblock3DRenderer.clearPreviewCache();
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, MIBVisualClientHandler::onClientTick);
        VisualClientBridge.setRegionRemeshHook(MIBVisualClientHandler::remeshRegionOnClient);
    }

    private static int clientOwnershipTickCounter = 0;

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        clientOwnershipTickCounter++;
        // Every 4 ticks: check ONLY already-discovered multiblock controllers (0..20 BEs) for shapeValid flips
        if ((clientOwnershipTickCounter & 3) == 0) {
            MultiblockOwnershipTracker.tickTrackedControllers(mc.level);
        }
        // Every 20 ticks: inspect ONLY chunk BlockEntity maps in 3x3 chunks around player for newly placed MI native controllers
        if (clientOwnershipTickCounter >= 20) {
            clientOwnershipTickCounter = 0;
            MultiblockOwnershipTracker.discoverClientControllersNear(mc.level, mc.player.blockPosition());
        }
    }

    private static void onRegisterAdditional(ModelEvent.RegisterAdditional event) {
        for (TechTier tier : TechTier.values()) {
            MachineCasing casing = MIBIndustrialCasings.casingOf(tier);
            if (casing != null) {
                event.register(MachineBakedModel.getCasingModelId(casing));
            }
        }
        for (VisualFrameProfile profile : VisualFrameProfile.values()) {
            MachineCasing casing = MIBVisualFrames.casingOf(profile);
            if (casing != null) {
                event.register(MachineBakedModel.getCasingModelId(casing));
            }
        }
        for (var tier : new aztech.modern_industrialization.api.energy.CableTier[] {
                MIBCableTiers.IV, MIBCableTiers.LUV, MIBCableTiers.ZPM, MIBCableTiers.ST }) {
            if (tier != null && tier.casing != null) {
                event.register(MachineBakedModel.getCasingModelId(tier.casing));
            }
        }
    }

    private static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        int mibWrapped = 0;
        int miWrapped = 0;
        int hatchWrapped = 0;

        for (ResourceLocation blockId : MIBVisualRegistry.allRegisteredBlockIds()) {
            SurfaceMaterialProfile surface = MIBVisualRegistry.profileOfBlockId(blockId);
            if (surface == null) {
                continue;
            }
            Block block = BuiltInRegistries.BLOCK.get(blockId);
            if (block == null || block == Blocks.AIR) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                ModelResourceLocation mrl = BlockModelShaper.stateToModelLocation(state);
                BakedModel original = models.get(mrl);
                if (original != null && !(original instanceof ConnectedFrameBakedModel)) {
                    models.put(mrl, new ConnectedFrameBakedModel(original, surface));
                    if ("modern_industrialization".equals(blockId.getNamespace())) {
                        miWrapped++;
                    } else {
                        mibWrapped++;
                    }
                }
            }
        }

        // MachineBakedModel fetches casing models by standalone ID, not by blockstate.
        // Wrap the casing geometry independently so the controller's original overlays stay intact.
        for (MachineCasing casing : MachineCasings.registeredCasings.values()) {
            var surface = MIBVisualRegistry.profileOfCasing(casing);
            if (surface == null || surface.renderStrategy() == SurfaceMaterialProfile.RenderStrategy.NATIVE_SPRITE_TRANSITION_ONLY) {
                continue;
            }
            var id = MachineBakedModel.getCasingModelId(casing);
            var original = models.get(id);
            if (original != null && !(original instanceof ConnectedFrameBakedModel)
                    && !(original instanceof UseBlockModelBakedModel)) {
                models.put(id, new ConnectedFrameBakedModel(original, surface));
            }
        }

        // Wrap MI native & MIB multiblock hatches ONLY (never controllers or single-block machines!)
        // using NATIVE_SPRITE_TRANSITION_ONLY so MachineBakedModel overlays, casing linking, and output
        // arrows stay 100% untouched while emitting crisp HATCH_BEZEL / GLASS / FLANGE seams!
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof MachineBlock mb)) {
                continue;
            }
            boolean isHatch;
            try {
                isHatch = mb.getBlockEntityInstance() instanceof HatchBlockEntity;
            } catch (Throwable ignored) {
                isHatch = false;
            }
            if (!isHatch) {
                continue;
            }
            ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(block);
            if (blockId == null) {
                continue;
            }
            SurfaceMaterialProfile hatchSurface = new SurfaceMaterialProfile(
                    "hatch_" + blockId.getNamespace() + "_" + blockId.getPath(),
                    SurfaceMaterialProfile.RenderStrategy.NATIVE_SPRITE_TRANSITION_ONLY,
                    null,
                    null,
                    TransitionGroup.HATCH_PORT,
                    TransitionGroup.HATCH_PORT.priority(),
                    false);
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                ModelResourceLocation mrl = BlockModelShaper.stateToModelLocation(state);
                BakedModel original = models.get(mrl);
                if (original != null && !(original instanceof ConnectedFrameBakedModel)) {
                    models.put(mrl, new ConnectedFrameBakedModel(original, hatchSurface));
                    hatchWrapped++;
                }
            }
        }
        MIB.LOGGER.info("Wrapped {} MIB + {} verified MI native structural states + {} hatch states with 47-state CTM & Transition overlays.",
                mibWrapped, miWrapped, hatchWrapped);
    }

    private static void onBakingCompleted(ModelEvent.BakingCompleted event) {
        ConnectedFrameBakedModel.clearCache();
    }

    private static void remeshRegionOnClient(Level level, BlockPos minPos, BlockPos maxPos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level != level) {
            return;
        }
        Runnable task = () -> {
            if (mc.level != level) {
                return;
            }
            int minX = Math.min(minPos.getX(), maxPos.getX());
            int minY = Math.min(minPos.getY(), maxPos.getY());
            int minZ = Math.min(minPos.getZ(), maxPos.getZ());
            int maxX = Math.min(minX + MAX_REMESH_EXTENT, Math.max(minPos.getX(), maxPos.getX()));
            int maxY = Math.min(minY + MAX_REMESH_EXTENT, Math.max(minPos.getY(), maxPos.getY()));
            int maxZ = Math.min(minZ + MAX_REMESH_EXTENT, Math.max(minPos.getZ(), maxPos.getZ()));

            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    for (int x = minX; x <= maxX; x++) {
                        cursor.set(x, y, z);
                        BlockEntity be = level.getBlockEntity(cursor);
                        if (be != null) {
                            be.requestModelDataUpdate();
                        }
                    }
                }
            }
            mc.levelRenderer.setBlocksDirty(minX, minY, minZ, maxX, maxY, maxZ);
        };
        if (mc.isSameThread()) {
            task.run();
        } else {
            mc.execute(task);
        }
    }
}
