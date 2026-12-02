package com.mib.modern_industrialization_beyond.client.mixin;

// Adapted from Yiaex/multiblock-viewer v0.2.9 (MIT); see META-INF/LICENSE-Multiblock-Viewer.txt.
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.FlowingFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(FlowingFluid.class)
public interface PreviewFlowingFluidAccessor {
    @Invoker("getDropOff")
    int mib$getDropOff(LevelReader level);
}
