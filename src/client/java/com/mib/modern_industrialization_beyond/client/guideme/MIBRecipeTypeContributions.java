package com.mib.modern_industrialization_beyond.client.guideme;

import aztech.modern_industrialization.MIText;
import aztech.modern_industrialization.client.compat.guideme.recipe.LytMachineRecipeSlots;
import aztech.modern_industrialization.client.compat.guideme.recipe.header.LytMachineRecipeHeader;
import aztech.modern_industrialization.client.compat.guideme.recipe.header.LytMachineRecipeHeaderConditionItemImage;
import aztech.modern_industrialization.client.compat.guideme.recipe.header.LytMachineRecipeHeaderEuCostImage;
import aztech.modern_industrialization.compat.rei.machines.MachineCategoryParams;
import aztech.modern_industrialization.compat.rei.machines.ReiMachineRecipes;
import aztech.modern_industrialization.machines.recipe.MachineRecipe;
import aztech.modern_industrialization.machines.recipe.MachineRecipeType;
import aztech.modern_industrialization.util.TextHelper;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.integration.viewer.MIBViewerIntegration;
import com.mib.modern_industrialization_beyond.recipe.MIBRecipeTypes;
import guideme.compiler.tags.RecipeTypeMappingSupplier;
import guideme.document.DefaultStyles;
import guideme.document.block.AlignItems;
import guideme.document.block.LytBlock;
import guideme.document.block.LytParagraph;
import guideme.document.block.recipes.LytStandardRecipeBox;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

/**
 * Registers GuideME {@code <Recipe>} / {@code <RecipeFor>} / {@code <RecipesFor>} handlers
 * for every custom {@link MachineRecipeType} registered by Modern Industrialization: Beyond.
 *
 * Modern Industrialization's own {@code MIRecipeTypeContributions} only iterates
 * {@code MIMachineRecipeTypes.getRecipeTypes()}, leaving addon {@link MachineRecipeType}s
 * without a GuideME handler ("Couldn't find a handler for recipe ...").
 * Discovered automatically by GuideME's {@code RecipeCompiler} via Java {@link java.util.ServiceLoader}.
 */
public final class MIBRecipeTypeContributions implements RecipeTypeMappingSupplier {
    private static final Set<ResourceLocation> LOGGED_MISSING_CATEGORIES = ConcurrentHashMap.newKeySet();

    @Override
    public void collect(RecipeTypeMappings mappings) {
        // Ensure REI/GuideME categories are initialized regardless of setup ordering.
        MIBViewerIntegration.init();

        for (MachineRecipeType recipeType : MIBRecipeTypes.all()) {
            mappings.add(recipeType, MIBRecipeTypeContributions::buildMachineRecipeBox);
        }
    }

    private static LytBlock buildMachineRecipeBox(RecipeHolder<MachineRecipe> holder) {
        MachineRecipe recipe = holder.value();
        MachineCategoryParams params = findCategoryParams(recipe);
        if (params == null) {
            if (LOGGED_MISSING_CATEGORIES.add(holder.id())) {
                MIB.LOGGER.error(
                        "GuideME recipe box missing MachineCategoryParams for MIB recipe {} (type={})",
                        holder.id(),
                        BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()));
            }
            LytParagraph fallback = new LytParagraph();
            fallback.appendText(Component.translatable(
                    "guideme." + MIB.ID + ".error.missing_recipe_category",
                    holder.id().toString()).getString());
            return fallback;
        }

        MachineCategoryParams.Dimensions dims = params.calculateDimensions();
        ItemStack iconStack = params.workstations.isEmpty()
                ? ItemStack.EMPTY
                : BuiltInRegistries.ITEM.get(params.workstations.getFirst()).getDefaultInstance();

        String titleKey = "rei_categories.%s.%s".formatted(
                params.category.getNamespace(),
                params.category.getPath());

        return LytStandardRecipeBox.builder()
                .icon(iconStack)
                .title(Component.translatable(titleKey).getString())
                .addTop(buildMachineHeader(params, dims, recipe))
                .customBody(new LytMachineRecipeSlots(params, dims, recipe))
                .build(holder);
    }

    @Nullable
    private static MachineCategoryParams findCategoryParams(MachineRecipe recipe) {
        for (MachineCategoryParams params : ReiMachineRecipes.categories.values()) {
            if (params.recipeType == recipe.getType() && params.recipePredicate.test(recipe)) {
                return params;
            }
        }
        return null;
    }

    private static LytBlock buildMachineHeader(
            MachineCategoryParams params,
            MachineCategoryParams.Dimensions dims,
            MachineRecipe recipe) {
        LytMachineRecipeHeader header = new LytMachineRecipeHeader(params, recipe, dims.width());
        header.setGap(2);
        header.setAlignItems(AlignItems.CENTER);
        header.append(new LytMachineRecipeHeaderEuCostImage(params.steamMode));

        LytParagraph euParagraph = new LytParagraph();
        euParagraph.setStyle(DefaultStyles.CRAFTING_RECIPE_TYPE);
        euParagraph.appendText(TextHelper.getEuTextTick(recipe.eu).getString());
        header.append(euParagraph);

        boolean hasConditions = params.includeRecipeConditionDisplay(recipe);
        if (hasConditions) {
            LytMachineRecipeHeaderConditionItemImage condImage =
                    new LytMachineRecipeHeaderConditionItemImage(params.getRecipeConditionDisplayItems(recipe));
            condImage.setMarginLeft(5);
            condImage.setMarginRight(5);
            header.append(condImage);
        }

        LytParagraph durationParagraph = new LytParagraph();
        durationParagraph.setStyle(DefaultStyles.CRAFTING_RECIPE_TYPE);
        durationParagraph.appendText(
                MIText.BaseDurationSeconds.text(recipe.duration / 20.0).getString());
        if (!hasConditions) {
            durationParagraph.setMarginLeft(10);
        }
        header.append(durationParagraph);
        return header;
    }
}
