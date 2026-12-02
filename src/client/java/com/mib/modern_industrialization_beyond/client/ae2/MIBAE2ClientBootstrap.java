package com.mib.modern_industrialization_beyond.client.ae2;

import aztech.modern_industrialization.client.machines.MachineBlockEntityRenderer;
import com.mib.modern_industrialization_beyond.integration.ae2.MIBAE2Hatches;
import com.mib.modern_industrialization_beyond.integration.ae2.MEPatternHatchMenu;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * Isolated AE2 client bootstrapper. Only class-loaded when AE2 is installed.
 */
public final class MIBAE2ClientBootstrap {
    private MIBAE2ClientBootstrap() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterMenuScreensEvent.class, event ->
                event.<MEPatternHatchMenu, AbstractContainerScreen<MEPatternHatchMenu>>register(
                        MIBAE2Hatches.ME_PATTERN_HATCH_MENU.get(), (menu, inventory, title) ->
                        menu.isManagement() ? new MEPatternHatchScreen(menu, inventory, title)
                                : new PatternProviderHatchScreen(menu, inventory, title)));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, event -> {
            for (MIBAE2Hatches.RegisteredPatternHatch hatch : MIBAE2Hatches.all()) {
                event.registerBlockEntityRenderer(hatch.bet().get(), MachineBlockEntityRenderer::new);
            }
        });
    }
}
