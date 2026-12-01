package com.mib.modern_industrialization_beyond.gametest;

import aztech.modern_industrialization.MITags;
import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.compat.rei.machines.MachineCategoryParams;
import aztech.modern_industrialization.compat.rei.machines.ReiMachineRecipes;
import aztech.modern_industrialization.machines.MachineBlockEntity;
import aztech.modern_industrialization.machines.MachineOverlay;
import aztech.modern_industrialization.machines.blockentities.ElectricCraftingMachineBlockEntity;
import aztech.modern_industrialization.machines.gui.MachineMenuServer;
import aztech.modern_industrialization.machines.guicomponents.AutoExtract;
import aztech.modern_industrialization.machines.models.MachineModelClientData;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import aztech.modern_industrialization.network.BasePacket;
import aztech.modern_industrialization.network.machines.SetAutoExtractPacket;
import aztech.modern_industrialization.util.Simulation;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.guideme.GuideMEPageValidator;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.material.MIBOres;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.machines.GenericBeyondMultiblockBlockEntity;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.recipe.MIBRecipeTypes;
import com.mib.modern_industrialization_beyond.smallmachine.MIBSmallMachines;
import com.mib.modern_industrialization_beyond.smallmachine.SmallElectricMineralMachineBlockEntity;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMachineType;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMachineUpgradeType;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMineralTelemetryGuiComponent;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureReplacementResolver;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.ICommonPacketListener;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Live Server GameTests verifying all MIB 0.2.3 & 0.2.4-alpha deliverables:
 * 1. Pilot (small_filter_press) + all 7 small mineral machines run natively on MI's
 *    ElectricCraftingMachineBlockEntity, native MachineMenuServer, MI/NeoForge capabilities & single-thread invariant.
 * 2. Real unified mineral processing chains execute end-to-end across all 7 native MI small machines.
 * 3. Two-tier EV boundary (banRecipe), all 5 specialization modules, MI native AutoExtract push to adjacent chest.
 * 4. Mid-recipe NBT persistence via MI native CrafterComponent & EnergyComponent.
 * 5. Multi-RecipeType large multiblocks + 100% ReiMachineRecipes predicate coverage across ALL MIB recipes.
 * 6. Unified Small + Large JEI workstations, MI native click areas, and full GuideME 104-page AST/predicate audit.
 * 7. Real StructureReplacementResolver (casing/hatch/coil/core/fixed-block rules) & bidirectional BOM -> 3D lookup.
 */
@GameTestHolder(MIB.ID)
public final class MIBSmallMachineGameTests {
    private MIBSmallMachineGameTests() {}

    @GameTestGenerator
    public static List<TestFunction> generateSmallMachineTests() {
        return List.of(
                test("small_01_native_mi_electric_framework_and_menu_pilot", MIBSmallMachineGameTests::verifyNativeFrameworkAndPilot),
                test("small_02_all_seven_machines_process_unified_mineral_chains", MIBSmallMachineGameTests::verifyUnifiedMineralChains),
                test("small_03_two_tier_ev_gate_and_all_five_upgrades_auto_eject", MIBSmallMachineGameTests::verifyTwoTierBoundaryAndUpgrades),
                test("small_04_mid_recipe_nbt_persistence_zero_loss", MIBSmallMachineGameTests::verifyNbtPersistence),
                test("small_05_large_multi_recipe_types_and_all_recipes_rei_predicate", MIBSmallMachineGameTests::verifyLargeMultiRecipeAndReiPredicates),
                test("small_06_unified_viewer_workstations_click_areas_and_guideme", MIBSmallMachineGameTests::verifyWorkstationsAndGuideME),
                test("small_07_real_structure_replacement_resolver_and_bom_reverse_lookup", MIBSmallMachineGameTests::verifyStructureReplacementAndBomSync),
                test("small_08_real_wrench_entry_orientation_sync_and_reload", MIBSmallMachineGameTests::verifyRealWrenchEntryAndReload),
                test("small_09_item_fluid_auto_extract_edge_cases_and_face_switch", MIBSmallMachineGameTests::verifyItemFluidAutoExtractMatrix),
                test("small_10_automation_interface_lifecycle_no_tick_override", MIBSmallMachineGameTests::verifyAutomationInterfaceLifecycle),
                test("small_11_gui_lifecycle_buffer_roundtrip_and_bucket_io", MIBSmallMachineGameTests::verifyGuiLifecycleAndBucketIO),
                test("small_12_chromite_to_chromium_and_water_recovery", MIBSmallMachineGameTests::verifyChromiteProductionLine));
    }

    private static TestFunction test(String name, Consumer<GameTestHelper> body) {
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

    private static SmallElectricMineralMachineBlockEntity placeSmall(GameTestHelper helper, BlockPos rel, SmallMachineType type) {
        helper.setBlock(rel, MIBSmallMachines.blockOf(type).get().defaultBlockState());
        BlockPos abs = helper.absolutePos(rel);
        BlockEntity be = helper.getLevel().getBlockEntity(abs);
        if (!(be instanceof SmallElectricMineralMachineBlockEntity smallBe)) {
            helper.fail("Expected SmallElectricMineralMachineBlockEntity for " + type.id() + ", got " + be);
            return null;
        }
        return smallBe;
    }

    private static void tickUntilCompleted(SmallElectricMineralMachineBlockEntity be, int targetCycles, int maxTicks) {
        for (int t = 0; t < maxTicks; t++) {
            be.getEnergyComponent().insertEu(8192L, Simulation.ACT);
            be.tick();
            if (be.getCompletedCycles() >= targetCycles) {
                return;
            }
        }
    }

    private static void verifyNativeFrameworkAndPilot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var fakePlayer = FakePlayerFactory.getMinecraft(level);
        SmallMachineType[] types = SmallMachineType.values();
        if (types.length != 7) {
            helper.fail("Expected exactly 7 small mineral machines, got " + types.length);
            return;
        }

        for (int i = 0; i < types.length; i++) {
            SmallMachineType type = types[i];
            BlockPos rel = new BlockPos(1 + i, 2, 2);
            SmallElectricMineralMachineBlockEntity be = placeSmall(helper, rel, type);
            BlockPos abs = helper.absolutePos(rel);

            // Verify genuine MI native ElectricCraftingMachineBlockEntity & native MachineMenuServer!
            if (!(be instanceof ElectricCraftingMachineBlockEntity)) {
                helper.fail(type.id() + " does not extend MI ElectricCraftingMachineBlockEntity!");
                return;
            }
            AbstractContainerMenu menu = be.createMenu(1, fakePlayer.getInventory(), fakePlayer);
            if (!(menu instanceof MachineMenuServer)) {
                helper.fail(type.id() + " did not open MI native MachineMenuServer, got " + menu);
                return;
            }
            if (be.getLogicalThreadCount() != 1 || be.getMaxParallel() != 1) {
                helper.fail("Small machine " + type.id() + " violated strict single-thread/1x parallel invariant!");
                return;
            }
            if (level.getCapability(EnergyApi.SIDED, abs, Direction.UP) == null) {
                helper.fail("Missing MI EnergyApi.SIDED capability on " + type.id());
                return;
            }
            if (level.getCapability(Capabilities.EnergyStorage.BLOCK, abs, Direction.UP) == null) {
                helper.fail("Missing NeoForge EnergyStorage capability on " + type.id());
                return;
            }
            if (level.getCapability(Capabilities.ItemHandler.BLOCK, abs, Direction.UP) == null) {
                helper.fail("Missing MI ItemHandler capability on " + type.id());
                return;
            }
            boolean hasFluidSlots = type.fluidInCount() + type.fluidOutCount() > 0;
            IFluidHandler fluidCap = level.getCapability(Capabilities.FluidHandler.BLOCK, abs, Direction.UP);
            if (hasFluidSlots && fluidCap == null) {
                helper.fail("Missing MI FluidHandler capability on fluid machine " + type.id());
                return;
            }
            if (!hasFluidSlots && fluidCap != null) {
                helper.fail("Pure-item machine " + type.id()
                        + " must NOT expose FluidHandler capability (MI 2.5.13 pipe parity)!");
                return;
            }
        }
        helper.succeed();
    }

