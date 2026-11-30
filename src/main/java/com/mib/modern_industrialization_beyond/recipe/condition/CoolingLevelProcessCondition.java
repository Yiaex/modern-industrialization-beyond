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
 * Enforces a minimum cooling module tier on cryogenic / fusion recipes.
 */
public record CoolingLevelProcessCondition(int minLevel) implements MachineProcessCondition {
    public static final MapCodec<CoolingLevelProcessCondition> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.INT.fieldOf("level").forGetter(CoolingLevelProcessCondition::minLevel))
                    .apply(instance, CoolingLevelProcessCondition::new));

    public static final StreamCodec<ByteBuf, CoolingLevelProcessCondition> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(CoolingLevelProcessCondition::new, CoolingLevelProcessCondition::minLevel);

    @Override
    public boolean canProcessRecipe(Context context, MachineRecipe recipe) {
        MachineBlockEntity be = context.getBlockEntity();
        if (be instanceof BeyondMultiblockBlockEntity beyond) {
            return beyond.getStructureCapabilities().coolingLevel() >= minLevel;
        }
        return false;
    }

    @Override
    public void appendDescription(List<Component> list) {
        list.add(Component.translatable("condition." + MIB.ID + ".cooling_level", minLevel));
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
