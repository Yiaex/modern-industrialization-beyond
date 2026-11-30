package com.mib.modern_industrialization_beyond.mining;

import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.MIEnergyStorage;
import com.mib.modern_industrialization_beyond.worldgen.fluid.FluidReservoirRegistry;
import com.mib.modern_industrialization_beyond.worldgen.fluid.UndergroundResourceSavedData;
import com.mib.modern_industrialization_beyond.worldgen.vein.VeinRegionCoord;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Industrial Underground Fluid Derrick (MV+).
 * Taps the enclosing 3x3-chunk {@link FluidReservoirRegistry.ReservoirInstance} (Crude Oil, Natural Gas,
 * Lithium-Rich Mineral Brine, Deep Geothermal Fluid, or Rare-Gas Mixture), consuming EU power and
 * periodic Industrial Drill Heads while depleting the regional reservoir toward its geological trickle floor.
 */
public class IndustrialFluidDerrickBlockEntity extends BlockEntity {
    public static final long ENERGY_CAPACITY = 131_072L;
    public static final long EU_PER_CYCLE = 1_024L;
    public static final int CYCLE_TICKS = 20;
    public static final int CYCLES_PER_DRILL_HEAD = 32;

    private long storedEu = 0L;
    private int progressTicks = 0;
    private int maintenanceCycles = 0;

    private final ItemStackHandler consumableInv = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return DeepVeinMinerBlockEntity.isDrillConsumable(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private final FluidTank outputTank = new FluidTank(64_000) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };

    private final MIEnergyStorage energyStorage = new MIEnergyStorage() {
        @Override
        public boolean canConnect(CableTier cableTier) {
            return cableTier.eu >= CableTier.MV.eu;
        }

        @Override
        public long receive(long maxReceive, boolean simulate) {
            long accepted = Math.min(maxReceive, ENERGY_CAPACITY - storedEu);
            if (!simulate && accepted > 0) {
                storedEu += accepted;
                setChanged();
            }
            return accepted;
        }

        @Override
        public long extract(long maxExtract, boolean simulate) { return 0; }
        @Override
        public long getAmount() { return storedEu; }
        @Override
        public long getCapacity() { return ENERGY_CAPACITY; }
        @Override
        public boolean canExtract() { return false; }
        @Override
        public boolean canReceive() { return true; }
    };

    public IndustrialFluidDerrickBlockEntity(BlockPos pos, BlockState state) {
        super(MIBMiningAndProspecting.INDUSTRIAL_FLUID_DERRICK_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, IndustrialFluidDerrickBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        VeinRegionCoord region = VeinRegionCoord.fromBlock(pos.getX(), pos.getZ());
        var reservoir = FluidReservoirRegistry.resolve(serverLevel.getSeed(), serverLevel.dimension().location(), region);
        if (reservoir.isEmpty() || reservoir.type() == null) {
            be.progressTicks = 0;
            return;
        }
        Fluid targetFluid = reservoir.type().resolveFluid();
        if (targetFluid == Fluids.EMPTY) return;

        if (be.storedEu < EU_PER_CYCLE) return;

        if (be.maintenanceCycles <= 0) {
            ItemStack head = be.consumableInv.getStackInSlot(0);
            if (!DeepVeinMinerBlockEntity.isDrillConsumable(head)) return;
            be.consumableInv.extractItem(0, 1, false);
            be.maintenanceCycles = CYCLES_PER_DRILL_HEAD;
            be.setChanged();
        }

        be.progressTicks++;
        if (be.progressTicks < CYCLE_TICKS) return;

        UndergroundResourceSavedData saved = UndergroundResourceSavedData.get(serverLevel);
        long extractedSoFar = saved.getFluidExtractedMb(region);
        int yieldMb = reservoir.effectiveYieldMb(extractedSoFar);
        if (yieldMb <= 0) return;

        FluidStack produced = new FluidStack(targetFluid, yieldMb);
        int filledSim = be.outputTank.fill(produced, IFluidHandler.FluidAction.SIMULATE);
        if (filledSim < yieldMb) {
            return; // Output tank full — pause cleanly without wasting power or reservoir
        }

        be.progressTicks = 0;
        be.storedEu -= EU_PER_CYCLE;
        be.maintenanceCycles--;
        be.outputTank.fill(produced, IFluidHandler.FluidAction.EXECUTE);
        saved.addFluidExtractedMb(region, yieldMb);
        be.setChanged();
    }

    public IItemHandler getItemHandler() { return consumableInv; }
    public IFluidHandler getFluidHandler() { return outputTank; }
    public MIEnergyStorage getEnergyStorage() { return energyStorage; }
    public long getStoredEu() { return storedEu; }
    public FluidStack getStoredFluid() { return outputTank.getFluid(); }
    public int getDrillHeadCount() { return consumableInv.getStackInSlot(0).getCount(); }
    public int getMaintenanceCycles() { return maintenanceCycles; }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("eu", storedEu);
        tag.putInt("progress", progressTicks);
        tag.putInt("maint", maintenanceCycles);
        tag.put("items", consumableInv.serializeNBT(registries));
        tag.put("fluid", outputTank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        storedEu = tag.getLong("eu");
        progressTicks = tag.getInt("progress");
        maintenanceCycles = tag.getInt("maint");
        if (tag.contains("items")) consumableInv.deserializeNBT(registries, tag.getCompound("items"));
        if (tag.contains("fluid")) outputTank.readFromNBT(registries, tag.getCompound("fluid"));
    }
}
