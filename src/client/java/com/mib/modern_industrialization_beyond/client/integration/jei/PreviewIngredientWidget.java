package com.mib.modern_industrialization_beyond.client.integration.jei;

// Adapted from Yiaex/multiblock-viewer v0.2.9 (MIT); see META-INF/LICENSE-Multiblock-Viewer.txt.
import com.mib.modern_industrialization_beyond.client.structure.Multiblock3DRenderer;
import com.mib.modern_industrialization_beyond.structure.PreviewMaterialPlan;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.StructureReplacementResolver;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.visual.VisualFrameProfile;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.HashSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.inputs.RecipeSlotUnderMouse;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.gui.widgets.ISlottedRecipeWidget;
import mezz.jei.api.gui.widgets.ISlottedWidgetFactory;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.fluids.FluidStack;

/** Routes custom-drawn materials through JEI's native recipe-slot actions. */
final class PreviewIngredientWidget implements ISlottedWidgetFactory<MIBMultiblockJeiRecipe>, ISlottedRecipeWidget {
    private record IngredientKey(Object ingredient, DataComponentPatch components) {
        static IngredientKey of(Object value) {
            if (value instanceof ItemStack item) return new IngredientKey(item.getItem(), item.getComponentsPatch());
            var fluid = (FluidStack) value;
            return new IngredientKey(fluid.getFluid(), fluid.getComponentsPatch());
        }
    }

    private final MIBMultiblockJeiRecipe recipe;
    private final Map<IngredientKey, IRecipeSlotDrawable> slots = new HashMap<>();
    private double mouseX, mouseY;

    PreviewIngredientWidget(MIBMultiblockJeiRecipe recipe) {
        this.recipe = recipe;
    }

    private record CandidateGroup(Object member, Object flags, StructureSlotRole role, List<?> explicitCandidates) {}

    void addSlots(IRecipeLayoutBuilder layout) {
        var def = recipe.definition();
        var items = new LinkedHashSet<Item>();
        var fluids = new LinkedHashSet<Fluid>();
        for (var variant : def.publicVariants()) {
            var groups = new HashSet<CandidateGroup>();
            for (var cell : variant.cells().values()) {
                if (cell.requiredAir()) continue;
                var state = cell.previewState();
                items.add(state.getBlock().asItem());
                if (state.getBlock().asItem() == Items.AIR && !state.getFluidState().isEmpty()) {
                    fluids.add(PreviewMaterialPlan.sourceType(state.getFluidState().getType()));
                }
                if (groups.add(new CandidateGroup(cell.member(), cell.hatchFlags(), cell.role(), cell.resolvedCandidates()))) {
                    for (var candidate : StructureReplacementResolver.inspectCell(def, variant, def.minTier(), cell).candidates()) {
                        items.add(candidate.block().asItem());
                    }
                }
                if (!def.isVanillaAdapted() && (cell.role() == StructureSlotRole.CASING
                        || cell.role() == StructureSlotRole.PARALLEL_CORE || cell.role() == StructureSlotRole.PROCESSOR)) {
                    for (var tier : TechTier.values()) {
                        if (tier.isAtLeast(def.minTier())) items.add(Multiblock3DRenderer.resolveState(def, tier, cell).getBlock().asItem());
                    }
                    if (cell.role() == StructureSlotRole.CASING) {
                        for (var frame : VisualFrameProfile.values()) {
                            items.add(Multiblock3DRenderer.resolveState(def, def.minTier(), frame, cell).getBlock().asItem());
                        }
                    }
                }
            }
        }
        items.remove(Items.AIR);
        items.forEach(item -> addSlot(layout, VanillaTypes.ITEM_STACK, new ItemStack(item)));
        fluids.forEach(fluid -> addSlot(layout, NeoForgeTypes.FLUID_STACK, new FluidStack(fluid, 1000)));
    }

    private <T> void addSlot(IRecipeLayoutBuilder layout, IIngredientType<T> type, T value) {
        layout.addSlotToWidget(RecipeIngredientRole.RENDER_ONLY, this)
                .addIngredient(type, value)
                .setCustomRenderer(type, new HoverRenderer<>())
                .addRichTooltipCallback((slot, tooltip) -> {
                    tooltip.clear();
                    MIBMultiblockJeiCategory.addHoverTooltip(tooltip, recipe, mouseX, mouseY);
                });
    }

    @Override
    public void createWidgetForSlots(IRecipeExtrasBuilder extras, MIBMultiblockJeiRecipe recipe, List<IRecipeSlotDrawable> drawables) {
        for (var slot : drawables) {
            slot.getDisplayedIngredient().ifPresent(i -> slots.put(IngredientKey.of(i.getIngredient()), slot));
        }
        extras.addSlottedWidget(this, drawables);
    }

    @Override
    public ScreenPosition getPosition() {
        return new ScreenPosition(0, 0);
    }

    @Override
    public Optional<RecipeSlotUnderMouse> getSlotUnderMouse(double x, double y) {
        mouseX = x;
        mouseY = y;
        return MIBMultiblockJeiCategory.ingredientAt(recipe, x, y).map(i -> slots.get(IngredientKey.of(i.getIngredient())))
                .map(slot -> new RecipeSlotUnderMouse(slot, Mth.floor(x), Mth.floor(y)));
    }

    /** The category draws the icon or 3D model. Limit JEI's rectangular hover highlight to the pointer. */
    private static final class HoverRenderer<T> implements IIngredientRenderer<T> {
        @Override public void render(GuiGraphics graphics, T ingredient) {}
        @Override public List<Component> getTooltip(T ingredient, TooltipFlag flag) { return List.of(); }
        @Override public int getWidth() { return 1; }
        @Override public int getHeight() { return 1; }
    }
}
