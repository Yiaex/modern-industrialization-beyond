package com.mib.modern_industrialization_beyond.mining;

import aztech.modern_industrialization.api.energy.EnergyApi;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import com.mib.modern_industrialization_beyond.prospecting.GeologicalSurveyReportItem;
import com.mib.modern_industrialization_beyond.prospecting.ProspectingToolItem;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Registers all P1-1 Prospecting Tools / Geological Survey Report and P1-3 Industrial Extraction
 * facilities (Deep Vein Miner, Industrial Fluid Derrick, Industrial Drill Head) + capabilities.
 */
public final class MIBMiningAndProspecting {
    // P1-1 Prospecting Tools & Survey Report
    public static final DeferredItem<ProspectingToolItem> BASIC_ORE_PROSPECTOR = MIBRegistries.ITEMS.register(
            "basic_ore_prospector", () -> new ProspectingToolItem(ProspectingToolItem.Tier.BASIC, new Item.Properties()));
    public static final DeferredItem<ProspectingToolItem> ADVANCED_VEIN_SCANNER = MIBRegistries.ITEMS.register(
            "advanced_vein_scanner", () -> new ProspectingToolItem(ProspectingToolItem.Tier.ADVANCED, new Item.Properties()));
    public static final DeferredItem<ProspectingToolItem> INDUSTRIAL_GEOLOGICAL_ANALYZER = MIBRegistries.ITEMS.register(
            "industrial_geological_analyzer", () -> new ProspectingToolItem(ProspectingToolItem.Tier.ANALYZER, new Item.Properties()));
    public static final DeferredItem<ProspectingToolItem> REGIONAL_GEOLOGICAL_SURVEYOR = MIBRegistries.ITEMS.register(
            "regional_geological_surveyor", () -> new ProspectingToolItem(ProspectingToolItem.Tier.SURVEYOR, new Item.Properties()));
    public static final DeferredItem<GeologicalSurveyReportItem> GEOLOGICAL_SURVEY_REPORT = MIBRegistries.ITEMS.register(
            "geological_survey_report", () -> new GeologicalSurveyReportItem(new Item.Properties()));

    // P1-3 Drilling Maintenance Consumable
    public static final DeferredItem<Item> INDUSTRIAL_DRILL_HEAD = MIBRegistries.ITEMS.register(
            "industrial_drill_head", () -> new Item(new Item.Properties()) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tips, TooltipFlag flag) {
                    super.appendHoverText(stack, ctx, tips, flag);
                    tips.add(Component.translatable("tooltip." + MIB.ID + ".industrial_drill_head")
                            .withStyle(ChatFormatting.GRAY));
                }
            });

    // P1-3 Deep Vein Miner & Industrial Fluid Derrick
    public static final DeferredBlock<DeepVeinMinerBlock> DEEP_VEIN_MINER = MIBRegistries.BLOCKS.register(
            "deep_vein_miner",
            () -> new DeepVeinMinerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(5.5f, 10.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()));
    public static final DeferredItem<BlockItem> DEEP_VEIN_MINER_ITEM = MIBRegistries.ITEMS.register(
            "deep_vein_miner", () -> new BlockItem(DEEP_VEIN_MINER.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DeepVeinMinerBlockEntity>> DEEP_VEIN_MINER_BE =
            MIBRegistries.BLOCK_ENTITIES.register("deep_vein_miner",
                    () -> BlockEntityType.Builder.of(DeepVeinMinerBlockEntity::new, DEEP_VEIN_MINER.get()).build(null));

    public static final DeferredBlock<IndustrialFluidDerrickBlock> INDUSTRIAL_FLUID_DERRICK = MIBRegistries.BLOCKS.register(
            "industrial_fluid_derrick",
            () -> new IndustrialFluidDerrickBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(5.5f, 10.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()));
    public static final DeferredItem<BlockItem> INDUSTRIAL_FLUID_DERRICK_ITEM = MIBRegistries.ITEMS.register(
            "industrial_fluid_derrick", () -> new BlockItem(INDUSTRIAL_FLUID_DERRICK.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IndustrialFluidDerrickBlockEntity>> INDUSTRIAL_FLUID_DERRICK_BE =
            MIBRegistries.BLOCK_ENTITIES.register("industrial_fluid_derrick",
                    () -> BlockEntityType.Builder.of(IndustrialFluidDerrickBlockEntity::new, INDUSTRIAL_FLUID_DERRICK.get()).build(null));

    private MIBMiningAndProspecting() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(MIBMiningAndProspecting::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, DEEP_VEIN_MINER_BE.get(), (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, DEEP_VEIN_MINER_BE.get(), (be, side) -> be.getFluidHandler());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, DEEP_VEIN_MINER_BE.get(), (be, side) -> be.getEnergyStorage());
        event.registerBlockEntity(EnergyApi.SIDED, DEEP_VEIN_MINER_BE.get(), (be, side) -> be.getEnergyStorage());

        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, INDUSTRIAL_FLUID_DERRICK_BE.get(), (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, INDUSTRIAL_FLUID_DERRICK_BE.get(), (be, side) -> be.getFluidHandler());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, INDUSTRIAL_FLUID_DERRICK_BE.get(), (be, side) -> be.getEnergyStorage());
        event.registerBlockEntity(EnergyApi.SIDED, INDUSTRIAL_FLUID_DERRICK_BE.get(), (be, side) -> be.getEnergyStorage());
    }
}
