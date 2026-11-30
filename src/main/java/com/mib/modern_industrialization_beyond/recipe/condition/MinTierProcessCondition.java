package com.mib.modern_industrialization_beyond.recipe.condition;

import aztech.modern_industrialization.api.energy.CableTierHolder;
import aztech.modern_industrialization.machines.MachineBlockEntity;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.condition.MachineProcessCondition;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.energy.MIBCableTiers;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.progression.TieredMachineHolder;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;

/**
 * MI MachineProcessCondition enforcing a minimum MIB TechTier on any recipe.
 * Prevents vanilla MI low-tier machines from bypassing IV..ST progression gates.
 */
public record MinTierProcessCondition(TechTier minTier) implements MachineProcessCondition {
    public static final MapCodec<MinTierProcessCondition> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    TechTier.CODEC.fieldOf("tier").forGetter(MinTierProcessCondition::minTier))
                    .apply(instance, MinTierProcessCondition::new));

    public static final StreamCodec<ByteBuf, MinTierProcessCondition> STREAM_CODEC =
            TechTier.STREAM_CODEC.map(MinTierProcessCondition::new, MinTierProcessCondition::minTier);

    @Override
    public boolean canProcessRecipe(Context context, MachineRecipe recipe) {
        MachineBlockEntity be = context.getBlockEntity();
        if (be instanceof TieredMachineHolder tiered) {
            return tiered.getMachineTier().isAtLeast(minTier);
        }
        if (be instanceof CableTierHolder cableTierHolder) {
            TechTier effective = MIBCableTiers.fromCableTier(cableTierHolder.getCableTier());
            return effective.isAtLeast(minTier);
        }
        // Vanilla non-tiered machines cannot bypass IV+ stage gates
        return !minTier.isMultithreadingAllowed();
    }

    @Override
    public void appendDescription(List<Component> list) {
        list.add(Component.translatable("condition." + MIB.ID + ".min_tier", minTier.displayName()));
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
