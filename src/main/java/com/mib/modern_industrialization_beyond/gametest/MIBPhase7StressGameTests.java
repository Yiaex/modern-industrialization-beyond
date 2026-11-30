package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.blockentities.hatches.ItemHatch;
import aztech.modern_industrialization.machines.init.MIMachineRecipeTypes;
import aztech.modern_industrialization.machines.init.MultiblockHatches;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.thirdparty.fabrictransfer.api.item.ItemVariant;
import aztech.modern_industrialization.util.Simulation;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.energy.MIBEnergyHatches;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.material.MIBMaterials;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.machines.LargeAssemblerBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.recipe.RecipeLookupCache;
import com.mib.modern_industrialization_beyond.scheduler.IsolatedInputPool;
import com.mib.modern_industrialization_beyond.scheduler.ThreadScheduler;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;

/**
 * Phase 7 release-readiness GameTests:
 * 1. Multi-machine ST 32x512 (65,536 ops across 4 live controllers, strictly 128 batches) TPS stress test.
 * 2. Complete EN/ZH localization & MI auto-casing JSON resource audit.
 */
@GameTestHolder(MIB.ID)
public final class MIBPhase7StressGameTests {
    private MIBPhase7StressGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generatePhase7Tests() {
        return List.of(
                test("phase7_multi_machine_st_32x512_tps_stress", MIBPhase7StressGameTests::verifyMultiMachineStStress),
                test("phase7_assets_casings_and_i18n_completeness", MIBPhase7StressGameTests::verifyAssetsAndI18n),
                test("phase7_all_mib_items_have_recipes_and_viewer_categories", MIBPhase7StressGameTests::verifyAllRecipesAndViewerCategories));
    }

