package com.mib.modern_industrialization_beyond.mixin;

import aztech.modern_industrialization.machines.components.CrafterComponent;
import aztech.modern_industrialization.machines.components.UpgradeComponent;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.condition.MachineProcessCondition;
import aztech.modern_industrialization.util.Simulation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.mib.modern_industrialization_beyond.processing.NativeOverclockBatch;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CrafterComponent.class, remap = false)
abstract class CrafterOverclockMixin {
    @Shadow @Final private CrafterComponent.Behavior behavior;
    @Shadow @Final private MachineProcessCondition.Context conditionContext;
    @Shadow private RecipeHolder<MachineRecipe> activeRecipe;
    @Shadow private long usedEnergy;
    @Shadow private long recipeEnergy;
    @Shadow private long recipeMaxEu;
    @Shadow protected abstract boolean takeItemInputs(MachineRecipe recipe, boolean simulate);
    @Shadow protected abstract boolean takeFluidInputs(MachineRecipe recipe, boolean simulate);
    @Shadow protected abstract boolean putItemOutputs(MachineRecipe recipe, boolean simulate, boolean lock);
    @Shadow protected abstract boolean putFluidOutputs(MachineRecipe recipe, boolean simulate, boolean lock);
    @Shadow protected abstract void clearLocks();

    // MI has finished and paid for the first operation. Its normal warm-up and overlap selection run once per tick.
    @Inject(method = "tickRecipe", at = @At(value = "INVOKE",
            target = "Laztech/modern_industrialization/machines/components/CrafterComponent$Behavior;onCraft()V", shift = At.Shift.AFTER))
    private void mib$spendOverclock(CallbackInfoReturnable<Boolean> callback, @Local(ordinal = 0) long paidThisTick) {
        if (recipeEnergy <= 0 || recipeMaxEu < recipeEnergy) return;
        var upgrades = conditionContext.getBlockEntity().components.getNullable(UpgradeComponent.class);
        if (upgrades == null || upgrades.getAddMaxEUPerTick() <= 0) return;

        MachineRecipe recipe = activeRecipe.value();
        long spare = behavior.getMaxRecipeEu() - paidThisTick;
        while (spare > 0 && behavior.isEnabled() && !behavior.banRecipe(recipe)) {
            long available = behavior.consumeEu(spare, Simulation.SIMULATE);
            if (available <= 0 || !mib$canStart(recipe)) break;
            int copies = NativeOverclockBatch.fittingCopies(recipe, behavior, available / recipeEnergy, this::mib$canStart);
            long paid = behavior.consumeEu(Math.min(available, recipeEnergy * copies), Simulation.ACT);
            if (paid <= 0) break;
            spare -= paid;
            int finished = (int) (paid / recipeEnergy);
            if (finished > 0) {
                MachineRecipe full = NativeOverclockBatch.request(recipe, finished);
                mib$reserve(full);
                putItemOutputs(full, false, false);
                putFluidOutputs(full, false, false);
                clearLocks();
                behavior.onCraft(); // Bulk mode is available only when this is MI's empty default callback.
            }
            long partial = paid % recipeEnergy;
            if (partial > 0) {
                mib$reserve(recipe);
                usedEnergy = partial;
                break;
            }
        }
    }

    @Unique
    private boolean mib$canStart(MachineRecipe recipe) {
        return takeItemInputs(recipe, true) && takeFluidInputs(recipe, true) && putItemOutputs(recipe, true, false)
                && putFluidOutputs(recipe, true, false) && recipe.conditionsMatch(conditionContext);
    }

    // MI 2.5.14 defers clearing output locks until the next tick. Keep the locks of a prepaid operation.
    @WrapWithCondition(method = "resetFinishedState()V", at = @At(value = "INVOKE",
            target = "Laztech/modern_industrialization/machines/components/CrafterComponent;clearLocks()V"), require = 0)
    private boolean mib$keepPrepaidLocks(CrafterComponent crafter) {
        return usedEnergy == 0;
    }

    @ModifyExpressionValue(method = "getProgress", at = @At(value = "FIELD",
            target = "Laztech/modern_industrialization/machines/components/CrafterComponent;finishedRecipe:Z"), require = 0)
    private boolean mib$showPrepaidProgress(boolean finished) {
        return finished && usedEnergy == 0;
    }

    @Unique
    private void mib$reserve(MachineRecipe recipe) {
        takeItemInputs(recipe, false);
        takeFluidInputs(recipe, false);
        putItemOutputs(recipe, true, true);
        putFluidOutputs(recipe, true, true);
    }

    // MI 2.5.13 writes longs but reads these three fields as ints. Preserve partially paid industrial recipes on reload.
    @Inject(method = "readNbt", at = @At("RETURN"))
    private void mib$restorePaidWork(CompoundTag tag, HolderLookup.Provider registries, boolean upgrading, CallbackInfo ci) {
        if (!tag.contains("activeRecipe") || conditionContext.getBlockEntity().components.getNullable(UpgradeComponent.class) == null) return;
        usedEnergy = tag.getLong("usedEnergy");
        recipeEnergy = tag.getLong("recipeEnergy");
        recipeMaxEu = tag.getLong("recipeMaxEu");
    }
}
