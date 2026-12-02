package com.mib.modern_industrialization_beyond.client.mixin;

// Adapted from Yiaex/multiblock-viewer v0.2.9 (MIT); see META-INF/LICENSE-Multiblock-Viewer.txt.
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mib.modern_industrialization_beyond.client.integration.jei.PreviewNavigation;
import mezz.jei.api.recipe.IFocusGroup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "mezz.jei.gui.recipes.RecipeGuiLogic", remap = false)
abstract class JeiLookupHistoryMixin implements PreviewNavigation.History {
    @WrapMethod(method = "showFocus", require = 0)
    private boolean mib$followHoveredIngredient(IFocusGroup focuses, Operation<Boolean> original) {
        return PreviewNavigation.nativeLookup(focuses, () -> original.call(focuses));
    }

    @Inject(method = "setState(Lmezz/jei/gui/recipes/lookups/ILookupState;Z)Z", at = @At("RETURN"), require = 0)
    private void mib$onLookupChanged(@Coerce Object lookup, boolean saveHistory, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ()) {
            PreviewNavigation.changed(this, lookup);
        }
    }
}
