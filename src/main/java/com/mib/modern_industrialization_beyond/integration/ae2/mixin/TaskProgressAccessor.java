package com.mib.modern_industrialization_beyond.integration.ae2.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = {
        "appeng.crafting.execution.ExecutingCraftingJob$TaskProgress",
        "net.pedroksl.advanced_ae.common.logic.ExecutingCraftingJob$TaskProgress"
}, remap = false)
public interface TaskProgressAccessor {
    @Accessor(value = "value", remap = false) long mib$getRemaining();
    @Accessor(value = "value", remap = false) void mib$setRemaining(long remaining);
}
