package com.mib.modern_industrialization_beyond.core;

import com.mib.modern_industrialization_beyond.engineering.IndustrialBlueprintItem;
import com.mib.modern_industrialization_beyond.engineering.IndustrialEngineeringTerminalItem;
import com.mib.modern_industrialization_beyond.memory.ProcessMemoryChipItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

public final class MIBItems {
    public static final DeferredItem<ProcessMemoryChipItem> PROCESS_MEMORY_CHIP =
            MIBRegistries.ITEMS.registerItem("process_memory_chip", ProcessMemoryChipItem::new, new Item.Properties());

    public static final DeferredItem<IndustrialEngineeringTerminalItem> INDUSTRIAL_ENGINEERING_TERMINAL =
            MIBRegistries.ITEMS.registerItem("industrial_engineering_terminal",
                    IndustrialEngineeringTerminalItem::new, new Item.Properties());

    public static final DeferredItem<IndustrialBlueprintItem> INDUSTRIAL_BLUEPRINT =
            MIBRegistries.ITEMS.registerItem("industrial_blueprint",
                    IndustrialBlueprintItem::new, new Item.Properties());

    private MIBItems() {}

    public static void init() {
        // Trigger static registration
    }
}
