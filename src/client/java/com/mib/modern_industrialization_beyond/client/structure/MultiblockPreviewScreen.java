package com.mib.modern_industrialization_beyond.client.structure;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.MaterialCalculator;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureChamberAnalyzer;
import com.mib.modern_industrialization_beyond.structure.StructureReplacementResolver;
import com.mib.modern_industrialization_beyond.structure.StructureSlotRole;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Full-Screen Interactive 3D Multiblock Structure Workbench (v0.2.4+):
 * - Maximized central 3D viewport with exact projected bounding-box auto-fit (~82% fill).
 * - True 3D orthographic ray-AABB block picking (left-click selects without interfering with left-drag orbit!).
 * - Real structure replacement inspector backed by {@link StructureReplacementResolver} (single source of truth).
 * - Bidirectional BOM <-> 3D linking (click any BOM item to highlight all occurrences and step between them).
 * - Every left vertical toolbar button is audited, real, tooltipped, and reflects live disabled states.
 */
public final class MultiblockPreviewScreen extends Screen {
    private static final int LEFT_W = 112;
    private static final int RIGHT_W = 176;
    private static final int CAND_COLS = 8;
    private static final int CAND_ROWS = 2;
    private static final int CAND_PER_PAGE = CAND_COLS * CAND_ROWS; // 16

    @Nullable
    private final Screen parent;
    private UnifiedMultiblockDefinition definition;
    private int variantIndex = 0;
    private TechTier previewTier;
    @Nullable
    private com.mib.modern_industrialization_beyond.visual.VisualFrameProfile previewFrame = null;

    // Interactive 3D camera state
    private float yaw = Multiblock3DRenderer.DEFAULT_YAW;
    private float pitch = Multiblock3DRenderer.DEFAULT_PITCH;
    private float zoom = 14.0f;
    private float panX = 0.0f;
    private float panY = 0.0f;

    // Display filters
    private boolean singleLayerOnly = false;
    private int sliceMaxY = 99;
    private boolean hideCasings = false;
    @Nullable
    private StructureSlotRole highlightRole = null;
    private StructureChamberAnalyzer.ChamberAnalysis chamberAnalysis = StructureChamberAnalyzer.ChamberAnalysis.EMPTY;
    private StructureChamberAnalyzer.HighlightState chamberHighlight = StructureChamberAnalyzer.HighlightState.OFF;

    // Mouse drag disambiguation (distinguish clean click from orbit drag!)
    private boolean mouseDownInViewport = false;
    private double dragDistance = 0.0;

    // 3D selection & replacement inspection state
    @Nullable
    private BlockPos selectedPos = null;
    @Nullable
    private StructureReplacementResolver.CellInspection selectedInspection = null;
    private int candidatePage = 0;
    private int selectedCandidateIndex = -1;

    // Bidirectional BOM highlight state
    @Nullable
    private Item selectedBomItem = null;
    private List<BlockPos> bomMatches = List.of();
    private Set<BlockPos> bomMatchSet = Set.of();
    private int bomMatchIndex = 0;
    private int bomScrollOffset = 0;

    // Dynamic layout geometry
    private int viewX, viewY, viewW, viewH;
    private int rightX, rightY, rightW, bomPanelH, inspPanelY, inspPanelH;

    // Unified MIB + MI Native browser filter state
    @Nullable
    private UnifiedMultiblockDefinition.StructureOrigin originFilter = null; // null = ALL
    @Nullable
    private TechTier tierFilter = null; // null = ALL
    private String searchQuery = "";
    private List<UnifiedMultiblockDefinition> filteredDefinitions = List.of();

    // Audited buttons whose active state updates live
    private Button variantBtn;
    private Button tierBtn;
    private Button frameBtn;
    private Button yDownBtn;
    private Button yUpBtn;
    private Button clearSelBtn;
    private Button chamberBtn;
    private Button chamberIsolateBtn;
    private EditBox searchBox;

    public MultiblockPreviewScreen(
            @Nullable Screen parent,
            ResourceLocation machineId,
            String variantId,
            TechTier initialTier) {
        super(Component.translatable("gui." + MIB.ID + ".preview.title"));
        this.parent = parent;
        UnifiedMultiblockDefinition def = UnifiedStructureRegistry.get(machineId);
        if (def == null) {
            def = UnifiedStructureRegistry.allMibDefinitions().getFirst();
        }
        this.definition = def;
        List<StructureVariant> vars = def.publicVariants();
        for (int i = 0; i < vars.size(); i++) {
            if (vars.get(i).variantId().equals(variantId)) {
                this.variantIndex = i;
                break;
            }
        }
        this.previewTier = initialTier.isAtLeast(def.minTier()) ? initialTier : def.minTier();
        this.sliceMaxY = currentVariant().maxY();
        recomputeChambers();
    }

    private StructureVariant currentVariant() {
        List<StructureVariant> vars = definition.publicVariants();
        return vars.get(Math.max(0, Math.min(variantIndex, vars.size() - 1)));
    }

    private void computeLayout() {
        viewX = LEFT_W + 14;
        viewY = 22;
        rightW = Math.min(RIGHT_W, Math.max(140, width / 3));
        viewW = Math.max(120, width - viewX - rightW - 14);
        viewH = Math.max(120, height - 30);

        rightX = viewX + viewW + 6;
        rightY = viewY;
        bomPanelH = Math.max(76, (viewH * 46) / 100);
        inspPanelY = rightY + bomPanelH + 4;
        inspPanelH = Math.max(82, viewH - bomPanelH - 4);
    }

    private void resetCameraForCurrentVariant() {
        StructureVariant v = currentVariant();
        this.yaw = Multiblock3DRenderer.DEFAULT_YAW;
        this.pitch = Multiblock3DRenderer.DEFAULT_PITCH;
        this.zoom = Multiblock3DRenderer.computeAutoFitZoom(v, yaw, pitch, Math.max(140, viewW), Math.max(140, viewH));
        this.panX = 0.0f;
        this.panY = 0.0f;
        this.sliceMaxY = v.maxY();
        this.singleLayerOnly = false;
        this.hideCasings = false;
        this.highlightRole = null;
        this.chamberHighlight = StructureChamberAnalyzer.HighlightState.OFF;
        recomputeChambers();
        updateDynamicButtonStates();
    }

