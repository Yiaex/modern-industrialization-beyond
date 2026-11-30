package com.mib.modern_industrialization_beyond.integration.ae2;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import com.mib.modern_industrialization_beyond.network.MIBPackets;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Isolated AE2 integration bootstrapper. Only class-loaded when AE2 is installed
 * and MIBStartupConfig.enableAe2Compat is true.
 */
public final class MIBAE2Bootstrap {
    private MIBAE2Bootstrap() {}

    public static void init(IEventBus modBus) {
        MIBAE2Hatches.init(modBus);
        MIBPackets.registerExtra(MIBAE2Packets::register);
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(TerminalAE2Bridge::register));
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey().equals(MIBRegistries.MAIN_TAB.getKey())) {
                event.accept(MIBAE2Hatches.MV_ME_PATTERN_HATCH.block().get());
                event.accept(MIBAE2Hatches.EV_ME_PATTERN_HATCH.block().get());
                event.accept(MIBAE2Hatches.IV_ME_PATTERN_HATCH.block().get());
                event.accept(MIBAE2Hatches.ZPM_ME_PATTERN_HATCH.block().get());
            }
        });
        modBus.addListener(RegisterGameTestsEvent.class, event -> event.register(MIBAE2GameTests.class));
        MIB.LOGGER.info("Detected Applied Energistics 2; registered 4 tiered ME Industrial Pattern Hatches, interactive Menu/Packets, Terminal AE2 Bridge, and AE2 GameTests.");
    }
}
