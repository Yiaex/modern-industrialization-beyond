package com.mib.modern_industrialization_beyond.machine;

import aztech.modern_industrialization.MIFluids;
import aztech.modern_industrialization.inventory.ConfigurableFluidStack;
import com.mib.modern_industrialization_beyond.config.MIBServerConfig;
import com.mib.modern_industrialization_beyond.memory.RecipeMemoryDatabase;
import com.mib.modern_industrialization_beyond.processing.InventoryBatchAccessor;
import com.mib.modern_industrialization_beyond.processing.ProcessingBatch;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;

/**
 * Lubricant integration for MIB large machines preserving vanilla MI's 25 mB = +1 efficiencyTick rule:
 * 1. Automatic consumption from fluid input hatches strictly while a thread is actively consuming EU
 *    and below its current efficiency ceiling (never consumed while idle, starved, or blocked).
 * 2. Direct right-click injection with lubricant buckets/tanks matching MI LubricantHelper.
 */
public final class LubricantConsumerComponent {
    public static final int DEFAULT_MB_PER_EFFICIENCY_TICK = 25;
    public static final int DEFAULT_INTERVAL_TICKS = 20;

    private static boolean isAutoLubricantGloballyEnabled() {
        return !MIBServerConfig.SPEC.isLoaded() || MIBServerConfig.INSTANCE.enableAutoLubricant.getAsBoolean();
    }

    private static int getConfiguredIntervalTicks() {
        return MIBServerConfig.SPEC.isLoaded()
                ? MIBServerConfig.INSTANCE.lubricantTickInterval.getAsInt()
                : DEFAULT_INTERVAL_TICKS;
    }

    private static int getConfiguredMbPerTick() {
        return MIBServerConfig.SPEC.isLoaded()
                ? MIBServerConfig.INSTANCE.lubricantMbPerEfficiencyTick.getAsInt()
                : DEFAULT_MB_PER_EFFICIENCY_TICK;
    }

    private int activeTickAccumulator = 0;

    public int getActiveTickAccumulator() {
        return activeTickAccumulator;
    }

    public void setActiveTickAccumulator(int activeTickAccumulator) {
        this.activeTickAccumulator = Math.max(0, activeTickAccumulator);
    }

    /**
     * Called strictly on ticks where {@code batch} actively consumed > 0 EU.
     * Accumulates across consecutive short batches so fast recipes still benefit from lubricant.
     *
     * @return true if lubricant was consumed and efficiency was boosted
     */
    public boolean tickActiveBatch(
            ProcessingBatch batch,
            int currentEffectiveEfficiency,
            int maxEfficiencyTicks,
            List<ConfigurableFluidStack> fluidInputs,
            RecipeMemoryDatabase memoryDb,
            MachineUserConfig userConfig,
            long gameTime) {
        if (!isAutoLubricantGloballyEnabled() || !userConfig.isAutoLubricant()) {
            return false;
        }
        if (currentEffectiveEfficiency >= maxEfficiencyTicks || fluidInputs.isEmpty()) {
            return false;
        }

        int interval = Math.max(1, getConfiguredIntervalTicks());
        int acc = activeTickAccumulator + 1;
        if (acc < interval) {
            activeTickAccumulator = acc;
            return false;
        }

        int mbPerTick = Math.max(1, getConfiguredMbPerTick());
        if (!InventoryBatchAccessor.consumeExactFluid(fluidInputs, MIFluids.LUBRICANT.asFluid(), mbPerTick)) {
            activeTickAccumulator = interval;
            return false;
        }

        activeTickAccumulator = 0;
        int added = memoryDb.applyLubricantBoost(
                batch.getRecipeId(),
                batch.getRecipeFingerprint(),
                1,
                maxEfficiencyTicks,
                gameTime);
        return added > 0;
    }

    /**
     * Manual player right-click lubricant boost matching MI's LubricantHelper.onUse semantics.
     */
    public ItemInteractionResult onManualUse(
            Player player,
            InteractionHand hand,
            ResourceLocation activeRecipeId,
            long activeRecipeFingerprint,
            int currentEffectiveEfficiency,
            int maxEfficiencyTicks,
            RecipeMemoryDatabase memoryDb,
            long gameTime) {
        int remaining = maxEfficiencyTicks - currentEffectiveEfficiency;
        if (remaining <= 0) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        int mbPerTick = Math.max(1, getConfiguredMbPerTick());
        long maxAllowedLong = (long) remaining * mbPerTick;
        int maxAllowed = (int) Math.min(Integer.MAX_VALUE, maxAllowedLong);

        FluidTank interactionTank = new FluidTank(
                maxAllowed,
                stack -> stack.getFluid() == MIFluids.LUBRICANT.asFluid());
        var result = FluidUtil.tryEmptyContainerAndStow(
                player.getItemInHand(hand),
                interactionTank,
                new PlayerMainInvWrapper(player.getInventory()),
                maxAllowed,
                player,
                true);

        if (result.isSuccess() && interactionTank.getFluidAmount() >= mbPerTick) {
            int ticksAdded = interactionTank.getFluidAmount() / mbPerTick;
            memoryDb.applyLubricantBoost(activeRecipeId, activeRecipeFingerprint, ticksAdded, maxEfficiencyTicks, gameTime);
            player.setItemInHand(hand, result.getResult());
            return ItemInteractionResult.SUCCESS;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
}
