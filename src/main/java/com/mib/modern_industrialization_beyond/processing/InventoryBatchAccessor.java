package com.mib.modern_industrialization_beyond.processing;

import aztech.modern_industrialization.inventory.ConfigurableFluidStack;
import aztech.modern_industrialization.inventory.ConfigurableItemStack;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.fluid.FluidVariant;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import com.mib.modern_industrialization_beyond.core.BinomialSampler;
import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;

/**
 * Overflow-safe batch bridge between Beyond's long-based processing engine and MI's
 * ConfigurableItemStack / ConfigurableFluidStack multiblock hatch inventories.
 */
public final class InventoryBatchAccessor {
    private InventoryBatchAccessor() {}

    public static boolean fluidIngredientMatches(FluidVariant resource, FluidIngredient ingredient) {
        if (resource.isBlank()) {
            return false;
        }
        if (ingredient.isSimple()) {
            for (var stack : ingredient.getStacks()) {
                if (resource.equals(FluidVariant.of(stack.getFluid()))) {
                    return true;
                }
            }
            return false;
        }
        return ingredient.test(resource.toStack(1));
    }

    /**
     * Simulates whether {@code parallel} copies of {@code recipe} can be atomically funded
     * from the provided input hatches (accounting for overlapping ingredients across slots).
     */
    public static boolean simulateConsumeInputs(
            MachineRecipe recipe,
            List<ConfigurableItemStack> itemInputs,
            List<ConfigurableFluidStack> fluidInputs,
            int parallel) {
        if (parallel <= 0) {
            return false;
        }

        if (!recipe.itemInputs.isEmpty()) {
            long[] remainingSlotAmounts = new long[itemInputs.size()];
            for (int i = 0; i < itemInputs.size(); i++) {
                remainingSlotAmounts[i] = itemInputs.get(i).getAmount();
            }

            for (MachineRecipe.ItemInput input : recipe.itemInputs) {
                // Non-consumed catalyst (probability == 0): only require base amount present once
                long needed = input.probability() <= 0.0f
                        ? input.amount()
                        : SafeLongMath.mulClamped(input.amount(), parallel);
                if (needed <= 0L) {
                    continue;
                }
                for (int i = 0; i < itemInputs.size() && needed > 0L; i++) {
                    long avail = remainingSlotAmounts[i];
                    if (avail <= 0L) {
                        continue;
                    }
                    ConfigurableItemStack slot = itemInputs.get(i);
                    if (!slot.getResource().test(input.ingredient())) {
                        continue;
                    }
                    long take = Math.min(avail, needed);
                    if (input.probability() > 0.0f) {
                        remainingSlotAmounts[i] -= take;
                    }
                    needed -= take;
                }
                if (needed > 0L) {
                    return false;
                }
            }
        }

        if (!recipe.fluidInputs.isEmpty()) {
            long[] remainingSlotAmounts = new long[fluidInputs.size()];
            for (int i = 0; i < fluidInputs.size(); i++) {
                remainingSlotAmounts[i] = fluidInputs.get(i).getAmount();
            }

            for (MachineRecipe.FluidInput input : recipe.fluidInputs) {
                long needed = input.probability() <= 0.0f
                        ? input.amount()
                        : SafeLongMath.mulClamped(input.amount(), parallel);
                if (needed <= 0L) {
                    continue;
                }
                for (int i = 0; i < fluidInputs.size() && needed > 0L; i++) {
                    long avail = remainingSlotAmounts[i];
                    if (avail <= 0L) {
                        continue;
                    }
                    ConfigurableFluidStack slot = fluidInputs.get(i);
                    if (!fluidIngredientMatches(slot.getResource(), input.fluid())) {
                        continue;
                    }
                    long take = Math.min(avail, needed);
                    if (input.probability() > 0.0f) {
                        remainingSlotAmounts[i] -= take;
                    }
                    needed -= take;
                }
                if (needed > 0L) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Computes the maximum parallel batch size in [0, maxParallel] affordable from input hatches.
     * Uses fast-path checks for 1 and maxParallel, then O(log N) binary search (<= 9 probes at 512).
     */
    public static int computeMaxAffordableParallel(
            MachineRecipe recipe,
            List<ConfigurableItemStack> itemInputs,
            List<ConfigurableFluidStack> fluidInputs,
            int maxParallel) {
        if (maxParallel <= 0) {
            return 0;
        }
        if (!simulateConsumeInputs(recipe, itemInputs, fluidInputs, 1)) {
            return 0;
        }
        if (maxParallel == 1) {
            return 1;
        }
        if (simulateConsumeInputs(recipe, itemInputs, fluidInputs, maxParallel)) {
            return maxParallel;
        }
        int lo = 1;
        int hi = maxParallel - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (simulateConsumeInputs(recipe, itemInputs, fluidInputs, mid)) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    /**
     * Atomically consumes inputs for {@code parallel} copies of {@code recipe}.
     * Probabilistic inputs use exact discrete binomial sampling via {@link BinomialSampler}.
     */
    public static boolean consumeInputsAtomic(
            MachineRecipe recipe,
            List<ConfigurableItemStack> itemInputs,
            List<ConfigurableFluidStack> fluidInputs,
            int parallel,
            RandomGenerator random) {
        if (!simulateConsumeInputs(recipe, itemInputs, fluidInputs, parallel)) {
            return false;
        }

        for (MachineRecipe.ItemInput input : recipe.itemInputs) {
            if (input.probability() <= 0.0f) {
                continue;
            }
            int copiesToConsume = BinomialSampler.sample(parallel, input.probability(), random);
            long remaining = SafeLongMath.mulClamped(input.amount(), copiesToConsume);
            for (int i = 0; i < itemInputs.size() && remaining > 0L; i++) {
                ConfigurableItemStack slot = itemInputs.get(i);
                long avail = slot.getAmount();
                if (avail <= 0L || !slot.getResource().test(input.ingredient())) {
                    continue;
                }
                long taken = Math.min(avail, remaining);
                slot.decrement(taken);
                remaining -= taken;
            }
        }

        for (MachineRecipe.FluidInput input : recipe.fluidInputs) {
            if (input.probability() <= 0.0f) {
                continue;
            }
            int copiesToConsume = BinomialSampler.sample(parallel, input.probability(), random);
            long remaining = SafeLongMath.mulClamped(input.amount(), copiesToConsume);
            for (int i = 0; i < fluidInputs.size() && remaining > 0L; i++) {
                ConfigurableFluidStack slot = fluidInputs.get(i);
                long avail = slot.getAmount();
                if (avail <= 0L || !fluidIngredientMatches(slot.getResource(), input.fluid())) {
                    continue;
                }
                long taken = Math.min(avail, remaining);
                slot.decrement(taken);
                remaining -= taken;
            }
        }

        return true;
    }

    /**
     * Simulates whether deterministic (probability == 1.0f) outputs of {@code parallel} copies
     * can fit in the provided output hatches right now.
     */
    public static boolean simulateFitDeterministicOutputs(
            MachineRecipe recipe,
            List<ConfigurableItemStack> itemOutputs,
            List<ConfigurableFluidStack> fluidOutputs,
            int parallel) {
        if (parallel <= 0) {
            return false;
        }

        boolean hasDetItems = false;
        for (MachineRecipe.ItemOutput out : recipe.itemOutputs) {
            if (out.probability() >= 1.0f) {
                hasDetItems = true;
                break;
            }
        }
        if (hasDetItems) {
            List<ConfigurableItemStack> simItems = new ArrayList<>(itemOutputs.size());
            for (ConfigurableItemStack stack : itemOutputs) {
                simItems.add(new ConfigurableItemStack(stack));
            }
            for (MachineRecipe.ItemOutput out : recipe.itemOutputs) {
                if (out.probability() < 1.0f) {
                    continue;
                }
                long amount = SafeLongMath.mulClamped(out.amount(), parallel);
                long inserted = insertItemVariant(simItems, out.variant(), amount);
                if (inserted < amount) {
                    return false;
                }
            }
        }

        boolean hasDetFluids = false;
        for (MachineRecipe.FluidOutput out : recipe.fluidOutputs) {
            if (out.probability() >= 1.0f) {
                hasDetFluids = true;
                break;
            }
        }
        if (hasDetFluids) {
            List<ConfigurableFluidStack> simFluids = new ArrayList<>(fluidOutputs.size());
            for (ConfigurableFluidStack stack : fluidOutputs) {
                simFluids.add(new ConfigurableFluidStack(stack));
            }
            for (MachineRecipe.FluidOutput out : recipe.fluidOutputs) {
                if (out.probability() < 1.0f) {
                    continue;
                }
                long amount = SafeLongMath.mulClamped(out.amount(), parallel);
                long inserted = insertFluidVariant(simFluids, FluidVariant.of(out.fluid()), amount);
                if (inserted < amount) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Computes maximum parallel count in [0, candidateMax] whose deterministic outputs fit in output hatches.
     */
    public static int computeMaxFittableParallel(
            MachineRecipe recipe,
            List<ConfigurableItemStack> itemOutputs,
            List<ConfigurableFluidStack> fluidOutputs,
            int candidateMax) {
        if (candidateMax <= 0) {
            return 0;
        }
        if (simulateFitDeterministicOutputs(recipe, itemOutputs, fluidOutputs, candidateMax)) {
            return candidateMax;
        }
        if (candidateMax == 1 || !simulateFitDeterministicOutputs(recipe, itemOutputs, fluidOutputs, 1)) {
            return 0;
        }
        int lo = 1;
        int hi = candidateMax - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (simulateFitDeterministicOutputs(recipe, itemOutputs, fluidOutputs, mid)) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    /**
     * Inserts up to {@code amount} of {@code variant} into MI configurable item output stacks.
     * Pass 0 prefers matching non-empty or locked slots; pass 1 populates empty unlocked slots.
     *
     * @return exact count inserted (0 <= inserted <= amount)
     */
    public static long insertItemVariant(List<ConfigurableItemStack> itemOutputs, ItemVariant variant, long amount) {
        if (variant == null || variant.isBlank() || amount <= 0L || itemOutputs.isEmpty()) {
            return 0L;
        }
        long remaining = amount;
        for (int pass = 0; pass < 2 && remaining > 0L; pass++) {
            for (ConfigurableItemStack slot : itemOutputs) {
                if (remaining <= 0L) {
                    break;
                }
                if (!slot.isResourceAllowedByLock(variant)) {
                    continue;
                }
                ItemVariant key = slot.getResource();
                if (!key.isBlank() && !key.equals(variant)) {
                    continue;
                }
                if (key.isBlank() && pass == 0 && !slot.isPlayerLocked() && !slot.isMachineLocked()) {
                    continue;
                }
                long cap = slot.getRemainingCapacityFor(variant);
                if (cap <= 0L) {
                    continue;
                }
                long ins = Math.min(remaining, cap);
                if (key.isBlank()) {
                    slot.setKey(variant);
                    slot.setAmount(ins);
                } else {
                    slot.increment(ins);
                }
                remaining -= ins;
            }
        }
        return amount - remaining;
    }

    /**
     * Inserts up to {@code amount} mB of {@code variant} into MI configurable fluid output stacks.
     *
     * @return exact mB inserted (0 <= inserted <= amount)
     */
    public static long insertFluidVariant(List<ConfigurableFluidStack> fluidOutputs, FluidVariant variant, long amount) {
        if (variant == null || variant.isBlank() || amount <= 0L || fluidOutputs.isEmpty()) {
            return 0L;
        }
        long remaining = amount;
        for (int pass = 0; pass < 2 && remaining > 0L; pass++) {
            for (ConfigurableFluidStack slot : fluidOutputs) {
                if (remaining <= 0L) {
                    break;
                }
                if (!slot.isResourceAllowedByLock(variant)) {
                    continue;
                }
                FluidVariant key = slot.getResource();
                if (!key.isBlank() && !key.equals(variant)) {
                    continue;
                }
                if (key.isBlank() && pass == 0 && !slot.isPlayerLocked() && !slot.isMachineLocked()) {
                    continue;
                }
                long space = slot.getRemainingSpace();
                if (space <= 0L) {
                    continue;
                }
                long ins = Math.min(remaining, space);
                if (key.isBlank()) {
                    slot.setKey(variant);
                    slot.setAmount(ins);
                } else {
                    slot.increment(ins);
                }
                remaining -= ins;
            }
        }
        return amount - remaining;
    }

    /**
     * Atomically consumes {@code exactAmount} mB of {@code targetFluid} from input hatches.
     * Returns false without modifying any slot if insufficient fluid is available.
     */
    public static boolean consumeExactFluid(List<ConfigurableFluidStack> fluidInputs, Fluid targetFluid, long exactAmount) {
        if (exactAmount <= 0L) {
            return true;
        }
        FluidVariant target = FluidVariant.of(targetFluid);
        long available = 0L;
        for (ConfigurableFluidStack slot : fluidInputs) {
            if (slot.getResource().equals(target)) {
                available = SafeLongMath.addClamped(available, slot.getAmount());
                if (available >= exactAmount) {
                    break;
                }
            }
        }
        if (available < exactAmount) {
            return false;
        }

        long remaining = exactAmount;
        for (ConfigurableFluidStack slot : fluidInputs) {
            if (remaining <= 0L) {
                break;
            }
            if (!slot.getResource().equals(target) || slot.getAmount() <= 0L) {
                continue;
            }
            long take = Math.min(slot.getAmount(), remaining);
            slot.decrement(take);
            remaining -= take;
        }
        return true;
    }
}
