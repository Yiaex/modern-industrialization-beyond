package com.mib.modern_industrialization_beyond.integration.ae2.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.inv.ListCraftingInventory;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import com.mib.modern_industrialization_beyond.integration.ae2.CpuPatternBatch;
import com.mib.modern_industrialization_beyond.integration.ae2.MEPatternHatchBlockEntity;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "appeng.crafting.execution.CraftingCpuLogic",
        "net.pedroksl.advanced_ae.common.logic.AdvCraftingCPULogic"
}, remap = false)
abstract class CraftingCpuMixin {
    @Shadow(remap = false) public abstract ListCraftingInventory getInventory();

    @WrapOperation(method = "executeCrafting", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingProvider;pushPattern(Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;)Z"),
            require = 0)
    private boolean mib$pushBatch(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] first,
            Operation<Boolean> original, @Local Map.Entry<?, ?> task, @Local(ordinal = 0) KeyCounter outputs,
            @Local(ordinal = 1) KeyCounter containers, @Local(argsOnly = true) IEnergyService energy,
            @Local LocalDoubleRef patternPower) {
        if (provider instanceof MEPatternHatchBlockEntity hatch && task.getValue() instanceof TaskProgressAccessor progress) {
            long remaining = progress.mib$getRemaining();
            double power = patternPower.get();
            int copies = CpuPatternBatch.tryDispatch(hatch, pattern, first, remaining, getInventory(), outputs,
                    containers, energy, power, inputs -> original.call(provider, pattern, inputs));
            if (copies > 1) {
                progress.mib$setRemaining(remaining - (copies - 1));
                patternPower.set(power * copies);
                return true;
            }
        }
        return original.call(provider, pattern, first);
    }
}