    private void recomputeChambers() {
        this.chamberAnalysis = StructureChamberAnalyzer.analyze(definition, currentVariant(), previewTier);
        if (!chamberAnalysis.hasChambers()) {
            this.chamberHighlight = StructureChamberAnalyzer.HighlightState.OFF;
        } else if (chamberHighlight.selectedChamberId() != null
                && chamberAnalysis.findById(chamberHighlight.selectedChamberId()) == null) {
            this.chamberHighlight = new StructureChamberAnalyzer.HighlightState(
                    chamberHighlight.enabled(), null, chamberHighlight.hideNonChamberBlocks());
        }
    }

    private void cycleChamberHighlight() {
        if (!chamberAnalysis.hasChambers()) {
            this.chamberHighlight = StructureChamberAnalyzer.HighlightState.OFF;
            return;
        }
        var regions = chamberAnalysis.regions();
        if (!chamberHighlight.enabled()) {
            this.chamberHighlight = new StructureChamberAnalyzer.HighlightState(
                    true, null, chamberHighlight.hideNonChamberBlocks());
        } else if (chamberHighlight.selectedChamberId() == null) {
            this.chamberHighlight = new StructureChamberAnalyzer.HighlightState(
                    true, regions.getFirst().id(), chamberHighlight.hideNonChamberBlocks());
        } else {
            int idx = -1;
            for (int i = 0; i < regions.size(); i++) {
                if (regions.get(i).id().equals(chamberHighlight.selectedChamberId())) {
                    idx = i;
                    break;
                }
            }
            if (idx >= 0 && idx + 1 < regions.size()) {
                this.chamberHighlight = new StructureChamberAnalyzer.HighlightState(
                        true, regions.get(idx + 1).id(), chamberHighlight.hideNonChamberBlocks());
            } else {
                this.chamberHighlight = StructureChamberAnalyzer.HighlightState.OFF;
            }
        }
        updateDynamicButtonStates();
    }

    private Component formatChamberButtonLabel() {
        if (!chamberAnalysis.hasChambers()) {
            return Component.translatable("gui." + MIB.ID + ".chamber.none");
        }
        if (!chamberHighlight.enabled()) {
            return Component.translatable("gui." + MIB.ID + ".chamber.off");
        }
        if (chamberHighlight.selectedChamberId() == null) {
            return Component.translatable("gui." + MIB.ID + ".chamber.all", chamberAnalysis.regions().size());
        }
        var reg = chamberAnalysis.findById(chamberHighlight.selectedChamberId());
        if (reg == null) {
            return Component.translatable("gui." + MIB.ID + ".chamber.all", chamberAnalysis.regions().size());
        }
        return Component.literal(trim(Component.translatable(reg.nameKey()).getString(), 68));
    }

    @Override
    protected void init() {
        super.init();
        computeLayout();
        // Auto-fit camera cleanly on first open / window resize
        if (zoom <= 0.1f || dragDistance == 0.0) {
            this.zoom = Multiblock3DRenderer.computeAutoFitZoom(currentVariant(), yaw, pitch, viewW, viewH);
        }

        int left = 8;
        int top = 22;
        int btnW = LEFT_W;
        int btnH = 17;
        int gap = 19;

        // 0. Unified MIB + MI Native Multiblock Browser Bar (top header y=3..18)
        rebuildFilteredDefinitions();
        Component catLabel = originFilter == null
                ? Component.translatable("gui." + MIB.ID + ".preview.cat_all")
                : switch (originFilter) {
                    case MIB -> Component.translatable("gui." + MIB.ID + ".preview.cat_mib");
                    case MI_NATIVE -> Component.translatable("gui." + MIB.ID + ".preview.cat_mi");
                    case ADDON -> Component.translatable("gui." + MIB.ID + ".preview.cat_addon");
                };
        addRenderableWidget(Button.builder(catLabel, b -> {
            UnifiedMultiblockDefinition.StructureOrigin[] cycle = {
                    null,
                    UnifiedMultiblockDefinition.StructureOrigin.MIB,
                    UnifiedMultiblockDefinition.StructureOrigin.MI_NATIVE,
                    UnifiedMultiblockDefinition.StructureOrigin.ADDON
            };
            int cur = 0;
            for (int i = 0; i < cycle.length; i++) {
                if (cycle[i] == originFilter) { cur = i; break; }
            }
            originFilter = cycle[(cur + 1) % cycle.length];
            rebuildFilteredDefinitions();
            if (!filteredDefinitions.isEmpty() && !filteredDefinitions.contains(definition)) {
                switchToDefinition(filteredDefinitions.getFirst());
            }
            rebuildWidgets();
        }).bounds(left, 3, 38, 15)
                .tooltip(Tooltip.create(Component.translatable("gui." + MIB.ID + ".preview.tip_category")))
                .build());

        addRenderableWidget(Button.builder(
                tierFilter == null ? Component.literal("All") : Component.literal(tierFilter.code()),
                b -> {
                    TechTier[] vals = TechTier.values();
                    if (tierFilter == null) {
                        tierFilter = vals[0];
                    } else {
                        int next = tierFilter.ordinal() + 1;
                        tierFilter = next < vals.length ? vals[next] : null;
                    }
                    rebuildFilteredDefinitions();
                    if (!filteredDefinitions.isEmpty() && !filteredDefinitions.contains(definition)) {
                        switchToDefinition(filteredDefinitions.getFirst());
                    }
                    rebuildWidgets();
                }).bounds(left + 40, 3, 34, 15)
                .tooltip(Tooltip.create(Component.translatable("gui." + MIB.ID + ".preview.tip_tier_filter")))
                .build());

        addRenderableWidget(Button.builder(Component.literal("<"), b -> stepFilteredMachine(-1))
                .bounds(left + 76, 3, 17, 15)
                .tooltip(Tooltip.create(Component.translatable("gui." + MIB.ID + ".preview.tip_prev_machine")))
                .build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> stepFilteredMachine(1))
                .bounds(left + 95, 3, 17, 15)
                .tooltip(Tooltip.create(Component.translatable("gui." + MIB.ID + ".preview.tip_next_machine")))
                .build());

        searchBox = new EditBox(font, rightX, 3, rightW, 15,
                Component.translatable("gui." + MIB.ID + ".preview.search_hint"));
        searchBox.setHint(Component.translatable("gui." + MIB.ID + ".preview.search_hint"));
        searchBox.setValue(searchQuery);
        searchBox.setResponder(q -> {
            searchQuery = q;
            rebuildFilteredDefinitions();
            if (!filteredDefinitions.isEmpty() && !filteredDefinitions.contains(definition)) {
                switchToDefinition(filteredDefinitions.getFirst());
            }
            updateDynamicButtonStates();
        });
        addRenderableWidget(searchBox);

