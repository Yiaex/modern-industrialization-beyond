package com.mib.modern_industrialization_beyond.recipe.condition;

import aztech.modern_industrialization.machines.MachineBlockEntity;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.condition.MachineProcessCondition;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMultiblockBlockEntity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Enforces machine-specific v2 architectural capability requirements on recipes:
 * grinding_tier, pressure_tier, assembly_precision, cutting_precision, electrode_tier,
 * rotor_tier, tower_height, assembly_stations, vacuum_tier, magnetic_confinement, quantum_compute_tier.
 */
public record MachinePropertyProcessCondition(String property, int minLevel) implements MachineProcessCondition {
    public static final MapCodec<MachinePropertyProcessCondition> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.STRING.fieldOf("property").forGetter(MachinePropertyProcessCondition::property),
                    Codec.INT.fieldOf("min_level").forGetter(MachinePropertyProcessCondition::minLevel))
                    .apply(instance, MachinePropertyProcessCondition::new));

    public static final StreamCodec<ByteBuf, MachinePropertyProcessCondition> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, MachinePropertyProcessCondition::property,
            ByteBufCodecs.VAR_INT, MachinePropertyProcessCondition::minLevel,
            MachinePropertyProcessCondition::new);

    @Override
    public boolean canProcessRecipe(Context context, MachineRecipe recipe) {
        MachineBlockEntity be = context.getBlockEntity();
        if (be instanceof BeyondMultiblockBlockEntity beyond) {
            return beyond.getStructureCapabilities().getPropertyLevel(property) >= minLevel;
        }
        return false;
    }

    @Override
    public void appendDescription(List<Component> list) {
        list.add(Component.translatable(
                "condition." + MIB.ID + ".machine_property",
                Component.translatable("property." + MIB.ID + "." + property),
                minLevel));
    }

    @Override
    public MapCodec<? extends MachineProcessCondition> codec() {
        return CODEC;
    }

    @Override
    public StreamCodec<? super RegistryFriendlyByteBuf, ? extends MachineProcessCondition> streamCodec() {
        return STREAM_CODEC;
    }
}
