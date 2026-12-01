package com.mib.modern_industrialization_beyond.recipe;

import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import com.mib.modern_industrialization_beyond.processing.BatchRecipeSnapshot;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

/**
 * Event-invalidated cache for fast O(1) recipe ID lookups and structural fingerprints.
 * Avoids scanning full RecipeManager collections on every machine tick.
 */
public final class RecipeLookupCache {
    private static final Map<ResourceLocation, TypeSnapshot> CACHE = new ConcurrentHashMap<>();

    private static final AtomicLong REVISION = new AtomicLong();

    private RecipeLookupCache() {}

    public static void invalidateAll() {
        CACHE.clear();
        REVISION.incrementAndGet();
    }

    public static long revision() {
        return REVISION.get();
    }

    @Nullable
    public static BatchRecipeSnapshot getBatchSnapshot(ServerLevel level, RecipeHolder<MachineRecipe> holder) {
        if (!(holder.value().getType() instanceof MachineRecipeType type)) return null;
        return getSnapshot(level, type).batchSnapshots
                .computeIfAbsent(holder.id(), ignored -> Optional.ofNullable(
                        BatchRecipeSnapshot.capture(holder.value(), level.registryAccess())))
                .orElse(null);
    }

    @Nullable
    public static RecipeHolder<MachineRecipe> getById(ServerLevel level, MachineRecipeType type, ResourceLocation recipeId) {
        return getSnapshot(level, type).byId.get(recipeId);
    }

    public static long getFingerprint(ServerLevel level, MachineRecipeType type, RecipeHolder<MachineRecipe> holder) {
        TypeSnapshot snapshot = getSnapshot(level, type);
        return snapshot.fingerprints.computeIfAbsent(holder.id(), id -> RecipeFingerprint.compute(holder.value()));
    }

    public static Collection<RecipeHolder<MachineRecipe>> getAll(ServerLevel level, MachineRecipeType type) {
        return getSnapshot(level, type).byId.values();
    }

    @Nullable
    public static RecipeHolder<MachineRecipe> getById(
            ServerLevel level,
            java.util.List<MachineRecipeType> types,
            ResourceLocation recipeId) {
        for (MachineRecipeType t : types) {
            RecipeHolder<MachineRecipe> h = getById(level, t, recipeId);
            if (h != null) {
                return h;
            }
        }
        return null;
    }

    public static long getFingerprint(
            ServerLevel level,
            java.util.List<MachineRecipeType> types,
            RecipeHolder<MachineRecipe> holder) {
        for (MachineRecipeType t : types) {
            if (holder.value().getType() == t) {
                return getFingerprint(level, t, holder);
            }
        }
        return RecipeFingerprint.compute(holder.value());
    }

    public static java.util.List<RecipeHolder<MachineRecipe>> getAll(
            ServerLevel level,
            java.util.List<MachineRecipeType> types) {
        if (types.size() == 1) {
            return new java.util.ArrayList<>(getAll(level, types.getFirst()));
        }
        java.util.List<RecipeHolder<MachineRecipe>> combined = new java.util.ArrayList<>();
        for (MachineRecipeType t : types) {
            combined.addAll(getAll(level, t));
        }
        return combined;
    }

    private static TypeSnapshot getSnapshot(ServerLevel level, MachineRecipeType type) {
        return CACHE.computeIfAbsent(type.getId(), ignored -> {
            Map<ResourceLocation, RecipeHolder<MachineRecipe>> map = new HashMap<>();
            for (RecipeHolder<MachineRecipe> holder : type.getRecipesWithCache(level)) {
                map.put(holder.id(), holder);
            }
            return new TypeSnapshot(Collections.unmodifiableMap(map));
        });
    }

    private static final class TypeSnapshot {
        final Map<ResourceLocation, RecipeHolder<MachineRecipe>> byId;
        final Map<ResourceLocation, Long> fingerprints = new ConcurrentHashMap<>();
        final Map<ResourceLocation, Optional<BatchRecipeSnapshot>> batchSnapshots = new ConcurrentHashMap<>();

        TypeSnapshot(Map<ResourceLocation, RecipeHolder<MachineRecipe>> byId) {
            this.byId = byId;
        }
    }
}
