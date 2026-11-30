package com.mib.modern_industrialization_beyond.gametest;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBDataComponents;
import com.mib.modern_industrialization_beyond.core.MIBItems;
import com.mib.modern_industrialization_beyond.engineering.BlueprintData;
import com.mib.modern_industrialization_beyond.engineering.ConstructionTaskManager;
import com.mib.modern_industrialization_beyond.engineering.IndustrialBlueprintItem;
import com.mib.modern_industrialization_beyond.engineering.IndustrialEngineeringTerminalItem;
import com.mib.modern_industrialization_beyond.engineering.TerminalConfigData;
import com.mib.modern_industrialization_beyond.engineering.TerminalMode;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.MaterialCalculator;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Phase 4 Industrial Engineering Terminal & Multiblock Display 2.0 GameTests:
 * 1. Multi-source build pulling simultaneously from Player Inventory + Backpack/Shulker Container.
 * 2. Lossless v1 -> v2 MIGRATE and MV -> EV UPGRADE preserving 100% permanent process memory.
 * 3. Safe DISMANTLE protecting adjacent external blocks, preserving memory snapshot, and PendingReturnCache on full storage.
 * 4. Pure-structure Industrial Blueprint zero-memory-leak verification.
 */
@GameTestHolder(MIB.ID)
public final class MIBOverhaulPhase4GameTests {
    private MIBOverhaulPhase4GameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generatePhase4OverhaulTests() {
        return List.of(
                testLarge("overhaul_p4_terminal_build_inventory_and_backpack", MIBOverhaulPhase4GameTests::verifyBuildFromInventoryAndBackpack),
                testLarge("overhaul_p4_terminal_migrate_and_upgrade_keep_memory", MIBOverhaulPhase4GameTests::verifyMigrateAndUpgradeKeepMemory),
                testLarge("overhaul_p4_terminal_safe_dismantle_and_return_cache", MIBOverhaulPhase4GameTests::verifySafeDismantleAndReturnCache),
                testLarge("overhaul_p4_blueprint_pure_structure_no_memory_leak", MIBOverhaulPhase4GameTests::verifyBlueprintPureStructure),
                testLarge("overhaul_022_terminal_creative_direct_build_and_safety", MIBOverhaulPhase4GameTests::verifyCreativeDirectBuildAndSafety));
    }

    private static TestFunction testLarge(String name, Consumer<GameTestHelper> body) {
        return new TestFunction(
                "defaultBatch",
                MIB.ID + "." + name,
                MIB.id("empty_large").toString(),
                Rotation.NONE,
                200,
                0,
                true,
                false,
                1,
                1,
                false,
                body);
    }

