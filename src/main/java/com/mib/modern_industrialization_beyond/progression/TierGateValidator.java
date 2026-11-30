package com.mib.modern_industrialization_beyond.progression;

import aztech.modern_industrialization.machines.blockentities.ReplicatorMachineBlockEntity;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.recipe.condition.MinTierProcessCondition;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/**
 * Central progression gate validator preventing tier skipping via recipes,
 * energy thresholds, upgrade cards, or replicator blacklists (#21).
 */
public final class TierGateValidator {
    private TierGateValidator() {}

    public static boolean canMachineRunRecipe(TechTier machineTier, long structureMaxRecipeEu, MachineRecipe recipe) {
        if (recipe.eu > structureMaxRecipeEu) {
            return false;
        }
        long tierCapEu = MIBCableTiers.getEffectiveEu(machineTier);
        if (recipe.eu > tierCapEu) {
            return false;
        }
        for (var condition : recipe.conditions) {
            if (condition instanceof MinTierProcessCondition minTierCondition
                    && !machineTier.isAtLeast(minTierCondition.minTier())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks whether an item is allowed in vanilla or MIB matter replicators.
     * Enforces MI's {@code modern_industrialization:replicator_blacklist} item tag.
     */
    public static boolean canReplicateItem(ItemStack stack) {
        return !stack.isEmpty() && !stack.is(ReplicatorMachineBlockEntity.BLACKLISTED);
    }

    /**
     * Checks whether a fluid is allowed in vanilla or MIB matter replicators.
     * Enforces MI's {@code modern_industrialization:replicator_blacklist} fluid tag.
     */
    @SuppressWarnings("deprecation")
    public static boolean canReplicateFluid(Fluid fluid) {
        return fluid != null && !fluid.is(ReplicatorMachineBlockEntity.BLACKLISTED_FLUIDS);
    }
}
