package com.mib.modern_industrialization_beyond.energy;

import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.machines.BEP;
import aztech.modern_industrialization.machines.MachineBlock;
import aztech.modern_industrialization.machines.blockentities.hatches.EnergyHatch;
import aztech.modern_industrialization.machines.gui.MachineGuiParameters;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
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

/**
 * Registers IV, LuV, ZPM, and ST Energy Input/Output Hatches powered by MIBCableTiers
 * and native MI EnergyHatch / EnergyApi.SIDED capabilities. (QT reuses MI's Superconductor hatch.)
 */
public final class MIBEnergyHatches {
    public record RegisteredEnergyHatch(
            DeferredBlock<MachineBlock> block,
            DeferredItem<BlockItem> item,
            DeferredHolder<BlockEntityType<?>, BlockEntityType<EnergyHatch>> bet,
            boolean input,
            CableTier tier) {}

    public record EnergyHatchPair(RegisteredEnergyHatch input, RegisteredEnergyHatch output) {}

    private static final List<RegisteredEnergyHatch> ALL = new ArrayList<>();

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

        modBus.addListener(RegisterCapabilitiesEvent.class, MIBEnergyHatches::registerCapabilities);
    }

    private static EnergyHatchPair registerPair(String prefix, CableTier tier) {
        return new EnergyHatchPair(
                registerOne(prefix + "_energy_input_hatch", true, tier),
                registerOne(prefix + "_energy_output_hatch", false, tier));
    }

    @SuppressWarnings("unchecked")
    private static RegisteredEnergyHatch registerOne(String id, boolean input, CableTier tier) {
        BlockEntityType<EnergyHatch>[] betHolder = new BlockEntityType[1];
        BiFunction<BlockPos, BlockState, EnergyHatch> ctor = (pos, state) -> new EnergyHatch(
                new BEP(betHolder[0], pos, state),
                new MachineGuiParameters.Builder(MIB.id(id), false).build(),
                input,
                tier);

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
        DeferredItem<BlockItem> item = MIBRegistries.ITEMS.registerSimpleBlockItem(id, block);
        DeferredHolder<BlockEntityType<?>, BlockEntityType<EnergyHatch>> bet =
                MIBRegistries.BLOCK_ENTITIES.register(id, () -> {
                    betHolder[0] = BlockEntityType.Builder.of(ctor::apply, block.get()).build(null);
                    return betHolder[0];
                });

        RegisteredEnergyHatch reg = new RegisteredEnergyHatch(block, item, bet, input, tier);
        ALL.add(reg);
        return reg;
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (RegisteredEnergyHatch hatch : ALL) {
            CableTier tier = hatch.tier();
            event.registerBlockEntity(EnergyApi.SIDED, hatch.bet().get(), (be, direction) -> {
                if (hatch.input()) {
                    return be.getEnergyComponent().buildInsertable(t -> t == tier);
                } else if (be.orientation.outputDirection == direction) {
                    return be.getEnergyComponent().buildExtractable(t -> t == tier);
                }
                return null;
            });
        }
    }

    public static List<RegisteredEnergyHatch> all() {
        return Collections.unmodifiableList(ALL);
    }
}
