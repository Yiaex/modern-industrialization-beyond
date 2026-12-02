package com.mib.modern_industrialization_beyond.energy;

import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.api.energy.MIEnergyStorage;
import aztech.modern_industrialization.machines.BEP;
import aztech.modern_industrialization.machines.MachineBlock;
import aztech.modern_industrialization.machines.blockentities.AbstractStorageMachineBlockEntity;
import aztech.modern_industrialization.pipes.MIPipes;
import aztech.modern_industrialization.pipes.api.PipeNetworkType;
import aztech.modern_industrialization.pipes.electricity.ElectricityNetwork;
import aztech.modern_industrialization.pipes.electricity.ElectricityNetworkData;
import aztech.modern_industrialization.pipes.electricity.ElectricityNetworkNode;
import aztech.modern_industrialization.pipes.impl.PipeItem;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBRegistries;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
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
import org.jetbrains.annotations.Nullable;

/** Connects the existing ST hatches to a real ST network. A step-up changes voltage, not generated EU. */
public final class MIBSpacetimePower {
    public static final String TRANSFORMER_ID = "qt_st_transformer";
    public static final String CABLE_ID = "spacetime_cable";

    public static final DeferredBlock<MachineBlock> TRANSFORMER;
    public static final DeferredItem<PipeItem> CABLE;
    private static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StepUp>> TRANSFORMER_ENTITY;

    static {
        CableTier st = MIBCableTiers.ST;
        if (st == null) throw new IllegalStateException("Register ST power after cable tiers");
        PipeNetworkType type = PipeNetworkType.register(MIB.id(CABLE_ID),
                (id, data) -> new ElectricityNetwork(id, data, st), ElectricityNetworkNode::new, 0xad75e5, false);
        CABLE = MIBRegistries.ITEMS.register(CABLE_ID, () -> new PipeItem(new Item.Properties(), type, new ElectricityNetworkData()));
        MIPipes.INSTANCE.register(type, CABLE);
        MIPipes.ELECTRICITY_PIPE_TIER.put(type, st);

        BiFunction<BlockPos, BlockState, StepUp> factory = (pos, state) -> new StepUp(new BEP(entityType(), pos, state));
        TRANSFORMER = MIBRegistries.BLOCKS.registerBlock(TRANSFORMER_ID, props -> new MachineBlock(factory, props),
                BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(6, 12).sound(SoundType.METAL)
                        .requiresCorrectToolForDrops().isRedstoneConductor((state, level, pos) -> false));
        MIBRegistries.ITEMS.registerSimpleBlockItem(TRANSFORMER_ID, TRANSFORMER);
        TRANSFORMER_ENTITY = MIBRegistries.BLOCK_ENTITIES.register(TRANSFORMER_ID,
                () -> BlockEntityType.Builder.of(factory::apply, TRANSFORMER.get()).build(null));
    }

    private MIBSpacetimePower() {}

    private static BlockEntityType<StepUp> entityType() {
        return TRANSFORMER_ENTITY.get();
    }

    public static void init(IEventBus bus) {
        bus.addListener(MIBSpacetimePower::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(EnergyApi.SIDED, entityType(), StepUp::port);
    }

    private static final class StepUp extends AbstractStorageMachineBlockEntity {
        StepUp(BEP bep) {
            super(bep, CableTier.SUPERCONDUCTOR, MIBCableTiers.ST, TRANSFORMER_ID,
                    200L * CableTier.SUPERCONDUCTOR.getEu(), true);
        }

        @Nullable
        MIEnergyStorage port(@Nullable Direction side) {
            if (side == null) return null;
            return side == orientation.outputDirection ? extractable : insertable;
        }
    }
}
