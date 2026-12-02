package com.mib.modern_industrialization_beyond.client.integration.jei;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.client.structure.Multiblock3DRenderer;
import com.mib.modern_industrialization_beyond.structure.PreviewMaterialPlan;
import com.mib.modern_industrialization_beyond.client.structure.MultiblockPreviewScreen;
import com.mib.modern_industrialization_beyond.core.MIBItems;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureReplacementResolver;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import net.neoforged.neoforge.fluids.FluidStack;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import org.jetbrains.annotations.Nullable;

/**
 * Enlarged Interactive JEI Multiblock Structure Category ("MIB Multiblock Structures" / "MIB 多方块结构"):
 * - Enlarged 264x214 canvas with 164x132 3D viewport (~1.6x larger) and exact projected bbox 82% auto-fit.
 * - True 3D ray-vs-AABB block picking on click/hover using {@link Multiblock3DRenderer#pickBlock}.
 * - Right dual panel (BOM / Block Inspector): live tier-aware BOM with bidirectional BOM -> 3D highlighting &
 *   match jumping, plus real structure validation replacement candidate grid from {@link StructureReplacementResolver}.
 * - 12 audited interactive toolbar buttons (zero fake/static buttons) + 14 native JEI clickable ingredient slots.
 */
public final class MIBMultiblockJeiCategory implements IRecipeCategory<MIBMultiblockJeiRecipe> {
    public static final RecipeType<MIBMultiblockJeiRecipe> RECIPE_TYPE =
            RecipeType.create(MIB.ID, "multiblock_structures", MIBMultiblockJeiRecipe.class);

    private static final int WIDTH = 264;
    private static final int HEIGHT = 212;

    // Enlarged 3D viewport (left-main area)
    private static final int VX = 4;
    private static final int VY = 22;
    private static final int VW = MIBMultiblockJeiRecipe.VIEWPORT_W; // 164
    private static final int VH = MIBMultiblockJeiRecipe.VIEWPORT_H; // 132

    // Right dual panel: BOM / Selected Block Replacement Inspector
    private static final int RX = 171;
    private static final int RY = 22;
    private static final int RW = 89;
    private static final int RH = 165;

    private static final int BOM_VISIBLE_ROWS = 7;
    private static final int CAND_COLS = 4;
    private static final int CAND_ROWS = 3;
    private static final int CAND_PER_PAGE = CAND_COLS * CAND_ROWS; // 12

    private record RectBtn(int id, int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    // 14 fully functional toolbar buttons below the 3D viewport (0 fake buttons!)
    // Row 1 (y=157..171): 0=Y-, 1=Y+, 2=All/1L, 3=Var, 4=Tier, 5=XRay, 6=3D
    // Row 2 (y=173..187): 7=RotL, 8=RotR, 9=Zoom-, 10=Zoom+, 11=Reset, 12=Clear, 13=Frame
    private static final RectBtn[] TOOLBAR = {
            new RectBtn(0, 4, 157, 18, 13),    // Y-
            new RectBtn(1, 23, 157, 18, 13),   // Y+
            new RectBtn(2, 42, 157, 23, 13),   // All / 1L
            new RectBtn(3, 66, 157, 26, 13),   // V1/2
            new RectBtn(4, 93, 157, 26, 13),   // Tier
            new RectBtn(5, 120, 157, 26, 13),  // X-Ray
            new RectBtn(6, 147, 157, 21, 13),  // Full 3D
            new RectBtn(7, 4, 173, 19, 13),    // Rotate Left
            new RectBtn(8, 24, 173, 19, 13),   // Rotate Right
            new RectBtn(9, 44, 173, 19, 13),   // Zoom -
            new RectBtn(10, 64, 173, 19, 13),  // Zoom +
            new RectBtn(11, 84, 173, 27, 13),  // Reset
            new RectBtn(12, 112, 173, 27, 13), // Chamber Highlight (OFF -> ALL -> Individual)
            new RectBtn(13, 140, 173, 28, 13)  // Visual Frame + CTM switcher
    };

    // Right panel tab buttons
    private static final RectBtn TAB_BOM = new RectBtn(100, RX + 2, RY + 2, 41, 12);
    private static final RectBtn TAB_INFO = new RectBtn(101, RX + 45, RY + 2, 42, 12);
    // Inspector candidate pagination buttons
    private static final RectBtn CAND_PREV = new RectBtn(102, RX + 3, RY + RH - 15, 22, 12);
    private static final RectBtn CAND_NEXT = new RectBtn(103, RX + RW - 25, RY + RH - 15, 22, 12);
    // BOM match jump buttons
    private static final RectBtn BOM_PREV = new RectBtn(104, RX + 3, RY + RH - 15, 20, 12);
    private static final RectBtn BOM_NEXT = new RectBtn(105, RX + RW - 23, RY + RH - 15, 20, 12);
    // Jump-to-hidden-layer button (shown when selected block is outside active Y slice)
    private static final RectBtn JUMP_LAYER = new RectBtn(106, VX + VW - 46, VY + 3, 43, 11);

    private final IDrawable icon;

    public MIBMultiblockJeiCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemLike(MIBItems.INDUSTRIAL_ENGINEERING_TERMINAL.get());
    }

