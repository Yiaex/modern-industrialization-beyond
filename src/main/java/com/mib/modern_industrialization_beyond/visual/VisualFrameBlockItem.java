package com.mib.modern_industrialization_beyond.visual;

import net.minecraft.world.item.BlockItem;

/**
 * BlockItem for MIB's replaceable Visual Frame blocks. Can be placed in-world as a connected
 * industrial casing block OR right-clicked directly onto MIB small machines / large multiblock
 * controllers to swap their visual frame in-place without destroying the BlockEntity.
 */
public final class VisualFrameBlockItem extends BlockItem {
    private final VisualFrameProfile profile;

    public VisualFrameBlockItem(VisualFrameBlock block, VisualFrameProfile profile, Properties properties) {
        super(block, properties);
        this.profile = profile;
    }

    public VisualFrameProfile getProfile() {
        return profile;
    }
}
