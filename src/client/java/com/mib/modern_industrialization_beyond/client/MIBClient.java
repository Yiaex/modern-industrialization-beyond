package com.mib.modern_industrialization_beyond.client;

import aztech.modern_industrialization.client.machines.GuiComponentsClient;
import aztech.modern_industrialization.client.machines.MachineBlockEntityRenderer;
import aztech.modern_industrialization.client.pipes.MIPipesClient;
import aztech.modern_industrialization.client.pipes.api.PipeRenderer;
import aztech.modern_industrialization.pipes.api.PipeNetworkType;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.client.guideme.MIBGuideMEClientVerifier;
import com.mib.modern_industrialization_beyond.client.screen.BeyondMachineScreen;
import com.mib.modern_industrialization_beyond.client.screen.EngineeringTerminalScreen;
import com.mib.modern_industrialization_beyond.client.screen.SmallMineralTelemetryGuiClient;
import com.mib.modern_industrialization_beyond.client.structure.HologramProjectionManager;
import com.mib.modern_industrialization_beyond.client.structure.WorldHologramRenderer;
import com.mib.modern_industrialization_beyond.client.visual.MIBVisualClientHandler;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import com.mib.modern_industrialization_beyond.energy.MIBEnergyHatches;
import com.mib.modern_industrialization_beyond.energy.MIBSpacetimePower;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.network.ClientEngineeringHooks;
import com.mib.modern_industrialization_beyond.smallmachine.MIBSmallMachines;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMachineType;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMineralTelemetryGuiComponent;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = MIB.ID, dist = Dist.CLIENT)
public final class MIBClient {
    private static final ResourceLocation FLUID_STILL = MIB.id("block/fluid_still");
    private static final ResourceLocation FLUID_FLOW = MIB.id("block/fluid_flow");

    public MIBClient(IEventBus modBus) {
        modBus.addListener(RegisterMenuScreensEvent.class, this::registerMenuScreens);
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, this::registerBlockEntityRenderers);
        modBus.addListener(RegisterClientExtensionsEvent.class, this::registerClientExtensions);
        modBus.addListener(FMLClientSetupEvent.class, this::registerSpacetimeCableRenderer);
        MIBVisualClientHandler.init(modBus);
        GuiComponentsClient.register(SmallMineralTelemetryGuiComponent.TYPE, SmallMineralTelemetryGuiClient::new);
        GuiComponentsClient.register(com.mib.modern_industrialization_beyond.machine.ControllerPanel.TYPE,
                com.mib.modern_industrialization_beyond.client.screen.ControllerPanelClient::new);
        NeoForge.EVENT_BUS.addListener(WorldHologramRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(this::registerClientCommands);

        ClientEngineeringHooks.registerOpenTerminalHandler(snapshot -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof EngineeringTerminalScreen existing) {
                existing.applyLiveSnapshot(snapshot);
            } else {
                mc.setScreen(new EngineeringTerminalScreen(snapshot));
            }
        });
        ClientEngineeringHooks.registerHologramSyncHandler((enabled, id, variant, pos, facing, tier) -> {
            if (enabled) {
                HologramProjectionManager.project(id, variant, pos, facing, tier);
            } else {
                HologramProjectionManager.clear();
            }
        });
        ClientEngineeringHooks.registerOpenVeinMapHandler(snapshot -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof com.mib.modern_industrialization_beyond.client.screen.VeinMapScreen existing) {
                existing.updateSnapshot(snapshot);
            } else {
                mc.setScreen(new com.mib.modern_industrialization_beyond.client.screen.VeinMapScreen(snapshot));
            }
        });

        if (net.neoforged.fml.ModList.get().isLoaded("ae2")
                && com.mib.modern_industrialization_beyond.config.MIBStartupConfig.INSTANCE.enableAe2Compat.getAsBoolean()) {
            try {
                Class<?> cls = Class.forName("com.mib.modern_industrialization_beyond.client.ae2.MIBAE2ClientBootstrap");
                cls.getMethod("init", IEventBus.class).invoke(null, modBus);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException("Failed to initialize optional AE2 client integration for MIB", e);
            }
        }

        MIB.LOGGER.info("Modern Industrialization: Beyond client setup initialized (Display 2.0 + World Hologram ready).");
    }

    private void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(MIBRegistries.BEYOND_MACHINE_MENU.get(), BeyondMachineScreen::new);
    }

    private void registerSpacetimeCableRenderer(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            var stockCable = PipeNetworkType.getTypes().get(
                    ResourceLocation.fromNamespaceAndPath("modern_industrialization", "superconductor_cable"));
            var renderer = stockCable == null ? null : PipeRenderer.get(stockCable);
            if (renderer == null) {
                throw new IllegalStateException("MI's superconductor cable renderer is unavailable for the spacetime cable");
            }
            // MI scans cable types before addons can register late types. Use the same baked
            // factory (including endpoint geometry); the ST network still supplies its own tint.
            PipeRenderer.register(MIBSpacetimePower.CABLE.get().type, renderer);
            MIPipesClient.RENDERERS.add(renderer);
        });
    }

    private void registerBlockEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (SmallMachineType type : SmallMachineType.values()) {
            event.registerBlockEntityRenderer(
                    MIBSmallMachines.blockEntityTypeOf(type),
                    MachineBlockEntityRenderer::new);
        }
        for (var bet : MIBMachines.allBlockEntityTypes()) {
            event.registerBlockEntityRenderer(bet.get(), MachineBlockEntityRenderer::new);
        }
        for (var hatch : MIBEnergyHatches.all()) {
            event.registerBlockEntityRenderer(hatch.bet().get(), MachineBlockEntityRenderer::new);
        }
    }

    private void registerClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mib_audit_guideme").executes(ctx -> {
            MIBGuideMEClientVerifier.ClientAuditResult res = MIBGuideMEClientVerifier.auditLiveGuide();
            if (res.errors().isEmpty()) {
                ctx.getSource().sendSuccess(() -> Component.translatable(
                        "command." + MIB.ID + ".guideme_audit.pass",
                        res.totalPages(), res.mibPages()).withStyle(ChatFormatting.GREEN), false);
            } else {
                ctx.getSource().sendFailure(Component.translatable(
                        "command." + MIB.ID + ".guideme_audit.fail",
                        res.errors().size(), res.totalPages()));
                for (int i = 0; i < Math.min(10, res.errors().size()); i++) {
                    String err = res.errors().get(i);
                    ctx.getSource().sendFailure(Component.literal(" - " + err));
                }
            }
            return res.errors().isEmpty() ? 1 : 0;
        }));
    }

    private void registerClientExtensions(RegisterClientExtensionsEvent event) {
        for (MIBFluids.RegisteredFluid fluid : MIBFluids.all()) {
            int tint = fluid.argbColor();
            event.registerFluidType(new IClientFluidTypeExtensions() {
                @Override
                public ResourceLocation getStillTexture() {
                    return FLUID_STILL;
                }

                @Override
                public ResourceLocation getFlowingTexture() {
                    return FLUID_FLOW;
                }

                @Override
                public int getTintColor() {
                    return tint;
                }
            }, fluid.type().get());
        }
    }
}