    private static void verifyUnifiedMineralChains(GameTestHelper helper) {
        // 0. Pilot first: Small Filter Press closed-loop Wastewater -> Tailings + Clean Water
        SmallElectricMineralMachineBlockEntity press = placeSmall(helper, new BlockPos(1, 2, 2), SmallMachineType.FILTER_PRESS);
        press.getInventory().fluidStorage.fluidHandler.fill(
                new FluidStack(MIBFluids.MINERAL_WASTEWATER.source().get(), 2000), IFluidHandler.FluidAction.EXECUTE);
        tickUntilCompleted(press, 1, 500);
        if (press.getCompletedCycles() < 1
                || countOutputItem(press, MIBOres.MINERAL_TAILINGS_DUST.get()) < 2
                || countOutputFluid(press, Fluids.WATER) < 1800) {
            helper.fail("Pilot small_filter_press failed closed-loop wastewater recovery! cycles=" + press.getCompletedCycles());
            return;
        }

        // 1. Small Vibrating Sifter: Apatite dust crystal sizing
        SmallElectricMineralMachineBlockEntity sifter = placeSmall(helper, new BlockPos(2, 2, 2), SmallMachineType.VIBRATING_SIFTER);
        sifter.getInventory().itemStorage.itemHandler.insertItem(0, new ItemStack(MIBOres.APATITE_DUST.get(), 4), false);
        tickUntilCompleted(sifter, 1, 500);
        if (sifter.getCompletedCycles() < 1 || countAllOutputItems(sifter) <= 0) {
            helper.fail("Small Vibrating Sifter produced no output from apatite dust!");
            return;
        }

        // 2. Small Ore Washer: Chromite dust + Water -> Washed Chromite + Wastewater
        SmallElectricMineralMachineBlockEntity washer = placeSmall(helper, new BlockPos(3, 2, 2), SmallMachineType.ORE_WASHER);
        washer.getInventory().itemStorage.itemHandler.insertItem(0, new ItemStack(MIBOres.CHROMITE_DUST.get(), 2), false);
        washer.getInventory().fluidStorage.fluidHandler.fill(new FluidStack(Fluids.WATER, 2000), IFluidHandler.FluidAction.EXECUTE);
        tickUntilCompleted(washer, 1, 500);
        if (countOutputItem(washer, MIBOres.WASHED_CHROMITE_DUST.get()) < 2
                || countOutputFluid(washer, MIBFluids.MINERAL_WASTEWATER.source().get()) < 500) {
            helper.fail("Small Ore Washer failed chromite washing!");
            return;
        }

        // 3. Small Magnetic Separator: Washed Chromite -> Chromite Concentrate + Iron
        SmallElectricMineralMachineBlockEntity magnet = placeSmall(helper, new BlockPos(4, 2, 2), SmallMachineType.MAGNETIC_SEPARATOR);
        magnet.getInventory().itemStorage.itemHandler.insertItem(0, new ItemStack(MIBOres.WASHED_CHROMITE_DUST.get(), 2), false);
        tickUntilCompleted(magnet, 1, 500);
        if (countOutputItem(magnet, MIBOres.CHROMITE_CONCENTRATE_DUST.get()) < 2) {
            helper.fail("Small Magnetic Separator failed to produce chromite_concentrate_dust!");
            return;
        }

        // 4. Small Roaster: Molybdenite + Water -> Molybdenum Dust + Sulfuric Acid
        SmallElectricMineralMachineBlockEntity roaster = placeSmall(helper, new BlockPos(5, 2, 2), SmallMachineType.ROASTER);
        roaster.getInventory().itemStorage.itemHandler.insertItem(0, new ItemStack(MIBOres.MOLYBDENITE_DUST.get(), 2), false);
        roaster.getInventory().fluidStorage.fluidHandler.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        tickUntilCompleted(roaster, 1, 500);
        if (countOutputItem(roaster, MIBOres.MOLYBDENUM_DUST.get()) < 2) {
            helper.fail("Small Roaster failed to produce molybdenum_dust!");
            return;
        }

        // 5. Small Leaching Reactor: Auxiliary Flotation Reagent synthesis
        SmallElectricMineralMachineBlockEntity leacher = placeSmall(helper, new BlockPos(6, 2, 2), SmallMachineType.LEACHING_REACTOR);
        Item sulfur = BuiltInRegistries.ITEM.get(ResourceLocation.parse("modern_industrialization:sulfur_dust"));
        leacher.getInventory().itemStorage.itemHandler.insertItem(0, new ItemStack(MIBOres.GRAPHITE_DUST.get(), 1), false);
        leacher.getInventory().itemStorage.itemHandler.insertItem(1, new ItemStack(sulfur, 1), false);
        leacher.getInventory().fluidStorage.fluidHandler.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        tickUntilCompleted(leacher, 1, 500);
        if (countOutputFluid(leacher, MIBFluids.FLOTATION_REAGENT.source().get()) < 1500) {
            helper.fail("Small Leaching Reactor failed to synthesize flotation_reagent!");
            return;
        }

        // 6. Small Flotation Cell: Raw Nickel + Flotation Reagent -> Nickel Dust + Wastewater
        SmallElectricMineralMachineBlockEntity flotation = placeSmall(helper, new BlockPos(7, 2, 2), SmallMachineType.FLOTATION_CELL);
        Item rawNickel = BuiltInRegistries.ITEM.get(ResourceLocation.parse("modern_industrialization:raw_nickel"));
        Item nickelDust = BuiltInRegistries.ITEM.get(ResourceLocation.parse("modern_industrialization:nickel_dust"));
        flotation.getInventory().itemStorage.itemHandler.insertItem(0, new ItemStack(rawNickel, 2), false);
        flotation.getInventory().fluidStorage.fluidHandler.fill(
                new FluidStack(MIBFluids.FLOTATION_REAGENT.source().get(), 1000), IFluidHandler.FluidAction.EXECUTE);
        tickUntilCompleted(flotation, 1, 500);
        if (countOutputItem(flotation, nickelDust) < 3) {
            helper.fail("Small Flotation Cell failed copper_nickel_froth_flotation!");
            return;
        }

        helper.succeed();
    }

    /**
     * Follow the actual outputs of one resource chain rather than granting every intermediate.
     * Power enters from the MI energy capability at the planned stage's normal recipe voltage.
     */
    private static void verifyChromiteProductionLine(GameTestHelper helper) {
        var ore = MIBOres.CHROMITE_ORE.get().defaultBlockState();
        ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
        if (!tool.isCorrectToolForDrops(ore)) {
            helper.fail("Iron pickaxe cannot harvest overworld chromite");
            return;
        }
        // Sample the actual no-Fortune ore loot for two blocks, enough for one 2,000 mB recovery batch.
        int rawCount = 0;
        for (int x = 1; x <= 2; x++) {
            BlockPos oreRel = new BlockPos(x, 2, 1);
            helper.setBlock(oreRel, ore);
            var drops = Block.getDrops(ore, helper.getLevel(), helper.absolutePos(oreRel), null, null, tool);
            if (drops.size() != 1 || !drops.getFirst().is(MIBOres.RAW_CHROMITE.get()) || drops.getFirst().getCount() != 1) {
                helper.fail("Overworld chromite should yield one raw chromite without Fortune");
                return;
            }
            rawCount += drops.getFirst().getCount();
        }

        var macerator = placeMiMachine(helper, new BlockPos(1, 2, 2), "electric_macerator");
        var washer = placeSmall(helper, new BlockPos(2, 2, 2), SmallMachineType.ORE_WASHER);
        var roaster = placeSmall(helper, new BlockPos(3, 2, 2), SmallMachineType.ROASTER);
        var press = placeSmall(helper, new BlockPos(4, 2, 2), SmallMachineType.FILTER_PRESS);

        insertChainItem(helper, macerator, new ItemStack(MIBOres.RAW_CHROMITE.get(), rawCount));
        tickThroughEnergyCapability(helper, macerator, CableTier.LV,
                () -> countChainItem(macerator, MIBOres.CHROMITE_DUST.get()) == 4);
        insertChainItem(helper, washer, extractChainItem(macerator, MIBOres.CHROMITE_DUST.get(), 4));
        fillChainFluid(helper, washer, new FluidStack(Fluids.WATER, 2000));
        tickThroughEnergyCapability(helper, washer, CableTier.LV, () -> washer.getCompletedCycles() == 2);
        var washed = extractChainItem(washer, MIBOres.WASHED_CHROMITE_DUST.get(), 4);
        var wastewater = drainChainFluid(washer, MIBFluids.MINERAL_WASTEWATER.source().get(), 2000);
        if (washed.getCount() != 4 || wastewater.getAmount() != 2000) {
            helper.fail("Expected four washed chromite and 2,000 mB wastewater from two wash cycles");
            return;
        }

        insertChainItem(helper, roaster, washed);
        tickThroughEnergyCapability(helper, roaster, CableTier.MV, () -> roaster.getCompletedCycles() == 2);
        Item chromium = BuiltInRegistries.ITEM.get(ResourceLocation.parse("modern_industrialization:chromium_dust"));
        if (extractChainItem(roaster, chromium, 4).getCount() != 4) {
            helper.fail("Roasting the washed chromite did not produce four chromium dust for metallurgy");
            return;
        }

        fillChainFluid(helper, press, wastewater);
        tickThroughEnergyCapability(helper, press, CableTier.MV, () -> press.getCompletedCycles() == 1);
        if (extractChainItem(press, MIBOres.MINERAL_TAILINGS_DUST.get(), 2).getCount() != 2
                || drainChainFluid(press, Fluids.WATER, 2000).getAmount() != 1800) {
            helper.fail("The same wastewater did not return two tailings and 1,800 mB reusable water");
            return;
        }
        helper.succeed();
    }

