package com.mib.modern_industrialization_beyond.memory;

import com.mib.modern_industrialization_beyond.core.SafeLongMath;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Controller-owned permanent process memory database.
 * Guarantees:
 * - 100% retention across recipe switches, thread switches, structure upgrades, and server restarts.
 * - Zero decay, zero forgetting, zero capacity limit.
 * - Keyed by actual MI recipe ID + semantic content fingerprint (never AE2 pattern item/slot/name).
 * - Parallel batch size NEVER multiplies efficiency accumulation speed (+1 tick per completed batch).
 * - Datapack/KubeJS recipe modifications (fingerprint mismatch) isolate stale records and restart from 0.
 */
public final class RecipeMemoryDatabase {
    public enum SortMode {
        EFFICIENCY_DESC,
        OPERATIONS_DESC,
        RECENT_DESC,
        NAME_ASC;

        public static SortMode byOrdinal(int ordinal) {
            SortMode[] values = values();
            return (ordinal >= 0 && ordinal < values.length) ? values[ordinal] : EFFICIENCY_DESC;
        }
    }

    public record MemoryPageResult(
            List<RecipeMemoryEntry> items,
            int totalMatched,
            int totalStored,
            int page,
            int totalPages) {}

    private final Map<ResourceLocation, MutableEntry> entries = new LinkedHashMap<>();
    private final List<RecipeMemoryEntry> archivedInvalidated = new ArrayList<>();
    private long revision = 0L;

