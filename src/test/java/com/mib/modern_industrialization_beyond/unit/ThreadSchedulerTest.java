package com.mib.modern_industrialization_beyond.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.mib.modern_industrialization_beyond.integration.PatternReturnAddress;
import com.mib.modern_industrialization_beyond.machine.MachineUserConfig;
import com.mib.modern_industrialization_beyond.multiblock.StructureCapabilities;
import com.mib.modern_industrialization_beyond.processing.ProcessingBatch;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.scheduler.RecipeTaskQueue;
import com.mib.modern_industrialization_beyond.scheduler.ThreadScheduler;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ThreadSchedulerTest {
    private static ResourceLocation recipe(String name) {
        return ResourceLocation.fromNamespaceAndPath("modern_industrialization", "assembler/" + name);
    }

    @Test
    void mergesSameRecipeIntoSingleQueueAndEnforcesUniquenessLock() {
        ThreadScheduler scheduler = new ThreadScheduler();
        scheduler.ensureSlotCapacity(4);

        ResourceLocation rA = recipe("alpha");
        ResourceLocation rB = recipe("beta");

        // Submit same recipe 5 times -> must merge into 1 single RecipeTaskQueue
        for (int i = 0; i < 5; i++) {
            scheduler.enqueueTask(rA, 32L, null);
        }
        assertEquals(1, scheduler.getQueuedRecipeCount());
        RecipeTaskQueue qA = scheduler.getQueue(rA);
        assertNotNull(qA);
        assertEquals(160L, qA.getPendingOperations());
        assertEquals(5, qA.getMergedSubmissionCount());

        // Assign rA to slot 0
        ProcessingBatch batchA0 = new ProcessingBatch(rA, 1L, 16L, 1600L, 64, 64L * 1600L);
        assertTrue(scheduler.assignBatchToSlot(0, batchA0));
        assertEquals(Integer.valueOf(0), scheduler.getThreadForRecipe(rA));

        // Attempting to assign same recipeId rA to slot 1 MUST be rejected by uniqueness lock
        ProcessingBatch batchA1 = new ProcessingBatch(rA, 1L, 16L, 1600L, 64, 64L * 1600L);
        assertFalse(scheduler.assignBatchToSlot(1, batchA1));
        assertTrue(scheduler.getSlot(1).isIdle());
        assertEquals(1, scheduler.getActiveBatchCount());

        // Distinct recipeId rB CAN run concurrently on slot 1
        ProcessingBatch batchB1 = new ProcessingBatch(rB, 2L, 16L, 1600L, 64, 64L * 1600L);
        assertTrue(scheduler.assignBatchToSlot(1, batchB1));
        assertEquals(2, scheduler.getActiveBatchCount());

        // Releasing slot 0 unlocks rA so slot 2 can run it next
        scheduler.releaseSlot(0);
        assertFalse(scheduler.isRecipeActive(rA));
        assertTrue(scheduler.assignBatchToSlot(2, batchA1));
        assertEquals(Integer.valueOf(2), scheduler.getThreadForRecipe(rA));
    }

    @Test
    void recipeEscrowSeparatesAdjacentAndReplacedHatchesAcrossSave() {
        ThreadScheduler scheduler = new ThreadScheduler();
        ResourceLocation recipe = recipe("escrow");
        var hatchOne = new PatternReturnAddress(new BlockPos(1, 2, 3), new UUID(123L, 1L));
        var hatchTwo = new PatternReturnAddress(new BlockPos(1, 2, 4), new UUID(123L, 2L));
        var newHatchAtFirstPos = new PatternReturnAddress(hatchOne.pos(), new UUID(123L, 3L));
        assertSame(scheduler.enqueueTask(recipe, 2, null, hatchOne),
                scheduler.enqueueTask(recipe, 3, null, hatchOne));
        scheduler.enqueueTask(recipe, 7, null, hatchTwo);
        scheduler.enqueueTask(recipe, 11, null, newHatchAtFirstPos);
        var legacyTag = new CompoundTag();
        legacyTag.putLong("returnBridgePos", hatchOne.pos().asLong());
        var legacy = PatternReturnAddress.read(legacyTag);
        assertNotEquals(hatchOne, legacy);
        assertNull(legacy.hatchId());
        scheduler.enqueueTask(recipe, 13, null, legacy);

        ThreadScheduler reloaded = new ThreadScheduler();
        reloaded.loadNbt(scheduler.toNbt(null), null);
        assertEquals(4, reloaded.getQueuedRecipeCount());
        var cancelled = reloaded.cancelQueuedRecipe(recipe);
        assertEquals(java.util.List.of(5L, 7L, 11L, 13L),
                cancelled.stream().map(RecipeTaskQueue::getPendingOperations).toList());
        assertEquals(java.util.List.of(hatchOne, hatchTwo, newHatchAtFirstPos, legacy),
                cancelled.stream().map(RecipeTaskQueue::getReturnAddress).toList());
        assertTrue(reloaded.getQueuedRecipes().isEmpty());
    }

    @Test
    void lvThroughEvHardLockedToOneThreadRegardlessOfProcessorOrConfig() {
        ThreadScheduler scheduler = new ThreadScheduler();
        MachineUserConfig cfg = new MachineUserConfig();
        cfg.setMaxThreadsLimit(32);

        for (TechTier tier : new TechTier[]{TechTier.LV, TechTier.MV, TechTier.HV, TechTier.EV}) {
            StructureCapabilities caps = StructureCapabilities.computeFromParams(
                    tier,
                    TechTier.ST,
                    TechTier.ST,
                    tier.defaultMaxParallel(),
                    TechTier.ST.defaultMaxParallel(),
                    tier.defaultMaxThreads(),
                    TechTier.ST.defaultMaxThreads(),
                    tier.defaultEuPerTick());
            assertEquals(1, scheduler.computeAllowedThreads(caps, cfg), "Tier " + tier + " must allow only 1 thread");
        }
    }

    @Test
    void independentParallelNeverBorrowsFromIdleThreads() {
        ThreadScheduler scheduler = new ThreadScheduler();
        MachineUserConfig cfg = new MachineUserConfig();
        StructureCapabilities luv = StructureCapabilities.computeFromParams(
                TechTier.LUV, TechTier.LUV, TechTier.LUV, 64, 64, 4, 4, TechTier.LUV.defaultEuPerTick());

        assertEquals(4, scheduler.computeAllowedThreads(luv, cfg));
        assertEquals(64, scheduler.computeIndependentParallelLimit(luv, cfg));

        // Even with 3 idle threads, busy thread's parallel limit remains strictly 64 (NOT 256)
        scheduler.ensureSlotCapacity(4);
        scheduler.assignBatchToSlot(0, new ProcessingBatch(recipe("only_one"), 1L, 32L, 3200L, 64, 64L * 3200L));
        assertEquals(1, scheduler.getActiveBatchCount());
        assertEquals(64, scheduler.computeIndependentParallelLimit(luv, cfg));
        assertEquals(64L, scheduler.getTotalActiveParallelOperations());
    }

    @Test
    void st32x512AllocatesStrictly32SlotsAnd32BatchesNever16384() {
        ThreadScheduler scheduler = new ThreadScheduler();
        MachineUserConfig cfg = new MachineUserConfig();
        StructureCapabilities st = StructureCapabilities.computeFromParams(
                TechTier.ST, TechTier.ST, TechTier.ST, 512, 512, 32, 32, TechTier.ST.defaultEuPerTick());

        int allowed = scheduler.computeAllowedThreads(st, cfg);
        int perThread = scheduler.computeIndependentParallelLimit(st, cfg);
        assertEquals(32, allowed);
        assertEquals(512, perThread);

        scheduler.ensureSlotCapacity(allowed);
        for (int i = 0; i < 32; i++) {
            ProcessingBatch batch = new ProcessingBatch(
                    recipe("st_recipe_" + i),
                    100L + i,
                    1024L,
                    102_400L,
                    perThread,
                    512L * 102_400L);
            assertTrue(scheduler.assignBatchToSlot(i, batch));
        }

        // Acceptance #18: strictly 32 slots & 32 active batches, NOT 16,384 task instances
        assertEquals(32, scheduler.getAllocatedSlotCount());
        assertEquals(32, scheduler.getActiveBatchCount());
        assertEquals(16_384L, scheduler.getTotalActiveParallelOperations());

        // 33rd slot is impossible
        assertFalse(scheduler.assignBatchToSlot(32, new ProcessingBatch(recipe("overflow"), 999L, 32L, 320L, 1, 320L)));
        assertEquals(32, scheduler.getAllocatedSlotCount());
    }
}
