package com.mib.modern_industrialization_beyond.processing;

import aztech.modern_industrialization.machines.components.CrafterComponent;
import aztech.modern_industrialization.machines.recipe.MIRecipeJson;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import java.util.function.Predicate;

/** A temporary inventory request. The machine always remembers the original recipe for the next tick. */
public final class NativeOverclockBatch extends MIRecipeJson<NativeOverclockBatch> {
    private static final ClassValue<Boolean> DEFAULT_ON_CRAFT = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("onCraft").getDeclaringClass() == CrafterComponent.Behavior.class;
            } catch (NoSuchMethodException ignored) {
                return false;
            }
        }
    };

    private NativeOverclockBatch(MachineRecipe source, int copies) {
        super((MachineRecipeType) source.getType(), source.eu, source.duration);
        for (var input : source.itemInputs) {
            int amount = input.probability() == 0 ? input.amount() : Math.multiplyExact(input.amount(), copies);
            recipe.itemInputs.add(new MachineRecipe.ItemInput(input.ingredient(), amount, input.probability()));
        }
        for (var input : source.fluidInputs) {
            long amount = input.probability() == 0 ? input.amount() : Math.multiplyExact(input.amount(), copies);
            recipe.fluidInputs.add(new MachineRecipe.FluidInput(input.fluid(), amount, input.probability()));
        }
        for (var out : source.itemOutputs) {
            recipe.itemOutputs.add(new MachineRecipe.ItemOutput(out.variant(), Math.multiplyExact(out.amount(), copies), 1));
        }
        for (var out : source.fluidOutputs) {
            recipe.fluidOutputs.add(new MachineRecipe.FluidOutput(out.fluid(), Math.multiplyExact(out.amount(), copies), 1));
        }
    }

    public static MachineRecipe request(MachineRecipe source, int copies) {
        return copies == 1 ? source : new NativeOverclockBatch(source, copies).recipe;
    }

    /** Keep chance rolls, custom callbacks and machine-specific conditions on MI's one-copy path. */
    public static int fittingCopies(MachineRecipe recipe, CrafterComponent.Behavior behavior, long affordable,
            Predicate<MachineRecipe> canStart) {
        if (affordable < 8 || !recipe.conditions.isEmpty() || behavior.oneFluidInputPerStack()
                || !DEFAULT_ON_CRAFT.get(behavior.getClass())) return 1;
        long limit = Math.min(affordable, Integer.MAX_VALUE);
        for (var in : recipe.itemInputs) {
            if (in.probability() == 0) continue;
            if (in.probability() != 1) return 1;
            limit = Math.min(limit, Integer.MAX_VALUE / in.amount());
        }
        for (var in : recipe.fluidInputs) {
            if (in.probability() == 0) continue;
            if (in.probability() != 1) return 1;
            limit = Math.min(limit, Long.MAX_VALUE / in.amount());
        }
        for (var out : recipe.itemOutputs) {
            if (out.probability() != 1) return 1;
            limit = Math.min(limit, Integer.MAX_VALUE / out.amount());
        }
        for (var out : recipe.fluidOutputs) {
            if (out.probability() != 1) return 1;
            limit = Math.min(limit, Long.MAX_VALUE / out.amount());
        }
        int lo = 1;
        int hi = (int) limit;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (canStart.test(request(recipe, mid))) lo = mid;
            else hi = mid - 1;
        }
        return lo;
    }
}
