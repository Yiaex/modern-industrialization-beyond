package com.mib.modern_industrialization_beyond.smallmachine;

import aztech.modern_industrialization.inventory.HackySlot;
import aztech.modern_industrialization.inventory.SlotGroup;
import aztech.modern_industrialization.machines.MachineBlockEntity;
import aztech.modern_industrialization.machines.gui.GuiComponent;
import aztech.modern_industrialization.machines.gui.GuiComponentServer;
import com.mib.modern_industrialization_beyond.MIB;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Native Modern Industrialization {@link GuiComponentServer} that renders directly inside MI's
 * native {@code MachineScreen}:
 * 1. Syncs machine-specific industrial telemetry (filtration pressure/filtrate, flotation reagent/slurry,
 *    magnetic flux/grade, roasting temp/acid recovery, leaching pressure, sifter Hz, washer flow).
 * 2. Exposes MIB's single-block Specialization Module slot as a native MI side slot via
 *    {@link GuiComponent.MenuFacade#addSlotToMenu} using {@link SlotGroup#UPGRADES}.
 */
public final class SmallMineralTelemetryGuiComponent
        implements GuiComponentServer<SmallMineralTelemetryGuiComponent.Params, SmallMineralTelemetryGuiComponent.Data> {

    public static final int SPEC_SLOT_X = -20;
    public static final int SPEC_SLOT_Y = 18;

    public record Params(int machineTypeOrdinal, int barX, int barY, int barWidth) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Params> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.machineTypeOrdinal);
                    buf.writeVarInt(p.barX);
                    buf.writeVarInt(p.barY);
                    buf.writeVarInt(p.barWidth);
                },
                buf -> new Params(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
    }

    public record Data(
            boolean active,
            long currentEuPerTick,
            long effectiveMaxEu,
            int completedCycles,
            int primaryMetric,
            int secondaryMetric,
            int upgradeOrdinal,
            int byproductBonusPct,
            int energySavingsPct,
            boolean autoExtractActive) {

        public static final StreamCodec<RegistryFriendlyByteBuf, Data> STREAM_CODEC = StreamCodec.of(
                (buf, d) -> {
                    buf.writeBoolean(d.active);
                    buf.writeVarLong(d.currentEuPerTick);
                    buf.writeVarLong(d.effectiveMaxEu);
                    buf.writeVarInt(d.completedCycles);
                    buf.writeVarInt(d.primaryMetric);
                    buf.writeVarInt(d.secondaryMetric);
                    buf.writeVarInt(d.upgradeOrdinal);
                    buf.writeVarInt(d.byproductBonusPct);
                    buf.writeVarInt(d.energySavingsPct);
                    buf.writeBoolean(d.autoExtractActive);
                },
                buf -> new Data(
                        buf.readBoolean(),
                        buf.readVarLong(),
                        buf.readVarLong(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readVarInt(),
                        buf.readBoolean()));
    }

    public static final GuiComponentServer.Type<Params, Data> TYPE = new GuiComponentServer.Type<>(
            MIB.id("small_mineral_telemetry"),
            Params.STREAM_CODEC,
            Data.STREAM_CODEC);

    private final MachineBlockEntity host;
    private final SmallMachineSpecializationComponent specialization;
    private final Params params;
    private final Supplier<Data> dataSupplier;

    public SmallMineralTelemetryGuiComponent(
            MachineBlockEntity host,
            SmallMachineSpecializationComponent specialization,
            Params params,
            Supplier<Data> dataSupplier) {
        this.host = host;
        this.specialization = specialization;
        this.params = params;
        this.dataSupplier = dataSupplier;
    }

    @Override
    public Params getParams() {
        return params;
    }

    @Override
    public Data extractData() {
        return dataSupplier.get();
    }

    @Override
    public GuiComponentServer.Type<Params, Data> getType() {
        return TYPE;
    }

    @Override
    public void setupMenu(GuiComponent.MenuFacade menu) {
        menu.addSlotToMenu(new HackySlot(SPEC_SLOT_X, SPEC_SLOT_Y) {
            @Override
            protected ItemStack getRealStack() {
                return specialization.getStack().copy();
            }

            @Override
            protected void setRealStack(ItemStack stack) {
                specialization.setStackServer(host, stack);
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof SmallMachineUpgradeItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        }, SlotGroup.UPGRADES);
    }
}
