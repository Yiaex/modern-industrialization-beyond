package com.mib.modern_industrialization_beyond.client.integration.jei;

import com.mib.modern_industrialization_beyond.client.structure.Multiblock3DRenderer;
import com.mib.modern_industrialization_beyond.structure.PreviewMaterialPlan;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.visual.VisualFrameProfile;
import com.mib.modern_industrialization_beyond.structure.StructureCell;
import com.mib.modern_industrialization_beyond.structure.StructureChamberAnalyzer;
import com.mib.modern_industrialization_beyond.structure.StructureReplacementResolver;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * Interactive JEI recipe wrapper for a MIB large modular multiblock backed directly by
 * {@link UnifiedMultiblockDefinition} and {@link StructureReplacementResolver}.
 *
 * Holds per-entry camera state, layer slice (preserving manual zoom across Y-layer switches),
 * X-ray casing toggle, 3D selected block + real replacement inspection, and bidirectional BOM selection.
 */
public final class MIBMultiblockJeiRecipe {
    public static final int VIEWPORT_W = 164;
    public static final int VIEWPORT_H = 132;

    private final UnifiedMultiblockDefinition definition;
    private int variantIndex = 0;
    private TechTier previewTier;
    @Nullable
    private com.mib.modern_industrialization_beyond.visual.VisualFrameProfile previewFrame = null;

    // Camera state
    private float yaw = Multiblock3DRenderer.DEFAULT_YAW;
    private float pitch = Multiblock3DRenderer.DEFAULT_PITCH;
    private float zoom;
    private int sliceMaxY;
    private boolean singleLayerOnly = false;
    private boolean hideCasings = false;
    private int pressedButton = -1;

    // Interactive 3D block picking & replacement inspection state
    @Nullable
    private BlockPos selectedPos = null;
    @Nullable
    private StructureReplacementResolver.CellInspection selectedInspection = null;
    private int candidatePage = 0;
    private int selectedCandidateIndex = -1;

    // Bidirectional BOM -> 3D highlight state
    @Nullable
    private Item selectedBomItem = null;
    private List<BlockPos> bomMatches = List.of();
    private Set<BlockPos> bomMatchSet = Set.of();
    private int bomMatchIndex = 0;
    private int bomScrollOffset = 0;

    // Chamber highlight state
    private StructureChamberAnalyzer.ChamberAnalysis chamberAnalysis = StructureChamberAnalyzer.ChamberAnalysis.EMPTY;
    private StructureChamberAnalyzer.HighlightState chamberHighlight = StructureChamberAnalyzer.HighlightState.OFF;

    // Right panel tab: false = BOM, true = Block Inspector
    private boolean inspectorTab = false;

    public MIBMultiblockJeiRecipe(UnifiedMultiblockDefinition definition) {
        this.definition = definition;
        this.previewTier = definition.minTier();
        recomputeChambers();
        resetCamera();
    }

    public UnifiedMultiblockDefinition definition() { return definition; }

    public StructureVariant currentVariant() {
        List<StructureVariant> variants = definition.publicVariants();
        return variants.get(Math.max(0, Math.min(variantIndex, variants.size() - 1)));
    }

    public TechTier previewTier() { return previewTier; }
    public @Nullable com.mib.modern_industrialization_beyond.visual.VisualFrameProfile previewFrame() { return previewFrame; }
    public void cyclePreviewFrame() {
        var vals = com.mib.modern_industrialization_beyond.visual.VisualFrameProfile.values();
        if (previewFrame == null) {
            previewFrame = vals[0];
        } else {
            int next = previewFrame.ordinal() + 1;
            previewFrame = next < vals.length ? vals[next] : null;
        }
        if (selectedBomItem != null) selectBomItem(selectedBomItem);
    }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
    public float zoom() { return zoom; }
    public int sliceMaxY() { return sliceMaxY; }
    public boolean singleLayerOnly() { return singleLayerOnly; }
    public boolean hideCasings() { return hideCasings; }
    public StructureChamberAnalyzer.ChamberAnalysis chamberAnalysis() { return chamberAnalysis; }
    public StructureChamberAnalyzer.HighlightState chamberHighlight() { return chamberHighlight; }
    public int pressedButton() { return pressedButton; }
    public void setPressedButton(int btn) { this.pressedButton = btn; }

    public @Nullable BlockPos selectedPos() { return selectedPos; }
    public @Nullable StructureReplacementResolver.CellInspection selectedInspection() { return selectedInspection; }
    public int candidatePage() { return candidatePage; }
    public int selectedCandidateIndex() { return selectedCandidateIndex; }

    public @Nullable Item selectedBomItem() { return selectedBomItem; }
    public List<BlockPos> bomMatches() { return bomMatches; }
    public Set<BlockPos> bomMatchSet() { return bomMatchSet; }
    public int bomMatchIndex() { return bomMatchIndex; }
    public int bomScrollOffset() { return bomScrollOffset; }
    public boolean isInspectorTab() { return inspectorTab; }

