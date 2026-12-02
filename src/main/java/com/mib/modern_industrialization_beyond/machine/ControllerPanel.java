package com.mib.modern_industrialization_beyond.machine;

import aztech.modern_industrialization.machines.gui.GuiComponentServer;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.processing.BatchState;
import com.mib.modern_industrialization_beyond.processing.PauseReason;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;

/** Live summary for the native MI multiblock panel. The service slots belong to MI's SlotPanel. */
public record ControllerPanel(BeyondMultiblockBlockEntity controller) implements GuiComponentServer<Unit, ControllerPanel.Status> {
    public record Status(boolean formed, boolean enabled, TechTier tier, BatchState state, PauseReason reason,
            int threads, int maxThreads, int parallel, long power, int progressPercent) {}

    public static final Type<Unit, Status> TYPE = new Type<>(MIB.id("controller_panel"), StreamCodec.unit(Unit.INSTANCE),
            StreamCodec.of((buf, v) -> {
                buf.writeBoolean(v.formed());
                buf.writeBoolean(v.enabled());
                buf.writeEnum(v.tier());
                buf.writeEnum(v.state());
                buf.writeEnum(v.reason());
                buf.writeVarInt(v.threads());
                buf.writeVarInt(v.maxThreads());
                buf.writeVarInt(v.parallel());
                buf.writeVarLong(v.power());
                buf.writeByte(v.progressPercent());
            }, (RegistryFriendlyByteBuf buf) -> new Status(buf.readBoolean(), buf.readBoolean(), buf.readEnum(TechTier.class),
                    buf.readEnum(BatchState.class), buf.readEnum(PauseReason.class), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarLong(), buf.readByte())));

    @Override public Unit getParams() { return Unit.INSTANCE; }
    @Override public Type<Unit, Status> getType() { return TYPE; }

    @Override
    public Status extractData() {
        var engine = controller.getProcessingEngine();
        var batch = engine.getActiveBatch();
        var caps = controller.getStructureCapabilities();
        var config = controller.getUserConfig();
        return new Status(caps.valid(), config.isEnabled(), caps.valid() ? caps.machineTier() : controller.getMinMachineTier(),
                engine.getCurrentState(), engine.getPauseReason(), engine.getActiveThreadCount(), config.effectiveThreadLimit(caps),
                config.effectiveParallelLimit(caps), controller.getWorldTickPower(),
                batch == null ? -1 : Math.min(100, Math.round(100 * batch.getProgress())));
    }
}
