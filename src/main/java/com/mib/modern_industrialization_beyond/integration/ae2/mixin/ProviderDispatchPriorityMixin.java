package com.mib.modern_industrialization_beyond.integration.ae2.mixin;

import appeng.api.networking.crafting.ICraftingProvider;
import com.google.common.collect.Iterators;
import com.mib.modern_industrialization_beyond.integration.ae2.MEPatternHatchBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.TreeMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** AE2 ranks different patterns by priority but normally cycles all providers of an identical pattern. */
@Pseudo
@Mixin(targets = "appeng.me.service.helpers.NetworkCraftingProviders$CraftingProviderList", remap = false)
abstract class ProviderDispatchPriorityMixin {
    @Shadow @Final private List<ICraftingProvider> providers;
    @Unique private List<Iterable<ICraftingProvider>> mib$groups;

    @Inject(method = {"add", "remove"}, at = @At("RETURN"), require = 2)
    private void mib$invalidate(ICraftingProvider provider, CallbackInfo ci) {
        mib$groups = null;
    }

    @Inject(method = "iterator", at = @At("HEAD"), cancellable = true, require = 1)
    private void mib$prioritize(CallbackInfoReturnable<Iterator<ICraftingProvider>> ci) {
        if (mib$groups == null) {
            mib$groups = List.of();
            if (providers.size() > 1 && providers.stream().anyMatch(p -> p instanceof MEPatternHatchBlockEntity && p.getPatternPriority() != 0)) {
                var groups = new TreeMap<Integer, List<ICraftingProvider>>(Comparator.reverseOrder());
                for (var provider : providers) {
                    groups.computeIfAbsent(provider.getPatternPriority(), ignored -> new ArrayList<>()).add(provider);
                }
                if (groups.size() > 1) {
                    mib$groups = new ArrayList<>(groups.size());
                    for (var group : groups.values()) {
                        var cycle = Iterators.cycle(group);
                        mib$groups.add(() -> Iterators.limit(cycle, group.size()));
                    }
                }
            }
        }
        if (!mib$groups.isEmpty()) {
            ci.setReturnValue(Iterators.concat(Iterators.transform(mib$groups.iterator(), Iterable::iterator)));
        }
    }
}