    public @Nullable BlockPos focusedBomPos() {
        if (bomMatches.isEmpty()) return null;
        return bomMatches.get(Math.max(0, Math.min(bomMatchIndex, bomMatches.size() - 1)));
    }

    public void setInspectorTab(boolean inspector) {
        this.inspectorTab = inspector;
    }

    public void resetCamera() {
        StructureVariant v = currentVariant();
        this.yaw = Multiblock3DRenderer.DEFAULT_YAW;
        this.pitch = Multiblock3DRenderer.DEFAULT_PITCH;
        this.zoom = Multiblock3DRenderer.computeAutoFitZoom(v, yaw, pitch, VIEWPORT_W, VIEWPORT_H);
        this.sliceMaxY = v.maxY();
        this.singleLayerOnly = false;
        this.hideCasings = false;
        this.chamberHighlight = StructureChamberAnalyzer.HighlightState.OFF;
    }

    public void recomputeChambers() {
        this.chamberAnalysis = StructureChamberAnalyzer.analyze(definition, currentVariant(), previewTier);
        if (!chamberAnalysis.hasChambers()) {
            this.chamberHighlight = StructureChamberAnalyzer.HighlightState.OFF;
        } else if (chamberHighlight.selectedChamberId() != null
                && chamberAnalysis.findById(chamberHighlight.selectedChamberId()) == null) {
            this.chamberHighlight = new StructureChamberAnalyzer.HighlightState(
                    chamberHighlight.enabled(), null, chamberHighlight.hideNonChamberBlocks());
        }
    }

    public void cycleChamberHighlight() {
        if (!chamberAnalysis.hasChambers()) {
            this.chamberHighlight = StructureChamberAnalyzer.HighlightState.OFF;
            return;
        }
        var regions = chamberAnalysis.regions();
        if (!chamberHighlight.enabled()) {
            this.chamberHighlight = new StructureChamberAnalyzer.HighlightState(true, null, false);
        } else if (chamberHighlight.selectedChamberId() == null) {
            this.chamberHighlight = new StructureChamberAnalyzer.HighlightState(true, regions.getFirst().id(), false);
        } else {
            int idx = -1;
            for (int i = 0; i < regions.size(); i++) {
                if (regions.get(i).id().equals(chamberHighlight.selectedChamberId())) {
                    idx = i;
                    break;
                }
            }
            if (idx >= 0 && idx + 1 < regions.size()) {
                this.chamberHighlight = new StructureChamberAnalyzer.HighlightState(true, regions.get(idx + 1).id(), false);
            } else {
                this.chamberHighlight = StructureChamberAnalyzer.HighlightState.OFF;
            }
        }
    }

    public void rotate(float dragX, float dragY) {
        this.yaw += dragX * 1.05f;
        this.pitch = Math.max(-80.0f, Math.min(80.0f, this.pitch + dragY * 1.05f));
    }

    public void adjustZoom(float scrollDelta) {
        this.zoom = Math.max(3.0f, Math.min(34.0f, this.zoom + scrollDelta * 1.15f));
    }

    public boolean canStepLayer(int delta) {
        StructureVariant v = currentVariant();
        int next = sliceMaxY + delta;
        return next >= v.minY() && next <= v.maxY();
    }

    public void stepLayer(int delta) {
        StructureVariant v = currentVariant();
        // Deliberately preserves user's manual zoom & orbit angle!
        this.sliceMaxY = Math.max(v.minY(), Math.min(v.maxY(), this.sliceMaxY + delta));
    }

    public void toggleSingleLayer() {
        this.singleLayerOnly = !this.singleLayerOnly;
    }

    public void toggleHideCasings() {
        this.hideCasings = !this.hideCasings;
    }

    public boolean hasMultipleVariants() {
        return definition.publicVariants().size() > 1;
    }

    public void cycleVariant() {
        List<StructureVariant> vars = definition.publicVariants();
        if (vars.size() > 1) {
            variantIndex = (variantIndex + 1) % vars.size();
            resetCamera();
            revalidateSelectionAfterStructureChange();
        }
    }

    public void cycleTier() {
        TechTier[] all = TechTier.values();
        int idx = (previewTier.ordinal() + 1) % all.length;
        while (!all[idx].isAtLeast(definition.minTier())) {
            idx = (idx + 1) % all.length;
        }
        previewTier = all[idx];
        revalidateSelectionAfterStructureChange();
    }

    private StructureVariant materialVariant;
    private TechTier materialTier;
    private VisualFrameProfile materialFrame;
    private PreviewMaterialPlan materials;

    PreviewMaterialPlan materials() {
        var v = currentVariant();
        if (materials == null || materialVariant != v || materialTier != previewTier || materialFrame != previewFrame) {
            materialVariant = v;
            materialTier = previewTier;
            materialFrame = previewFrame;
            materials = PreviewMaterialPlan.create(definition, v,
                    cell -> Multiblock3DRenderer.resolveState(definition, previewTier, previewFrame, cell));
        }
        return materials;
    }

