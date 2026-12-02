package com.mib.modern_industrialization_beyond.core;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.energy.MIBEnergyHatches;
import com.mib.modern_industrialization_beyond.energy.MIBSpacetimePower;
import com.mib.modern_industrialization_beyond.machine.BeyondMachineMenu;
import com.mib.modern_industrialization_beyond.material.MIBFluids;
import com.mib.modern_industrialization_beyond.material.MIBMaterials;
import com.mib.modern_industrialization_beyond.material.MIBOres;
import com.mib.modern_industrialization_beyond.mining.MIBMiningAndProspecting;
import com.mib.modern_industrialization_beyond.multiblock.IndustrialArchBlocks;
import com.mib.modern_industrialization_beyond.multiblock.ModuleBlocks;
import com.mib.modern_industrialization_beyond.multiblock.machines.MIBMachines;
import com.mib.modern_industrialization_beyond.smallmachine.MIBSmallMachines;
import com.mib.modern_industrialization_beyond.visual.MIBIndustrialCasings;
import com.mib.modern_industrialization_beyond.visual.MIBVisualFrames;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class MIBRegistries {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MIB.ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MIB.ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MIB.ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, MIB.ID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, MIB.ID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MIB.ID);
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MIB.ID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, MIB.ID);
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, MIB.ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MIB.ID);

    public static final DeferredHolder<MenuType<?>, MenuType<BeyondMachineMenu>> BEYOND_MACHINE_MENU =
            MENUS.register("beyond_machine", () -> IMenuTypeExtension.create(BeyondMachineMenu::new));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = CREATIVE_TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + MIB.ID + ".main"))
                    .icon(() -> new ItemStack(MIBMachines.LARGE_INDUSTRIAL_ASSEMBLER.block().get()))
                    .displayItems((params, output) -> {
                        MIBMachines.allControllerBlocks().forEach(b -> output.accept(b.get()));
                        MIBSmallMachines.allBlocks().forEach(b -> output.accept(b.get()));
                        MIBSmallMachines.allUpgrades().forEach(i -> output.accept(i.get()));
                        output.accept(MIBItems.PROCESS_MEMORY_CHIP.get());
                        output.accept(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());
                        output.accept(MIBItems.INDUSTRIAL_BLUEPRINT.get());
                        output.accept(MIBMiningAndProspecting.BASIC_ORE_PROSPECTOR.get());
                        output.accept(MIBMiningAndProspecting.ADVANCED_VEIN_SCANNER.get());
                        output.accept(MIBMiningAndProspecting.INDUSTRIAL_GEOLOGICAL_ANALYZER.get());
                        output.accept(MIBMiningAndProspecting.REGIONAL_GEOLOGICAL_SURVEYOR.get());
                        output.accept(MIBMiningAndProspecting.GEOLOGICAL_SURVEY_REPORT.get());
                        output.accept(MIBMiningAndProspecting.INDUSTRIAL_DRILL_HEAD.get());
                        output.accept(MIBMiningAndProspecting.DEEP_VEIN_MINER.get());
                        output.accept(MIBMiningAndProspecting.INDUSTRIAL_FLUID_DERRICK.get());
                        MIBIndustrialCasings.allBlocks().forEach(b -> output.accept(b.get()));
                        output.accept(MIBBlocks.IV_MACHINE_HULL.get());
                        output.accept(MIBBlocks.LUV_MACHINE_HULL.get());
                        output.accept(MIBBlocks.ZPM_MACHINE_HULL.get());
                        output.accept(MIBBlocks.ST_MACHINE_HULL.get());
                        MIBVisualFrames.allBlocks().forEach(b -> output.accept(b.get()));
                        ModuleBlocks.allParallelCores().values().forEach(b -> output.accept(b.get()));
                        ModuleBlocks.allMulticoreProcessors().values().forEach(b -> output.accept(b.get()));
                        ModuleBlocks.allSpecialModules().forEach(b -> output.accept(b.get()));
                        IndustrialArchBlocks.all().forEach(b -> output.accept(b.get()));
                        MIBEnergyHatches.all().forEach(h -> output.accept(h.block().get()));
                        output.accept(MIBSpacetimePower.TRANSFORMER.get());
                        output.accept(MIBSpacetimePower.CABLE.get());
                        MIBMaterials.all().forEach(i -> output.accept(i.get()));
                        MIBOres.allOreBlocks().forEach(b -> output.accept(b.get()));
                        MIBOres.allItems().forEach(i -> output.accept(i.get()));
                        MIBFluids.all().forEach(f -> output.accept(f.bucket().get()));
                    })
                    .build());

    private MIBRegistries() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
        DATA_COMPONENTS.register(modBus);
        FLUIDS.register(modBus);
        FLUID_TYPES.register(modBus);
        CREATIVE_TABS.register(modBus);
    }
}
