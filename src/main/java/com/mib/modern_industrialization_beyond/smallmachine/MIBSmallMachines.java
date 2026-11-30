package com.mib.modern_industrialization_beyond.smallmachine;

import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.machines.BEP;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Registers all 7 native-MI single-block small mineral processing machines
 * ({@link SmallElectricMineralMachineBlockEntity} extending MI's {@code ElectricCraftingMachineBlockEntity}),
 * their 5 late-game single-block specialization modules, and full MI + NeoForge capabilities.
 */
public final class MIBSmallMachines {
    private static final Map<SmallMachineType, DeferredBlock<SmallMineralMachineBlock>> BLOCKS =
            new EnumMap<>(SmallMachineType.class);
    private static final Map<SmallMachineType, DeferredItem<BlockItem>> BLOCK_ITEMS =
            new EnumMap<>(SmallMachineType.class);
    private static final Map<SmallMachineType, DeferredHolder<BlockEntityType<?>, BlockEntityType<SmallElectricMineralMachineBlockEntity>>> BLOCK_ENTITIES =
            new EnumMap<>(SmallMachineType.class);
    private static final Map<SmallMachineUpgradeType, DeferredItem<SmallMachineUpgradeItem>> UPGRADES =
            new EnumMap<>(SmallMachineUpgradeType.class);

    static {
        for (SmallMachineType type : SmallMachineType.values()) {
            registerNativeSmallMachine(type);
        }
        for (SmallMachineUpgradeType up : SmallMachineUpgradeType.values()) {
            UPGRADES.put(up, MIBRegistries.ITEMS.register(
                    up.id(),
                    () -> new SmallMachineUpgradeItem(up, new Item.Properties())));
        }
    }

    @SuppressWarnings("unchecked")
    private static void registerNativeSmallMachine(SmallMachineType type) {
        BlockEntityType<SmallElectricMineralMachineBlockEntity>[] betHolder = new BlockEntityType[1];
        BiFunction<BlockPos, BlockState, SmallElectricMineralMachineBlockEntity> ctor =
                (pos, state) -> new SmallElectricMineralMachineBlockEntity(new BEP(betHolder[0], pos, state), type);

        DeferredBlock<SmallMineralMachineBlock> block = MIBRegistries.BLOCKS.registerBlock(
                type.id(),
                props -> new SmallMineralMachineBlock(type, ctor, props),
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .strength(4.0f, 8.0f)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops()
                        .isValidSpawn((s, g, p, t) -> false)
                        .isRedstoneConductor((s, g, p) -> false));
        DeferredItem<BlockItem> item = MIBRegistries.ITEMS.registerSimpleBlockItem(type.id(), block);
        DeferredHolder<BlockEntityType<?>, BlockEntityType<SmallElectricMineralMachineBlockEntity>> be =
                MIBRegistries.BLOCK_ENTITIES.register(
                        type.id(),
                        () -> {
                            betHolder[0] = BlockEntityType.Builder.of(ctor::apply, block.get()).build(null);
                            return betHolder[0];
                        });

        BLOCKS.put(type, block);
        BLOCK_ITEMS.put(type, item);
        BLOCK_ENTITIES.put(type, be);
    }

    private MIBSmallMachines() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(MIBSmallMachines::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (SmallMachineType type : SmallMachineType.values()) {
            BlockEntityType<SmallElectricMineralMachineBlockEntity> beType = BLOCK_ENTITIES.get(type).get();
            if (type.itemInCount() + type.itemOutCount() > 0) {
                event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, beType,
                        (be, side) -> be.getInventory().itemStorage.itemHandler);
            }
            if (type.fluidInCount() + type.fluidOutCount() > 0) {
                event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, beType,
                        (be, side) -> be.getInventory().fluidStorage.fluidHandler);
            }
            event.registerBlockEntity(EnergyApi.SIDED, beType,
                    (be, side) -> be.getEnergyInsertable());
            event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, beType,
                    (be, side) -> be.getEnergyInsertable());
        }
    }

    public static DeferredBlock<SmallMineralMachineBlock> blockOf(SmallMachineType type) {
        return BLOCKS.get(type);
    }

    public static DeferredItem<BlockItem> itemOf(SmallMachineType type) {
        return BLOCK_ITEMS.get(type);
    }

    public static BlockEntityType<SmallElectricMineralMachineBlockEntity> blockEntityTypeOf(SmallMachineType type) {
        return BLOCK_ENTITIES.get(type).get();
    }

    public static DeferredItem<SmallMachineUpgradeItem> upgradeOf(SmallMachineUpgradeType type) {
        return UPGRADES.get(type);
    }

    public static Collection<DeferredBlock<SmallMineralMachineBlock>> allBlocks() {
        return Collections.unmodifiableCollection(BLOCKS.values());
    }

    public static Collection<DeferredItem<SmallMachineUpgradeItem>> allUpgrades() {
        return Collections.unmodifiableCollection(UPGRADES.values());
    }
}
