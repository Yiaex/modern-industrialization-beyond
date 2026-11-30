package com.mib.modern_industrialization_beyond.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.mib.modern_industrialization_beyond.memory.MemorySnapshotData;
import com.mib.modern_industrialization_beyond.memory.RecipeMemoryDatabase;
import com.mib.modern_industrialization_beyond.memory.RecipeMemoryEntry;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class RecipeMemoryDatabaseTest {
    private static final ResourceLocation RECIPE_A = ResourceLocation.fromNamespaceAndPath("modern_industrialization", "assembler/recipe_a");
    private static final ResourceLocation RECIPE_B = ResourceLocation.fromNamespaceAndPath("modern_industrialization", "assembler/recipe_b");
    private static final ResourceLocation RECIPE_C = ResourceLocation.fromNamespaceAndPath("modern_industrialization", "assembler/recipe_c");

    @Test
    void retains100PercentAcrossRecipeSwitchesAndNeverMultipliesByParallel() {
        RecipeMemoryDatabase db = new RecipeMemoryDatabase();
        long fpA = 0x1111_2222_3333_4444L;
        long fpB = 0x5555_6666_7777_8888L;

        // Acceptance #12: parallel batch size 512 must increment efficiency by strictly +1, NOT +512
        int effAfterBatch1 = db.recordBatchCompletion(RECIPE_A, fpA, 512, 600, 100L);
        assertEquals(1, effAfterBatch1);
        RecipeMemoryEntry after1 = db.getEntry(RECIPE_A).orElseThrow();
        assertEquals(1L, after1.totalBatchesCompleted());
        assertEquals(512L, after1.totalOperationsCompleted());

        // Accumulate up to 25 ticks on recipe A
        for (int i = 0; i < 24; i++) {
            db.recordBatchCompletion(RECIPE_A, fpA, 64, 600, 101L + i);
        }
        assertEquals(25, db.getRawEfficiencyTicks(RECIPE_A, fpA));

        // Acceptance #1: switch to B, complete multiple batches, switch back to A -> 100% retained
        for (int i = 0; i < 10; i++) {
            db.recordBatchCompletion(RECIPE_B, fpB, 4, 200, 200L + i);
        }
        assertEquals(10, db.getRawEfficiencyTicks(RECIPE_B, fpB));
        assertEquals(25, db.getRawEfficiencyTicks(RECIPE_A, fpA));

        // Effective clamp during temporary downgrade never erases raw accumulation
        assertEquals(12, db.getEffectiveEfficiencyTicks(RECIPE_A, fpA, 12));
        db.recordBatchCompletion(RECIPE_A, fpA, 2, 12, 300L);
        assertEquals(25, db.getRawEfficiencyTicks(RECIPE_A, fpA));
    }

    @Test
    void isolatesStaleRecordWhenFingerprintChanges() {
        RecipeMemoryDatabase db = new RecipeMemoryDatabase();
        long oldFp = 1001L;
        long newFp = 2002L;

        for (int i = 0; i < 50; i++) {
            db.recordBatchCompletion(RECIPE_A, oldFp, 4, 600, i);
        }
        assertEquals(50, db.getRawEfficiencyTicks(RECIPE_A, oldFp));

        // Datapack modified recipe A -> fingerprint mismatch resets active efficiency to 0 and archives old entry
        RecipeMemoryEntry validated = db.getOrValidate(RECIPE_A, newFp);
        assertEquals(0, validated.accumulatedEfficiencyTicks());
        assertEquals(newFp, validated.fingerprint());
        assertEquals(1, db.getArchivedInvalidatedCount());
    }

    @Test
    void lubricantBoostRespectsCapAndDoesNotOvershoot() {
        RecipeMemoryDatabase db = new RecipeMemoryDatabase();
        long fp = 999L;

        assertEquals(10, db.applyLubricantBoost(RECIPE_A, fp, 10, 12, 50L));
        assertEquals(2, db.applyLubricantBoost(RECIPE_A, fp, 10, 12, 60L));
        assertEquals(0, db.applyLubricantBoost(RECIPE_A, fp, 5, 12, 70L));
        assertEquals(12, db.getRawEfficiencyTicks(RECIPE_A, fp));
    }

    @Test
    void oneWayExtractionClearsSourceAndMergesWithoutDuplication() {
        RecipeMemoryDatabase source = new RecipeMemoryDatabase();
        source.recordBatchCompletion(RECIPE_A, 10L, 4, 100, 10L);
        source.applyLubricantBoost(RECIPE_A, 10L, 19, 100, 11L);
        source.recordBatchCompletion(RECIPE_B, 20L, 8, 100, 12L);

        MemorySnapshotData extracted = source.extractAllToSnapshot();
        assertEquals(2, extracted.size());
        assertTrue(source.isEmpty());

        RecipeMemoryDatabase target = new RecipeMemoryDatabase();
        target.recordBatchCompletion(RECIPE_A, 10L, 2, 100, 5L);
        int merged = target.mergeSnapshot(extracted);
        assertEquals(2, merged);
        assertEquals(20, target.getRawEfficiencyTicks(RECIPE_A, 10L));
        assertEquals(6L, target.getEntry(RECIPE_A).orElseThrow().totalOperationsCompleted());
        assertEquals(1, target.getRawEfficiencyTicks(RECIPE_B, 20L));
    }

    @Test
    void paginationSearchAndSortingWorkCorrectly() {
        RecipeMemoryDatabase db = new RecipeMemoryDatabase();
        db.applyLubricantBoost(RECIPE_A, 1L, 30, 600, 100L);
        db.recordBatchCompletion(RECIPE_A, 1L, 10, 600, 100L);
        db.applyLubricantBoost(RECIPE_B, 2L, 80, 600, 50L);
        db.recordBatchCompletion(RECIPE_B, 2L, 2, 600, 50L);
        db.applyLubricantBoost(RECIPE_C, 3L, 10, 600, 300L);
        db.recordBatchCompletion(RECIPE_C, 3L, 500, 600, 300L);

        // Efficiency descending, with RECIPE_C active -> RECIPE_C pinned first, then RECIPE_B (81), then RECIPE_A (31)
        var page0 = db.queryPage("", RecipeMemoryDatabase.SortMode.EFFICIENCY_DESC, 0, 2, Set.of(RECIPE_C));
        assertEquals(3, page0.totalMatched());
        assertEquals(2, page0.totalPages());
        assertEquals(2, page0.items().size());
        assertEquals(RECIPE_C, page0.items().get(0).recipeId());
        assertEquals(RECIPE_B, page0.items().get(1).recipeId());

        var page1 = db.queryPage("", RecipeMemoryDatabase.SortMode.EFFICIENCY_DESC, 1, 2, Set.of(RECIPE_C));
        assertEquals(1, page1.items().size());
        assertEquals(RECIPE_A, page1.items().get(0).recipeId());

        // Search filter
        var search = db.queryPage("recipe_b", RecipeMemoryDatabase.SortMode.NAME_ASC, 0, 8, Set.of());
        assertEquals(1, search.totalMatched());
        assertEquals(RECIPE_B, search.items().get(0).recipeId());
    }

    @Test
    void nbtRoundTripPreservesFullLongCountsAndEntries() {
        RecipeMemoryDatabase original = new RecipeMemoryDatabase();
        original.recordBatchCompletion(RECIPE_A, 0xCAFE_BABE_1234_5678L, 512, 600, 123_456_789L);
        original.applyLubricantBoost(RECIPE_A, 0xCAFE_BABE_1234_5678L, 199, 600, 123_456_790L);
        original.recordBatchCompletion(RECIPE_B, -9876543210123L, 256, 600, 999L);

        CompoundTag nbt = original.saveNbt();
        RecipeMemoryDatabase restored = new RecipeMemoryDatabase();
        restored.loadNbt(nbt);

        assertEquals(2, restored.size());
        RecipeMemoryEntry restoredA = restored.getEntry(RECIPE_A).orElseThrow();
        assertEquals(0xCAFE_BABE_1234_5678L, restoredA.fingerprint());
        assertEquals(200, restoredA.accumulatedEfficiencyTicks());
        assertEquals(1L, restoredA.totalBatchesCompleted());
        assertEquals(512L, restoredA.totalOperationsCompleted());
        assertEquals(123_456_790L, restoredA.lastCraftedGameTime());

        RecipeMemoryEntry restoredB = restored.getEntry(RECIPE_B).orElseThrow();
        assertEquals(-9876543210123L, restoredB.fingerprint());
        assertEquals(1, restoredB.accumulatedEfficiencyTicks());
    }
}