    public int size() {
        return entries.size();
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public long getRevision() {
        return revision;
    }

    public int getArchivedInvalidatedCount() {
        return archivedInvalidated.size();
    }

    public Optional<RecipeMemoryEntry> getEntry(ResourceLocation recipeId) {
        MutableEntry entry = entries.get(recipeId);
        return entry == null ? Optional.empty() : Optional.of(entry.toImmutable());
    }

    /**
     * Fetches the active record for a recipe, validating its structural fingerprint.
     * If a datapack or script modified the recipe (fingerprint changed), the stale record
     * is isolated into {@link #archivedInvalidated} and a fresh 0-tick record is initialized.
     */
    public RecipeMemoryEntry getOrValidate(ResourceLocation recipeId, long currentFingerprint) {
        MutableEntry entry = entries.get(recipeId);
        if (entry == null) {
            entry = new MutableEntry(recipeId, currentFingerprint, 0, 0L, 0L, 0L);
            entries.put(recipeId, entry);
            revision++;
            return entry.toImmutable();
        }
        if (entry.fingerprint != currentFingerprint) {
            archivedInvalidated.add(entry.toImmutable());
            entry = new MutableEntry(recipeId, currentFingerprint, 0, 0L, 0L, 0L);
            entries.put(recipeId, entry);
            revision++;
        }
        return entry.toImmutable();
    }

    /**
     * Returns raw stored efficiency ticks if fingerprint matches, otherwise 0.
     * Does not mutate the database (safe for read-only inspection).
     */
    public int getRawEfficiencyTicks(ResourceLocation recipeId, long currentFingerprint) {
        MutableEntry entry = entries.get(recipeId);
        if (entry == null || entry.fingerprint != currentFingerprint) {
            return 0;
        }
        return entry.accumulatedEfficiencyTicks;
    }

    /**
     * Returns effective efficiency ticks clamped to the current structure's maximum,
     * preserving the underlying raw accumulation intact.
     */
    public int getEffectiveEfficiencyTicks(ResourceLocation recipeId, long currentFingerprint, int currentMaxEfficiencyTicks) {
        int raw = getRawEfficiencyTicks(recipeId, currentFingerprint);
        return Math.min(raw, Math.max(0, currentMaxEfficiencyTicks));
    }

    /**
     * Records completion of one batch of {@code batchParallel} copies.
     * Strictly increments efficiency ticks by at most +1 regardless of {@code batchParallel}.
     * Never reduces a previously accumulated efficiency value if the machine was temporarily downgraded.
     *
     * @return updated raw accumulated efficiency ticks
     */
    public int recordBatchCompletion(
            ResourceLocation recipeId,
            long currentFingerprint,
            int batchParallel,
            int currentMaxEfficiencyTicks,
            long gameTime) {
        return recordBatchCompletion(recipeId, currentFingerprint, batchParallel, currentMaxEfficiencyTicks, gameTime, true);
    }

    public int recordBatchCompletion(ResourceLocation recipeId, long currentFingerprint, int batchParallel,
            int currentMaxEfficiencyTicks, long gameTime, boolean trainEfficiency) {
        MutableEntry entry = ensureValidMutable(recipeId, currentFingerprint);
        int safeParallel = Math.max(1, batchParallel);
        if (trainEfficiency && entry.accumulatedEfficiencyTicks < currentMaxEfficiencyTicks) {
            entry.accumulatedEfficiencyTicks = Math.min(currentMaxEfficiencyTicks, entry.accumulatedEfficiencyTicks + 1);
        }
        entry.totalBatchesCompleted = SafeLongMath.addClamped(entry.totalBatchesCompleted, 1L);
        entry.totalOperationsCompleted = SafeLongMath.addClamped(entry.totalOperationsCompleted, safeParallel);
        entry.lastCraftedGameTime = gameTime;
        revision++;
        return entry.accumulatedEfficiencyTicks;
    }

    /**
     * Applies a lubricant efficiency boost up to {@code currentMaxEfficiencyTicks}.
     * Returns the actual number of efficiency ticks added (0 if already at or above cap).
     */
    public int applyLubricantBoost(
            ResourceLocation recipeId,
            long currentFingerprint,
            int ticksToAdd,
            int currentMaxEfficiencyTicks,
            long gameTime) {
        if (ticksToAdd <= 0 || currentMaxEfficiencyTicks <= 0) {
            return 0;
        }
        MutableEntry entry = ensureValidMutable(recipeId, currentFingerprint);
        if (entry.accumulatedEfficiencyTicks >= currentMaxEfficiencyTicks) {
            return 0;
        }
        int before = entry.accumulatedEfficiencyTicks;
        int after = Math.min(currentMaxEfficiencyTicks, before + ticksToAdd);
        entry.accumulatedEfficiencyTicks = after;
        entry.lastCraftedGameTime = Math.max(entry.lastCraftedGameTime, gameTime);
        int added = after - before;
        if (added > 0) {
            revision++;
        }
        return added;
    }

    /**
     * Creates a non-destructive snapshot copy (used for survival block drop DataComponent).
     */
    public MemorySnapshotData createSnapshot() {
        if (entries.isEmpty()) {
            return MemorySnapshotData.EMPTY;
        }
        List<RecipeMemoryEntry> list = new ArrayList<>(entries.size());
        for (MutableEntry entry : entries.values()) {
            list.add(entry.toImmutable());
        }
        return new MemorySnapshotData(list);
    }

    /**
     * One-way extraction for Process Memory Chip: exports all entries and clears this controller
     * so process memory can never be duplicated across machines.
     */
    public MemorySnapshotData extractAllToSnapshot() {
        MemorySnapshotData snapshot = createSnapshot();
        if (!snapshot.isEmpty()) {
            entries.clear();
            revision++;
        }
        return snapshot;
    }

    /**
     * Imports/merges a snapshot (from a placed controller item or a Process Memory Chip).
     * When merging an entry with matching recipeId + fingerprint, retains the higher raw efficiency
     * and sums completed batch/operation counters without overflow.
     */
    public int mergeSnapshot(MemorySnapshotData snapshot) {
        if (snapshot == null || snapshot.isEmpty()) {
            return 0;
        }
        int imported = 0;
        for (RecipeMemoryEntry incoming : snapshot.entries()) {
            MutableEntry existing = entries.get(incoming.recipeId());
            if (existing == null) {
                entries.put(incoming.recipeId(), MutableEntry.fromImmutable(incoming));
                imported++;
            } else if (existing.fingerprint == incoming.fingerprint()) {
                existing.accumulatedEfficiencyTicks = Math.max(existing.accumulatedEfficiencyTicks, incoming.accumulatedEfficiencyTicks());
                existing.totalBatchesCompleted = SafeLongMath.addClamped(existing.totalBatchesCompleted, incoming.totalBatchesCompleted());
                existing.totalOperationsCompleted = SafeLongMath.addClamped(existing.totalOperationsCompleted, incoming.totalOperationsCompleted());
                existing.lastCraftedGameTime = Math.max(existing.lastCraftedGameTime, incoming.lastCraftedGameTime());
                imported++;
            } else {
                // Keep whichever has higher accumulated efficiency if fingerprints differ during migration
                if (incoming.accumulatedEfficiencyTicks() > existing.accumulatedEfficiencyTicks) {
                    archivedInvalidated.add(existing.toImmutable());
                    entries.put(incoming.recipeId(), MutableEntry.fromImmutable(incoming));
                    imported++;
                }
            }
        }
        if (imported > 0) {
            revision++;
        }
        return imported;
    }

    public MemoryPageResult queryPage(
            @Nullable String searchQuery,
            SortMode sortMode,
            int requestedPage,
            int pageSize,
            Set<ResourceLocation> activeRecipeIds) {
        int safePageSize = Math.max(1, Math.min(64, pageSize));
        String needle = searchQuery == null ? "" : searchQuery.trim().toLowerCase(Locale.ROOT);

        List<RecipeMemoryEntry> filtered = new ArrayList<>();
        for (MutableEntry entry : entries.values()) {
            if (needle.isEmpty() || entry.recipeId.toString().toLowerCase(Locale.ROOT).contains(needle)) {
                filtered.add(entry.toImmutable());
            }
        }

        Comparator<RecipeMemoryEntry> baseComparator = switch (sortMode) {
            case EFFICIENCY_DESC -> Comparator.comparingInt(RecipeMemoryEntry::accumulatedEfficiencyTicks).reversed()
                    .thenComparing(e -> e.recipeId().toString());
            case OPERATIONS_DESC -> Comparator.comparingLong(RecipeMemoryEntry::totalOperationsCompleted).reversed()
                    .thenComparing(e -> e.recipeId().toString());
            case RECENT_DESC -> Comparator.comparingLong(RecipeMemoryEntry::lastCraftedGameTime).reversed()
                    .thenComparing(e -> e.recipeId().toString());
            case NAME_ASC -> Comparator.comparing(e -> e.recipeId().toString());
        };

        if (activeRecipeIds != null && !activeRecipeIds.isEmpty()) {
            Comparator<RecipeMemoryEntry> activeFirst = Comparator.comparing(
                    (RecipeMemoryEntry e) -> activeRecipeIds.contains(e.recipeId()) ? 0 : 1);
            filtered.sort(activeFirst.thenComparing(baseComparator));
        } else {
            filtered.sort(baseComparator);
        }

        int totalMatched = filtered.size();
        int totalPages = Math.max(1, (totalMatched + safePageSize - 1) / safePageSize);
        int clampedPage = Math.max(0, Math.min(requestedPage, totalPages - 1));
        int fromIndex = clampedPage * safePageSize;
        int toIndex = Math.min(fromIndex + safePageSize, totalMatched);
        List<RecipeMemoryEntry> slice = fromIndex < toIndex
                ? List.copyOf(filtered.subList(fromIndex, toIndex))
                : List.of();

        return new MemoryPageResult(slice, totalMatched, entries.size(), clampedPage, totalPages);
    }

    public CompoundTag saveNbt() {
        CompoundTag root = new CompoundTag();
        ListTag list = new ListTag();
        for (MutableEntry entry : entries.values()) {
            list.add(entry.toImmutable().toNbt());
        }
        root.put("entries", list);

        if (!archivedInvalidated.isEmpty()) {
            ListTag archived = new ListTag();
            for (RecipeMemoryEntry entry : archivedInvalidated) {
                archived.add(entry.toNbt());
            }
            root.put("archivedInvalidated", archived);
        }
        return root;
    }

    public void loadNbt(CompoundTag root) {
        entries.clear();
        archivedInvalidated.clear();
        if (root == null) {
            revision++;
            return;
        }
        ListTag list = root.getList("entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            RecipeMemoryEntry parsed = RecipeMemoryEntry.fromNbt(list.getCompound(i));
            if (parsed != null) {
                entries.put(parsed.recipeId(), MutableEntry.fromImmutable(parsed));
            }
        }
        ListTag archived = root.getList("archivedInvalidated", Tag.TAG_COMPOUND);
        for (int i = 0; i < archived.size(); i++) {
            RecipeMemoryEntry parsed = RecipeMemoryEntry.fromNbt(archived.getCompound(i));
            if (parsed != null) {
                archivedInvalidated.add(parsed);
            }
        }
        revision++;
    }

    private MutableEntry ensureValidMutable(ResourceLocation recipeId, long currentFingerprint) {
        MutableEntry entry = entries.get(recipeId);
        if (entry == null) {
            entry = new MutableEntry(recipeId, currentFingerprint, 0, 0L, 0L, 0L);
            entries.put(recipeId, entry);
            return entry;
        }
        if (entry.fingerprint != currentFingerprint) {
            archivedInvalidated.add(entry.toImmutable());
            entry = new MutableEntry(recipeId, currentFingerprint, 0, 0L, 0L, 0L);
            entries.put(recipeId, entry);
        }
        return entry;
    }

    private static final class MutableEntry {
        final ResourceLocation recipeId;
        final long fingerprint;
        int accumulatedEfficiencyTicks;
        long totalBatchesCompleted;
        long totalOperationsCompleted;
        long lastCraftedGameTime;

        MutableEntry(
                ResourceLocation recipeId,
                long fingerprint,
                int accumulatedEfficiencyTicks,
                long totalBatchesCompleted,
                long totalOperationsCompleted,
                long lastCraftedGameTime) {
            this.recipeId = recipeId;
            this.fingerprint = fingerprint;
            this.accumulatedEfficiencyTicks = accumulatedEfficiencyTicks;
            this.totalBatchesCompleted = totalBatchesCompleted;
            this.totalOperationsCompleted = totalOperationsCompleted;
            this.lastCraftedGameTime = lastCraftedGameTime;
        }

        RecipeMemoryEntry toImmutable() {
            return new RecipeMemoryEntry(
                    recipeId,
                    fingerprint,
                    accumulatedEfficiencyTicks,
                    totalBatchesCompleted,
                    totalOperationsCompleted,
                    lastCraftedGameTime);
        }

        static MutableEntry fromImmutable(RecipeMemoryEntry e) {
            return new MutableEntry(
                    e.recipeId(),
                    e.fingerprint(),
                    e.accumulatedEfficiencyTicks(),
                    e.totalBatchesCompleted(),
                    e.totalOperationsCompleted(),
                    e.lastCraftedGameTime());
        }
    }
}
