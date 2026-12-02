package com.mib.modern_industrialization_beyond.energy;

import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.machines.BEP;
import aztech.modern_industrialization.machines.MachineBlock;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.gui.MachineGuiParameters;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class MIBEnergyHatches {
    public record RegisteredEnergyHatch<T extends HatchBlockEntity>(
            DeferredBlock<MachineBlock> block,
            DeferredItem<BlockItem> item,
            DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> bet,
            boolean input,
            CableTier tier) {}

    public record EnergyHatchPair(RegisteredEnergyHatch<EnergyHatch> input, RegisteredEnergyHatch<EnergyHatch> output) {}

    private static final List<RegisteredEnergyHatch<?>> ALL = new ArrayList<>();

    public static EnergyHatchPair IV_ENERGY;
    public static EnergyHatchPair LUV_ENERGY;
    public static EnergyHatchPair ZPM_ENERGY;
    public static EnergyHatchPair ST_ENERGY;

    private static boolean initialized = false;

    private MIBEnergyHatches() {}

    public static synchronized void init(IEventBus modBus) {
        if (initialized) {
            return;
        }
        initialized = true;
        MIBCableTiers.init();

        IV_ENERGY = registerPair("iv", MIBCableTiers.IV);
        LUV_ENERGY = registerPair("luv", MIBCableTiers.LUV);
        ZPM_ENERGY = registerPair("zpm", MIBCableTiers.ZPM);
        ST_ENERGY = registerPair("st", MIBCableTiers.ST);

        for (TechTier tier : TechTier.values()) {
            for (PowerIntake kind : PowerIntake.values()) {
                register(kind.id(tier), true, MIBCableTiers.of(tier), bep -> new PowerIntakeBlockEntity(bep, tier, kind),
                        (block, properties) -> new PowerIntakeItem(block, properties, tier, kind));
            }
        }
        modBus.addListener(RegisterCapabilitiesEvent.class, MIBEnergyHatches::registerCapabilities);
    }

    private static EnergyHatchPair registerPair(String prefix, CableTier tier) {
        return new EnergyHatchPair(
                registerOne(prefix + "_energy_input_hatch", true, tier),
                registerOne(prefix + "_energy_output_hatch", false, tier));
    }

    private static RegisteredEnergyHatch<EnergyHatch> registerOne(String id, boolean input, CableTier tier) {
        return register(id, input, tier, bep -> new EnergyHatch(bep,
                new MachineGuiParameters.Builder(MIB.id(id), false).build(), input, tier), BlockItem::new);
    }

    @SuppressWarnings("unchecked")
    private static <T extends HatchBlockEntity> RegisteredEnergyHatch<T> register(String id, boolean input, CableTier tier,
            Function<BEP, T> factory, BiFunction<Block, Item.Properties, BlockItem> itemFactory) {
        BlockEntityType<T>[] betHolder = new BlockEntityType[1];
        BiFunction<BlockPos, BlockState, T> ctor = (pos, state) -> factory.apply(new BEP(betHolder[0], pos, state));

        DeferredBlock<MachineBlock> block = MIBRegistries.BLOCKS.registerBlock(
                id,
                props -> new MachineBlock(ctor, props),
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.METAL)
                        .strength(6.0f, 12.0f)
                        .sound(SoundType.METAL)
                        .requiresCorrectToolForDrops()
                        .isValidSpawn((state, getter, pos, type) -> false)
                        .isRedstoneConductor((state, getter, pos) -> false));
        DeferredItem<BlockItem> item = MIBRegistries.ITEMS.register(id, () -> itemFactory.apply(block.get(), new Item.Properties()));
        DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> bet =
                MIBRegistries.BLOCK_ENTITIES.register(id, () -> {
                    betHolder[0] = BlockEntityType.Builder.of(ctor::apply, block.get()).build(null);
                    return betHolder[0];
                });

        var reg = new RegisteredEnergyHatch<>(block, item, bet, input, tier);
        ALL.add(reg);
        return reg;
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (var hatch : ALL) {
            CableTier tier = hatch.tier();
            event.registerBlockEntity(EnergyApi.SIDED, hatch.bet().get(), (be, direction) -> {
                if (be instanceof PowerIntakeBlockEntity intake) return intake.wiredPort(direction);
                var stock = (EnergyHatch) be;
                if (hatch.input()) {
                    return stock.getEnergyComponent().buildInsertable(t -> t == tier);
                } else if (be.orientation.outputDirection == direction) {
                    return stock.getEnergyComponent().buildExtractable(t -> t == tier);
                }
                return null;
            });
        }
    }

    public static List<RegisteredEnergyHatch<?>> all() {
        return Collections.unmodifiableList(ALL);
    }
}
