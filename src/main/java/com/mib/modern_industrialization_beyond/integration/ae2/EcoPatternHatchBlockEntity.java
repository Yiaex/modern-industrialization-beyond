package com.mib.modern_industrialization_beyond.integration.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import aztech.modern_industrialization.machines.BEP;
import cn.dancingsnow.neoecoae.api.me.provider.ECOParallelCraftingProvider;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

/** Neo ECO supplies the complete batch of real inputs and handles its own CPU accounting. */
final class EcoPatternHatchBlockEntity extends MEPatternHatchBlockEntity implements ECOParallelCraftingProvider {
    EcoPatternHatchBlockEntity(BEP bep, ResourceLocation id, TechTier tier, int slots, int capacity) {
        super(bep, id, tier, slots, capacity);
    }

    @Override
    public int eco$getAvailableParallelSlots() {
        return availableBulkOperations();
    }

    @Override
    public boolean eco$pushPatternBatch(IPatternDetails details, KeyCounter[] inputs, long copies, UUID jobId) {
        return copies > 0 && copies <= Integer.MAX_VALUE && pushPatterns(details, inputs, (int) copies);
    }
}
