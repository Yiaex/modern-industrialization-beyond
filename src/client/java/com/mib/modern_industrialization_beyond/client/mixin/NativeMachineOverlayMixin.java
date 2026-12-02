package com.mib.modern_industrialization_beyond.client.mixin;

import aztech.modern_industrialization.client.machines.MachineBlockEntityRenderer;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mib.modern_industrialization_beyond.client.visual.ConnectedFrameBakedModel;
import net.minecraft.client.resources.model.BakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Preserve MI's own animated overlay renderer without bypassing MIB's chunk model. */
@Mixin(value = MachineBlockEntityRenderer.class, remap = false)
abstract class NativeMachineOverlayMixin {
    @ModifyExpressionValue(
            method = "getMachineModel",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockModelShaper;getBlockModel(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/client/resources/model/BakedModel;"),
            require = 0)
    private BakedModel mib$unwrapConnectedFrameForNativeOverlay(BakedModel model) {
        return model instanceof ConnectedFrameBakedModel frame ? frame.originalModel() : model;
    }
}
