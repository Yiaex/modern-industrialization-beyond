package com.mib.modern_industrialization_beyond.integration.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import com.mib.modern_industrialization_beyond.processing.InventoryBatchAccessor;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

/**
 * Resolves native AE2 processing patterns against actual Modern Industrialization recipes.
 *
 * Enforced invariants:
 * - Maps pattern strictly to (actual MI recipeId + structural fingerprint + integer multiplier),
 *   never keying on AE2 pattern item identity, slot index, or custom display name (Acceptance #4 & #10).
 * - Rejects patterns whose promised AE2 outputs include probabilistic MI outputs (probability < 1.0f),
 *   preventing AE2 Crafting CPU permanent stalls while still allowing probabilistic byproducts to return naturally.
 */
public final class PatternRecipeResolver {
    public enum Status {
        VALID,
        INVALID_NOT_PROCESSING,
        NO_MATCHING_RECIPE,
        PROBABILISTIC_OUTPUT_REJECTED,
        TIER_OR_CONDITION_BLOCKED
    }

    public record Resolution(
            Status status,
            @Nullable RecipeHolder<MachineRecipe> recipeHolder,
            long fingerprint,
            int patternMultiplier) {

        public boolean isValid() {
            return status == Status.VALID && recipeHolder != null && patternMultiplier >= 1;
        }

        public @Nullable ResourceLocation recipeId() {
            return recipeHolder != null ? recipeHolder.id() : null;
        }
    }

    private PatternRecipeResolver() {}

    public static Resolution resolve(
            ServerLevel level,
            MachineRecipeType recipeType,
            IPatternDetails patternDetails) {
        return resolve(level, List.of(recipeType), patternDetails);
    }

    public static Resolution resolve(
            ServerLevel level,
            List<MachineRecipeType> recipeTypes,
            IPatternDetails patternDetails) {
        if (patternDetails == null || !patternDetails.supportsPushInputsToExternalInventory()) {
            return new Resolution(Status.INVALID_NOT_PROCESSING, null, 0L, 0);
        }

        List<GenericStack> patternOutputs = patternDetails.getOutputs();
        IPatternDetails.IInput[] patternInputs = patternDetails.getInputs();
        if (patternOutputs.isEmpty() || patternInputs.length == 0) {
            return new Resolution(Status.NO_MATCHING_RECIPE, null, 0L, 0);
        }

        // Aggregate pattern outputs by AEKey
        Map<AEKey, Long> outItemsAndFluids = new LinkedHashMap<>();
        for (GenericStack gs : patternOutputs) {
            if (gs != null && gs.amount() > 0L) {
                outItemsAndFluids.merge(gs.what(), gs.amount(), SafeLongMath::addClamped);
            }
        }

        // Aggregate pattern inputs using primary candidate from each IInput
        Map<ItemVariant, Long> patItems = new LinkedHashMap<>();
        Map<FluidVariant, Long> patFluids = new LinkedHashMap<>();
        for (IPatternDetails.IInput input : patternInputs) {
            GenericStack[] possible = input.getPossibleInputs();
            if (possible.length == 0) {
                return new Resolution(Status.NO_MATCHING_RECIPE, null, 0L, 0);
            }
            GenericStack primary = possible[0];
            long totalAmount = SafeLongMath.mulClamped(primary.amount(), input.getMultiplier());
            if (primary.what() instanceof AEItemKey itemKey) {
                ItemStack stack = itemKey.toStack(1);
                patItems.merge(ItemVariant.of(stack), totalAmount, SafeLongMath::addClamped);
            } else if (primary.what() instanceof AEFluidKey fluidKey) {
                patFluids.merge(FluidVariant.of(fluidKey.toStack(1)), totalAmount, SafeLongMath::addClamped);
            } else {
                return new Resolution(Status.NO_MATCHING_RECIPE, null, 0L, 0);
            }
        }

        Collection<RecipeHolder<MachineRecipe>> candidates = RecipeLookupCache.getAll(level, recipeTypes);
        boolean sawProbabilisticMismatch = false;

        for (RecipeHolder<MachineRecipe> holder : candidates) {
            MachineRecipe recipe = holder.value();
            int multiplier = inferAndVerifyOutputMultiplier(recipe, outItemsAndFluids);
            if (multiplier == -2) {
                sawProbabilisticMismatch = true;
                continue;
            }
            if (multiplier < 1) {
                continue;
            }
            if (verifyPatternInputsMatch(recipe, patItems, patFluids, multiplier)) {
                long fp = RecipeLookupCache.getFingerprint(level, recipeTypes, holder);
                return new Resolution(Status.VALID, holder, fp, multiplier);
            }
        }

        return new Resolution(
                sawProbabilisticMismatch ? Status.PROBABILISTIC_OUTPUT_REJECTED : Status.NO_MATCHING_RECIPE,
                null,
                0L,
                0);
    }

