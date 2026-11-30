package com.mib.modern_industrialization_beyond.visual;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * Lightweight immutable identity representing one live formed multiblock instance
 * (either MIB or MI Native). Used by {@link MultiblockOwnershipIndex} and
 * {@link VisualRelationResolver} to enforce strict visual boundary isolation between
 * adjacent independent multiblocks without adding BlockEntities to casing blocks.
 */
public record StructureOwnerId(
        BlockPos controllerPos,
        ResourceLocation machineId,
        boolean miNative) {

    public StructureOwnerId {
        controllerPos = controllerPos.immutable();
    }
}