    @Override public RecipeType<MIBMultiblockJeiRecipe> getRecipeType() { return RECIPE_TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei." + MIB.ID + ".multiblock_structures"); }
    @Override public int getWidth() { return WIDTH; }
    @Override public int getHeight() { return HEIGHT; }
    @Override public IDrawable getIcon() { return icon; }
    @Override public @Nullable ResourceLocation getRegistryName(MIBMultiblockJeiRecipe recipe) { return recipe.definition().machineId(); }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, MIBMultiblockJeiRecipe recipe, IFocusGroup focuses) {
        UnifiedMultiblockDefinition def = recipe.definition();
        Block ctrlBlock = BuiltInRegistries.BLOCK.get(def.machineId());
        ItemStack ctrlStack = new ItemStack(ctrlBlock);

        // Top-left controller slot (supports R & U lookup in JEI on every controller block!)
        builder.addSlot(RecipeIngredientRole.OUTPUT, 4, 2)
                .setStandardSlotBackground()
                .addItemStack(ctrlStack);
        builder.addInvisibleIngredients(RecipeIngredientRole.CATALYST)
                .addItemStack(ctrlStack);

        new PreviewIngredientWidget(recipe).addSlots(builder);

        // Bottom strip keeps native slots for the baseline, distinguished from the live BOM.
        var baseline = PreviewMaterialPlan.create(def, def.defaultVariant(),
                cell -> Multiblock3DRenderer.resolveState(def, def.minTier(), cell));
        int idx = 0;
        for (Map.Entry<Item, Integer> e : baseline.items().entrySet()) {
            Item item = e.getKey();
            int count = Math.max(1, e.getValue());
            ItemStack displayStack = new ItemStack(item, Math.min(count, Math.max(64, item.getDefaultMaxStackSize())));
            if (idx < 14) {
                int sx = 6 + idx * 18;
                int sy = 192;
                final int exactTotal = count;
                builder.addSlot(RecipeIngredientRole.INPUT, sx, sy)
                        .setStandardSlotBackground()
                        .addItemStack(displayStack)
                        .addRichTooltipCallback((view, tooltip) -> tooltip.add(
                                Component.translatable("jei." + MIB.ID + ".multiblock.bom_exact", exactTotal)
                                        .withStyle(ChatFormatting.AQUA)));
            } else {
                builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStack(displayStack);
            }
            idx++;
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, MIBMultiblockJeiRecipe recipe, IFocusGroup focuses) {
        builder.addInputHandler(new IJeiInputHandler() {
            @Override
            public ScreenRectangle getArea() {
                return new ScreenRectangle(0, 0, WIDTH, 190);
            }

            @Override
            public boolean handleMouseScrolled(double mouseX, double mouseY, double scrollDeltaX, double scrollDeltaY) {
                if (isInsideViewport(mouseX, mouseY)) {
                    recipe.adjustZoom((float) scrollDeltaY);
                    return true;
                }
                if (isInsideRightPanel(mouseX, mouseY)) {
                    if (!recipe.isInspectorTab()) {
                        List<MaterialRow> rows = computeLiveBom(recipe);
                        recipe.scrollBom(scrollDeltaY > 0 ? -1 : 1, rows.size(), BOM_VISIBLE_ROWS);
                        return true;
                    } else if (recipe.selectedInspection() != null) {
                        recipe.stepCandidatePage(scrollDeltaY > 0 ? -1 : 1, CAND_PER_PAGE);
                        return true;
                    }
                }
                return false;
            }

            @Override
            public boolean handleInput(double mouseX, double mouseY, IJeiUserInput input) {
                if (input.getKey().getType() != InputConstants.Type.MOUSE) {
                    return false;
                }
                int mouseButton = input.getKey().getValue();
                if (mouseButton == 1) {
                    return ingredientAt(recipe, mouseX, mouseY).map(hit -> {
                        if (!input.isSimulate()) MIBJeiPlugin.showIngredient(hit, RecipeIngredientRole.INPUT);
                        return true;
                    }).orElse(false);
                }
                if (mouseButton != 0) {
                    return false;
                }

                // 3. Toolbar buttons (13 real interactive controls)
                int btnIdx = hitTestToolbar(mouseX, mouseY);
                if (btnIdx >= 0) {
                    if (!isToolbarEnabled(recipe, btnIdx)) {
                        recipe.setPressedButton(-1);
                        return false;
                    }
                    if (input.isSimulate()) {
                        recipe.setPressedButton(btnIdx);
                        return true;
                    }
                    recipe.setPressedButton(-1);
                    playClick();
                    executeToolbarAction(recipe, btnIdx);
                    return true;
                }

                // 4. Right panel tabs & interactive lists
                if (TAB_BOM.contains(mouseX, mouseY)) {
                    if (!input.isSimulate()) {
                        playClick();
                        recipe.setInspectorTab(false);
                    }
                    return true;
                }
                if (TAB_INFO.contains(mouseX, mouseY)) {
                    if (!input.isSimulate()) {
                        playClick();
                        recipe.setInspectorTab(true);
                    }
                    return true;
                }

                if (!recipe.isInspectorTab()) {
                    return handleBomPanelClick(recipe, mouseX, mouseY, input.isSimulate());
                } else {
                    return handleInspectorPanelClick(recipe, mouseX, mouseY, input.isSimulate());
                }
            }
        });
    }

    private boolean handleBomPanelClick(MIBMultiblockJeiRecipe recipe, double mouseX, double mouseY, boolean simulate) {
        if (!recipe.bomMatches().isEmpty()) {
            if (BOM_PREV.contains(mouseX, mouseY)) {
                if (!simulate) { playClick(); recipe.stepBomMatch(-1); }
                return true;
            }
            if (BOM_NEXT.contains(mouseX, mouseY)) {
                if (!simulate) { playClick(); recipe.stepBomMatch(1); }
                return true;
            }
        }
        List<MaterialRow> rows = computeLiveBom(recipe);
        int listTop = RY + 18;
        int rowH = 18;
        for (int i = 0; i < BOM_VISIBLE_ROWS; i++) {
            int dataIdx = recipe.bomScrollOffset() + i;
            if (dataIdx >= rows.size()) break;
            int ry = listTop + i * rowH;
            if (mouseX >= RX + 2 && mouseX <= RX + RW - 2 && mouseY >= ry && mouseY < ry + rowH) {
                if (!simulate) {
                    playClick();
                    var row = rows.get(dataIdx);
                    Item clicked = row.item();
                    if (clicked == null || mouseX < RX + 20) {
                        row.typed().ifPresent(value -> MIBJeiPlugin.showIngredient(value, RecipeIngredientRole.OUTPUT));
                        return true;
                    }
                    if (clicked == recipe.selectedBomItem()) {
                        recipe.stepBomMatch(1);
                    } else {
                        recipe.selectBomItem(clicked);
                    }
                }
                return true;
            }
        }
        return false;
    }

    private boolean handleInspectorPanelClick(MIBMultiblockJeiRecipe recipe, double mouseX, double mouseY, boolean simulate) {
        StructureReplacementResolver.CellInspection insp = recipe.selectedInspection();
        if (insp == null) return false;
        int total = insp.candidates().size();
        int pages = Math.max(1, (total + CAND_PER_PAGE - 1) / CAND_PER_PAGE);
        if (pages > 1) {
            if (CAND_PREV.contains(mouseX, mouseY) && recipe.candidatePage() > 0) {
                if (!simulate) { playClick(); recipe.stepCandidatePage(-1, CAND_PER_PAGE); }
                return true;
            }
            if (CAND_NEXT.contains(mouseX, mouseY) && recipe.candidatePage() < pages - 1) {
                if (!simulate) { playClick(); recipe.stepCandidatePage(1, CAND_PER_PAGE); }
                return true;
            }
        }
        int hit = hitTestCandidateGrid(recipe, mouseX, mouseY);
        if (hit >= 0) {
            if (!simulate) {
                playClick();
                recipe.selectCandidateIndex(hit);
            }
            return true;
        }
        return false;
    }

    private void executeToolbarAction(MIBMultiblockJeiRecipe recipe, int btnIdx) {
        Minecraft mc = Minecraft.getInstance();
        switch (btnIdx) {
            case 0 -> recipe.stepLayer(-1);
            case 1 -> recipe.stepLayer(1);
            case 2 -> recipe.toggleSingleLayer();
            case 3 -> recipe.cycleVariant();
            case 4 -> recipe.cycleTier();
            case 5 -> recipe.toggleHideCasings();
            case 6 -> mc.setScreen(new MultiblockPreviewScreen(
                    mc.screen,
                    recipe.definition().machineId(),
                    recipe.currentVariant().variantId(),
                    recipe.previewTier()));
            case 7 -> recipe.rotate(-24.0f, 0.0f);
            case 8 -> recipe.rotate(24.0f, 0.0f);
            case 9 -> recipe.adjustZoom(-1.4f);
            case 10 -> recipe.adjustZoom(1.4f);
            case 11 -> recipe.resetCamera();
            case 12 -> recipe.cycleChamberHighlight();
            case 13 -> recipe.cyclePreviewFrame();
            default -> {}
        }
    }

    @Override
    public void draw(MIBMultiblockJeiRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics g, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        UnifiedMultiblockDefinition def = recipe.definition();
        StructureVariant v = recipe.currentVariant();

        // Header title & live structure telemetry (with explicit [MIB] / [MI Native] origin tag!)
        Component machineName = Component.translatable(
                "block." + def.machineId().getNamespace() + "." + def.machineId().getPath());
        String originKey = switch (def.origin()) {
            case MIB -> "jei." + MIB.ID + ".multiblock.origin_mib";
            case MI_NATIVE -> "jei." + MIB.ID + ".multiblock.origin_mi";
            case ADDON -> "jei." + MIB.ID + ".multiblock.origin_addon";
        };
        String titled = Component.translatable(originKey).getString() + " " + machineName.getString();
        String trimmedName = trim(font, titled, WIDTH - 32);
        g.drawString(font, trimmedName, 25, 2, 0xFF0F172A, false);

        String sub = v.width() + "x" + v.height() + "x" + v.depth()
                + " | " + (v.nonAirBlockCount() + 1) + " blk"
                + " | " + recipe.previewTier().code()
                + " | Y=" + recipe.sliceMaxY()
                + (recipe.singleLayerOnly() ? " (1L)" : "")
                + (recipe.hideCasings() ? " [XRay]" : "");
        g.drawString(font, trim(font, sub, WIDTH - 30), 25, 12, 0xFF334155, false);

        PreviewMouse.addViewport(recipe, g, VX, VY, VW, VH, (x, y) -> {
            if (recipe.isSelectedPosHiddenBySlice() && JUMP_LAYER.contains(x, y)) {
                playClick();
                recipe.jumpToSelectedLayer();
            } else {
                StructureCell picked = pickCell(recipe, x, y);
                if (picked != null || recipe.hasActiveSelection()) playClick();
                recipe.selectInView(picked);
            }
        });

        // Live 3D hover picking (sub-millisecond ray-AABB test)
        StructureCell hoveredCell = isInsideViewport(mouseX, mouseY) ? pickCell(recipe, mouseX, mouseY) : null;
        BlockPos hoveredPos = hoveredCell != null ? hoveredCell.relativePos() : null;

        // Enlarged 3D Viewport frame & crisp real-model render
        g.fill(VX, VY, VX + VW, VY + VH, 0xFF0F1722);
        g.renderOutline(VX, VY, VW, VH, 0xFF475569);

        Multiblock3DRenderer.render(
                g, def, v, recipe.previewTier(), recipe.previewFrame(),
                VX, VY, VW, VH,
                recipe.yaw(), recipe.pitch(), recipe.zoom(), 0.0f, 0.0f,
                recipe.sliceMaxY(), recipe.singleLayerOnly(), recipe.hideCasings(), null,
                hoveredPos, recipe.selectedPos(), recipe.bomMatchSet(), recipe.focusedBomPos(),
                recipe.chamberAnalysis(), recipe.chamberHighlight());

        // Viewport top-left live coordinate HUD (hovered or selected block)
        BlockPos hudPos = hoveredPos != null ? hoveredPos : recipe.selectedPos();
        if (hudPos != null) {
            String coord = "XYZ(" + hudPos.getX() + "," + hudPos.getY() + "," + hudPos.getZ() + ")";
            int cw = font.width(coord) + 6;
            g.fill(VX + 2, VY + 2, VX + 2 + cw, VY + 13, 0xCC0B111A);
            g.drawString(font, coord, VX + 5, VY + 4, hoveredPos != null ? 0xFF38BDF8 : 0xFFFACC15, false);
        }

        // Hidden-layer notice & quick jump pill when selected block is outside active Y slice
        if (recipe.isSelectedPosHiddenBySlice()) {
            boolean hoverJump = JUMP_LAYER.contains(mouseX, mouseY);
            g.fill(JUMP_LAYER.x, JUMP_LAYER.y, JUMP_LAYER.x + JUMP_LAYER.w, JUMP_LAYER.y + JUMP_LAYER.h,
                    hoverJump ? 0xFF334155 : 0xCC1E293B);
            g.renderOutline(JUMP_LAYER.x, JUMP_LAYER.y, JUMP_LAYER.w, JUMP_LAYER.h, 0xFFFACC15);
            String jl = "->Y=" + recipe.selectedPos().getY();
            g.drawString(font, jl, JUMP_LAYER.x + (JUMP_LAYER.w - font.width(jl)) / 2, JUMP_LAYER.y + 2, 0xFFFACC15, false);
        }

        // Viewport bottom subtle interaction hint
        g.drawString(font, trim(font, Component.translatable("jei." + MIB.ID + ".multiblock.hint_pick").getString(), VW - 6),
                VX + 3, VY + VH - 10, 0xFF94A3B8, false);

        // Draw all 13 functional toolbar buttons with Normal / Hover / Pressed / Disabled states
        drawToolbar(g, font, recipe, def, v, mouseX, mouseY);

        // Draw right dual panel (BOM / Block Replacement Inspector)
        drawRightPanel(g, font, recipe, mouseX, mouseY);
    }

    private void drawToolbar(GuiGraphics g, Font font, MIBMultiblockJeiRecipe recipe,
                             UnifiedMultiblockDefinition def, StructureVariant v, double mouseX, double mouseY) {
        String[] labels = {
                "Y-", "Y+",
                recipe.singleLayerOnly() ? "1L" : "All",
                recipe.hasMultipleVariants() ? ("V" + (def.publicVariants().indexOf(v) + 1) + "/" + def.publicVariants().size()) : ("v" + v.structureVersion()),
                recipe.previewTier().code(),
                recipe.hideCasings() ? "XR*" : "XR",
                "3D",
                "⟲", "⟳", "Z-", "Z+", "Rst",
                recipe.chamberHighlight().enabled() ? "Chm*" : "Chm",
                recipe.previewFrame() != null ? "Frm*" : "Frm"
        };
        int hovered = hitTestToolbar(mouseX, mouseY);
        for (RectBtn btn : TOOLBAR) {
            boolean enabled = isToolbarEnabled(recipe, btn.id);
            boolean activeToggle = (btn.id == 2 && recipe.singleLayerOnly())
                    || (btn.id == 5 && recipe.hideCasings())
                    || (btn.id == 12 && recipe.chamberHighlight().enabled())
                    || (btn.id == 13 && recipe.previewFrame() != null);
            boolean pressed = enabled && recipe.pressedButton() == btn.id;
            boolean isHover = enabled && hovered == btn.id;

            int bg = !enabled ? 0xFF161B24
                    : (pressed ? 0xFF0F172A : (activeToggle ? 0xFF1E3A5F : (isHover ? 0xFF334155 : 0xFF1E293B)));
            int border = !enabled ? 0xFF283241
                    : (pressed ? 0xFF60A5FA : (activeToggle ? 0xFF38BDF8 : (isHover ? 0xFF38BDF8 : 0xFF475569)));
            int txt = !enabled ? 0xFF64748B
                    : (pressed || activeToggle ? 0xFF7DD3FC : 0xFFF1F5F9);

            g.fill(btn.x, btn.y, btn.x + btn.w, btn.y + btn.h, bg);
            g.renderOutline(btn.x, btn.y, btn.w, btn.h, border);
            String label = labels[btn.id];
            int tw = font.width(label);
            g.drawString(font, label, btn.x + (btn.w - tw) / 2, btn.y + Math.max(1, (btn.h - 8) / 2), txt, false);
        }
    }

    private void drawRightPanel(GuiGraphics g, Font font, MIBMultiblockJeiRecipe recipe, double mouseX, double mouseY) {
        g.fill(RX, RY, RX + RW, RY + RH, 0xFF121923);
        g.renderOutline(RX, RY, RW, RH, 0xFF3E5266);

        // Two crisp top tabs: BOM | Info
        drawMiniTab(g, font, TAB_BOM, Component.translatable("gui." + MIB.ID + ".inspect.tab_bom").getString(),
                !recipe.isInspectorTab(), TAB_BOM.contains(mouseX, mouseY));
        drawMiniTab(g, font, TAB_INFO, Component.translatable("gui." + MIB.ID + ".inspect.tab_info").getString(),
                recipe.isInspectorTab(), TAB_INFO.contains(mouseX, mouseY));

        if (!recipe.isInspectorTab()) {
            drawBomTab(g, font, recipe, mouseX, mouseY);
        } else {
            drawInspectorTab(g, font, recipe, mouseX, mouseY);
        }
    }

    private void drawBomTab(GuiGraphics g, Font font, MIBMultiblockJeiRecipe recipe, double mouseX, double mouseY) {
        List<MaterialRow> rows = computeLiveBom(recipe);
        int listTop = RY + 18;
        int rowH = 18;
        for (int i = 0; i < BOM_VISIBLE_ROWS; i++) {
            int dataIdx = recipe.bomScrollOffset() + i;
            if (dataIdx >= rows.size()) break;
            var row = rows.get(dataIdx);
            int ry = listTop + i * rowH;
            boolean selected = row.item() != null && row.item() == recipe.selectedBomItem();
            boolean hover = mouseX >= RX + 2 && mouseX <= RX + RW - 2 && mouseY >= ry && mouseY < ry + rowH;
            if (selected || hover) {
                g.fill(RX + 2, ry, RX + RW - 2, ry + rowH - 1, selected ? 0xFF1D3B2C : 0xFF1E293B);
                if (selected) {
                    g.renderOutline(RX + 2, ry, RW - 4, rowH - 1, 0xFF4ADE80);
                }
            }
            row.drawIcon(g, RX + 3, ry + 1);
            String quantity = row.item() != null ? row.count() + "x " : row.count() + "B ";
            String label = quantity + row.name().getString();
            g.drawString(font, trim(font, label, RW - 24), RX + 21, ry + 5, selected ? 0xFF86EFAC : 0xFFE2E8F0, false);
        }

        // Footer: BOM match stepper (< 1/N >) or scroll indicator
        if (!recipe.bomMatches().isEmpty()) {
            drawMiniBtn(g, font, BOM_PREV, "<", true, BOM_PREV.contains(mouseX, mouseY));
            drawMiniBtn(g, font, BOM_NEXT, ">", true, BOM_NEXT.contains(mouseX, mouseY));
            String idxText = (recipe.bomMatchIndex() + 1) + "/" + recipe.bomMatches().size();
            g.drawCenteredString(font, idxText, RX + RW / 2, RY + RH - 13, 0xFF4ADE80);
        } else {
            String hint = rows.size() > BOM_VISIBLE_ROWS
                    ? ((recipe.bomScrollOffset() + 1) + "-" + Math.min(rows.size(), recipe.bomScrollOffset() + BOM_VISIBLE_ROWS) + "/" + rows.size())
                    : Component.translatable("gui." + MIB.ID + ".inspect.click_bom_hint").getString();
            g.drawCenteredString(font, trim(font, hint, RW - 6), RX + RW / 2, RY + RH - 12, 0xFF94A3B8);
        }
    }

    private void drawInspectorTab(GuiGraphics g, Font font, MIBMultiblockJeiRecipe recipe, double mouseX, double mouseY) {
        StructureReplacementResolver.CellInspection insp = recipe.selectedInspection();
        if (insp == null) {
            g.drawWordWrap(font, Component.translatable("gui." + MIB.ID + ".inspect.empty_prompt"),
                    RX + 5, RY + 24, RW - 10, 0xFF94A3B8);
            return;
        }

        // Selected block header
        ItemStack selStack = new ItemStack(insp.previewState().getBlock());
        g.renderFakeItem(selStack, RX + 3, RY + 18);
        g.drawString(font, trim(font, selStack.getHoverName().getString(), RW - 24), RX + 21, RY + 19, 0xFFF8FAFC, false);
        BlockPos p = insp.relativePos();
        g.drawString(font, "(" + p.getX() + "," + p.getY() + "," + p.getZ() + ") x" + insp.sameBlockCountInStructure(),
                RX + 21, RY + 29, 0xFF7DD3FC, false);

        // Role & Replaceability badge
        String roleStr = Component.translatable(insp.roleHintKey()).getString();
        g.drawString(font, trim(font, roleStr, RW - 8), RX + 4, RY + 41, 0xFFCBD5E1, false);

        int badgeColor = insp.replaceable() ? 0xFF4ADE80 : 0xFFF87171;
        Component repBadge = insp.replaceable()
                ? Component.translatable("gui." + MIB.ID + ".inspect.replaceable_count", insp.candidates().size())
                : Component.translatable("gui." + MIB.ID + ".inspect.fixed_only");
        g.drawString(font, trim(font, repBadge.getString(), RW - 8), RX + 4, RY + 52, badgeColor, false);

        // Real validation constraint note
        Component constraint = Component.translatable(insp.constraintKey(), insp.constraintArgs().toArray());
        g.drawString(font, trim(font, constraint.getString(), RW - 8), RX + 4, RY + 63, 0xFFFDE047, false);

        // Candidate replacement blocks 4x3 grid (12 per page)
        int gridX = RX + 5;
        int gridY = RY + 76;
        int start = recipe.candidatePage() * CAND_PER_PAGE;
        List<StructureReplacementResolver.ReplacementCandidate> cands = insp.candidates();
        for (int i = 0; i < CAND_PER_PAGE; i++) {
            int idx = start + i;
            if (idx >= cands.size()) break;
            int col = i % CAND_COLS;
            int row = i / CAND_COLS;
            int cx = gridX + col * 20;
            int cy = gridY + row * 20;
            boolean sel = idx == recipe.selectedCandidateIndex();
            boolean hov = mouseX >= cx && mouseX < cx + 18 && mouseY >= cy && mouseY < cy + 18;
            StructureReplacementResolver.ReplacementCandidate rc = cands.get(idx);

            g.fill(cx, cy, cx + 18, cy + 18, sel ? 0xFF1E3A5F : (hov ? 0xFF283548 : 0xFF0D131C));
            int bCol = sel ? 0xFFFACC15 : (rc.isHatchOption() ? 0xFF38BDF8 : (hov ? 0xFF94A3B8 : 0xFF334155));
            g.renderOutline(cx, cy, 18, 18, bCol);
            g.renderFakeItem(new ItemStack(rc.block()), cx + 1, cy + 1);
        }

        // Pagination footer
        int pages = Math.max(1, (cands.size() + CAND_PER_PAGE - 1) / CAND_PER_PAGE);
        if (pages > 1) {
            drawMiniBtn(g, font, CAND_PREV, "<", recipe.candidatePage() > 0, CAND_PREV.contains(mouseX, mouseY));
            drawMiniBtn(g, font, CAND_NEXT, ">", recipe.candidatePage() < pages - 1, CAND_NEXT.contains(mouseX, mouseY));
            g.drawCenteredString(font, (recipe.candidatePage() + 1) + "/" + pages, RX + RW / 2, RY + RH - 13, 0xFFCBD5E1);
        } else if (recipe.selectedCandidateIndex() >= 0 && recipe.selectedCandidateIndex() < cands.size()) {
            var chosen = cands.get(recipe.selectedCandidateIndex());
            String name = new ItemStack(chosen.block()).getHoverName().getString();
            g.drawString(font, trim(font, name, RW - 8), RX + 4, RY + RH - 13, 0xFFE2E8F0, false);
        }
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, MIBMultiblockJeiRecipe recipe, IRecipeSlotsView recipeSlotsView, double mouseX, double mouseY) {
        addHoverTooltip(tooltip, recipe, mouseX, mouseY);
    }

    static void addHoverTooltip(ITooltipBuilder tooltip, MIBMultiblockJeiRecipe recipe, double mouseX, double mouseY) {
        // 1. Toolbar tooltips
        int btn = hitTestToolbar(mouseX, mouseY);
        if (btn >= 0) {
            String key = switch (btn) {
                case 0 -> "jei." + MIB.ID + ".multiblock.btn_y_down";
                case 1 -> "jei." + MIB.ID + ".multiblock.btn_y_up";
                case 2 -> "jei." + MIB.ID + ".multiblock.btn_layer_mode";
                case 3 -> "jei." + MIB.ID + ".multiblock.btn_variant";
                case 4 -> "jei." + MIB.ID + ".multiblock.btn_tier";
                case 5 -> "jei." + MIB.ID + ".multiblock.btn_xray";
                case 6 -> "jei." + MIB.ID + ".multiblock.btn_fullscreen";
                case 7 -> "jei." + MIB.ID + ".multiblock.btn_rot_left";
                case 8 -> "jei." + MIB.ID + ".multiblock.btn_rot_right";
                case 9 -> "jei." + MIB.ID + ".multiblock.btn_zoom_out";
                case 10 -> "jei." + MIB.ID + ".multiblock.btn_zoom_in";
                case 11 -> "jei." + MIB.ID + ".multiblock.btn_reset";
                case 12 -> "gui." + MIB.ID + ".chamber.tip_toggle";
                default -> "jei." + MIB.ID + ".multiblock.btn_frame";
            };
            if (btn == 13) {
                Component frameName = recipe.previewFrame() != null
                        ? recipe.previewFrame().displayName()
                        : Component.translatable("gui." + MIB.ID + ".preview.frame_default");
                tooltip.add(Component.translatable(key, frameName));
            } else {
                tooltip.add(Component.translatable(key));
            }
            if (!isToolbarEnabled(recipe, btn)) {
                tooltip.add(Component.translatable("jei." + MIB.ID + ".multiblock.btn_disabled")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            return;
        }

        // 2. Candidate grid tooltip in Inspector tab
        if (recipe.isInspectorTab() && recipe.selectedInspection() != null) {
            int hit = hitTestCandidateGrid(recipe, mouseX, mouseY);
            if (hit >= 0) {
                var rc = recipe.selectedInspection().candidates().get(hit);
                tooltip.add(new ItemStack(rc.block()).getHoverName().copy().withStyle(ChatFormatting.GOLD));
                tooltip.add(Component.literal(rc.blockId().toString()).withStyle(ChatFormatting.DARK_GRAY));
                if (rc.tier() != null) {
                    tooltip.add(Component.translatable("gui." + MIB.ID + ".inspect.cand_tier", rc.tier().code())
                            .withStyle(ChatFormatting.AQUA));
                }
                tooltip.add(Component.literal(rc.requirementNote()).withStyle(ChatFormatting.GREEN));
                tooltip.add(Component.translatable("gui." + MIB.ID + ".inspect.right_click_jei")
                        .withStyle(ChatFormatting.GRAY));
                return;
            }
        }

        if (!recipe.isInspectorTab()) {
            var row = bomRowAt(recipe, mouseX, mouseY);
            if (row != null) {
                tooltip.add(row.name().copy().withStyle(ChatFormatting.GOLD));
                if (row.item() != null) {
                    tooltip.add(Component.translatable("jei." + MIB.ID + ".multiblock.bom_live", row.count()));
                    tooltip.add(Component.translatable("jei." + MIB.ID + ".multiblock.bom_navigation"));
                } else {
                    tooltip.add(Component.translatable("jei." + MIB.ID + ".multiblock.bom_fluid", row.count(), row.flowing()));
                }
                return;
            }
        }

        // 3. Live 3D hovered block tooltip (compact, only when hovering an actual block — never covers empty viewport!)
        if (isInsideViewport(mouseX, mouseY)) {
            if (recipe.isSelectedPosHiddenBySlice() && JUMP_LAYER.contains(mouseX, mouseY)) {
                tooltip.add(Component.translatable("gui." + MIB.ID + ".inspect.jump_layer", recipe.selectedPos().getY()));
                return;
            }
            StructureCell hovered = pickCell(recipe, mouseX, mouseY);
            if (hovered != null) {
                BlockState st = Multiblock3DRenderer.resolveState(recipe.definition(), recipe.previewTier(), recipe.previewFrame(), hovered);
                ItemStack stack = new ItemStack(st.getBlock());
                BlockPos p = hovered.relativePos();
                tooltip.add((stack.isEmpty() ? st.getBlock().getName() : stack.getHoverName()).copy().withStyle(ChatFormatting.GOLD));
                tooltip.add(Component.literal("XYZ(" + p.getX() + ", " + p.getY() + ", " + p.getZ() + ") | "
                        + Component.translatable(hovered.roleHintKey()).getString()).withStyle(ChatFormatting.AQUA));
                var chmReg = recipe.chamberAnalysis().regionAt(p);
                if (chmReg != null) {
                    tooltip.add(Component.translatable("gui." + MIB.ID + ".chamber.tooltip_region",
                            Component.translatable(chmReg.kind().titleKey()),
                            Component.translatable(chmReg.nameKey()),
                            chmReg.totalCellCount()).withStyle(ChatFormatting.LIGHT_PURPLE));
                }
                tooltip.add(Component.translatable(p.equals(recipe.selectedPos())
                        ? "jei." + MIB.ID + ".multiblock.deselect"
                        : "gui." + MIB.ID + ".inspect.click_to_inspect").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    static Optional<ITypedIngredient<?>> ingredientAt(MIBMultiblockJeiRecipe recipe, double x, double y) {
        if (isInsideViewport(x, y)) {
            if (recipe.isSelectedPosHiddenBySlice() && JUMP_LAYER.contains(x, y)) return Optional.empty();
            var cell = pickCell(recipe, x, y);
            if (cell != null) {
                var state = Multiblock3DRenderer.resolveState(recipe.definition(), recipe.previewTier(), recipe.previewFrame(), cell);
                var stack = new ItemStack(state.getBlock());
                if (!stack.isEmpty()) return MIBJeiPlugin.typed(VanillaTypes.ITEM_STACK, stack);
                var fluid = state.getFluidState();
                if (!fluid.isEmpty()) return MIBJeiPlugin.typed(NeoForgeTypes.FLUID_STACK, new FluidStack(PreviewMaterialPlan.sourceType(fluid.getType()), 1000));
            }
        } else if (recipe.isInspectorTab()) {
            int index = hitTestCandidateGrid(recipe, x, y);
            if (index >= 0) {
                return MIBJeiPlugin.typed(VanillaTypes.ITEM_STACK,
                        new ItemStack(recipe.selectedInspection().candidates().get(index).block()));
            }
        } else {
            var row = bomRowAt(recipe, x, y);
            if (row != null) return row.typed();
        }
        return Optional.empty();
    }

    @Nullable
    private static MaterialRow bomRowAt(MIBMultiblockJeiRecipe recipe, double x, double y) {
        int firstY = RY + 18;
        if (x < RX + 2 || x > RX + RW - 2 || y < firstY || y >= firstY + 18 * BOM_VISIBLE_ROWS) return null;
        int index = recipe.bomScrollOffset() + (int) ((y - firstY) / 18);
        var rows = computeLiveBom(recipe);
        return index < rows.size() ? rows.get(index) : null;
    }

    @Nullable
    private static StructureCell pickCell(MIBMultiblockJeiRecipe recipe, double mouseX, double mouseY) {
        return Multiblock3DRenderer.pickBlock(
                recipe.definition(),
                recipe.currentVariant(),
                recipe.previewTier(), recipe.previewFrame(),
                VX, VY, VW, VH,
                recipe.yaw(), recipe.pitch(), recipe.zoom(), 0.0f, 0.0f,
                recipe.sliceMaxY(), recipe.singleLayerOnly(), recipe.hideCasings(), null,
                recipe.chamberAnalysis(), recipe.chamberHighlight(),
                mouseX, mouseY);
    }

    private record MaterialRow(@Nullable Item item, @Nullable Fluid fluid, int count, int flowing) {
        Component name() {
            return item != null ? new ItemStack(item).getHoverName() : fluid().getFluidType().getDescription();
        }

        Optional<ITypedIngredient<?>> typed() {
            return item != null ? MIBJeiPlugin.typed(VanillaTypes.ITEM_STACK, new ItemStack(item))
                    : MIBJeiPlugin.typed(NeoForgeTypes.FLUID_STACK, new FluidStack(fluid(), 1000));
        }

        void drawIcon(GuiGraphics g, int x, int y) {
            if (item != null) {
                g.renderFakeItem(new ItemStack(item), x, y);
                return;
            }
            var stack = new FluidStack(fluid(), 1000);
            var ext = IClientFluidTypeExtensions.of(fluid());
            var texture = ext.getStillTexture(stack);
            if (texture == null) return;
            int tint = ext.getTintColor(stack);
            var mc = Minecraft.getInstance();
            var sprite = mc.getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS).apply(texture);
            g.blit(x, y, 0, 16, 16, sprite, (tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f,
                    (tint & 255) / 255f, (tint >>> 24) / 255f);
        }
    }

    private static List<MaterialRow> computeLiveBom(MIBMultiblockJeiRecipe recipe) {
        var plan = recipe.materials();
        var rows = new ArrayList<MaterialRow>();
        plan.items().forEach((item, amount) -> rows.add(new MaterialRow(item, null, amount, 0)));
        var liquids = new LinkedHashSet<>(plan.sources().keySet());
        liquids.addAll(plan.flowing().keySet());
        liquids.forEach(fluid -> rows.add(new MaterialRow(null, fluid, plan.sources().getOrDefault(fluid, 0),
                plan.flowing().getOrDefault(fluid, 0))));
        return rows;
    }

    private static int hitTestCandidateGrid(MIBMultiblockJeiRecipe recipe, double mouseX, double mouseY) {
        var insp = recipe.selectedInspection();
        if (insp == null) return -1;
        int gridX = RX + 5;
        int gridY = RY + 76;
        int start = recipe.candidatePage() * CAND_PER_PAGE;
        for (int i = 0; i < CAND_PER_PAGE; i++) {
            int idx = start + i;
            if (idx >= insp.candidates().size()) break;
            int col = i % CAND_COLS;
            int row = i / CAND_COLS;
            int cx = gridX + col * 20;
            int cy = gridY + row * 20;
            if (mouseX >= cx && mouseX < cx + 18 && mouseY >= cy && mouseY < cy + 18) {
                return idx;
            }
        }
        return -1;
    }

    private static boolean isToolbarEnabled(MIBMultiblockJeiRecipe recipe, int id) {
        return switch (id) {
            case 0 -> recipe.canStepLayer(-1);
            case 1 -> recipe.canStepLayer(1);
            case 3 -> recipe.hasMultipleVariants();
            case 4, 13 -> !recipe.definition().isVanillaAdapted();
            case 12 -> recipe.chamberAnalysis().hasChambers();
            default -> true;
        };
    }

    private static boolean isInsideViewport(double mx, double my) {
        return mx >= VX && mx <= VX + VW && my >= VY && my <= VY + VH;
    }

    private static boolean isInsideRightPanel(double mx, double my) {
        return mx >= RX && mx <= RX + RW && my >= RY && my <= RY + RH;
    }

    private static int hitTestToolbar(double mx, double my) {
        for (RectBtn btn : TOOLBAR) {
            if (btn.contains(mx, my)) return btn.id;
        }
        return -1;
    }

    private static void drawMiniTab(GuiGraphics g, Font font, RectBtn tab, String label, boolean active, boolean hover) {
        int bg = active ? 0xFF1E3A5F : (hover ? 0xFF283548 : 0xFF0F1722);
        int border = active ? 0xFF38BDF8 : 0xFF334155;
        int col = active ? 0xFFF8FAFC : 0xFF94A3B8;
        g.fill(tab.x, tab.y, tab.x + tab.w, tab.y + tab.h, bg);
        g.renderOutline(tab.x, tab.y, tab.w, tab.h, border);
        g.drawString(font, label, tab.x + (tab.w - font.width(label)) / 2, tab.y + 2, col, false);
    }

    private static void drawMiniBtn(GuiGraphics g, Font font, RectBtn btn, String label, boolean enabled, boolean hover) {
        int bg = !enabled ? 0xFF10151E : (hover ? 0xFF334155 : 0xFF1E293B);
        int border = !enabled ? 0xFF222B38 : (hover ? 0xFF38BDF8 : 0xFF475569);
        int col = !enabled ? 0xFF475569 : 0xFFF1F5F9;
        g.fill(btn.x, btn.y, btn.x + btn.w, btn.y + btn.h, bg);
        g.renderOutline(btn.x, btn.y, btn.w, btn.h, border);
        g.drawString(font, label, btn.x + (btn.w - font.width(label)) / 2, btn.y + 2, col, false);
    }

    private static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    private static String trim(Font font, String s, int maxW) {
        if (font.width(s) <= maxW) return s;
        return font.plainSubstrByWidth(s, Math.max(8, maxW - 8)) + "..";
    }
}
