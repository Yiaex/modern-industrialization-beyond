package com.mib.modern_industrialization_beyond.processing;

import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import com.mib.modern_industrialization_beyond.MIB;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/** Detached recipe semantics for inputs already admitted by the controller. */
public final class BatchRecipeSnapshot {
    private final CompoundTag encoded;
    private final MachineRecipe recipe;

    private BatchRecipeSnapshot(CompoundTag encoded, MachineRecipe recipe) {
        this.encoded = encoded;
        this.recipe = recipe;
    }

    @Nullable
    public static BatchRecipeSnapshot capture(MachineRecipe original, HolderLookup.Provider registries) {
        if (!(original.getType() instanceof MachineRecipeType type)) return null;
        try {
            var codec = MachineRecipe.codec(type).codec();
            var ops = registries.createSerializationContext(NbtOps.INSTANCE);
            var encoded = codec.encodeStart(ops, original);
            encoded.error().ifPresent(error ->
                    MIB.LOGGER.warn("Cannot snapshot recipe type {}: {}", type.getId(), error.message()));
            var body = encoded.result();
            if (body.isEmpty() || !(body.get() instanceof CompoundTag recipeTag)) return null;
            // Immediately detach from mutable datapack/KubeJS objects.
            var roundTrip = codec.parse(ops, recipeTag).result();
            if (roundTrip.isEmpty()) return null;
            var data = new CompoundTag();
            data.putInt("version", 1);
            data.putString("type", type.getId().toString());
            data.put("recipe", recipeTag);
            return new BatchRecipeSnapshot(data, roundTrip.get());
        } catch (RuntimeException ex) {
            MIB.LOGGER.warn("Cannot snapshot recipe type {}", type.getId(), ex);
            return null; // Never pull inputs for a recipe whose semantics cannot survive a restart.
        }
    }

    public CompoundTag toNbt() {
        return encoded.copy();
    }

    @Nullable
    public static BatchRecipeSnapshot decode(CompoundTag raw, HolderLookup.Provider registries, List<MachineRecipeType> allowedTypes) {
        var recipe = restore(raw, registries, allowedTypes);
        return recipe == null ? null : new BatchRecipeSnapshot(raw.copy(), recipe);
    }

    public MachineRecipe recipe() {
        return recipe;
    }

    @Nullable
    static MachineRecipe restore(CompoundTag raw, HolderLookup.Provider registries, List<MachineRecipeType> allowedTypes) {
        if (raw.getInt("version") != 1 || !raw.contains("recipe", Tag.TAG_COMPOUND)) return null;
        for (MachineRecipeType type : allowedTypes) {
            if (!type.getId().toString().equals(raw.getString("type"))) continue;
            try {
                return MachineRecipe.codec(type).codec()
                        .parse(registries.createSerializationContext(NbtOps.INSTANCE), raw.getCompound("recipe"))
                        .result().orElse(null);
            } catch (RuntimeException ex) {
                return null; // Preserve raw snapshot; retry after applicable recipes/conditions are restored.
            }
        }
        return null;
    }
}
