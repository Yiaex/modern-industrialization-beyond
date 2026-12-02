package com.mib.modern_industrialization_beyond.client.integration.jei;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.core.MIBItems;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.neoforged.fml.ModList;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Strictly isolated optional JEI integration plugin.
 * Discovered by JEI only when JEI is installed; zero JEI imports exist outside client.integration.jei.
 */
@JeiPlugin
public final class MIBJeiPlugin implements IModPlugin {
    public static final ResourceLocation PLUGIN_UID = MIB.id("jei_multiblock_plugin");
    @Nullable
    private static volatile IJeiRuntime runtime;

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        PreviewNavigation.install(jeiRuntime.getIngredientManager());
    }

    @Override
    public void onRuntimeUnavailable() {
        PreviewMouse.reset();
        PreviewNavigation.reset();
        runtime = null;
    }

    static <T> Optional<ITypedIngredient<?>> typed(IIngredientType<T> type, T value) {
        var rt = runtime;
        return rt == null ? Optional.empty()
                : rt.getIngredientManager().createTypedIngredient(type, value).map(hit -> hit);
    }

    public static boolean showRecipesFor(ItemStack stack, RecipeIngredientRole role) {
        return stack != null && !stack.isEmpty() && typed(VanillaTypes.ITEM_STACK, stack)
                .map(hit -> showIngredient(hit, role)).orElse(false);
    }

    static <T> boolean showIngredient(ITypedIngredient<T> ingredient, RecipeIngredientRole role) {
        var rt = runtime;
        if (rt == null) return false;
        var focus = rt.getJeiHelpers().getFocusFactory().createFocus(role, ingredient.getType(), ingredient.getIngredient());
        var gui = rt.getRecipesGui();
        PreviewNavigation.open(gui, () -> gui.show(focus));
        return true;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        PreviewMouse.install();
        registration.addRecipeCategories(new MIBMultiblockJeiCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        if (ModList.get().getModContainerById("multiblock_viewer")
                .filter(mod -> mod.getModInfo().getVersion().toString().equals("0.2.9"))
                .isPresent()
                && ModList.get().getModContainerById("ae2")
                .filter(mod -> {
                    var version = mod.getModInfo().getVersion();
                    return version.compareTo(new DefaultArtifactVersion("19.2.19")) >= 0
                            && version.compareTo(new DefaultArtifactVersion("20")) < 0;
                }).isPresent()) {
            ViewerDispatchTransfer.register(registration);
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<MIBMultiblockJeiRecipe> recipes = new ArrayList<>();
        for (UnifiedMultiblockDefinition def : UnifiedStructureRegistry.allUnifiedOrdered()) {
            recipes.add(new MIBMultiblockJeiRecipe(def));
        }
        registration.addRecipes(MIBMultiblockJeiCategory.RECIPE_TYPE, recipes);
        MIB.LOGGER.info("Registered {} unified multiblock structures ({} MIB + {} MI/addon) into optional JEI category.",
                recipes.size(),
                UnifiedStructureRegistry.allMibDefinitions().size(),
                UnifiedStructureRegistry.allVanillaAdaptedDefinitions().size());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        // Keep JEI's left catalyst bar clean and purposeful: only engineering tools sit on the catalyst rail.
        // Every MIB controller block already opens its exact structure page via R / U through setRecipe()!
        registration.addRecipeCatalyst(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get(), MIBMultiblockJeiCategory.RECIPE_TYPE);
        registration.addRecipeCatalyst(MIBItems.INDUSTRIAL_BLUEPRINT.get(), MIBMultiblockJeiCategory.RECIPE_TYPE);
    }
}