    private static TestFunction test(String name, Consumer<GameTestHelper> body) {
        return new TestFunction(
                "defaultBatch",
                MIB.ID + "." + name,
                MIB.id("empty").toString(),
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

    private static void verifyMultiMachineStStress(GameTestHelper helper) {
        // Collect 32 distinct deterministic item assembler recipes
        List<RecipeHolder<MachineRecipe>> recipes32 = new ArrayList<>();
        for (RecipeHolder<MachineRecipe> holder : RecipeLookupCache.getAll(helper.getLevel(), MIMachineRecipeTypes.ASSEMBLER)) {
            MachineRecipe r = holder.value();
            if (!r.fluidInputs.isEmpty() || !r.fluidOutputs.isEmpty() || !r.conditions.isEmpty()
                    || r.itemInputs.isEmpty() || r.itemOutputs.isEmpty()) {
                continue;
            }
            boolean ok = true;
            for (var in : r.itemInputs) {
                if (in.probability() < 1.0f || in.ingredient().getItems().length == 0) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                recipes32.add(holder);
                if (recipes32.size() == 32) {
                    break;
                }
            }
        }
        if (recipes32.size() < 32) {
            helper.fail("Need 32 distinct assembler recipes for ST 32x512 stress test, found " + recipes32.size());
            return;
        }

        // Build 4 simultaneous ST 32x512 Large Industrial Assemblers inside the 8x8x8 plot
        // Placed as 2x2 grid in X/Z: (1,1,1), (5,1,1), (1,5,1), (5,5,1) -> 3x3x3 each fits cleanly inside 8x8x8!
        BlockPos[] origins = {
                new BlockPos(1, 2, 1),
                new BlockPos(5, 2, 1),
                new BlockPos(1, 6, 1),
                new BlockPos(5, 6, 1)
        };
        List<LargeAssemblerBlockEntity> controllers = new ArrayList<>();
        List<EnergyHatch> energyHatches = new ArrayList<>();
        Block stCasing = ModuleBlocks.getCasingBlock(TechTier.ST);

        for (BlockPos ctrlRel : origins) {
            for (int y = -1; y <= 1; y++) {
                for (int x = -1; x <= 1; x++) {
                    for (int z = 0; z <= 2; z++) {
                        if (x == 0 && y == 0 && z == 1) {
                            helper.setBlock(ctrlRel.offset(-x, y, z), Blocks.AIR);
                            continue;
                        }
                        helper.setBlock(ctrlRel.offset(-x, y, z), stCasing);
                    }
                }
            }
            helper.setBlock(ctrlRel, MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().get());
            LargeAssemblerBlockEntity ctrl = helper.getBlockEntity(ctrlRel);
            ctrl.orientation.facingDirection = Direction.NORTH;
            ctrl.unlink();

            helper.setBlock(ctrlRel.offset(0, 1, 1), ModuleBlocks.getParallelCore(TechTier.ST).get());
            helper.setBlock(ctrlRel.offset(0, 0, 2), ModuleBlocks.getMulticoreProcessor(TechTier.ST).get());
            BlockPos energyRel = ctrlRel.offset(0, -1, 1);
            BlockPos outRel = ctrlRel.offset(-1, -1, 0);
            helper.setBlock(energyRel, MIBEnergyHatches.ST_ENERGY.input().block().get());
            helper.setBlock(outRel, MultiblockHatches.HIGHLY_ADVANCED_ITEM.output().asBlock());

            ctrl.tick();
            if (!ctrl.isShapeValid()
                    || ctrl.getStructureCapabilities().effectiveMaxThreads() != 32
                    || ctrl.getStructureCapabilities().effectiveMaxParallel() != 512) {
                helper.fail("ST stress controller failed to form at " + ctrlRel);
                return;
            }
            // Enqueue 32 distinct recipes x 512 parallel = 16,384 active ops per machine (65,536 total!)
            ctrl.getUserConfig().setPowerCapEuPerTick(1024L);
            ThreadScheduler sched = ctrl.getThreadScheduler();
            for (RecipeHolder<MachineRecipe> rh : recipes32) {
                IsolatedInputPool pool = new IsolatedInputPool();
                for (var in : rh.value().itemInputs) {
                    pool.depositItem(ItemVariant.of(in.ingredient().getItems()[0]), (long) in.amount() * 512L);
                }
                sched.enqueueTask(rh.id(), 512, pool);
            }
            controllers.add(ctrl);
            energyHatches.add(helper.getBlockEntity(energyRel));
        }

        // Tick all 4 ST machines simultaneously for 100 ticks and measure wall-clock latency
        long startNs = System.nanoTime();
        for (int t = 0; t < 100; t++) {
            for (int i = 0; i < controllers.size(); i++) {
                EnergyHatch eh = energyHatches.get(i);
                long rem = eh.getEnergyComponent().getRemainingCapacity();
                if (rem > 0L) {
                    eh.getEnergyComponent().insertEu(rem, Simulation.ACT);
                }
                controllers.get(i).tick();
            }
            if (t == 0) {
                int totalActiveBatches = 0;
                long totalOps = 0L;
                for (LargeAssemblerBlockEntity ctrl : controllers) {
                    int active = ctrl.getThreadScheduler().getActiveBatchCount();
                    if (active != 32) {
                        helper.fail("Expected strictly 32 active ProcessingBatch objects per ST machine, got " + active);
                        return;
                    }
                    totalActiveBatches += active;
                    for (var slot : ctrl.getThreadScheduler().getSlots()) {
                        if (slot.getActiveBatch() != null) {
                            totalOps += slot.getActiveBatch().getBatchParallel();
                        }
                    }
                }
                if (totalActiveBatches != 128 || totalOps != 65_536L) {
                    helper.fail("Expected 128 batches / 65,536 active ops across 4 ST machines, got "
                            + totalActiveBatches + " / " + totalOps);
                    return;
                }
            }
        }
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        double avgMsPerTick = elapsedMs / 100.0;
        MIB.LOGGER.info("Phase 7 Stress Benchmark: 4x ST (128 threads, 65,536 active ops) ran 100 ticks in {} ms ({} ms/tick).",
                elapsedMs, String.format("%.3f", avgMsPerTick));
        if (avgMsPerTick >= 50.0) {
            helper.fail("Multi-machine ST 32x512 stress exceeded 50ms/tick server budget: " + avgMsPerTick + " ms/tick");
            return;
        }
        helper.succeed();
    }

    private static void verifyAssetsAndI18n(GameTestHelper helper) {
        ClassLoader cl = MIB.class.getClassLoader();
        // 1. Verify all 4 MI auto-casing models exist (prevents missing model warnings on client)
        for (String tier : List.of("iv", "luv", "zpm", "st")) {
            String path = "assets/modern_industrialization/models/machine_casing/" + tier + ".json";
            if (cl.getResource(path) == null) {
                helper.fail("Missing MI auto-casing model resource: " + path);
                return;
            }
        }

        // 2. Verify EN & ZH lang JSONs contain keys for every registered MIB controller, module, hatch, material & fluid
        JsonObject en = loadJson(cl, "assets/" + MIB.ID + "/lang/en_us.json");
        JsonObject zh = loadJson(cl, "assets/" + MIB.ID + "/lang/zh_cn.json");
        if (en == null || zh == null) {
            helper.fail("Failed to load EN/ZH lang JSONs from classpath");
            return;
        }

        List<String> requiredKeys = new ArrayList<>();
        MIBMachines.allControllerBlocks().forEach(b -> requiredKeys.add("block." + MIB.ID + "." + b.getId().getPath()));
        ModuleBlocks.allParallelCores().values().forEach(b -> requiredKeys.add("block." + MIB.ID + "." + b.getId().getPath()));
        ModuleBlocks.allMulticoreProcessors().values().forEach(b -> requiredKeys.add("block." + MIB.ID + "." + b.getId().getPath()));
        ModuleBlocks.allSpecialModules().forEach(b -> requiredKeys.add("block." + MIB.ID + "." + b.getId().getPath()));
        com.mib.modern_industrialization_beyond.multiblock.IndustrialArchBlocks.all()
                .forEach(b -> requiredKeys.add("block." + MIB.ID + "." + b.getId().getPath()));
        MIBEnergyHatches.all().forEach(h -> requiredKeys.add("block." + MIB.ID + "." + h.block().getId().getPath()));
        MIBMaterials.all().forEach(i -> requiredKeys.add("item." + MIB.ID + "." + i.getId().getPath()));
        requiredKeys.add("item." + MIB.ID + ".industrial_engineering_terminal");
        requiredKeys.add("item." + MIB.ID + ".industrial_blueprint");
        MIBFluids.all().forEach(f -> {
            requiredKeys.add("item." + MIB.ID + "." + f.bucket().getId().getPath());
            requiredKeys.add("fluid_type." + MIB.ID + "." + f.id());
        });

        for (String key : requiredKeys) {
            if (!en.has(key) || !zh.has(key)) {
                helper.fail("Missing EN/ZH localization key: " + key + " (en=" + en.has(key) + ", zh=" + zh.has(key) + ")");
                return;
            }
        }
        // Verify strict 1:1 key parity between en_us.json and zh_cn.json
        for (String key : en.keySet()) {
            if (!zh.has(key)) {
                helper.fail("zh_cn.json is missing key present in en_us.json: " + key);
                return;
            }
        }
        for (String key : zh.keySet()) {
            if (!en.has(key)) {
                helper.fail("en_us.json is missing key present in zh_cn.json: " + key);
                return;
            }
        }

        // 3. Verify every registered MIB controller has a blockstate + block model + PNG texture
        for (var ctrl : MIBMachines.allControllerBlocks()) {
            String p = ctrl.getId().getPath();
            if (cl.getResource("assets/" + MIB.ID + "/blockstates/" + p + ".json") == null
                    || cl.getResource("assets/" + MIB.ID + "/models/block/" + p + ".json") == null
                    || cl.getResource("assets/" + MIB.ID + "/textures/block/" + p + "_front.png") == null
                    || cl.getResource("assets/" + MIB.ID + "/textures/block/" + p + "_front_active.png") == null) {
                helper.fail("Missing visual assets for controller: " + p);
                return;
            }
        }
        for (var arch : com.mib.modern_industrialization_beyond.multiblock.IndustrialArchBlocks.all()) {
            String p = arch.getId().getPath();
            if (cl.getResource("assets/" + MIB.ID + "/blockstates/" + p + ".json") == null
                    || cl.getResource("assets/" + MIB.ID + "/models/block/" + p + ".json") == null
                    || cl.getResource("assets/" + MIB.ID + "/textures/block/" + p + ".png") == null) {
                helper.fail("Missing visual assets for architectural block: " + p);
                return;
            }
        }

        // 4. Verify all 26 MI GuideME guidebook pages (13 EN + 13 ZH) exist and all 10 MIB advancements loaded
        List<String> guidePages = List.of(
                "index.md",
                "endgame.md",
                "lategame/fusion_reactor.md",
                "lategame/quantum_tier.md",
                "lategame/replicator.md",
                "midgame/beyond_large_machines.md",
                "midgame/permanent_memory_and_ae2.md",
                "beyond_progression.md",
                "beyond/iv_precision.md",
                "beyond/luv_nano.md",
                "beyond/zpm_plasma_fusion.md",
                "beyond/qt_quantum.md",
                "beyond/st_spacetime.md");
        for (String page : guidePages) {
            if (cl.getResource("assets/modern_industrialization/mi_guidebook/" + page) == null) {
                helper.fail("Missing English GuideME page: " + page);
                return;
            }
            if (cl.getResource("assets/modern_industrialization/mi_guidebook/_zh_cn/" + page) == null) {
                helper.fail("Missing Simplified Chinese GuideME page: " + page);
                return;
            }
        }
        var advMgr = helper.getLevel().getServer().getAdvancements();
        List<String> requiredAdvancements = List.of(
                "root", "mv_large_machine", "memory_chip", "ev_assembly_line",
                "iv_multithreading", "luv_nano", "zpm_fusion", "qt_quantum", "st_spacetime", "st_ultimate");
        for (String adv : requiredAdvancements) {
            if (advMgr.get(MIB.id(adv)) == null) {
                helper.fail("Missing loaded MIB advancement: " + MIB.id(adv));
                return;
            }
        }
        helper.succeed();
    }

    private static void verifyAllRecipesAndViewerCategories(GameTestHelper helper) {
        // 1. Verify all 9 custom MIB JEI/EMI/REI categories exist and all 20 MIB machines are registered as workstations
        java.util.Set<net.minecraft.resources.ResourceLocation> allWorkstations = new java.util.HashSet<>();
        int customCategories = 0;
        for (var entry : aztech.modern_industrialization.compat.rei.machines.ReiMachineRecipes.categories.entrySet()) {
            if (MIB.ID.equals(entry.getKey().getNamespace())) {
                customCategories++;
            }
            allWorkstations.addAll(entry.getValue().workstations);
        }
        if (customCategories < 9) {
            helper.fail("Expected 9 custom MIB JEI/EMI/REI recipe categories, found " + customCategories);
            return;
        }
        for (var ctrl : MIBMachines.allControllerBlocks()) {
            if (!allWorkstations.contains(ctrl.getId())) {
                helper.fail("MIB machine missing JEI/EMI/REI workstation registration: " + ctrl.getId());
                return;
            }
        }

        // 2. Collect every item produced by ANY loaded recipe (vanilla crafting + MI/MIB machine recipes)
        java.util.Set<net.minecraft.world.item.Item> craftableItems = new java.util.HashSet<>();
        var registries = helper.getLevel().registryAccess();
        for (var holder : helper.getLevel().getRecipeManager().getRecipes()) {
            var recipe = holder.value();
            if (recipe instanceof MachineRecipe mr) {
                for (var out : mr.itemOutputs) {
                    craftableItems.add(out.variant().getItem());
                }
            } else {
                var res = recipe.getResultItem(registries);
                if (!res.isEmpty()) {
                    craftableItems.add(res.getItem());
                }
            }
        }

        // 3. Assert EVERY registered non-bucket, non-worldgen-ore MIB item/block has at least 1 valid loaded recipe!
        java.util.Set<String> worldMinedDrops = java.util.Set.of(
                "raw_spodumene", "raw_bastnasite", "raw_coltan", "raw_scheelite",
                "raw_chromite", "raw_molybdenite", "raw_zircon", "raw_graphite",
                "apatite_crystal", "fluorite_crystal", "dimensional_crystal_shard");
        List<String> missingRecipes = new ArrayList<>();
        for (var itemHolder : com.mib.modern_industrialization_beyond.core.MIBRegistries.ITEMS.getEntries()) {
            var item = itemHolder.get();
            if (item instanceof net.minecraft.world.item.BucketItem) {
                continue;
            }
            String path = itemHolder.getId().getPath();
            if (path.endsWith("_ore") || worldMinedDrops.contains(path)) {
                continue;
            }
            if (!craftableItems.contains(item)) {
                missingRecipes.add(itemHolder.getId().toString());
            }
        }
        if (!missingRecipes.isEmpty()) {
            helper.fail("Registered MIB items missing crafting/machine recipes: " + missingRecipes);
            return;
        }
        helper.succeed();
    }

    private static JsonObject loadJson(ClassLoader cl, String path) {
        try (InputStream is = cl.getResourceAsStream(path)) {
            if (is == null) return null;
            return JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }
}