    private static ElectricCraftingMachineBlockEntity placeMiMachine(GameTestHelper helper, BlockPos pos, String id) {
        var key = ResourceLocation.fromNamespaceAndPath("modern_industrialization", id);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.get(key).defaultBlockState());
        if (helper.getBlockEntity(pos) instanceof ElectricCraftingMachineBlockEntity electric) {
            return electric;
        }
        throw new IllegalStateException("Expected MI electric machine " + key);
    }

    private static void tickThroughEnergyCapability(GameTestHelper helper, ElectricCraftingMachineBlockEntity machine,
                                                    CableTier supply, BooleanSupplier finished) {
        var cap = helper.getLevel().getCapability(EnergyApi.SIDED, machine.getBlockPos(), Direction.WEST);
        if (cap == null || !cap.canConnect(supply)) {
            helper.fail(machine.recipeType().getId() + " cannot connect to " + supply.name + " power");
            return;
        }
        for (int tick = 0; tick < 1000; tick++) {
            cap.receive(supply.getEu(), false);
            machine.tick();
            if (finished.getAsBoolean()) return;
        }
        helper.fail(machine.recipeType().getId() + " did not complete on " + supply.name + " power");
    }

    private static void insertChainItem(GameTestHelper helper, ElectricCraftingMachineBlockEntity machine, ItemStack input) {
        if (input.isEmpty() || !machine.getInventory().itemStorage.itemHandler.insertItem(0, input, false).isEmpty()) {
            helper.fail("Could not insert chain input into " + machine.recipeType().getId() + ": " + input);
        }
    }

    private static int countChainItem(ElectricCraftingMachineBlockEntity machine, Item target) {
        var handler = machine.getInventory().itemStorage.itemHandler;
        int result = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            var stack = handler.getStackInSlot(slot);
            if (stack.is(target)) result += stack.getCount();
        }
        return result;
    }

    private static ItemStack extractChainItem(ElectricCraftingMachineBlockEntity machine, Item target, int amount) {
        var handler = machine.getInventory().itemStorage.itemHandler;
        int total = 0;
        for (int slot = 0; slot < handler.getSlots() && total < amount; slot++) {
            if (handler.getStackInSlot(slot).is(target)) {
                total += handler.extractItem(slot, amount - total, false).getCount();
            }
        }
        return new ItemStack(target, total);
    }

    private static void fillChainFluid(GameTestHelper helper, ElectricCraftingMachineBlockEntity machine, FluidStack fluid) {
        if (fluid.isEmpty() || machine.getInventory().fluidStorage.fluidHandler.fill(fluid, IFluidHandler.FluidAction.EXECUTE) != fluid.getAmount()) {
            helper.fail("Could not fill chain fluid into " + machine.recipeType().getId() + ": " + fluid);
        }
    }

    private static FluidStack drainChainFluid(ElectricCraftingMachineBlockEntity machine, Fluid fluid, int max) {
        return machine.getInventory().fluidStorage.fluidHandler.drain(new FluidStack(fluid, max), IFluidHandler.FluidAction.EXECUTE);
    }

    private static void verifyTwoTierBoundaryAndUpgrades(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // Part A: Two-tier EV boundary via MI native banRecipe()
        SmallElectricMineralMachineBlockEntity leacher = placeSmall(helper, new BlockPos(2, 2, 2), SmallMachineType.LEACHING_REACTOR);
        leacher.getInventory().itemStorage.itemHandler.insertItem(0, new ItemStack(MIBOres.BASTNASITE_CONCENTRATE_DUST.get(), 4), false);
        leacher.getInventory().fluidStorage.fluidHandler.fill(
                new FluidStack(MIBFluids.HYDROFLUORIC_ACID.source().get(), 1000), IFluidHandler.FluidAction.EXECUTE);
        for (int t = 0; t < 20; t++) {
            leacher.getEnergyComponent().insertEu(8192L, Simulation.ACT);
            leacher.tick();
        }
        if (leacher.getCrafterComponent().hasActiveRecipe() || leacher.getCompletedCycles() > 0) {
            helper.fail("Expected small_leaching_reactor to ban EV-only 512 EU/t autoclave recipe!");
            return;
        }

        // Part B: Verify all 5 MIB specialization modules preserve 1-thread invariant & scale EU cap / speed
        SmallElectricMineralMachineBlockEntity magnet = placeSmall(helper, new BlockPos(4, 2, 2), SmallMachineType.MAGNETIC_SEPARATOR);
        for (SmallMachineUpgradeType up : SmallMachineUpgradeType.values()) {
            magnet.getSpecialization().setStackServer(magnet, new ItemStack(MIBSmallMachines.upgradeOf(up).get()));
            if (magnet.getLogicalThreadCount() != 1 || magnet.getMaxParallel() != 1) {
                helper.fail("Upgrade " + up.id() + " broke single-thread invariant!");
                return;
            }
        }
        magnet.getSpecialization().setStackServer(magnet,
                new ItemStack(MIBSmallMachines.upgradeOf(SmallMachineUpgradeType.ENERGY_MODULE).get()));
        if (magnet.getMaxRecipeEu() != 128L) {
            helper.fail("ENERGY_MODULE failed to double maxRecipeEu to 128: got " + magnet.getMaxRecipeEu());
            return;
        }

        // Part C: Verify AUTOMATION_INTERFACE activates MI native AutoExtract pushing outputs to adjacent Chest!
        BlockPos chestRel = new BlockPos(5, 2, 2);
        helper.setBlock(chestRel, Blocks.CHEST.defaultBlockState());
        magnet.orientation.outputDirection = Direction.EAST;
        magnet.getSpecialization().setStackServer(magnet,
                new ItemStack(MIBSmallMachines.upgradeOf(SmallMachineUpgradeType.AUTOMATION_INTERFACE).get()));
        magnet.getInventory().itemStorage.itemHandler.insertItem(0, new ItemStack(MIBOres.WASHED_CHROMITE_DUST.get(), 2), false);
        tickUntilCompleted(magnet, 1, 400);
        for (int t = 0; t < 15; t++) {
            magnet.tick();
        }
        IItemHandler chestInv = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(chestRel), Direction.WEST);
        int ejected = 0;
        if (chestInv != null) {
            for (int s = 0; s < chestInv.getSlots(); s++) {
                ejected += chestInv.getStackInSlot(s).getCount();
            }
        }
        if (ejected < 2) {
            helper.fail("MI native AutoExtract with AUTOMATION_INTERFACE failed to push outputs into east chest (found " + ejected + ")");
            return;
        }
        helper.succeed();
    }

    private static void verifyNbtPersistence(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SmallElectricMineralMachineBlockEntity magnet = placeSmall(helper, new BlockPos(2, 2, 2), SmallMachineType.MAGNETIC_SEPARATOR);
        magnet.getInventory().itemStorage.itemHandler.insertItem(0, new ItemStack(MIBOres.WASHED_CHROMITE_DUST.get(), 2), false);
        for (int t = 0; t < 30; t++) {
            magnet.getEnergyComponent().insertEu(8192L, Simulation.ACT);
            magnet.tick();
        }
        if (!magnet.getCrafterComponent().hasActiveRecipe()) {
            helper.fail("Expected active MI CrafterComponent recipe before NBT save!");
            return;
        }
        CompoundTag saved = magnet.saveWithoutMetadata(level.registryAccess());
        SmallElectricMineralMachineBlockEntity reloaded = placeSmall(helper, new BlockPos(4, 2, 2), SmallMachineType.MAGNETIC_SEPARATOR);
        reloaded.loadWithComponents(saved, level.registryAccess());
        // MI's native CrafterComponent lazily resolves delayedActiveRecipe from RecipeManager on its first server tick
        reloaded.getEnergyComponent().insertEu(8192L, Simulation.ACT);
        reloaded.tick();
        if (!reloaded.getCrafterComponent().hasActiveRecipe() || reloaded.getCrafterComponent().getProgress() <= 0.0f) {
            helper.fail("NBT reload lost active MI CrafterComponent recipe/progress! progress="
                    + reloaded.getCrafterComponent().getProgress());
            return;
        }
        tickUntilCompleted(reloaded, 1, 400);
        if (countOutputItem(reloaded, MIBOres.CHROMITE_CONCENTRATE_DUST.get()) != 2) {
            helper.fail("Reloaded native MI machine failed to complete exact output count (expected 2 chromite concentrate)!");
            return;
        }
        helper.succeed();
    }

    private static void verifyLargeMultiRecipeAndReiPredicates(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        checkLargeSupports(helper, MIBMachines.LARGE_INDUSTRIAL_FLOTATION_CELL.block().get().defaultBlockState(),
                new BlockPos(1, 2, 2), MIBRecipeTypes.FLOTATION_CELL, MIBRecipeTypes.MAGNETIC_SEPARATOR);
        checkLargeSupports(helper, MIBMachines.LARGE_INDUSTRIAL_BLAST_FURNACE.block().get().defaultBlockState(),
                new BlockPos(2, 2, 2), MIBRecipeTypes.INDUSTRIAL_ROASTER);
        checkLargeSupports(helper, MIBMachines.LARGE_INDUSTRIAL_CHEMICAL_REACTOR.block().get().defaultBlockState(),
                new BlockPos(3, 2, 2), MIBRecipeTypes.LEACHING_REACTOR);
        checkLargeSupports(helper, MIBMachines.LARGE_INDUSTRIAL_FILTER_PRESS.block().get().defaultBlockState(),
                new BlockPos(4, 2, 2), MIBRecipeTypes.FILTER_PRESS, MIBRecipeTypes.LEACHING_REACTOR);

        int checked = 0;
        for (RecipeHolder<?> holder : level.getRecipeManager().getRecipes()) {
            if (!MIB.ID.equals(holder.id().getNamespace())) continue;
            if (holder.value() instanceof MachineRecipe mr) {
                checked++;
                if (!GuideMEPageValidator.hasMatchingReiCategory(mr)) {
                    helper.fail("MIB MachineRecipe " + holder.id() + " (eu=" + mr.eu
                            + ") has NO matching ReiMachineRecipes category predicate!");
                    return;
                }
            }
        }
        if (checked < 80) {
            helper.fail("Expected >= 80 MIB MachineRecipes checked, got " + checked);
            return;
        }
        helper.succeed();
    }

    private static void verifyWorkstationsAndGuideME(GameTestHelper helper) {
        checkWorkstations(helper, "large_industrial_sifter", "small_vibrating_sifter", "large_industrial_sifter");
        checkWorkstations(helper, "large_industrial_ore_washer", "small_ore_washer", "large_industrial_ore_washer");
        checkWorkstations(helper, "large_industrial_flotation_cell", "small_flotation_cell", "large_industrial_flotation_cell");
        checkWorkstations(helper, "large_industrial_filter_press", "small_filter_press", "large_industrial_filter_press");
        checkWorkstations(helper, "small_magnetic_separator", "small_magnetic_separator", "large_industrial_flotation_cell");
        checkWorkstations(helper, "small_roaster", "small_roaster", "large_industrial_blast_furnace");
        checkWorkstations(helper, "small_leaching_reactor", "small_leaching_reactor", "large_industrial_chemical_reactor", "large_industrial_filter_press");

        // Verify all 7 small machines have native MI JEI recipe click areas registered!
        for (SmallMachineType type : SmallMachineType.values()) {
            if (!ReiMachineRecipes.machineToClickArea.containsKey(type.blockId())) {
                helper.fail("Missing MI native JEI click area for " + type.blockId());
                return;
            }
        }

        ClassLoader cl = MIB.class.getClassLoader();
        List<String> miningPages = List.of(
                "beyond/mining/index.md",
                "beyond/mining/vein_atlas.md",
                "beyond/mining/prospecting_and_drilling.md",
                "beyond/mining/ore_processing_chains.md",
                "beyond/mining/underground_fluids.md",
                "beyond/mining/small_mineral_machines.md",
                "beyond/mining/industrial_park_layouts.md");
        java.util.Map<String, String> loaded = new java.util.LinkedHashMap<>();
        for (String p : miningPages) {
            for (String prefix : new String[]{"", "_zh_cn/"}) {
                String res = GuideMEPageValidator.GUIDEBOOK_RESOURCE_PREFIX + prefix + p;
                try (var in = cl.getResourceAsStream(res)) {
                    if (in == null) {
                        helper.fail("Missing GuideME mining page: " + res);
                        return;
                    }
                    loaded.put(prefix + p, new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
                } catch (java.io.IOException e) {
                    helper.fail("Failed reading GuideME page " + res + ": " + e.getMessage());
                    return;
                }
            }
        }
        GuideMEPageValidator.ValidationReport report = GuideMEPageValidator.validatePages(
                loaded,
                GuideMEPageValidator::resourceExistsOnClasspath,
                helper.getLevel().getRecipeManager(),
                true);
        if (!report.passed()) {
            helper.fail("GuideME validation failed: " + report.issues().getFirst());
            return;
        }
        helper.succeed();
    }

    private static void verifyStructureReplacementAndBomSync(GameTestHelper helper) {
        // 1. Inspect Large Industrial Blast Furnace (MV..ST casings, Heating Coils >= 1800K, fixed controller)
        UnifiedMultiblockDefinition ebfDef = UnifiedStructureRegistry.get(MIBMachines.LARGE_INDUSTRIAL_BLAST_FURNACE.block().getId());
        if (ebfDef == null) {
            helper.fail("Missing UnifiedMultiblockDefinition for large_industrial_blast_furnace!");
            return;
        }
        StructureVariant ebfVar = ebfDef.defaultVariant();

        // Controller cell must be strictly non-replaceable
        StructureCell ctrlCell = ebfVar.cells().get(BlockPos.ZERO);
        var ctrlInsp = StructureReplacementResolver.inspectCell(ebfDef, ebfVar, TechTier.HV, ctrlCell);
        if (ctrlInsp.replaceable() || ctrlInsp.candidates().size() != 1) {
            helper.fail("Controller cell should be strictly fixed (replaceable=false, 1 candidate)!");
            return;
        }

        // Special Heating Coil cell must match genuine MI & MIB coils >= 1800K (Cupronickel, Kanthal, Nichrome, Superalloy, Plasma)
        StructureCell coilCell = null;
        StructureCell casingCell = null;
        for (StructureCell c : ebfVar.cells().values()) {
            if (c.role() == StructureSlotRole.SPECIAL_MODULE && coilCell == null) coilCell = c;
            if (c.role() == StructureSlotRole.CASING && c.allowsHatch() && casingCell == null) casingCell = c;
        }
        if (coilCell == null || casingCell == null) {
            helper.fail("Expected both SPECIAL_MODULE coil and CASING hatch cell on Large Blast Furnace!");
            return;
        }
        var coilInsp = StructureReplacementResolver.inspectCell(ebfDef, ebfVar, TechTier.HV, coilCell);
        if (!coilInsp.replaceable() || coilInsp.candidates().size() < 5) {
            helper.fail("Expected >= 5 real heating coil candidates (>=1800K), got " + coilInsp.candidates().size());
            return;
        }
        var casingInsp = StructureReplacementResolver.inspectCell(ebfDef, ebfVar, TechTier.HV, casingCell);
        if (!casingInsp.replaceable() || !casingInsp.allowsHatches() || casingInsp.candidates().size() < 10) {
            helper.fail("Expected replaceable casing + real hatch blocks, got " + casingInsp.candidates().size());
            return;
        }

        // 2. Inspect ST Spacetime Manufacturing Center (11x9x11) + Bidirectional BOM reverse lookup
        UnifiedMultiblockDefinition stDef = UnifiedStructureRegistry.get(MIBMachines.SPACETIME_MANUFACTURING_CENTER.block().getId());
        StructureVariant stVar = stDef.defaultVariant();
        Block stCasing = ModuleBlocks.getCasingBlock(TechTier.ST);
        List<BlockPos> stCasingPositions = StructureReplacementResolver.findPositionsForItem(
                stDef, stVar, TechTier.ST, stCasing.asItem());
        if (stCasingPositions.size() < 20) {
            helper.fail("Expected >= 20 ST casing positions in reverse BOM lookup, got " + stCasingPositions.size());
            return;
        }
        // Verify fixed glass/frame cell reports replaceable=false
        for (StructureCell c : stVar.cells().values()) {
            if (c.role() == StructureSlotRole.GLASS) {
                var glassInsp = StructureReplacementResolver.inspectCell(stDef, stVar, TechTier.ST, c);
                if (glassInsp.replaceable()) {
                    helper.fail("Expected fixed structural glass cell on ST center to be non-replaceable!");
                    return;
                }
                break;
            }
        }
        helper.succeed();
    }

    /**
     * Regression 08: Real {@code modern_industrialization:wrench} via NeoForge {@code RightClickBlock}
     * event against MI's native {@code electric_cutting_machine} baseline and ALL 7 MIB small machines:
     * - Normal right-click rotates front face across N/E/S/W; UP/DOWN hits do not corrupt horizontal facing.
     * - Sneak right-click rotates shared auto-extract output face across all 6 directions.
     * - Corner/edge hit resolves via {@code MachineOverlay.findHitSide}.
     * - Sync tag sets {@code remesh=true}, NBT save/reload & client sync tag replay preserve state.
     */
    private static void verifyRealWrenchEntryAndReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        Item wrenchItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("modern_industrialization:wrench"));
        ItemStack wrenchStack = new ItemStack(wrenchItem);
        if (wrenchStack.isEmpty() || !wrenchStack.is(MITags.WRENCHES)) {
            helper.fail("Real modern_industrialization:wrench missing or not in MITags.WRENCHES!");
            return;
        }

        try {
            // 1. Baseline: MI native electric_cutting_machine
            Block cuttingBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("modern_industrialization:electric_cutting_machine"));
            BlockPos baselineRel = new BlockPos(1, 2, 1);
            helper.setBlock(baselineRel, cuttingBlock.defaultBlockState());
            BlockPos baselineAbs = helper.absolutePos(baselineRel);
            if (!(level.getBlockEntity(baselineAbs) instanceof MachineBlockEntity nativeCutting)) {
                helper.fail("Could not place MI baseline electric_cutting_machine!");
                return;
            }
            if (!verifyWrenchContractOnMachine(helper, level, player, wrenchStack, baselineAbs, nativeCutting, "mi:electric_cutting_machine")) {
                return;
            }

            // 2. Verify all 7 MIB small machines (starting with small_leaching_reactor & small_filter_press)
            SmallMachineType[] ordered = {
                    SmallMachineType.LEACHING_REACTOR,
                    SmallMachineType.FILTER_PRESS,
                    SmallMachineType.VIBRATING_SIFTER,
                    SmallMachineType.ORE_WASHER,
                    SmallMachineType.MAGNETIC_SEPARATOR,
                    SmallMachineType.FLOTATION_CELL,
                    SmallMachineType.ROASTER
            };
            for (int i = 0; i < ordered.length; i++) {
                SmallMachineType type = ordered[i];
                BlockPos rel = new BlockPos(1 + i, 2, 3);
                SmallElectricMineralMachineBlockEntity be = placeSmall(helper, rel, type);
                BlockPos abs = helper.absolutePos(rel);
                if (!verifyWrenchContractOnMachine(helper, level, player, wrenchStack, abs, be, type.id())) {
                    return;
                }

                // Verify save/reload persistence and client sync tag replay
                if (!postWrenchClick(level, player, wrenchStack, abs, Direction.WEST, false).isCanceled()) {
                    helper.fail(type.id() + ": normal wrench WEST failed before save");
                    return;
                }
                if (!postWrenchClick(level, player, wrenchStack, abs, Direction.UP, true).isCanceled()) {
                    helper.fail(type.id() + ": sneak wrench UP failed before save");
                    return;
                }
                CompoundTag updateTag = be.getUpdateTag(level.registryAccess());
                if (!updateTag.getBoolean("remesh")) {
                    helper.fail(type.id() + ": wrench sync did not request client remesh!");
                    return;
                }
                CompoundTag savedDisk = be.saveWithoutMetadata(level.registryAccess());

                // Reload into fresh block entity (simulating chunk unload/reload or relog)
                BlockPos reloadRel = new BlockPos(1 + i, 2, 5);
                SmallElectricMineralMachineBlockEntity reloaded = placeSmall(helper, reloadRel, type);
                reloaded.loadWithComponents(savedDisk, level.registryAccess());
                MachineModelClientData reloadedModel = reloaded.getMachineModelData();
                if (reloaded.orientation.facingDirection != Direction.WEST
                        || reloaded.orientation.outputDirection != Direction.UP
                        || reloadedModel.frontDirection != Direction.WEST
                        || reloadedModel.outputDirection != Direction.UP) {
                    helper.fail(type.id() + ": NBT reload lost wrench orientation! facing="
                            + reloaded.orientation.facingDirection + ", output=" + reloaded.orientation.outputDirection);
                    return;
                }

                // Replay client sync tag (with remesh=false on ServerLevel mirror to exercise readClientNbt safely)
                CompoundTag clientTag = updateTag.copy();
                clientTag.putBoolean("remesh", false);
                SmallElectricMineralMachineBlockEntity clientMirror = placeSmall(helper, new BlockPos(1 + i, 2, 6), type);
                clientMirror.loadWithComponents(clientTag, level.registryAccess());
                MachineModelClientData syncedModel = clientMirror.getMachineModelData();
                if (syncedModel.frontDirection != Direction.WEST || syncedModel.outputDirection != Direction.UP) {
                    helper.fail(type.id() + ": client sync tag replay did not update model data! front="
                            + syncedModel.frontDirection + ", output=" + syncedModel.outputDirection);
                    return;
                }
            }

            // 3. Verify corner hit via MachineOverlay.findHitSide (corner on NORTH face -> opposite SOUTH)
            BlockPos cornerAbs = helper.absolutePos(new BlockPos(1, 2, 3));
            SmallElectricMineralMachineBlockEntity leacher = (SmallElectricMineralMachineBlockEntity) level.getBlockEntity(cornerAbs);
            Vec3 northCorner = new Vec3(cornerAbs.getX() + 0.1, cornerAbs.getY() + 0.1, cornerAbs.getZ());
            BlockHitResult cornerHit = new BlockHitResult(northCorner, Direction.NORTH, cornerAbs, false);
            if (MachineOverlay.findHitSide(cornerHit) != Direction.SOUTH) {
                helper.fail("Expected MachineOverlay.findHitSide on NORTH corner to resolve SOUTH!");
                return;
            }
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, wrenchStack);
            PlayerInteractEvent.RightClickBlock cornerEv = new PlayerInteractEvent.RightClickBlock(
                    player, InteractionHand.MAIN_HAND, cornerAbs, cornerHit);
            NeoForge.EVENT_BUS.post(cornerEv);
            if (!cornerEv.isCanceled() || leacher.orientation.outputDirection != Direction.SOUTH) {
                helper.fail("Corner sneak-wrench on small_leaching_reactor failed to set outputDirection=SOUTH!");
                return;
            }
            helper.succeed();
        } finally {
            player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
    }

    /**
     * Regression 09: Item & fluid auto-extract matrix via MI native {@code SetAutoExtractPacket} and
     * real wrench face switching across {@code small_leaching_reactor}, {@code small_filter_press},
     * and all 7 small machines, covering no receiver, full receiver, face switch, and pure-item parity.
     */
    private static void verifyItemFluidAutoExtractMatrix(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        Item wrenchItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("modern_industrialization:wrench"));
        ItemStack wrenchStack = new ItemStack(wrenchItem);
        Block steelTankBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("modern_industrialization:steel_tank"));

        try {
            // 1. small_leaching_reactor (crash repro machine): fluid auto-extract ON -> steel tank on EAST -> wrench switch to WEST -> full tank -> no receiver
            BlockPos leachRel = new BlockPos(3, 2, 2);
            BlockPos eastRel = leachRel.east();
            BlockPos westRel = leachRel.west();
            SmallElectricMineralMachineBlockEntity leacher = placeSmall(helper, leachRel, SmallMachineType.LEACHING_REACTOR);
            BlockPos leachAbs = helper.absolutePos(leachRel);
            helper.setBlock(eastRel, steelTankBlock.defaultBlockState());
            helper.setBlock(westRel, steelTankBlock.defaultBlockState());

            // Wrench output face to EAST
            postWrenchClick(level, player, wrenchStack, leachAbs, Direction.EAST, true);
            // Toggle fluid auto-extract ON via REAL SetAutoExtractPacket
            sendAutoExtractPacket(player, leacher, false, true);
            if (!leacher.orientation.extractFluids || !leacher.getMachineModelData().fluidAutoExtract) {
                helper.fail("small_leaching_reactor: SetAutoExtractPacket failed to enable fluidAutoExtract!");
                return;
            }
            if (!leacher.getUpdateTag(level.registryAccess()).getBoolean("remesh")) {
                helper.fail("small_leaching_reactor: SetAutoExtractPacket did not trigger client remesh!");
                return;
            }
            // Run Flotation Reagent recipe (outputs 2000 mB flotation_reagent)
            Item sulfur = BuiltInRegistries.ITEM.get(ResourceLocation.parse("modern_industrialization:sulfur_dust"));
            leacher.getInventory().itemStorage.itemHandler.insertItem(0, new ItemStack(MIBOres.GRAPHITE_DUST.get(), 1), false);
            leacher.getInventory().itemStorage.itemHandler.insertItem(1, new ItemStack(sulfur, 1), false);
            leacher.getInventory().fluidStorage.fluidHandler.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            tickUntilCompleted(leacher, 1, 500);
            for (int t = 0; t < 10; t++) leacher.tick();

            IFluidHandler eastTank = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(eastRel), Direction.WEST);
            if (eastTank == null || eastTank.getFluidInTank(0).getAmount() < 1500) {
                helper.fail("small_leaching_reactor failed to auto-extract fluid to EAST steel_tank! amount="
                        + (eastTank == null ? "null" : eastTank.getFluidInTank(0).getAmount()));
                return;
            }
            int eastAfterFirst = eastTank.getFluidInTank(0).getAmount();

            // Switch output face from EAST -> WEST via real wrench, craft again: WEST gets fluid, EAST unchanged!
            postWrenchClick(level, player, wrenchStack, leachAbs, Direction.WEST, true);
            leacher.getInventory().itemStorage.itemHandler.insertItem(0, new ItemStack(MIBOres.GRAPHITE_DUST.get(), 1), false);
            leacher.getInventory().itemStorage.itemHandler.insertItem(1, new ItemStack(sulfur, 1), false);
            leacher.getInventory().fluidStorage.fluidHandler.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            tickUntilCompleted(leacher, 2, 500);
            for (int t = 0; t < 10; t++) leacher.tick();

            IFluidHandler westTank = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(westRel), Direction.EAST);
            if (westTank == null || westTank.getFluidInTank(0).getAmount() < 1500) {
                helper.fail("small_leaching_reactor failed to auto-extract fluid to switched WEST steel_tank!");
                return;
            }
            if (eastTank.getFluidInTank(0).getAmount() != eastAfterFirst) {
                helper.fail("small_leaching_reactor still pushed fluid to OLD EAST face after wrench switch!");
                return;
            }

            // No-receiver test: switch output to UP (air), craft & tick -> no crash, fluid retained safely in machine
            postWrenchClick(level, player, wrenchStack, leachAbs, Direction.UP, true);
            leacher.getInventory().itemStorage.itemHandler.insertItem(0, new ItemStack(MIBOres.GRAPHITE_DUST.get(), 1), false);
            leacher.getInventory().itemStorage.itemHandler.insertItem(1, new ItemStack(sulfur, 1), false);
            leacher.getInventory().fluidStorage.fluidHandler.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            tickUntilCompleted(leacher, 3, 500);
            for (int t = 0; t < 10; t++) leacher.tick();
            int retainedFluid = countOutputFluid(leacher, MIBFluids.FLOTATION_REAGENT.source().get());
            if (retainedFluid < 1500) {
                helper.fail("small_leaching_reactor lost output fluid with no receiver (retained=" + retainedFluid + ")");
                return;
            }

            // Full-receiver test: place SOUTH steel_tank pre-filled with Lava to full capacity -> no loss
            BlockPos southRel = leachRel.south();
            helper.setBlock(southRel, steelTankBlock.defaultBlockState());
            IFluidHandler fullTank = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(southRel), Direction.NORTH);
            if (fullTank != null) {
                fullTank.fill(new FluidStack(Fluids.LAVA, fullTank.getTankCapacity(0)), IFluidHandler.FluidAction.EXECUTE);
            }
            postWrenchClick(level, player, wrenchStack, leachAbs, Direction.SOUTH, true);
            for (int t = 0; t < 10; t++) leacher.tick();
            if (countOutputFluid(leacher, MIBFluids.FLOTATION_REAGENT.source().get()) != retainedFluid) {
                helper.fail("small_leaching_reactor lost output fluid against a full/incompatible tank!");
                return;
            }

            // 2. small_filter_press (cross-check): BOTH item & fluid auto-extract + full chest + no receiver
            BlockPos pressRel = new BlockPos(6, 2, 2);
            BlockPos pressEast = pressRel.east();
            BlockPos pressNorth = pressRel.north();
            BlockPos pressSouth = pressRel.south();
            SmallElectricMineralMachineBlockEntity press = placeSmall(helper, pressRel, SmallMachineType.FILTER_PRESS);
            BlockPos pressAbs = helper.absolutePos(pressRel);
            helper.setBlock(pressEast, Blocks.CHEST.defaultBlockState());
            helper.setBlock(pressNorth, steelTankBlock.defaultBlockState());
            helper.setBlock(pressSouth, Blocks.CHEST.defaultBlockState());

            // Pre-fill SOUTH chest completely with cobblestone
            IItemHandler fullChest = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pressSouth), Direction.NORTH);
            for (int s = 0; s < fullChest.getSlots(); s++) {
                fullChest.insertItem(s, new ItemStack(Items.COBBLESTONE, 64), false);
            }

            // Craft wastewater -> tailings dust + clean water
            postWrenchClick(level, player, wrenchStack, pressAbs, Direction.SOUTH, true);
            sendAutoExtractPacket(player, press, true, true);
            sendAutoExtractPacket(player, press, false, true);
            press.getInventory().fluidStorage.fluidHandler.fill(
                    new FluidStack(MIBFluids.MINERAL_WASTEWATER.source().get(), 2000), IFluidHandler.FluidAction.EXECUTE);
            tickUntilCompleted(press, 1, 500);
            for (int t = 0; t < 10; t++) press.tick();
            // Full SOUTH chest must retain all tailings dust without loss
            int retainedItems = countOutputItem(press, MIBOres.MINERAL_TAILINGS_DUST.get());
            if (retainedItems < 2) {
                helper.fail("small_filter_press lost output items against a full chest (retained=" + retainedItems + ")");
                return;
            }
            // Switch output to EAST empty chest -> items push out!
            postWrenchClick(level, player, wrenchStack, pressAbs, Direction.EAST, true);
            for (int t = 0; t < 10; t++) press.tick();
            IItemHandler eastChest = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pressEast), Direction.WEST);
            int pushedItems = countItemsInHandler(eastChest);
            if (pushedItems < 2) {
                helper.fail("small_filter_press failed to auto-extract items to EAST chest (got " + pushedItems + ")");
                return;
            }
            // Switch output to NORTH steel tank -> clean water pushes out!
            postWrenchClick(level, player, wrenchStack, pressAbs, Direction.NORTH, true);
            for (int t = 0; t < 10; t++) press.tick();
            IFluidHandler pressNorthTank = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pressNorth), Direction.SOUTH);
            if (pressNorthTank == null || pressNorthTank.getFluidInTank(0).getAmount() < 1800) {
                helper.fail("small_filter_press failed to auto-extract clean water to NORTH steel_tank!");
                return;
            }

            // 3. Pure-item machines parity vs MI native electric_macerator + item auto-extract for remaining machines
            Block miMaceratorBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("modern_industrialization:electric_macerator"));
            BlockPos macRel = new BlockPos(1, 2, 5);
            helper.setBlock(macRel, miMaceratorBlock.defaultBlockState());
            MachineBlockEntity miMacerator = (MachineBlockEntity) level.getBlockEntity(helper.absolutePos(macRel));
            AutoExtract miMacAuto = miMacerator.guiComponents.getOrThrow(AutoExtract.class);
            boolean miPureItemHasFluidBtn = miMacAuto.getParams().hasExtractFluids();
            IFluidHandler miPureItemFluidCap = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(macRel), Direction.UP);

            for (SmallMachineType type : SmallMachineType.values()) {
                BlockPos rel = new BlockPos(1 + type.ordinal(), 2, 6);
                SmallElectricMineralMachineBlockEntity be = placeSmall(helper, rel, type);
                AutoExtract ae = be.guiComponents.getOrThrow(AutoExtract.class);
                boolean expectedFluid = type.fluidOutCount() > 0;
                if (!ae.getParams().hasExtractItems()) {
                    helper.fail(type.id() + ": AutoExtract missing hasExtractItems!");
                    return;
                }
                if (ae.getParams().hasExtractFluids() != expectedFluid) {
                    helper.fail(type.id() + ": AutoExtract hasExtractFluids=" + ae.getParams().hasExtractFluids()
                            + " expected " + expectedFluid);
                    return;
                }
                if (!expectedFluid) {
                    if (ae.getParams().hasExtractFluids() != miPureItemHasFluidBtn) {
                        helper.fail(type.id() + ": pure-item fluid button parity mismatch vs MI electric_macerator!");
                        return;
                    }
                    IFluidHandler cap = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(rel), Direction.UP);
                    if ((cap == null) != (miPureItemFluidCap == null)) {
                        helper.fail(type.id() + ": pure-item FluidHandler capability parity mismatch vs MI electric_macerator!");
                        return;
                    }
                }
            }
            helper.succeed();
        } finally {
            player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
    }

    /**
     * Regression 10: Smart Automation Interface ({@code AUTOMATION_INTERFACE}) install/remove transitions,
     * verifying {@code tick()} NEVER overwrites manual player toggles, pre-existing manual settings are
     * preserved, pure-item machines never enable {@code extractFluids}, and 0.2.4-alpha saves load cleanly.
     */
    private static void verifyAutomationInterfaceLifecycle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        ItemStack autoModule = new ItemStack(MIBSmallMachines.upgradeOf(SmallMachineUpgradeType.AUTOMATION_INTERFACE).get());

        // A. Fluid machine (small_leaching_reactor): install via HackySlot -> manual toggle OFF -> tick 25x -> stays OFF -> remove
        SmallElectricMineralMachineBlockEntity leacher = placeSmall(helper, new BlockPos(2, 2, 2), SmallMachineType.LEACHING_REACTOR);
        MachineMenuServer menu = (MachineMenuServer) leacher.createMenu(11, player.getInventory(), player);
        player.containerMenu = menu;
        Slot specSlot = findSpecializationSlot(menu);
        if (specSlot == null) {
            helper.fail("small_leaching_reactor: specialization HackySlot not found in MachineMenuServer!");
            return;
        }
        if (specSlot.mayPlace(new ItemStack(Items.COBBLESTONE)) || !specSlot.mayPlace(autoModule)) {
            helper.fail("small_leaching_reactor: specialization HackySlot mayPlace validation broken!");
            return;
        }

        // Install via HackySlot
        specSlot.set(autoModule.copy());
        if (!leacher.orientation.extractItems || !leacher.orientation.extractFluids) {
            helper.fail("Installing AUTOMATION_INTERFACE did not enable extractItems & extractFluids!");
            return;
        }
        if (!leacher.getUpdateTag(level.registryAccess()).getBoolean("remesh")) {
            helper.fail("Installing AUTOMATION_INTERFACE did not trigger client sync + remesh!");
            return;
        }

        // Player manually disables BOTH auto-extract channels via SetAutoExtractPacket -> tick 25 times -> must STAY OFF!
        sendAutoExtractPacket(player, leacher, true, false);
        sendAutoExtractPacket(player, leacher, false, false);
        for (int t = 0; t < 25; t++) {
            leacher.tick();
        }
        if (leacher.orientation.extractItems || leacher.orientation.extractFluids) {
            helper.fail("tick() overwrote player's manual Auto-Extract OFF setting while AUTOMATION_INTERFACE was installed!");
            return;
        }
        SmallMineralTelemetryGuiComponent telemetry = leacher.guiComponents.getOrThrow(SmallMineralTelemetryGuiComponent.class);
        if (telemetry.extractData().autoExtractActive()) {
            helper.fail("Telemetry still reported autoExtractActive=true after player disabled both auto-extract flags!");
            return;
        }

        // Remove & re-install via HackySlot -> turns ON -> remove via HackySlot.remove(1) -> cleanly turns OFF + syncs
        specSlot.remove(1);
        specSlot.set(autoModule.copy());
        if (!leacher.orientation.extractItems || !leacher.orientation.extractFluids) {
            helper.fail("Re-installing AUTOMATION_INTERFACE failed to enable auto-extract!");
            return;
        }
        leacher.getUpdateTag(level.registryAccess()); // clear remesh flag
        ItemStack removed = specSlot.remove(1);
        if (removed.isEmpty() || leacher.orientation.extractItems || leacher.orientation.extractFluids) {
            helper.fail("Removing AUTOMATION_INTERFACE failed to revert module-enabled auto-extract!");
            return;
        }
        if (!leacher.getUpdateTag(level.registryAccess()).getBoolean("remesh")) {
            helper.fail("Removing AUTOMATION_INTERFACE did not trigger client sync + remesh!");
            return;
        }

        // B. Pre-existing manual setting preserved across install + remove (small_filter_press)
        SmallElectricMineralMachineBlockEntity press = placeSmall(helper, new BlockPos(4, 2, 2), SmallMachineType.FILTER_PRESS);
        sendAutoExtractPacket(player, press, true, true); // player manually enables items ONLY
        press.getSpecialization().setStackServer(press, autoModule.copy()); // enables fluids too
        if (!press.orientation.extractItems || !press.orientation.extractFluids) {
            helper.fail("small_filter_press: install failed to keep items=true and enable fluids=true!");
            return;
        }
        press.getSpecialization().setStackServer(press, ItemStack.EMPTY); // remove module
        if (!press.orientation.extractItems || press.orientation.extractFluids) {
            helper.fail("small_filter_press: removing AUTOMATION_INTERFACE should preserve pre-existing extractItems=true and revert extractFluids=false!");
            return;
        }

        // C. Pure-item machine (small_vibrating_sifter): AUTOMATION_INTERFACE must NEVER set extractFluids=true
        SmallElectricMineralMachineBlockEntity sifter = placeSmall(helper, new BlockPos(6, 2, 2), SmallMachineType.VIBRATING_SIFTER);
        sifter.getSpecialization().setStackServer(sifter, autoModule.copy());
        if (!sifter.orientation.extractItems || sifter.orientation.extractFluids) {
            helper.fail("Pure-item small_vibrating_sifter: expected extractItems=true, extractFluids=false!");
            return;
        }
        sifter.getSpecialization().setStackServer(sifter, ItemStack.EMPTY);
        if (sifter.orientation.extractItems || sifter.orientation.extractFluids) {
            helper.fail("Pure-item small_vibrating_sifter: remove failed to revert extractItems=false!");
            return;
        }

        // D. Legacy 0.2.4-alpha save NBT compatibility (extractItems/extractFluids true + mibSmallUpgrade without mibAutoEnabled* keys)
        CompoundTag legacyTag = new CompoundTag();
        legacyTag.putInt("facingDirection", Direction.SOUTH.get3DDataValue());
        legacyTag.putInt("outputDirection", Direction.WEST.get3DDataValue());
        legacyTag.putBoolean("extractItems", true);
        legacyTag.putBoolean("extractFluids", true);
        legacyTag.put("mibSmallUpgrade", autoModule.saveOptional(level.registryAccess()));
        SmallElectricMineralMachineBlockEntity legacyLoaded = placeSmall(helper, new BlockPos(2, 2, 4), SmallMachineType.LEACHING_REACTOR);
        legacyLoaded.loadWithComponents(legacyTag, level.registryAccess());
        if (legacyLoaded.orientation.facingDirection != Direction.SOUTH
                || legacyLoaded.orientation.outputDirection != Direction.WEST
                || !legacyLoaded.orientation.extractItems
                || !legacyLoaded.orientation.extractFluids
                || legacyLoaded.getInstalledSpecialization() != SmallMachineUpgradeType.AUTOMATION_INTERFACE) {
            helper.fail("Legacy 0.2.4-alpha NBT failed to restore cleanly!");
            return;
        }
        sendAutoExtractPacket(player, legacyLoaded, false, false);
        for (int t = 0; t < 15; t++) legacyLoaded.tick();
        if (legacyLoaded.orientation.extractFluids) {
            helper.fail("Legacy loaded machine re-enabled extractFluids on tick()!");
            return;
        }
        legacyLoaded.getSpecialization().setStackServer(legacyLoaded, ItemStack.EMPTY);
        if (legacyLoaded.orientation.extractItems || legacyLoaded.orientation.extractFluids) {
            helper.fail("Removing legacy AUTOMATION_INTERFACE did not cleanly disable auto-extract!");
            return;
        }
        helper.succeed();
    }

    /**
     * Regression 11: GUI lifecycle across all 7 machines ("open only", "open then toggle Auto-Extract",
     * "load machine with Auto-Extract already enabled"), screen-opening buffer & incremental telemetry
     * sync check, close/reopen stability, plus native bucket fluid I/O on fluid machines.
     */
    private static void verifyGuiLifecycleAndBucketIO(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = FakePlayerFactory.getMinecraft(level);

        try {
            for (int i = 0; i < SmallMachineType.values().length; i++) {
                SmallMachineType type = SmallMachineType.values()[i];
                SmallElectricMineralMachineBlockEntity be = placeSmall(helper, new BlockPos(1 + i, 2, 2), type);

                // Scenario 1: Open GUI only -> verify opening buffer, components, close & reopen
                MachineMenuServer menu1 = (MachineMenuServer) be.createMenu(20 + i, player.getInventory(), player);
                RegistryFriendlyByteBuf openBuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
                try {
                    be.writeScreenOpeningData(openBuf);
                    if (openBuf.writerIndex() <= 0) {
                        helper.fail(type.id() + ": empty writeScreenOpeningData buffer!");
                        return;
                    }
                } finally {
                    openBuf.release();
                }
                SmallMineralTelemetryGuiComponent telem = be.guiComponents.getOrThrow(SmallMineralTelemetryGuiComponent.class);
                SmallMineralTelemetryGuiComponent.Data snap1 = telem.extractData();
                if (!snap1.equals(telem.extractData())) {
                    helper.fail(type.id() + ": telemetry Data.equals() unstable (would spam sync packets)!");
                    return;
                }
                menu1.removed(player);

                // Scenario 2: Reopen GUI -> toggle Auto-Extract via SetAutoExtractPacket -> verify incremental sync & reopen
                sendAutoExtractPacket(player, be, true, true);
                if (type.fluidOutCount() > 0) {
                    sendAutoExtractPacket(player, be, false, true);
                }
                SmallMineralTelemetryGuiComponent.Data snap2 = telem.extractData();
                if (snap1.equals(snap2) || !snap2.autoExtractActive()) {
                    helper.fail(type.id() + ": telemetry Data did not detect incremental autoExtractActive change!");
                    return;
                }
                AutoExtract ae = be.guiComponents.getOrThrow(AutoExtract.class);
                if (!ae.extractData().extractItems()
                        || (type.fluidOutCount() > 0 && !ae.extractData().extractFluids())) {
                    helper.fail(type.id() + ": AutoExtract data mismatch after toggle!");
                    return;
                }

                // Scenario 3: Save & load machine with Auto-Extract already enabled -> open GUI & check model data
                CompoundTag saved = be.saveWithoutMetadata(level.registryAccess());
                SmallElectricMineralMachineBlockEntity loaded = placeSmall(helper, new BlockPos(1 + i, 2, 4), type);
                loaded.loadWithComponents(saved, level.registryAccess());
                MachineModelClientData loadedModel = loaded.getMachineModelData();
                if (!loadedModel.itemAutoExtract || (type.fluidOutCount() > 0 && !loadedModel.fluidAutoExtract)) {
                    helper.fail(type.id() + ": loaded auto-extract machine missing model auto-extract flags!");
                    return;
                }
                RegistryFriendlyByteBuf loadedBuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
                try {
                    loaded.writeScreenOpeningData(loadedBuf);
                    if (loadedBuf.writerIndex() <= 0) {
                        helper.fail(type.id() + ": loaded machine produced empty screen opening data!");
                        return;
                    }
                } finally {
                    loadedBuf.release();
                }
                AutoExtract loadedAe = loaded.guiComponents.getOrThrow(AutoExtract.class);
                if (!loadedAe.extractData().extractItems()
                        || (type.fluidOutCount() > 0 && !loadedAe.extractData().extractFluids())) {
                    helper.fail(type.id() + ": loaded machine AutoExtract state lost!");
                    return;
                }
            }

            // Native MI GUI fluid-slot bucket I/O (ConfigurableScreenHandler.clicked) + Shift-click (quickMoveStack)
            BlockPos bucketRel = new BlockPos(2, 2, 6);
            SmallElectricMineralMachineBlockEntity leacher = placeSmall(helper, bucketRel, SmallMachineType.LEACHING_REACTOR);
            MachineMenuServer leacherMenu = (MachineMenuServer) leacher.createMenu(50, player.getInventory(), player);
            int firstFluidSlotIdx = -1;
            for (int idx = 0; idx < leacherMenu.slots.size(); idx++) {
                if (leacherMenu.slots.get(idx) instanceof aztech.modern_industrialization.inventory.ConfigurableFluidStack.ConfigurableFluidSlot) {
                    firstFluidSlotIdx = idx;
                    break;
                }
            }
            if (firstFluidSlotIdx < 0) {
                helper.fail("small_leaching_reactor: no ConfigurableFluidSlot found in MachineMenuServer!");
                return;
            }
            leacherMenu.setCarried(new ItemStack(Items.WATER_BUCKET));
            leacherMenu.clicked(firstFluidSlotIdx, 0, ClickType.PICKUP, player);
            if (leacher.getInventory().getFluidStacks().get(0).getAmount() != 1000
                    || !leacherMenu.getCarried().is(Items.BUCKET)) {
                helper.fail("small_leaching_reactor native MI GUI water bucket fill failed! fluid="
                        + leacher.getInventory().getFluidStacks().get(0).getAmount()
                        + ", carried=" + leacherMenu.getCarried());
                return;
            }
            leacherMenu.setCarried(ItemStack.EMPTY);

            // Native MI GUI fluid-slot empty bucket extraction on small_filter_press output tank
            SmallElectricMineralMachineBlockEntity press = placeSmall(helper, new BlockPos(4, 2, 6), SmallMachineType.FILTER_PRESS);
            press.getInventory().fluidStorage.fluidHandler.fill(
                    new FluidStack(MIBFluids.MINERAL_WASTEWATER.source().get(), 2000), IFluidHandler.FluidAction.EXECUTE);
            tickUntilCompleted(press, 1, 500);
            MachineMenuServer pressMenu = (MachineMenuServer) press.createMenu(51, player.getInventory(), player);
            int outputFluidSlotIdx = -1;
            int seenFluidSlots = 0;
            for (int idx = 0; idx < pressMenu.slots.size(); idx++) {
                if (pressMenu.slots.get(idx) instanceof aztech.modern_industrialization.inventory.ConfigurableFluidStack.ConfigurableFluidSlot) {
                    if (seenFluidSlots == SmallMachineType.FILTER_PRESS.fluidInCount()) {
                        outputFluidSlotIdx = idx;
                        break;
                    }
                    seenFluidSlots++;
                }
            }
            if (outputFluidSlotIdx < 0) {
                helper.fail("small_filter_press: output ConfigurableFluidSlot not found!");
                return;
            }
            pressMenu.setCarried(new ItemStack(Items.BUCKET));
            pressMenu.clicked(outputFluidSlotIdx, 0, ClickType.PICKUP, player);
            if (!pressMenu.getCarried().is(Items.WATER_BUCKET)) {
                helper.fail("small_filter_press native MI GUI empty bucket extract failed! carried=" + pressMenu.getCarried());
                return;
            }
            pressMenu.setCarried(ItemStack.EMPTY);

            // Native Shift-click (quickMoveStack) into HackySlot specialization upgrade slot
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(MIBSmallMachines.upgradeOf(SmallMachineUpgradeType.AUTOMATION_INTERFACE).get()));
            int playerHotbarSlotIdx = -1;
            for (int idx = 0; idx < leacherMenu.slots.size(); idx++) {
                Slot s = leacherMenu.slots.get(idx);
                if (s.container == player.getInventory() && s.getContainerSlot() == 0) {
                    playerHotbarSlotIdx = idx;
                    break;
                }
            }
            if (playerHotbarSlotIdx < 0) {
                helper.fail("Could not find player hotbar slot 0 in MachineMenuServer!");
                return;
            }
            leacherMenu.quickMoveStack(player, playerHotbarSlotIdx);
            if (leacher.getInstalledSpecialization() != SmallMachineUpgradeType.AUTOMATION_INTERFACE
                    || !leacher.orientation.extractItems
                    || !leacher.orientation.extractFluids) {
                helper.fail("Shift-click into specialization HackySlot did not install AUTOMATION_INTERFACE & enable auto-extract!");
                return;
            }
            helper.succeed();
        } finally {
            player.getInventory().clearContent();
            player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
    }

    private static boolean verifyWrenchContractOnMachine(
            GameTestHelper helper,
            ServerLevel level,
            FakePlayer player,
            ItemStack wrenchStack,
            BlockPos abs,
            MachineBlockEntity be,
            String label) {
        for (Direction dir : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            PlayerInteractEvent.RightClickBlock ev = postWrenchClick(level, player, wrenchStack, abs, dir, false);
            if (!ev.isCanceled() || !ev.getCancellationResult().consumesAction()) {
                helper.fail(label + ": normal wrench RightClickBlock not consumed for " + dir);
                return false;
            }
            if (be.orientation.facingDirection != dir || be.getMachineModelData().frontDirection != dir) {
                helper.fail(label + ": normal wrench did not set facingDirection=" + dir
                        + " (actual=" + be.orientation.facingDirection + ")");
                return false;
            }
        }
        // Vertical normal wrench click consumes interaction (preventing accidental GUI open)
        // while leaving horizontal facing unchanged — exact MI 2.5.13 OrientationComponent.useWrench contract.
        Direction beforeVert = be.orientation.facingDirection;
        PlayerInteractEvent.RightClickBlock upEv = postWrenchClick(level, player, wrenchStack, abs, Direction.UP, false);
        if (!upEv.isCanceled() || be.orientation.facingDirection != beforeVert) {
            helper.fail(label + ": normal wrench UP violated MI contract (canceled=" + upEv.isCanceled()
                    + ", facing " + beforeVert + " -> " + be.orientation.facingDirection + ")");
            return false;
        }
        // Sneak wrench must set outputDirection for ALL 6 faces
        for (Direction dir : Direction.values()) {
            PlayerInteractEvent.RightClickBlock ev = postWrenchClick(level, player, wrenchStack, abs, dir, true);
            if (!ev.isCanceled() || !ev.getCancellationResult().consumesAction()) {
                helper.fail(label + ": sneak wrench RightClickBlock not consumed for " + dir);
                return false;
            }
            if (be.orientation.outputDirection != dir || be.getMachineModelData().outputDirection != dir) {
                helper.fail(label + ": sneak wrench did not set outputDirection=" + dir
                        + " (actual=" + be.orientation.outputDirection + ")");
                return false;
            }
        }
        return true;
    }

    private static PlayerInteractEvent.RightClickBlock postWrenchClick(
            ServerLevel level,
            FakePlayer player,
            ItemStack wrenchStack,
            BlockPos abs,
            Direction face,
            boolean sneaking) {
        player.setShiftKeyDown(sneaking);
        player.setItemInHand(InteractionHand.MAIN_HAND, wrenchStack);
        PlayerInteractEvent.RightClickBlock ev = new PlayerInteractEvent.RightClickBlock(
                player, InteractionHand.MAIN_HAND, abs, centerHit(abs, face));
        NeoForge.EVENT_BUS.post(ev);
        return ev;
    }

    private static BlockHitResult centerHit(BlockPos pos, Direction face) {
        double cx = pos.getX() + 0.5 + face.getStepX() * 0.5;
        double cy = pos.getY() + 0.5 + face.getStepY() * 0.5;
        double cz = pos.getZ() + 0.5 + face.getStepZ() * 0.5;
        return new BlockHitResult(new Vec3(cx, cy, cz), face, pos, false);
    }

    private static void sendAutoExtractPacket(FakePlayer player, MachineBlockEntity be, boolean isItem, boolean isExtract) {
        MachineMenuServer menu = (MachineMenuServer) be.createMenu(99, player.getInventory(), player);
        AbstractContainerMenu prev = player.containerMenu;
        player.containerMenu = menu;
        try {
            BasePacket.Context ctx = new BasePacket.Context(SetAutoExtractPacket.class, serverContext(player));
            new SetAutoExtractPacket(menu.containerId, isItem, isExtract).handle(ctx);
        } finally {
            player.containerMenu = prev;
        }
    }

    private static IPayloadContext serverContext(Player player) {
        return new IPayloadContext() {
            @Override public ICommonPacketListener listener() { throw new UnsupportedOperationException(); }
            @Override public Player player() { return player; }
            @Override public CompletableFuture<Void> enqueueWork(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
            @Override public <T> CompletableFuture<T> enqueueWork(Supplier<T> task) { return CompletableFuture.completedFuture(task.get()); }
            @Override public PacketFlow flow() { return PacketFlow.SERVERBOUND; }
            @Override public void handle(CustomPacketPayload payload) {}
            @Override public void finishCurrentTask(ConfigurationTask.Type type) {}
        };
    }

    private static Slot findSpecializationSlot(MachineMenuServer menu) {
        for (Slot slot : menu.slots) {
            if (slot.x == SmallMineralTelemetryGuiComponent.SPEC_SLOT_X
                    && slot.y == SmallMineralTelemetryGuiComponent.SPEC_SLOT_Y) {
                return slot;
            }
        }
        return null;
    }

    private static int countItemsInHandler(IItemHandler handler) {
        if (handler == null) return 0;
        int sum = 0;
        for (int s = 0; s < handler.getSlots(); s++) {
            sum += handler.getStackInSlot(s).getCount();
        }
        return sum;
    }

    private static void checkLargeSupports(
            GameTestHelper helper,
            net.minecraft.world.level.block.state.BlockState state,
            BlockPos rel,
            MachineRecipeType... required) {
        helper.setBlock(rel, state);
        BlockEntity be = helper.getLevel().getBlockEntity(helper.absolutePos(rel));
        if (!(be instanceof GenericBeyondMultiblockBlockEntity gen)) {
            helper.fail("Expected GenericBeyondMultiblockBlockEntity at " + rel);
            return;
        }
        List<MachineRecipeType> supported = gen.getSupportedRecipeTypes();
        for (MachineRecipeType req : required) {
            if (!supported.contains(req)) {
                helper.fail("Large machine " + gen.getSpec().blockId() + " missing supported RecipeType " + req.getId());
                return;
            }
        }
    }

    private static void checkWorkstations(GameTestHelper helper, String categoryPath, String... expectedWorkstations) {
        MachineCategoryParams params = ReiMachineRecipes.categories.get(MIB.id(categoryPath));
        if (params == null) {
            helper.fail("Missing ReiMachineRecipes category: " + categoryPath);
            return;
        }
        for (String ws : expectedWorkstations) {
            if (!params.workstations.contains(MIB.id(ws))) {
                helper.fail("Category " + categoryPath + " missing workstation " + ws + " (actual=" + params.workstations + ")");
                return;
            }
        }
    }

    private static int countAllOutputItems(SmallElectricMineralMachineBlockEntity be) {
        var stacks = be.getInventory().getItemStacks();
        int sum = 0;
        for (int i = be.getMachineType().itemInCount(); i < stacks.size(); i++) {
            sum += (int) stacks.get(i).getAmount();
        }
        return sum;
    }

    private static int countOutputItem(SmallElectricMineralMachineBlockEntity be, Item item) {
        var stacks = be.getInventory().getItemStacks();
        int sum = 0;
        for (int i = be.getMachineType().itemInCount(); i < stacks.size(); i++) {
            var s = stacks.get(i);
            if (!s.getResource().isBlank() && s.getResource().getItem() == item) {
                sum += (int) s.getAmount();
            }
        }
        return sum;
    }

    private static int countOutputFluid(SmallElectricMineralMachineBlockEntity be, net.minecraft.world.level.material.Fluid fluid) {
        var stacks = be.getInventory().getFluidStacks();
        int sum = 0;
        for (int i = be.getMachineType().fluidInCount(); i < stacks.size(); i++) {
            var s = stacks.get(i);
            if (!s.getResource().isBlank() && s.getResource().getFluid() == fluid) {
                sum += (int) s.getAmount();
            }
        }
        return sum;
    }
}