        // 1. Variant switcher
        variantBtn = addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".preview.variant"),
                b -> {
                    List<StructureVariant> pub = definition.publicVariants();
                    if (pub.size() > 1) {
                        variantIndex = (variantIndex + 1) % pub.size();
                        resetCameraForCurrentVariant();
                        revalidateSelection();
                        rebuildWidgets();
                    }
                })
                .bounds(left, top, btnW, btnH)
                .tooltip(Tooltip.create(Component.translatable("jei." + MIB.ID + ".multiblock.btn_variant")))
                .build());

        // 2. Tier & Visual Frame switchers side-by-side (disabled cleanly for MI native fixed-casing machines)
        Component tierTip = definition.isVanillaAdapted()
                ? Component.translatable("gui." + MIB.ID + ".preview.fixed_mi_material")
                : Component.translatable("jei." + MIB.ID + ".multiblock.btn_tier");
        tierBtn = addRenderableWidget(Button.builder(
                Component.literal(previewTier.code()),
                b -> {
                    if (definition.isVanillaAdapted()) return;
                    TechTier[] all = TechTier.values();
                    int idx = (previewTier.ordinal() + 1) % all.length;
                    while (!all[idx].isAtLeast(definition.minTier())) {
                        idx = (idx + 1) % all.length;
                    }
                    previewTier = all[idx];
                    revalidateSelection();
                    rebuildWidgets();
                })
                .bounds(left, top + gap, 54, btnH)
                .tooltip(Tooltip.create(tierTip))
                .build());

        Component frameName = previewFrame != null
                ? previewFrame.displayName()
                : Component.translatable("gui." + MIB.ID + ".preview.frame_default");
        Component frameTip = definition.isVanillaAdapted()
                ? Component.translatable("gui." + MIB.ID + ".preview.fixed_mi_material")
                : Component.translatable("gui." + MIB.ID + ".preview.tip_frame", frameName);
        frameBtn = addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".preview.frame_btn")
                        .append(previewFrame != null ? "*" : ""),
                b -> {
                    if (definition.isVanillaAdapted()) return;
                    var vals = com.mib.modern_industrialization_beyond.visual.VisualFrameProfile.values();
                    if (previewFrame == null) {
                        previewFrame = vals[0];
                    } else {
                        int next = previewFrame.ordinal() + 1;
                        previewFrame = next < vals.length ? vals[next] : null;
                    }
                    rebuildWidgets();
                })
                .bounds(left + 57, top + gap, 55, btnH)
                .tooltip(Tooltip.create(frameTip))
                .build());

        // 3. Layer slice Y- / Y+ / Single-Layer (preserves manual zoom!)
        yDownBtn = addRenderableWidget(Button.builder(Component.literal("Y -"), b -> {
            StructureVariant v = currentVariant();
            sliceMaxY = Math.max(v.minY(), sliceMaxY - 1);
            updateDynamicButtonStates();
        })
                .bounds(left, top + gap * 2, 34, btnH)
                .tooltip(Tooltip.create(Component.translatable("jei." + MIB.ID + ".multiblock.btn_y_down")))
                .build());
        yUpBtn = addRenderableWidget(Button.builder(Component.literal("Y +"), b -> {
            StructureVariant v = currentVariant();
            sliceMaxY = Math.min(v.maxY(), sliceMaxY + 1);
            updateDynamicButtonStates();
        })
                .bounds(left + 37, top + gap * 2, 34, btnH)
                .tooltip(Tooltip.create(Component.translatable("jei." + MIB.ID + ".multiblock.btn_y_up")))
                .build());
        addRenderableWidget(Button.builder(
                Component.translatable(singleLayerOnly ? "gui." + MIB.ID + ".preview.single" : "gui." + MIB.ID + ".preview.cumul"),
                b -> {
                    singleLayerOnly = !singleLayerOnly;
                    rebuildWidgets();
                })
                .bounds(left + 74, top + gap * 2, 38, btnH)
                .tooltip(Tooltip.create(Component.translatable("jei." + MIB.ID + ".multiblock.btn_layer_mode")))
                .build());

        // 4. Hide Casings X-Ray toggle
        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".preview.xray", hideCasings ? "ON" : "OFF"),
                b -> {
                    hideCasings = !hideCasings;
                    rebuildWidgets();
                })
                .bounds(left, top + gap * 3, btnW, btnH)
                .tooltip(Tooltip.create(Component.translatable("jei." + MIB.ID + ".multiblock.btn_xray")))
                .build());

        // 5. Highlight Role filter
        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".preview.highlight",
                        highlightRole == null ? "ALL" : highlightRole.name()),
                b -> {
                    StructureSlotRole[] cycle = {null, StructureSlotRole.CASING, StructureSlotRole.PARALLEL_CORE,
                            StructureSlotRole.PROCESSOR, StructureSlotRole.SPECIAL_MODULE,
                            StructureSlotRole.MECHANICAL, StructureSlotRole.GLASS, StructureSlotRole.FRAME};
                    int cur = 0;
                    for (int i = 0; i < cycle.length; i++) {
                        if (cycle[i] == highlightRole) { cur = i; break; }
                    }
                    highlightRole = cycle[(cur + 1) % cycle.length];
                    rebuildWidgets();
                })
                .bounds(left, top + gap * 4, btnW, btnH)
                .tooltip(Tooltip.create(Component.translatable("gui." + MIB.ID + ".preview.tip_highlight")))
                .build());

        // 6. Rotate & Zoom toolbar row
        addRenderableWidget(Button.builder(Component.literal("⟲"), b -> yaw -= 22.5f)
                .bounds(left, top + gap * 5, 26, btnH)
                .tooltip(Tooltip.create(Component.translatable("jei." + MIB.ID + ".multiblock.btn_rot_left")))
                .build());
        addRenderableWidget(Button.builder(Component.literal("⟳"), b -> yaw += 22.5f)
                .bounds(left + 29, top + gap * 5, 26, btnH)
                .tooltip(Tooltip.create(Component.translatable("jei." + MIB.ID + ".multiblock.btn_rot_right")))
                .build());
        addRenderableWidget(Button.builder(Component.literal("Z-"), b -> zoom = Math.max(3.0f, zoom - 2.0f))
                .bounds(left + 58, top + gap * 5, 25, btnH)
                .tooltip(Tooltip.create(Component.translatable("jei." + MIB.ID + ".multiblock.btn_zoom_out")))
                .build());
        addRenderableWidget(Button.builder(Component.literal("Z+"), b -> zoom = Math.min(34.0f, zoom + 2.0f))
                .bounds(left + 86, top + gap * 5, 26, btnH)
                .tooltip(Tooltip.create(Component.translatable("jei." + MIB.ID + ".multiblock.btn_zoom_in")))
                .build());

        // 7. Reset View + Clear Selection
        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".preview.reset"),
                b -> { resetCameraForCurrentVariant(); rebuildWidgets(); })
                .bounds(left, top + gap * 6, 56, btnH)
                .tooltip(Tooltip.create(Component.translatable("jei." + MIB.ID + ".multiblock.btn_reset")))
                .build());
        clearSelBtn = addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".preview.clear_sel"),
                b -> { clearAllSelection(); updateDynamicButtonStates(); })
                .bounds(left + 59, top + gap * 6, 53, btnH)
                .tooltip(Tooltip.create(Component.translatable("jei." + MIB.ID + ".multiblock.btn_clear")))
                .build());

        // 8. Chamber Highlight & Non-Chamber Isolate Controls
        chamberBtn = addRenderableWidget(Button.builder(
                formatChamberButtonLabel(),
                b -> { cycleChamberHighlight(); rebuildWidgets(); })
                .bounds(left, top + gap * 7, 74, btnH)
                .tooltip(Tooltip.create(Component.translatable("gui." + MIB.ID + ".chamber.tip_toggle")))
                .build());
        chamberIsolateBtn = addRenderableWidget(Button.builder(
                Component.translatable(chamberHighlight.hideNonChamberBlocks()
                        ? "gui." + MIB.ID + ".chamber.iso_on"
                        : "gui." + MIB.ID + ".chamber.iso_off"),
                b -> {
                    if (chamberAnalysis.hasChambers() && chamberHighlight.enabled()) {
                        chamberHighlight = new StructureChamberAnalyzer.HighlightState(
                                true, chamberHighlight.selectedChamberId(), !chamberHighlight.hideNonChamberBlocks());
                        rebuildWidgets();
                    }
                })
                .bounds(left + 76, top + gap * 7, 36, btnH)
                .tooltip(Tooltip.create(Component.translatable("gui." + MIB.ID + ".chamber.tip_isolate")))
                .build());

        // 9. Project in World Hologram (uses authoritative StructureAnchorProfile — zero underground burial or floating!)
        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".preview.project"),
                b -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player != null) {
                        Direction lookDir = mc.player.getDirection();
                        Direction facing = lookDir.getOpposite();
                        StructureVariant v = currentVariant();
                        BlockPos target = v.anchorProfile().resolveHologramPosInFrontOfPlayer(
                                mc.player.blockPosition(), lookDir, facing, 2);
                        HologramProjectionManager.project(
                                definition.machineId(), v.variantId(), target, facing, previewTier);
                    }
                    onClose();
                })
                .bounds(left, top + gap * 8, btnW, btnH)
                .tooltip(Tooltip.create(Component.translatable("gui." + MIB.ID + ".preview.tip_project")))
                .build());

        // 10. Back
        addRenderableWidget(Button.builder(
                Component.translatable("gui.back"),
                b -> onClose()).bounds(left, height - 24, btnW, btnH).build());

        updateDynamicButtonStates();
    }

    private void rebuildFilteredDefinitions() {
        String q = searchQuery == null ? "" : searchQuery.trim().toLowerCase(java.util.Locale.ROOT);
        List<UnifiedMultiblockDefinition> source = UnifiedStructureRegistry.allByOrigin(originFilter);
        List<UnifiedMultiblockDefinition> matches = new ArrayList<>();
        for (UnifiedMultiblockDefinition def : source) {
            if (tierFilter != null && def.minTier() != tierFilter) {
                continue;
            }
            if (!q.isEmpty()) {
                String idStr = def.machineId().toString().toLowerCase(java.util.Locale.ROOT);
                String nameStr = Component.translatable(
                        "block." + def.machineId().getNamespace() + "." + def.machineId().getPath())
                        .getString().toLowerCase(java.util.Locale.ROOT);
                if (!idStr.contains(q) && !nameStr.contains(q)) {
                    continue;
                }
            }
            matches.add(def);
        }
        this.filteredDefinitions = matches;
    }

    private void stepFilteredMachine(int delta) {
        if (filteredDefinitions.isEmpty()) return;
        int cur = filteredDefinitions.indexOf(definition);
        int next = cur < 0 ? 0 : (cur + delta + filteredDefinitions.size()) % filteredDefinitions.size();
        switchToDefinition(filteredDefinitions.get(next));
        rebuildWidgets();
    }

    private void switchToDefinition(UnifiedMultiblockDefinition nextDef) {
        this.definition = nextDef;
        this.variantIndex = 0;
        this.previewTier = nextDef.minTier();
        this.previewFrame = null;
        clearAllSelection();
        resetCameraForCurrentVariant();
    }

    private void updateDynamicButtonStates() {
        StructureVariant v = currentVariant();
        if (variantBtn != null) variantBtn.active = definition.publicVariants().size() > 1;
        if (tierBtn != null) tierBtn.active = !definition.isVanillaAdapted();
        if (frameBtn != null) frameBtn.active = !definition.isVanillaAdapted();
        if (yDownBtn != null) yDownBtn.active = sliceMaxY > v.minY();
        if (yUpBtn != null) yUpBtn.active = sliceMaxY < v.maxY();
        if (clearSelBtn != null) clearSelBtn.active = selectedPos != null || selectedBomItem != null;
        if (chamberBtn != null) chamberBtn.active = chamberAnalysis.hasChambers();
        if (chamberIsolateBtn != null) {
            chamberIsolateBtn.active = chamberAnalysis.hasChambers() && chamberHighlight.enabled();
        }
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && isInsideViewport(mouseX, mouseY)) {
            // Check hidden-layer jump pill first
            if (isSelectedHiddenBySlice()
                    && mouseX >= viewX + viewW - 58 && mouseX <= viewX + viewW - 4
                    && mouseY >= viewY + 4 && mouseY <= viewY + 17) {
                playClick();
                sliceMaxY = selectedPos.getY();
                updateDynamicButtonStates();
                return true;
            }
            mouseDownInViewport = true;
            dragDistance = 0.0;
            return true;
        }
        if (button == 0 && handleRightPanelClick(mouseX, mouseY)) {
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && mouseDownInViewport) {
            dragDistance += Math.hypot(dragX, dragY);
            yaw += (float) dragX * 0.9f;
            pitch = Math.max(-85.0f, Math.min(85.0f, pitch + (float) dragY * 0.9f));
            return true;
        }
        if (button == 1 && isInsideViewport(mouseX, mouseY)) {
            panX += (float) dragX;
            panY += (float) dragY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseDownInViewport) {
            mouseDownInViewport = false;
            // Clean click (not orbit drag) -> perform exact 3D ray-AABB block pick!
            if (dragDistance < 4.5 && isInsideViewport(mouseX, mouseY)) {
                StructureCell picked = pickCell(mouseX, mouseY);
                if (picked != null) {
                    playClick();
                    selectCell(picked);
                    return true;
                }
            }
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isInsideViewport(mouseX, mouseY)) {
            zoom = Math.max(3.0f, Math.min(34.0f, zoom + (float) scrollY * 1.4f));
            return true;
        }
        if (mouseX >= rightX && mouseX <= rightX + rightW) {
            if (mouseY >= rightY && mouseY <= rightY + bomPanelH) {
                List<Map.Entry<Item, Integer>> rows = computeLiveBom();
                int visible = Math.max(1, (bomPanelH - 32) / 17);
                int maxOff = Math.max(0, rows.size() - visible);
                bomScrollOffset = Math.max(0, Math.min(maxOff, bomScrollOffset + (scrollY > 0 ? -1 : 1)));
                return true;
            }
            if (mouseY >= inspPanelY && mouseY <= inspPanelY + inspPanelH && selectedInspection != null) {
                int pages = Math.max(1, (selectedInspection.candidates().size() + CAND_PER_PAGE - 1) / CAND_PER_PAGE);
                candidatePage = Math.max(0, Math.min(pages - 1, candidatePage + (scrollY > 0 ? -1 : 1)));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private boolean handleRightPanelClick(double mouseX, double mouseY) {
        // 1. BOM panel clicks (row select + < / > match jump)
        if (mouseX >= rightX && mouseX <= rightX + rightW && mouseY >= rightY && mouseY <= rightY + bomPanelH) {
            if (!bomMatches.isEmpty() && mouseY >= rightY + bomPanelH - 16) {
                if (mouseX < rightX + 36) {
                    playClick();
                    stepBomMatch(-1);
                    return true;
                }
                if (mouseX > rightX + rightW - 36) {
                    playClick();
                    stepBomMatch(1);
                    return true;
                }
            }
            List<Map.Entry<Item, Integer>> rows = computeLiveBom();
            int listTop = rightY + 18;
            int visible = Math.max(1, (bomPanelH - 34) / 17);
            for (int i = 0; i < visible; i++) {
                int idx = bomScrollOffset + i;
                if (idx >= rows.size()) break;
                int ry = listTop + i * 17;
                if (mouseY >= ry && mouseY < ry + 17) {
                    playClick();
                    Item clicked = rows.get(idx).getKey();
                    if (clicked == selectedBomItem) {
                        stepBomMatch(1);
                    } else {
                        selectBomItem(clicked);
                    }
                    return true;
                }
            }
            return false;
        }

        // 2. Inspector panel clicks (candidate grid + pagination)
        if (selectedInspection != null
                && mouseX >= rightX && mouseX <= rightX + rightW
                && mouseY >= inspPanelY && mouseY <= inspPanelY + inspPanelH) {
            int total = selectedInspection.candidates().size();
            int pages = Math.max(1, (total + CAND_PER_PAGE - 1) / CAND_PER_PAGE);
            if (pages > 1 && mouseY >= inspPanelY + inspPanelH - 16) {
                if (mouseX < rightX + 36 && candidatePage > 0) {
                    playClick();
                    candidatePage--;
                    return true;
                }
                if (mouseX > rightX + rightW - 36 && candidatePage < pages - 1) {
                    playClick();
                    candidatePage++;
                    return true;
                }
            }
            int hit = hitTestCandidateGrid(mouseX, mouseY);
            if (hit >= 0) {
                playClick();
                selectedCandidateIndex = hit;
                return true;
            }
        }
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Crisp dark industrial backdrop without MC 1.21.1's Gaussian blur over foreground UI
        g.fill(0, 0, width, height, 0xCC070B11);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);

        StructureVariant v = currentVariant();
        Component machineName = Component.translatable(
                "block." + definition.machineId().getNamespace() + "." + definition.machineId().getPath());
        String originTag = switch (definition.origin()) {
            case MIB -> "[MIB]";
            case MI_NATIVE -> "[MI]";
            case ADDON -> "[Addon]";
        };
        int idxInList = filteredDefinitions.indexOf(definition);
        String counter = filteredDefinitions.isEmpty() ? "" : (" " + (idxInList + 1) + "/" + filteredDefinitions.size());
        String headerLine = originTag + counter + " " + machineName.getString()
                + " (" + v.anchorProfile().compactSummary()
                + ", " + (v.nonAirBlockCount() + 1) + " blk, " + previewTier.code() + ", Y=" + sliceMaxY + ")";
        g.drawString(font, trim(headerLine, Math.max(80, viewW - 68)), viewX, 7, 0xFFFDE047, true);

        // Honest Build Capability badge right-aligned inside viewport header
        Component capBadge = Component.translatable(definition.supportsAutoBuild()
                ? "gui." + MIB.ID + ".preview.badge_buildable"
                : "gui." + MIB.ID + ".preview.badge_preview_only");
        int capCol = definition.supportsAutoBuild() ? 0xFF4ADE80 : 0xFFF59E0B;
        int capW = font.width(capBadge);
        g.drawString(font, capBadge, viewX + viewW - capW, 7, capCol, false);

        // Live 3D hover picking
        StructureCell hovered = isInsideViewport(mouseX, mouseY) ? pickCell(mouseX, mouseY) : null;
        BlockPos hoveredPos = hovered != null ? hovered.relativePos() : null;

        // Maximized 3D Viewport
        g.fill(viewX, viewY, viewX + viewW, viewY + viewH, 0xFF0E141D);
        g.renderOutline(viewX, viewY, viewW, viewH, 0xFF4A6B8A);

        Multiblock3DRenderer.render(
                g, definition, v, previewTier, previewFrame,
                viewX, viewY, viewW, viewH,
                yaw, pitch, zoom, panX, panY,
                sliceMaxY, singleLayerOnly, hideCasings, highlightRole,
                hoveredPos, selectedPos, bomMatchSet, focusedBomPos(),
                chamberAnalysis, chamberHighlight);

        // Viewport top-left live coordinate HUD
        BlockPos hudPos = hoveredPos != null ? hoveredPos : selectedPos;
        int hudNextY = viewY + 4;
        if (hudPos != null) {
            String coord = "XYZ(" + hudPos.getX() + ", " + hudPos.getY() + ", " + hudPos.getZ() + ")";
            int cw = font.width(coord) + 8;
            g.fill(viewX + 4, hudNextY, viewX + 4 + cw, hudNextY + 12, 0xCC0A0F17);
            g.drawString(font, coord, viewX + 8, hudNextY + 2, hoveredPos != null ? 0xFF38BDF8 : 0xFFFACC15, false);
            hudNextY += 14;
        }
        // Active Chamber Highlight HUD legend inside viewport
        if (chamberHighlight.enabled() && chamberAnalysis.hasChambers()) {
            var activeReg = chamberAnalysis.findById(chamberHighlight.selectedChamberId());
            Component activeLabel = activeReg != null
                    ? Component.literal("[" + Component.translatable(activeReg.kind().titleKey()).getString() + "] "
                            + Component.translatable(activeReg.nameKey()).getString()
                            + " (Y=" + activeReg.minY() + ".." + activeReg.maxY() + ")")
                    : Component.translatable("gui." + MIB.ID + ".chamber.all", chamberAnalysis.regions().size());
            String pill = Component.translatable("gui." + MIB.ID + ".chamber.hud_active", activeLabel).getString();
            int pillW = Math.min(viewW - 12, font.width(pill) + 10);
            int accent = activeReg != null ? activeReg.kind().argbColor() : 0xFF22D3EE;
            g.fill(viewX + 4, hudNextY, viewX + 4 + pillW, hudNextY + 13, 0xCC0A111B);
            g.renderOutline(viewX + 4, hudNextY, pillW, 13, accent);
            g.drawString(font, trim(pill, pillW - 6), viewX + 7, hudNextY + 3, accent, false);
        }
        // Hidden-layer jump pill
        if (isSelectedHiddenBySlice()) {
            int jx = viewX + viewW - 58, jy = viewY + 4;
            g.fill(jx, jy, jx + 54, jy + 13, 0xCC1E293B);
            g.renderOutline(jx, jy, 54, 13, 0xFFFACC15);
            g.drawCenteredString(font, "-> Y=" + selectedPos.getY(), jx + 27, jy + 3, 0xFFFACC15);
        }

        // Bottom controls hint
        g.drawString(font, Component.translatable("gui." + MIB.ID + ".preview.controls_hint"),
                viewX + 6, viewY + viewH - 12, 0xFF94A3B8, false);

        // Right-hand Top: Interactive Bill of Materials (BOM)
        renderBomPanel(g, mouseX, mouseY);

        // Right-hand Bottom: Selected Block & Real Replacement Inspector
        renderInspectorPanel(g, mouseX, mouseY);

        // Top-layer hover tooltips (never covers empty viewport!)
        renderHoverTooltips(g, hovered, mouseX, mouseY);
    }

    private void renderBomPanel(GuiGraphics g, int mouseX, int mouseY) {
        g.fill(rightX, rightY, rightX + rightW, rightY + bomPanelH, 0xFF131A24);
        g.renderOutline(rightX, rightY, rightW, bomPanelH, 0xFF3E5266);
        g.drawString(font, Component.translatable("gui." + MIB.ID + ".preview.bom"), rightX + 6, rightY + 5, 0xFF7DD3FC, false);

        List<Map.Entry<Item, Integer>> rows = computeLiveBom();
        int listTop = rightY + 18;
        int visible = Math.max(1, (bomPanelH - 34) / 17);
        for (int i = 0; i < visible; i++) {
            int idx = bomScrollOffset + i;
            if (idx >= rows.size()) break;
            Map.Entry<Item, Integer> e = rows.get(idx);
            int ry = listTop + i * 17;
            boolean sel = e.getKey() == selectedBomItem;
            boolean hov = mouseX >= rightX + 2 && mouseX <= rightX + rightW - 2 && mouseY >= ry && mouseY < ry + 17;
            if (sel || hov) {
                g.fill(rightX + 2, ry, rightX + rightW - 2, ry + 16, sel ? 0xFF1D3B2C : 0xFF1E293B);
                if (sel) g.renderOutline(rightX + 2, ry, rightW - 4, 16, 0xFF4ADE80);
            }
            ItemStack icon = new ItemStack(e.getKey());
            g.renderFakeItem(icon, rightX + 4, ry);
            String label = e.getValue() + "x " + icon.getHoverName().getString();
            g.drawString(font, trim(label, rightW - 26), rightX + 22, ry + 4, sel ? 0xFF86EFAC : 0xFFF1F5F9, false);
        }

        // Footer: BOM match stepper (< 1/N >)
        if (!bomMatches.isEmpty()) {
            int fy = rightY + bomPanelH - 14;
            g.drawString(font, "< Prev", rightX + 6, fy, 0xFF7DD3FC, false);
            g.drawCenteredString(font, (bomMatchIndex + 1) + "/" + bomMatches.size(), rightX + rightW / 2, fy, 0xFF4ADE80);
            g.drawString(font, "Next >", rightX + rightW - 36, fy, 0xFF7DD3FC, false);
        } else {
            g.drawCenteredString(font,
                    trim(Component.translatable("gui." + MIB.ID + ".inspect.click_bom_hint").getString(), rightW - 10),
                    rightX + rightW / 2, rightY + bomPanelH - 13, 0xFF94A3B8);
        }
    }

    private void renderInspectorPanel(GuiGraphics g, int mouseX, int mouseY) {
        g.fill(rightX, inspPanelY, rightX + rightW, inspPanelY + inspPanelH, 0xFF121822);
        g.renderOutline(rightX, inspPanelY, rightW, inspPanelH, 0xFF475569);
        g.drawString(font, Component.translatable("gui." + MIB.ID + ".inspect.title"),
                rightX + 6, inspPanelY + 5, 0xFFFDE047, false);

        if (selectedInspection == null) {
            var activeChm = chamberHighlight.enabled()
                    ? chamberAnalysis.findById(chamberHighlight.selectedChamberId())
                    : null;
            if (activeChm != null) {
                g.drawString(font, trim("[" + Component.translatable(activeChm.kind().titleKey()).getString() + "] "
                                + Component.translatable(activeChm.nameKey()).getString(), rightW - 12),
                        rightX + 6, inspPanelY + 18, activeChm.kind().argbColor(), false);
                g.drawString(font, "Y=" + activeChm.minY() + ".." + activeChm.maxY()
                                + " | " + activeChm.totalCellCount() + " cells",
                        rightX + 6, inspPanelY + 29, 0xFF7DD3FC, false);
                g.drawWordWrap(font, Component.translatable(activeChm.descriptionKey()),
                        rightX + 6, inspPanelY + 41, rightW - 12, 0xFFCBD5E1);
                int matY = inspPanelY + 76;
                for (var entry : activeChm.requiredBlocks().entrySet()) {
                    if (matY + 16 > inspPanelY + inspPanelH - 6) break;
                    ItemStack st = new ItemStack(entry.getKey());
                    g.renderFakeItem(st, rightX + 6, matY);
                    g.drawString(font, trim(entry.getValue() + "x " + st.getHoverName().getString(), rightW - 28),
                            rightX + 24, matY + 4, 0xFFF1F5F9, false);
                    matY += 17;
                }
                return;
            }
            g.drawWordWrap(font, Component.translatable("gui." + MIB.ID + ".inspect.empty_prompt"),
                    rightX + 6, inspPanelY + 20, rightW - 12, 0xFF94A3B8);
            return;
        }

        var selChamber = chamberAnalysis.regionAt(selectedInspection.relativePos());
        if (selChamber != null) {
            String badge = trim(Component.translatable(selChamber.nameKey()).getString(), Math.max(40, rightW / 2));
            g.drawString(font, badge, rightX + rightW - font.width(badge) - 5, inspPanelY + 5,
                    selChamber.kind().argbColor(), false);
        }

        ItemStack selStack = new ItemStack(selectedInspection.previewState().getBlock());
        g.renderFakeItem(selStack, rightX + 5, inspPanelY + 17);
        g.drawString(font, trim(selStack.getHoverName().getString(), rightW - 28),
                rightX + 24, inspPanelY + 18, 0xFFF8FAFC, false);
        BlockPos p = selectedInspection.relativePos();
        g.drawString(font, "XYZ(" + p.getX() + "," + p.getY() + "," + p.getZ() + ") | "
                        + selectedInspection.sameBlockCountInStructure() + "x",
                rightX + 24, inspPanelY + 28, 0xFF7DD3FC, false);

        String roleLine = Component.translatable(selectedInspection.roleHintKey()).getString();
        g.drawString(font, trim(roleLine, rightW - 12), rightX + 6, inspPanelY + 40, 0xFFCBD5E1, false);

        int badgeCol = selectedInspection.replaceable() ? 0xFF4ADE80 : 0xFFF87171;
        Component repBadge = selectedInspection.replaceable()
                ? Component.translatable("gui." + MIB.ID + ".inspect.replaceable_count", selectedInspection.candidates().size())
                : Component.translatable("gui." + MIB.ID + ".inspect.fixed_only");
        g.drawString(font, trim(repBadge.getString(), rightW - 12), rightX + 6, inspPanelY + 51, badgeCol, false);

        Component constraint = Component.translatable(
                selectedInspection.constraintKey(), selectedInspection.constraintArgs().toArray());
        g.drawString(font, trim(constraint.getString(), rightW - 12), rightX + 6, inspPanelY + 62, 0xFFFDE047, false);

        // Candidate replacement blocks grid (8x2 = 16 per page)
        int gx = rightX + 6;
        int gy = inspPanelY + 75;
        int start = candidatePage * CAND_PER_PAGE;
        var cands = selectedInspection.candidates();
        for (int i = 0; i < CAND_PER_PAGE; i++) {
            int idx = start + i;
            if (idx >= cands.size()) break;
            int col = i % CAND_COLS;
            int row = i / CAND_COLS;
            int cx = gx + col * 20;
            int cy = gy + row * 20;
            if (cy + 18 > inspPanelY + inspPanelH - 16) break;
            boolean sel = idx == selectedCandidateIndex;
            boolean hov = mouseX >= cx && mouseX < cx + 18 && mouseY >= cy && mouseY < cy + 18;
            var rc = cands.get(idx);

            g.fill(cx, cy, cx + 18, cy + 18, sel ? 0xFF1E3A5F : (hov ? 0xFF283548 : 0xFF0C1119));
            int bCol = sel ? 0xFFFACC15 : (rc.isHatchOption() ? 0xFF38BDF8 : (hov ? 0xFF94A3B8 : 0xFF334155));
            g.renderOutline(cx, cy, 18, 18, bCol);
            g.renderFakeItem(new ItemStack(rc.block()), cx + 1, cy + 1);
        }

        int pages = Math.max(1, (cands.size() + CAND_PER_PAGE - 1) / CAND_PER_PAGE);
        int fy = inspPanelY + inspPanelH - 13;
        if (pages > 1) {
            g.drawString(font, "< Prev", rightX + 6, fy, candidatePage > 0 ? 0xFF7DD3FC : 0xFF475569, false);
            g.drawCenteredString(font, (candidatePage + 1) + "/" + pages, rightX + rightW / 2, fy, 0xFFCBD5E1);
            g.drawString(font, "Next >", rightX + rightW - 36, fy, candidatePage < pages - 1 ? 0xFF7DD3FC : 0xFF475569, false);
        } else if (selectedCandidateIndex >= 0 && selectedCandidateIndex < cands.size()) {
            var chosen = cands.get(selectedCandidateIndex);
            g.drawString(font, trim(new ItemStack(chosen.block()).getHoverName().getString(), rightW - 12),
                    rightX + 6, fy, 0xFFE2E8F0, false);
        }
    }

    private void renderHoverTooltips(GuiGraphics g, @Nullable StructureCell hovered3D, int mouseX, int mouseY) {
        // 1. Candidate replacement block hover tooltip
        if (selectedInspection != null) {
            int hit = hitTestCandidateGrid(mouseX, mouseY);
            if (hit >= 0) {
                var rc = selectedInspection.candidates().get(hit);
                List<Component> lines = new ArrayList<>();
                lines.add(new ItemStack(rc.block()).getHoverName().copy().withStyle(ChatFormatting.GOLD));
                lines.add(Component.literal(rc.blockId().toString()).withStyle(ChatFormatting.DARK_GRAY));
                if (rc.tier() != null) {
                    lines.add(Component.translatable("gui." + MIB.ID + ".inspect.cand_tier", rc.tier().code())
                            .withStyle(ChatFormatting.AQUA));
                }
                lines.add(Component.literal(rc.requirementNote()).withStyle(ChatFormatting.GREEN));
                g.renderComponentTooltip(font, lines, mouseX, mouseY);
                return;
            }
        }
        // 2. Hovered 3D block tooltip
        if (hovered3D != null) {
            BlockState st = Multiblock3DRenderer.resolveState(definition, previewTier, hovered3D);
            BlockPos p = hovered3D.relativePos();
            List<Component> lines = new ArrayList<>();
            lines.add(new ItemStack(st.getBlock()).getHoverName().copy().withStyle(ChatFormatting.GOLD));
            lines.add(Component.literal("XYZ(" + p.getX() + ", " + p.getY() + ", " + p.getZ() + ") | "
                    + Component.translatable(hovered3D.roleHintKey()).getString()).withStyle(ChatFormatting.AQUA));
            var chmReg = chamberAnalysis.regionAt(p);
            if (chmReg != null) {
                ChatFormatting chmStyle = switch (chmReg.kind()) {
                    case CORE -> ChatFormatting.LIGHT_PURPLE;
                    case SPECIAL -> ChatFormatting.YELLOW;
                    case STANDARD -> ChatFormatting.AQUA;
                };
                lines.add(Component.translatable("gui." + MIB.ID + ".chamber.tooltip_region",
                        Component.translatable(chmReg.kind().titleKey()),
                        Component.translatable(chmReg.nameKey()),
                        chmReg.totalCellCount()).withStyle(chmStyle));
                lines.add(Component.translatable(chmReg.descriptionKey()).withStyle(ChatFormatting.GRAY));
            }
            lines.add(Component.translatable("gui." + MIB.ID + ".inspect.click_to_inspect")
                    .withStyle(ChatFormatting.DARK_GRAY));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    @Nullable
    private StructureCell pickCell(double mouseX, double mouseY) {
        return Multiblock3DRenderer.pickBlock(
                definition, currentVariant(), previewTier, previewFrame,
                viewX, viewY, viewW, viewH,
                yaw, pitch, zoom, panX, panY,
                sliceMaxY, singleLayerOnly, hideCasings, highlightRole,
                chamberAnalysis, chamberHighlight,
                mouseX, mouseY);
    }

    private int hitTestCandidateGrid(double mouseX, double mouseY) {
        if (selectedInspection == null) return -1;
        int gx = rightX + 6;
        int gy = inspPanelY + 75;
        int start = candidatePage * CAND_PER_PAGE;
        var cands = selectedInspection.candidates();
        for (int i = 0; i < CAND_PER_PAGE; i++) {
            int idx = start + i;
            if (idx >= cands.size()) break;
            int col = i % CAND_COLS;
            int row = i / CAND_COLS;
            int cx = gx + col * 20;
            int cy = gy + row * 20;
            if (cy + 18 > inspPanelY + inspPanelH - 16) break;
            if (mouseX >= cx && mouseX < cx + 18 && mouseY >= cy && mouseY < cy + 18) {
                return idx;
            }
        }
        return -1;
    }

    private void selectCell(StructureCell cell) {
        this.selectedPos = cell.relativePos();
        this.selectedInspection = StructureReplacementResolver.inspectCell(
                definition, currentVariant(), previewTier, cell);
        this.candidatePage = 0;
        this.selectedCandidateIndex = 0;
        updateDynamicButtonStates();
    }

    private void selectBomItem(Item item) {
        this.selectedBomItem = item;
        this.bomMatches = StructureReplacementResolver.findPositionsForItem(
                definition, currentVariant(), previewTier, item);
        this.bomMatchSet = new LinkedHashSet<>(this.bomMatches);
        this.bomMatchIndex = 0;
        if (!bomMatches.isEmpty()) {
            focusCurrentBomMatch();
        }
        updateDynamicButtonStates();
    }

    private void stepBomMatch(int delta) {
        if (bomMatches.isEmpty()) return;
        bomMatchIndex = (bomMatchIndex + delta + bomMatches.size()) % bomMatches.size();
        focusCurrentBomMatch();
    }

    private void focusCurrentBomMatch() {
        BlockPos target = focusedBomPos();
        if (target == null) return;
        if (singleLayerOnly ? (target.getY() != sliceMaxY) : (target.getY() > sliceMaxY)) {
            sliceMaxY = target.getY();
        }
        StructureCell cell = currentVariant().cells().get(target);
        if (cell != null) {
            selectCell(cell);
        }
    }

    private @Nullable BlockPos focusedBomPos() {
        if (bomMatches.isEmpty()) return null;
        return bomMatches.get(Math.max(0, Math.min(bomMatchIndex, bomMatches.size() - 1)));
    }

    private void clearAllSelection() {
        selectedPos = null;
        selectedInspection = null;
        candidatePage = 0;
        selectedCandidateIndex = -1;
        selectedBomItem = null;
        bomMatches = List.of();
        bomMatchSet = Set.of();
        bomMatchIndex = 0;
    }

    private void revalidateSelection() {
        recomputeChambers();
        StructureVariant v = currentVariant();
        if (selectedPos != null) {
            StructureCell cell = v.cells().get(selectedPos);
            if (cell != null && !cell.requiredAir()) {
                selectedInspection = StructureReplacementResolver.inspectCell(definition, v, previewTier, cell);
                candidatePage = 0;
            } else {
                selectedPos = null;
                selectedInspection = null;
            }
        }
        if (selectedBomItem != null) {
            bomMatches = StructureReplacementResolver.findPositionsForItem(definition, v, previewTier, selectedBomItem);
            bomMatchSet = new LinkedHashSet<>(bomMatches);
            bomMatchIndex = 0;
        }
        updateDynamicButtonStates();
    }

    private boolean isSelectedHiddenBySlice() {
        if (selectedPos == null) return false;
        int y = selectedPos.getY();
        return singleLayerOnly ? (y != sliceMaxY) : (y > sliceMaxY);
    }

    private boolean isInsideViewport(double mx, double my) {
        return mx >= viewX && mx <= viewX + viewW && my >= viewY && my <= viewY + viewH;
    }

    private List<Map.Entry<Item, Integer>> computeLiveBom() {
        MaterialCalculator.MaterialBill bill = MaterialCalculator.calculate(definition, currentVariant(), previewTier, null);
        return new ArrayList<>(bill.totalRequired().entrySet());
    }

    private String trim(String s, int maxW) {
        if (font.width(s) <= maxW) return s;
        return font.plainSubstrByWidth(s, Math.max(8, maxW - 8)) + "..";
    }

    private static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
