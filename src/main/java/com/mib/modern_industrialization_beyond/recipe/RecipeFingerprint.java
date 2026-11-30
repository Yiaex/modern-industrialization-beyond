package com.mib.modern_industrialization_beyond.recipe;

import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Deterministic 64-bit structural fingerprint of a MachineRecipe's semantic contents.
 * Used by RecipeMemoryDatabase to detect datapack / KubeJS modifications so stale
 * efficiency data is never wrongly inherited by an altered recipe.
 */
public final class RecipeFingerprint {
    private RecipeFingerprint() {}

    public static long compute(MachineRecipe recipe) {
        List<String> canonicalTokens = new ArrayList<>();

        ResourceLocation typeId = recipe.getType() instanceof MachineRecipeType mrt
                ? mrt.getId()
                : BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        canonicalTokens.add("type=" + (typeId != null ? typeId : "unknown"));
        canonicalTokens.add("eu=" + recipe.eu);
        canonicalTokens.add("dur=" + recipe.duration);

        List<String> itemInputs = new ArrayList<>();
        for (var in : recipe.itemInputs) {
            List<String> candidates = new ArrayList<>();
            for (ItemStack stack : in.ingredient().getItems()) {
                candidates.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            }
            Collections.sort(candidates);
            itemInputs.add("ii:" + String.join("|", candidates) + "*" + in.amount() + "@" + Float.floatToIntBits(in.probability()));
        }
        Collections.sort(itemInputs);
        canonicalTokens.addAll(itemInputs);

        List<String> fluidInputs = new ArrayList<>();
        for (var in : recipe.fluidInputs) {
            List<String> candidates = new ArrayList<>();
            for (FluidStack stack : in.fluid().getStacks()) {
                candidates.add(BuiltInRegistries.FLUID.getKey(stack.getFluid()).toString());
            }
            Collections.sort(candidates);
            fluidInputs.add("fi:" + String.join("|", candidates) + "*" + in.amount() + "@" + Float.floatToIntBits(in.probability()));
        }
        Collections.sort(fluidInputs);
        canonicalTokens.addAll(fluidInputs);

        List<String> itemOutputs = new ArrayList<>();
        for (var out : recipe.itemOutputs) {
            ResourceLocation itemKey = BuiltInRegistries.ITEM.getKey(out.variant().getItem());
            int patchHash = out.variant().getComponentsPatch().hashCode();
            itemOutputs.add("io:" + itemKey + "#" + patchHash + "*" + out.amount() + "@" + Float.floatToIntBits(out.probability()));
        }
        Collections.sort(itemOutputs);
        canonicalTokens.addAll(itemOutputs);

        List<String> fluidOutputs = new ArrayList<>();
        for (var out : recipe.fluidOutputs) {
            ResourceLocation fluidKey = BuiltInRegistries.FLUID.getKey(out.fluid());
            fluidOutputs.add("fo:" + fluidKey + "*" + out.amount() + "@" + Float.floatToIntBits(out.probability()));
        }
        Collections.sort(fluidOutputs);
        canonicalTokens.addAll(fluidOutputs);

        List<String> conditions = new ArrayList<>();
        for (var cond : recipe.conditions) {
            conditions.add("cond:" + cond.getClass().getName() + "=" + cond);
        }
        Collections.sort(conditions);
        canonicalTokens.addAll(conditions);

        return hashCanonicalTokens(canonicalTokens);
    }

    /**
     * Pure deterministic 64-bit SHA-256 prefix hash over canonical tokens.
     * Directly unit-testable without Minecraft registry bootstrap.
     */
    public static long hashCanonicalTokens(List<String> canonicalTokens) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (String token : canonicalTokens) {
                md.update(token.getBytes(StandardCharsets.UTF_8));
                md.update((byte) '\n');
            }
            byte[] digest = md.digest();
            long result = 0L;
            for (int i = 0; i < 8; i++) {
                result = (result << 8) | (digest[i] & 0xFFL);
            }
            return result;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable in JVM", e);
        }
    }
}