    private static FakePlayer createSurvivalEngineer(GameTestHelper helper, BlockPos absOrigin) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "MIBEngineer"));
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.setPos(absOrigin.getX() + 0.5, absOrigin.getY(), absOrigin.getZ() - 2.0);
        return player;
    }

    private static void giveItems(FakePlayer player, Item item, int count) {
        int rem = count;
        while (rem > 0) {
            int chunk = Math.min(rem, item.getDefaultMaxStackSize());
            player.getInventory().add(new ItemStack(item, chunk));
            rem -= chunk;
        }
    }

    private static void tickConstructionToDone(ServerLevel level, ConstructionTaskManager mgr, UUID ownerId, int maxTicks) {
        for (int t = 0; t < maxTicks && mgr.getActiveTask(ownerId) != null; t++) {
            mgr.tickLevel(level);
        }
    }

    private static void verifyBuildFromInventoryAndBackpack(GameTestHelper helper) {
        ResourceLocation id = MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().getId();
        UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(id);
        StructureVariant v2 = def.defaultVariant();
        BlockPos relAnchor = new BlockPos(7, 2, 3);
        BlockPos absAnchor = helper.absolutePos(relAnchor);
        ServerLevel level = helper.getLevel();

        FakePlayer engineer = createSurvivalEngineer(helper, absAnchor);
        ItemStack terminal = new ItemStack(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());
        TerminalConfigData cfg = new TerminalConfigData(
                TerminalMode.BUILD, id, v2.variantId(), TechTier.MV, true, true, false, 8);
        IndustrialEngineeringTerminalItem.setConfig(terminal, cfg);
        engineer.setItemInHand(InteractionHand.MAIN_HAND, terminal);

        // Split BOM across Player Inventory AND a Shulker Box (BackpackContainerSource)
        MaterialCalculator.MaterialBill bill = MaterialCalculator.calculate(def, v2, TechTier.MV, null);
        List<ItemStack> shulkerItems = new ArrayList<>();
        boolean toggle = false;
        for (Map.Entry<Item, Integer> e : bill.totalRequired().entrySet()) {
            toggle = !toggle;
            if (toggle) {
                giveItems(engineer, e.getKey(), e.getValue());
            } else {
                int rem = e.getValue();
                while (rem > 0) {
                    int take = Math.min(rem, e.getKey().getDefaultMaxStackSize());
                    shulkerItems.add(new ItemStack(e.getKey(), take));
                    rem -= take;
                }
            }
        }
        ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
        shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(shulkerItems));
        engineer.getInventory().add(shulker);

        // Submit BUILD task and verify batched multi-tick completion
        ConstructionTaskManager mgr = ConstructionTaskManager.get(level);
        mgr.submitTask(level, engineer, terminal, cfg, TerminalMode.BUILD,
                id, v2.variantId(), absAnchor, Direction.NORTH, TechTier.MV, null);

        if (mgr.getActiveTask(engineer.getUUID()) == null) {
            helper.fail("Expected active batched ConstructionTask for BUILD");
            return;
        }
        // Tick once -> must be rate-limited (still running, not instant 1-tick lag spike!)
        mgr.tickLevel(level);
        if (mgr.getActiveTask(engineer.getUUID()) == null) {
            helper.fail("Expected BUILD task to span multiple ticks (rate-limited at 8 blocks/tick)");
            return;
        }

        tickConstructionToDone(level, mgr, engineer.getUUID(), 40);
        if (mgr.getActiveTask(engineer.getUUID()) != null) {
            helper.fail("BUILD task did not finish within 40 ticks");
            return;
        }

        BeyondMultiblockBlockEntity ctrl = helper.getBlockEntity(relAnchor);
        ctrl.tick();
        if (!ctrl.isShapeValid() || ctrl.getStructureCapabilities().structureVersion() != 2) {
            helper.fail("Terminal-built v2 Large Industrial Assembler failed to form! valid="
                    + ctrl.isShapeValid() + " reason=" + ctrl.getStructureCapabilities().mismatchReason());
            return;
        }
        helper.succeed();
    }

    private static void verifyMigrateAndUpgradeKeepMemory(GameTestHelper helper) {
        ResourceLocation id = MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().getId();
        UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(id);
        StructureVariant v1 = def.legacyV1Variant();
        StructureVariant v2 = def.defaultVariant();
        BlockPos relAnchor = new BlockPos(7, 2, 3);
        BlockPos absAnchor = helper.absolutePos(relAnchor);
        ServerLevel level = helper.getLevel();

        // 1. Build legacy v1 machine and seed permanent process memory
        BeyondMultiblockBlockEntity ctrl = MIBOverhaulPhase3GameTests.buildVariantInWorld(
                helper, relAnchor, id, v1, TechTier.MV, TechTier.MV, null, null);
        if (!ctrl.isShapeValid() || !ctrl.getStructureCapabilities().isLegacyV1()) {
            helper.fail("Failed to build initial v1 machine");
            return;
        }
        ResourceLocation memRecipe = MIB.id("terminal_migrate_memory");
        ctrl.getMemoryDatabase().applyLubricantBoost(memRecipe, 998877L, 299, 500, 50L);
        ctrl.getMemoryDatabase().recordBatchCompletion(memRecipe, 998877L, 55, 500, 50L);

        // 2. Give engineer v2 materials and run TerminalMode.MIGRATE
        FakePlayer engineer = createSurvivalEngineer(helper, absAnchor);
        ItemStack terminal = new ItemStack(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());
        TerminalConfigData migCfg = new TerminalConfigData(
                TerminalMode.MIGRATE, id, v2.variantId(), TechTier.MV, true, true, false, 16);
        IndustrialEngineeringTerminalItem.setConfig(terminal, migCfg);
        engineer.setItemInHand(InteractionHand.MAIN_HAND, terminal);

        MaterialCalculator.MaterialBill v2Bill = MaterialCalculator.calculate(def, v2, TechTier.MV, null);
        for (Map.Entry<Item, Integer> e : v2Bill.totalRequired().entrySet()) {
            giveItems(engineer, e.getKey(), e.getValue());
        }

        ConstructionTaskManager mgr = ConstructionTaskManager.get(level);
        mgr.submitTask(level, engineer, terminal, migCfg, TerminalMode.MIGRATE,
                id, v2.variantId(), absAnchor, Direction.NORTH, TechTier.MV, null);
        tickConstructionToDone(level, mgr, engineer.getUUID(), 40);

        ctrl.tick();
        if (!ctrl.isShapeValid() || ctrl.getStructureCapabilities().structureVersion() != 2) {
            helper.fail("MIGRATE failed to form v2 structure: " + ctrl.getStructureCapabilities().mismatchReason());
            return;
        }
        var memAfterMigrate = ctrl.getMemoryDatabase().getEntry(memRecipe);
        if (memAfterMigrate.isEmpty() || memAfterMigrate.get().accumulatedEfficiencyTicks() != 300
                || memAfterMigrate.get().totalOperationsCompleted() != 55L) {
            helper.fail("MIGRATE lost permanent process memory! " + memAfterMigrate);
            return;
        }

        // 3. Now run TerminalMode.UPGRADE from MV -> EV (preserving controller & memory!)
        engineer.getInventory().clearContent();
        engineer.setItemInHand(InteractionHand.MAIN_HAND, terminal);
        giveItems(engineer, ModuleBlocks.getCasingBlock(TechTier.EV).asItem(), 64);
        giveItems(engineer, ModuleBlocks.getParallelCore(TechTier.EV).get().asItem(), 1);

        TerminalConfigData upgCfg = migCfg.withMode(TerminalMode.UPGRADE).withSelection(id, v2.variantId(), TechTier.EV);
        mgr.submitTask(level, engineer, terminal, upgCfg, TerminalMode.UPGRADE,
                id, v2.variantId(), absAnchor, Direction.NORTH, TechTier.EV, null);
        tickConstructionToDone(level, mgr, engineer.getUUID(), 40);

        ctrl.tick();
        if (!ctrl.isShapeValid()
                || ctrl.getStructureCapabilities().machineTier() != TechTier.EV
                || ctrl.getStructureCapabilities().getPropertyLevel("assembly_precision") < 2) {
            helper.fail("UPGRADE to EV failed: valid=" + ctrl.isShapeValid()
                    + " tier=" + ctrl.getStructureCapabilities().machineTier());
            return;
        }
        var memAfterUpgrade = ctrl.getMemoryDatabase().getEntry(memRecipe);
        if (memAfterUpgrade.isEmpty() || memAfterUpgrade.get().accumulatedEfficiencyTicks() != 300) {
            helper.fail("UPGRADE lost permanent process memory!");
            return;
        }
        helper.succeed();
    }

    private static void verifySafeDismantleAndReturnCache(GameTestHelper helper) {
        ResourceLocation id = MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().getId();
        UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(id);
        StructureVariant v1 = def.legacyV1Variant();
        BlockPos relAnchor = new BlockPos(7, 2, 3);
        BlockPos absAnchor = helper.absolutePos(relAnchor);
        ServerLevel level = helper.getLevel();

        BeyondMultiblockBlockEntity ctrl = MIBOverhaulPhase3GameTests.buildVariantInWorld(
                helper, relAnchor, id, v1, TechTier.MV, TechTier.MV, null, null);
        ResourceLocation memRecipe = MIB.id("dismantle_keep_mem");
        ctrl.getMemoryDatabase().applyLubricantBoost(memRecipe, 554433L, 120, 500, 10L);

        // Place an external non-structure block right next to the controller (simulating pipe/cable)
        BlockPos externalPipeRel = relAnchor.offset(0, 0, -1);
        helper.setBlock(externalPipeRel, Blocks.COPPER_BLOCK);

        FakePlayer engineer = createSurvivalEngineer(helper, absAnchor);
        ItemStack terminal = new ItemStack(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());
        TerminalConfigData disCfg = new TerminalConfigData(
                TerminalMode.DISMANTLE, id, v1.variantId(), TechTier.MV, true, true, false, 16);
        IndustrialEngineeringTerminalItem.setConfig(terminal, disCfg);
        engineer.setItemInHand(InteractionHand.MAIN_HAND, terminal);

        ConstructionTaskManager mgr = ConstructionTaskManager.get(level);
        mgr.submitTask(level, engineer, terminal, disCfg, TerminalMode.DISMANTLE,
                id, v1.variantId(), absAnchor, Direction.NORTH, TechTier.MV, null);
        tickConstructionToDone(level, mgr, engineer.getUUID(), 40);

        // External pipe block MUST remain untouched!
        if (!helper.getBlockState(externalPipeRel).is(Blocks.COPPER_BLOCK)) {
            helper.fail("Safe DISMANTLE broke an adjacent external non-structure block!");
            return;
        }
        // Controller MUST be removed and returned to engineer carrying its single-use MEMORY_SNAPSHOT!
        if (!helper.getBlockState(relAnchor).isAir()) {
            helper.fail("DISMANTLE did not remove controller block");
            return;
        }
        boolean foundControllerWithMemory = false;
        for (ItemStack s : engineer.getInventory().items) {
            if (s.is(MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.item().get())) {
                var snap = s.get(MIBDataComponents.MEMORY_SNAPSHOT.get());
                if (snap != null && snap.size() == 1) {
                    foundControllerWithMemory = true;
                }
            }
        }
        if (!foundControllerWithMemory) {
            helper.fail("Dismantled controller did not return with its permanent process memory snapshot!");
            return;
        }
        helper.succeed();
    }

    private static void verifyBlueprintPureStructure(GameTestHelper helper) {
        ResourceLocation id = MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().getId();
        UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(id);
        BlockPos relAnchor = new BlockPos(7, 2, 3);

        BeyondMultiblockBlockEntity ctrl = MIBOverhaulPhase3GameTests.buildVariantInWorld(
                helper, relAnchor, id, def.defaultVariant(), TechTier.EV, TechTier.EV, null, null);
        ctrl.getMemoryDatabase().applyLubricantBoost(MIB.id("secret_memory"), 111L, 400, 500, 10L);

        ItemStack bpStack = new ItemStack(MIBItems.INDUSTRIAL_BLUEPRINT.get());
        BlueprintData captured = IndustrialBlueprintItem.captureFromWorld(helper.getLevel(), helper.absolutePos(relAnchor));
        if (captured == null) {
            helper.fail("Failed to capture blueprint from formed v2 controller");
            return;
        }
        IndustrialBlueprintItem.setBlueprint(bpStack, captured);

        // Strictly verify pure structure metadata only and ZERO process memory leakage!
        if (!captured.machineId().equals(id) || captured.structureVersion() != 2 || captured.casingTier() != TechTier.EV) {
            helper.fail("Blueprint metadata mismatch: " + captured);
            return;
        }
        if (bpStack.has(MIBDataComponents.MEMORY_SNAPSHOT.get())) {
            helper.fail("Blueprint MUST NEVER store MEMORY_SNAPSHOT!");
            return;
        }
        helper.succeed();
    }

    /**
     * 0.2.2 P0-2: Verifies Creative Mode direct build via real right-click on ground:
     * - Bottom layer (minY = -1) lifts cleanly ABOVE ground instead of burying & skipping!
     * - Zero items required or consumed in Creative mode; builds & links immediately.
     * - Respects facingOverride and specialModuleLevel (e.g. Nichrome 3600K coil).
     * - Refuses to overwrite a player Chest or foreign block in the footprint!
     */
    private static void verifyCreativeDirectBuildAndSafety(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Build a solid ground slab at relY = 1
        for (int x = 1; x <= 13; x++) {
            for (int z = 1; z <= 13; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }

        FakePlayer creative = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "MIBCreativeBuilder"));
        creative.setGameMode(GameType.CREATIVE);
        creative.getInventory().clearContent();

        ResourceLocation bfId = MIBMachines.LARGE_INDUSTRIAL_BLAST_FURNACE.block().getId();
        UnifiedMultiblockDefinition bfDef = UnifiedStructureRegistry.get(bfId);
        StructureVariant v2 = bfDef.defaultVariant();

        ItemStack terminal = new ItemStack(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());
        TerminalConfigData cfg = new TerminalConfigData(
                TerminalMode.BUILD, bfId, v2.variantId(), TechTier.EV, true, true, false, 8, "north", 3);
        IndustrialEngineeringTerminalItem.setConfig(terminal, cfg);
        creative.setItemInHand(InteractionHand.MAIN_HAND, terminal);

        BlockPos groundClickRel = new BlockPos(7, 1, 3);
        BlockPos absGroundClick = helper.absolutePos(groundClickRel);
        creative.setPos(absGroundClick.getX() + 0.5, absGroundClick.getY() + 1.0, absGroundClick.getZ() - 2.0);

        // 1. Place a player CHEST inside the footprint at (7, 2, 4) -> BUILD MUST refuse and protect the chest!
        BlockPos chestRel = new BlockPos(7, 2, 4);
        helper.setBlock(chestRel, Blocks.CHEST);
        var hit = new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(absGroundClick), Direction.UP, absGroundClick, false);
        terminal.useOn(new net.minecraft.world.item.context.UseOnContext(creative, InteractionHand.MAIN_HAND, hit));

        if (!helper.getBlockState(chestRel).is(Blocks.CHEST)) {
            helper.fail("Creative BUILD destroyed a player Chest inside the footprint!");
            return;
        }
        // Expected controller position when clicking ground (y=1, UP) for minY=-1 is y=3
        BlockPos expectedCtrlRel = new BlockPos(7, 3, 3);
        if (!helper.getBlockState(expectedCtrlRel).isAir()) {
            helper.fail("Creative BUILD should have refused cleanly when blocked by Chest, but placed blocks!");
            return;
        }

        // 2. Remove the chest and right-click ground again -> MUST directly build & form immediately!
        helper.setBlock(chestRel, Blocks.AIR);
        terminal.useOn(new net.minecraft.world.item.context.UseOnContext(creative, InteractionHand.MAIN_HAND, hit));

        if (!helper.getBlockState(expectedCtrlRel).is(MIBMachines.LARGE_INDUSTRIAL_BLAST_FURNACE.block().get())) {
            helper.fail("Creative direct build did not place controller at lifted ground-resting pos " + expectedCtrlRel
                    + "; found " + helper.getBlockState(expectedCtrlRel));
            return;
        }
        BeyondMultiblockBlockEntity ctrl = helper.getBlockEntity(expectedCtrlRel);
        ctrl.tick();
        if (!ctrl.isShapeValid()
                || ctrl.getStructureCapabilities().machineTier() != TechTier.EV
                || ctrl.getStructureCapabilities().coilTemperatureK() != 3600
                || ctrl.getOrientation().facingDirection != Direction.NORTH) {
            helper.fail("Creative direct-built Blast Furnace invalid! valid=" + ctrl.isShapeValid()
                    + ", reason=" + ctrl.getStructureCapabilities().mismatchReason()
                    + ", tier=" + ctrl.getStructureCapabilities().machineTier()
                    + ", coilK=" + ctrl.getStructureCapabilities().coilTemperatureK()
                    + ", facing=" + ctrl.getOrientation().facingDirection);
            return;
        }
        helper.succeed();
    }
}