    void selectInView(@org.jetbrains.annotations.Nullable StructureCell cell) {
        if (cell == null || cell.relativePos().equals(selectedPos)) {
            clearAllSelection();
            inspectorTab = false;
        } else {
            selectCell(cell);
        }
    }

    public void selectCell(StructureCell cell) {
        this.selectedPos = cell.relativePos();
        this.selectedInspection = StructureReplacementResolver.inspectCell(
                definition, currentVariant(), previewTier, cell);
        this.candidatePage = 0;
        this.selectedCandidateIndex = 0;
        this.inspectorTab = true;
    }

    public void selectCandidateIndex(int idx) {
        if (selectedInspection != null && idx >= 0 && idx < selectedInspection.candidates().size()) {
            this.selectedCandidateIndex = idx;
        }
    }

    public void stepCandidatePage(int delta, int pageSize) {
        if (selectedInspection == null) return;
        int total = selectedInspection.candidates().size();
        int pages = Math.max(1, (total + pageSize - 1) / pageSize);
        this.candidatePage = Math.max(0, Math.min(pages - 1, this.candidatePage + delta));
    }

    public void selectBomItem(Item item) {
        if (item == null) {
            clearBomSelection();
            return;
        }
        this.bomMatches = currentVariant().cells().values().stream()
                .filter(cell -> !cell.requiredAir() && Multiblock3DRenderer.resolveState(
                        definition, previewTier, previewFrame, cell).getBlock().asItem() == item)
                .map(StructureCell::relativePos)
                .sorted(java.util.Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ))
                .toList();
        if (bomMatches.isEmpty()) {
            clearBomSelection();
            return;
        }
        this.selectedBomItem = item;
        this.bomMatchSet = new LinkedHashSet<>(this.bomMatches);
        this.bomMatchIndex = 0;
        if (!bomMatches.isEmpty()) {
            focusCurrentBomMatch();
        }
    }

    public void stepBomMatch(int delta) {
        if (bomMatches.isEmpty()) return;
        this.bomMatchIndex = (bomMatchIndex + delta + bomMatches.size()) % bomMatches.size();
        focusCurrentBomMatch();
    }

    private void focusCurrentBomMatch() {
        BlockPos target = focusedBomPos();
        if (target == null) return;
        // Automatically ensure the focused BOM block is visible in the active Y-layer slice!
        if (singleLayerOnly ? (target.getY() != sliceMaxY) : (target.getY() > sliceMaxY)) {
            this.sliceMaxY = target.getY();
        }
        StructureCell cell = currentVariant().cells().get(target);
        if (cell != null) {
            this.selectedPos = target;
            this.selectedInspection = StructureReplacementResolver.inspectCell(
                    definition, currentVariant(), previewTier, cell);
            this.candidatePage = 0;
            this.selectedCandidateIndex = 0;
        }
    }

    public void scrollBom(int delta, int totalRows, int visibleRows) {
        int maxOffset = Math.max(0, totalRows - visibleRows);
        this.bomScrollOffset = Math.max(0, Math.min(maxOffset, this.bomScrollOffset + delta));
    }

    public void clearBomSelection() {
        this.selectedBomItem = null;
        this.bomMatches = List.of();
        this.bomMatchSet = Set.of();
        this.bomMatchIndex = 0;
    }

    public void clearAllSelection() {
        this.selectedPos = null;
        this.selectedInspection = null;
        this.candidatePage = 0;
        this.selectedCandidateIndex = -1;
        clearBomSelection();
    }

    public boolean hasActiveSelection() {
        return selectedPos != null || selectedBomItem != null;
    }

    public boolean isSelectedPosHiddenBySlice() {
        if (selectedPos == null) return false;
        int y = selectedPos.getY();
        return singleLayerOnly ? (y != sliceMaxY) : (y > sliceMaxY);
    }

    public void jumpToSelectedLayer() {
        if (selectedPos != null) {
            this.sliceMaxY = selectedPos.getY();
        }
    }

    private void revalidateSelectionAfterStructureChange() {
        recomputeChambers();
        StructureVariant v = currentVariant();
        if (selectedPos != null) {
            StructureCell cell = v.cells().get(selectedPos);
            if (cell != null && !cell.requiredAir()) {
                this.selectedInspection = StructureReplacementResolver.inspectCell(definition, v, previewTier, cell);
                this.candidatePage = 0;
            } else {
                this.selectedPos = null;
                this.selectedInspection = null;
            }
        }
        if (selectedBomItem != null) {
            this.bomMatches = StructureReplacementResolver.findPositionsForItem(definition, v, previewTier, selectedBomItem);
            this.bomMatchSet = new LinkedHashSet<>(this.bomMatches);
            this.bomMatchIndex = 0;
        }
    }
}