    /**
     * Infers integer multiplier m >= 1 from deterministic (probability == 1.0f) recipe outputs.
     * Returns -2 if the pattern promises an output that only exists as a probabilistic (< 1.0f) output in this recipe.
     * Returns -1 if outputs do not match.
     */
    private static int inferAndVerifyOutputMultiplier(MachineRecipe recipe, Map<AEKey, Long> patternOutputs) {
        Map<AEKey, Long> deterministicOutputs = new LinkedHashMap<>();
        Map<AEKey, Float> probabilisticOutputs = new LinkedHashMap<>();

        for (MachineRecipe.ItemOutput out : recipe.itemOutputs) {
            AEItemKey key = AEItemKey.of(out.variant().toStack(1));
            if (key == null) {
                continue;
            }
            if (out.probability() >= 1.0f) {
                deterministicOutputs.merge(key, (long) out.amount(), SafeLongMath::addClamped);
            } else {
                probabilisticOutputs.put(key, out.probability());
            }
        }
        for (MachineRecipe.FluidOutput out : recipe.fluidOutputs) {
            AEFluidKey key = AEFluidKey.of(out.fluid());
            if (key == null) {
                continue;
            }
            if (out.probability() >= 1.0f) {
                deterministicOutputs.merge(key, out.amount(), SafeLongMath::addClamped);
            } else {
                probabilisticOutputs.put(key, out.probability());
            }
        }

        int inferredMultiplier = -1;
        for (Map.Entry<AEKey, Long> patOut : patternOutputs.entrySet()) {
            AEKey key = patOut.getKey();
            long patAmt = patOut.getValue();
            Long detAmt = deterministicOutputs.get(key);
            if (detAmt == null || detAmt <= 0L) {
                if (probabilisticOutputs.containsKey(key)) {
                    return -2; // Pattern promised a probabilistic output!
                }
                return -1;
            }
            if (patAmt % detAmt != 0L) {
                return -1;
            }
            long multLong = patAmt / detAmt;
            if (multLong <= 0L || multLong > Integer.MAX_VALUE) {
                return -1;
            }
            int mult = (int) multLong;
            if (inferredMultiplier == -1) {
                inferredMultiplier = mult;
            } else if (inferredMultiplier != mult) {
                return -1;
            }
        }

        return inferredMultiplier;
    }

    private static boolean verifyPatternInputsMatch(
            MachineRecipe recipe,
            Map<ItemVariant, Long> patItems,
            Map<FluidVariant, Long> patFluids,
            int multiplier) {
        Map<ItemVariant, Long> remainingItems = new LinkedHashMap<>(patItems);
        for (MachineRecipe.ItemInput in : recipe.itemInputs) {
            if (in.probability() <= 0.0f) {
                // Non-consumed catalyst: optional in AE2 pattern or present once
                continue;
            }
            long needed = SafeLongMath.mulClamped(in.amount(), multiplier);
            for (Map.Entry<ItemVariant, Long> entry : remainingItems.entrySet()) {
                if (needed <= 0L) {
                    break;
                }
                long avail = entry.getValue();
                if (avail <= 0L || !entry.getKey().test(in.ingredient())) {
                    continue;
                }
                long take = Math.min(avail, needed);
                entry.setValue(avail - take);
                needed -= take;
            }
            if (needed > 0L) {
                return false;
            }
        }
        // Reject leftover unmatched item inputs so distinct recipes don't collide
        for (long leftover : remainingItems.values()) {
            if (leftover > 0L) {
                return false;
            }
        }

        Map<FluidVariant, Long> remainingFluids = new LinkedHashMap<>(patFluids);
        for (MachineRecipe.FluidInput in : recipe.fluidInputs) {
            if (in.probability() <= 0.0f) {
                continue;
            }
            long needed = SafeLongMath.mulClamped(in.amount(), multiplier);
            for (Map.Entry<FluidVariant, Long> entry : remainingFluids.entrySet()) {
                if (needed <= 0L) {
                    break;
                }
                long avail = entry.getValue();
                if (avail <= 0L || !InventoryBatchAccessor.fluidIngredientMatches(entry.getKey(), in.fluid())) {
                    continue;
                }
                long take = Math.min(avail, needed);
                entry.setValue(avail - take);
                needed -= take;
            }
            if (needed > 0L) {
                return false;
            }
        }
        for (long leftover : remainingFluids.values()) {
            if (leftover > 0L) {
                return false;
            }
        }

        return true;
    }
}
