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
 * Enforces a minimum cleanroom filtration level on precision semiconductor / nano recipes.
 */
public record CleanroomLevelProcessCondition(int minLevel) implements MachineProcessCondition {
    public static final MapCodec<CleanroomLevelProcessCondition> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.INT.fieldOf("level").forGetter(CleanroomLevelProcessCondition::minLevel))
                    .apply(instance, CleanroomLevelProcessCondition::new));

    public static final StreamCodec<ByteBuf, CleanroomLevelProcessCondition> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(CleanroomLevelProcessCondition::new, CleanroomLevelProcessCondition::minLevel);

    @Override
    public boolean canProcessRecipe(Context context, MachineRecipe recipe) {
        MachineBlockEntity be = context.getBlockEntity();
        if (be instanceof BeyondMultiblockBlockEntity beyond) {
            return beyond.getStructureCapabilities().cleanroomLevel() >= minLevel;
        }
        return false;
    }

    @Override
    public void appendDescription(List<Component> list) {
        list.add(Component.translatable("condition." + MIB.ID + ".cleanroom_level", minLevel));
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
