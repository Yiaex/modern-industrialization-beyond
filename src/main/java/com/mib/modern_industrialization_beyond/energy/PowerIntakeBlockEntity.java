package com.mib.modern_industrialization_beyond.energy;

import aztech.modern_industrialization.api.energy.CableTier;
import aztech.modern_industrialization.api.energy.CableTierHolder;
import aztech.modern_industrialization.api.energy.EnergyApi;
import aztech.modern_industrialization.api.energy.MIEnergyStorage;
import aztech.modern_industrialization.api.machine.holder.EnergyComponentHolder;
import aztech.modern_industrialization.inventory.MIInventory;
import aztech.modern_industrialization.machines.BEP;
import aztech.modern_industrialization.machines.MachineComponent;
import aztech.modern_industrialization.machines.components.EnergyComponent;
import aztech.modern_industrialization.machines.components.OrientationComponent;
import aztech.modern_industrialization.machines.gui.MachineGuiParameters;
import aztech.modern_industrialization.machines.guicomponents.EnergyBar;
import aztech.modern_industrialization.machines.multiblocks.HatchBlockEntity;
import aztech.modern_industrialization.machines.multiblocks.HatchType;
import aztech.modern_industrialization.machines.multiblocks.HatchTypes;
import aztech.modern_industrialization.util.Simulation;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import dev.technici4n.grandpower.api.EnergyStorageUtil;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

public final class PowerIntakeBlockEntity extends HatchBlockEntity implements EnergyComponentHolder, CableTierHolder {
    private final PowerIntake kind;
    private final CableTier voltage;
    private final long rate;
    private final EnergyComponent buffer;
    private final Inlet inlet = new Inlet();
    private long meteredTick = Long.MIN_VALUE;
    private long received;

    PowerIntakeBlockEntity(BEP bep, TechTier tier, PowerIntake kind) {
        super(bep, new MachineGuiParameters.Builder(MIB.id(kind.id(tier)), false).build(),
                kind == PowerIntake.COUPLER ? OrientationComponent.Params.noFacing(false, false)
                        : OrientationComponent.Params.noFacingNoOutput());
        this.kind = kind;
        voltage = MIBCableTiers.of(tier);
        rate = kind.rate(tier);
        buffer = new EnergyComponent(this, kind.capacity(tier));
        registerGuiComponent(new EnergyBar(new EnergyBar.Params(76, 39), buffer::getEu, buffer::getCapacity));
        registerComponents(buffer, inlet);
    }

    @Override public HatchType getHatchType() { return HatchTypes.ENERGY_INPUT; }
    @Override public boolean upgradesToSteel() { return false; }
    @Override public CableTier getCableTier() { return voltage; }
    @Override public MIInventory getInventory() { return MIInventory.EMPTY; }
    @Override public EnergyComponent getEnergyComponent() { return buffer; }
    @Override public void appendEnergyInputs(List<EnergyComponent> inputs) { inputs.add(buffer); }

    @Nullable
    MIEnergyStorage wiredPort(@Nullable Direction face) {
        if (face == null || kind == PowerIntake.COUPLER && face == orientation.outputDirection) return null;
        return inlet;
    }

    @Override
    protected void tickTransfer() {
        if (kind != PowerIntake.COUPLER || !isMatched() || inlet.receive(rate, true) == 0) return;
        Direction direction = orientation.outputDirection;
        BlockPos.MutableBlockPos cursor = getBlockPos().mutable();
        for (int distance = 1; distance <= PowerIntake.LINK_RANGE; distance++) {
            cursor.move(direction);
            if (!level.isInWorldBounds(cursor) || !level.isLoaded(cursor)) return;
            if (level.isEmptyBlock(cursor)) continue;
            if (level.getBlockEntity(cursor) instanceof PowerIntakeBlockEntity peer) {
                if (peer.kind == PowerIntake.COUPLER && !peer.isMatched() && peer.voltage == voltage
                        && peer.orientation.outputDirection == direction.getOpposite()) {
                    long accepted = inlet.receive(peer.buffer.getEu(), true);
                    if (accepted > 0) inlet.receive(peer.buffer.consumeEu(accepted, Simulation.ACT), false);
                }
            } else {
                var source = level.getCapability(EnergyApi.SIDED, cursor, direction.getOpposite());
                if (source != null && source.canExtract() && source.canConnect(voltage)) {
                    EnergyStorageUtil.move(source, inlet, rate);
                }
            }
            return;
        }
    }

    /** All cable faces and the directional link spend the same allowance for this world tick. */
    private final class Inlet implements MIEnergyStorage.NoExtract, MachineComponent.ServerOnly {
        @Override public boolean canConnect(CableTier tier) { return tier.getEu() <= voltage.getEu(); }
        @Override public boolean canReceive() { return true; }
        @Override public long getAmount() { return buffer.getEu(); }
        @Override public long getCapacity() { return buffer.getCapacity(); }

        @Override
        public long receive(long amount, boolean simulate) {
            if (amount <= 0 || level == null || level.isClientSide) return 0;
            long now = level.getGameTime();
            long used = meteredTick == now ? received : 0L;
            if (used >= rate || buffer.getRemainingCapacity() == 0) return 0;
            long accepted = buffer.insertEu(Math.min(amount, rate - used), simulate ? Simulation.SIMULATE : Simulation.ACT);
            if (!simulate && accepted > 0) {
                meteredTick = now;
                received = used + accepted;
            }
            return accepted;
        }

        @Override
        public void writeNbt(CompoundTag tag, HolderLookup.Provider registries) {
            if (level != null && meteredTick == level.getGameTime()) {
                tag.putLong("intakeTick", meteredTick);
                tag.putLong("intakeReceived", received);
            }
        }

        @Override
        public void readNbt(CompoundTag tag, HolderLookup.Provider registries, boolean upgrading) {
            meteredTick = tag.contains("intakeTick") ? tag.getLong("intakeTick") : Long.MIN_VALUE;
            received = Math.clamp(tag.getLong("intakeReceived"), 0L, rate);
        }
    }
}
