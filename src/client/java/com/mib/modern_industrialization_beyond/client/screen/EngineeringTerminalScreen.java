package com.mib.modern_industrialization_beyond.client.screen;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.client.structure.HologramProjectionManager;
import com.mib.modern_industrialization_beyond.client.structure.MultiblockPreviewScreen;
import com.mib.modern_industrialization_beyond.engineering.AE2LinkStatus;
import com.mib.modern_industrialization_beyond.engineering.TerminalConfigData;
import com.mib.modern_industrialization_beyond.engineering.TerminalMode;
import com.mib.modern_industrialization_beyond.network.C2STerminalActionPacket;
import com.mib.modern_industrialization_beyond.network.S2COpenEngineeringScreenPacket;
import com.mib.modern_industrialization_beyond.progression.TechTier;
import com.mib.modern_industrialization_beyond.structure.MaterialCalculator;
import com.mib.modern_industrialization_beyond.structure.StructureAnchorProfile;
import com.mib.modern_industrialization_beyond.structure.StructureVariant;
import com.mib.modern_industrialization_beyond.structure.UnifiedMultiblockDefinition;
import com.mib.modern_industrialization_beyond.structure.UnifiedStructureRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Refactored 4-Tab Formal Industrial Engineering Workstation (0.2.9-alpha):
 * - Tab 0 (Structure & Build): unified MIB + MI Native selector, localized variant/tier/facing/module config,
 *   live StructureAnchorProfile telemetry, 7 core build modes, 3D Preview & World Hologram launch.
 * - Tab 1 (Materials & Sources): live MaterialCalculator BOM (auto-refreshes on structure switch),
 *   Inventory/Backpack/AE2 source toggles with honest live AE2 reachability status & build speed.
 * - Tab 2 (Task & Blueprint): live construction progress bar, pause/resume/cancel, return cache claim,
 *   and pure structural Blueprint capture/inspector.
 * - Tab 3 (Diagnostics & Maintenance): hologram management and isolated Legacy Save Migration (v1->v2)
 *   safely separated from normal construction workflows.
 */
public final class EngineeringTerminalScreen extends Screen {
    private static final int PANEL_W = 356;
    private static final int PANEL_H = 258;
    private static final int BOM_VISIBLE_ROWS = 7;

    private static final int TAB_BUILD = 0;
    private static final int TAB_MATERIALS = 1;
    private static final int TAB_TASK_BP = 2;
    private static final int TAB_MAINTENANCE = 3;

    private TerminalConfigData config;
    private boolean hasActiveTask;
    private boolean taskPaused;
    private String activeTaskMachineId;
    private int completedOps;
    private int remainingOps;
    private String pauseReason;
    private int pendingReturns;
    private AE2LinkStatus ae2Status;
    private String ae2PosSummary;
    private boolean hasOffhandBlueprint;
    private String offhandBlueprintSummary;

    private int activeTab = TAB_BUILD;
    private List<UnifiedMultiblockDefinition> allDefinitions;
    @Nullable
    private UnifiedMultiblockDefinition.StructureOrigin sourceFilter = null;
    private int machineIndex = 0;

    private List<Map.Entry<Item, Integer>> cachedBom = List.of();
    private int bomScrollOffset = 0;

    public EngineeringTerminalScreen(S2COpenEngineeringScreenPacket snapshot) {
        super(Component.translatable("item." + MIB.ID + ".industrial_engineering_terminal"));
        this.config = snapshot.config().sanitize();
        this.allDefinitions = new ArrayList<>(UnifiedStructureRegistry.allUnifiedOrdered());
        applyLiveSnapshotFields(snapshot);
        syncMachineIndexToConfig();
        if (this.config.mode().isMaintenanceOnly()) {
            this.activeTab = TAB_MAINTENANCE;
        }
        recomputeLiveBom();
    }

    public void applyLiveSnapshot(S2COpenEngineeringScreenPacket snapshot) {
        this.config = snapshot.config().sanitize();
        applyLiveSnapshotFields(snapshot);
        syncMachineIndexToConfig();
        recomputeLiveBom();
        rebuildWidgets();
    }

    private void applyLiveSnapshotFields(S2COpenEngineeringScreenPacket snapshot) {
        this.hasActiveTask = snapshot.hasActiveTask();
        this.taskPaused = snapshot.taskPaused();
        this.activeTaskMachineId = snapshot.activeTaskMachineId() != null ? snapshot.activeTaskMachineId() : "";
        this.completedOps = Math.max(0, snapshot.completedOps());
        this.remainingOps = Math.max(0, snapshot.remainingOps());
        this.pauseReason = snapshot.pauseReason() != null ? snapshot.pauseReason() : "";
        this.pendingReturns = Math.max(0, snapshot.pendingReturns());
        this.ae2Status = snapshot.ae2Status();
        this.ae2PosSummary = snapshot.ae2PosSummary() != null ? snapshot.ae2PosSummary() : "";
        this.hasOffhandBlueprint = snapshot.hasOffhandBlueprint();
        this.offhandBlueprintSummary = snapshot.offhandBlueprintSummary() != null ? snapshot.offhandBlueprintSummary() : "";
    }

    private void syncMachineIndexToConfig() {
        if (allDefinitions.isEmpty()) {
            machineIndex = 0;
            return;
        }
        for (int i = 0; i < allDefinitions.size(); i++) {
            if (allDefinitions.get(i).machineId().equals(config.selectedMachineId())) {
                machineIndex = i;
                return;
            }
        }
        machineIndex = 0;
    }

    private UnifiedMultiblockDefinition currentDef() {
        if (allDefinitions.isEmpty()) {
            allDefinitions = new ArrayList<>(UnifiedStructureRegistry.allUnifiedOrdered());
        }
        return allDefinitions.get(Math.max(0, Math.min(machineIndex, allDefinitions.size() - 1)));
    }

    private StructureVariant currentVariant() {
        UnifiedMultiblockDefinition def = currentDef();
        StructureVariant v = def.getPublicVariant(config.selectedVariantId());
        return v != null ? v : def.defaultVariant();
    }

    private void onStructureSelectionChanged(UnifiedMultiblockDefinition def, StructureVariant variant, TechTier tier) {
        TechTier safeTier = tier.isAtLeast(def.minTier()) ? tier : def.minTier();
        config = config.withSelection(def.machineId(), variant.variantId(), safeTier).sanitize();
        // Clear stale world hologram if it was projecting a different machine or variant!
        if (HologramProjectionManager.isActive()) {
            var activeDef = HologramProjectionManager.getDefinition();
            var activeVar = HologramProjectionManager.getVariant();
            if (activeDef == null || !activeDef.machineId().equals(def.machineId())
                    || (activeVar != null && !activeVar.variantId().equals(variant.variantId()))) {
                HologramProjectionManager.clear();
            }
        }
        bomScrollOffset = 0;
        recomputeLiveBom();
        syncConfigToServer(C2STerminalActionPacket.ACTION_SAVE_CONFIG);
        rebuildWidgets();
    }

    private void recomputeLiveBom() {
        if (allDefinitions.isEmpty()) {
            cachedBom = List.of();
            return;
        }
        UnifiedMultiblockDefinition def = currentDef();
        StructureVariant v = currentVariant();
        TechTier tier = config.targetTier().isAtLeast(def.minTier()) ? config.targetTier() : def.minTier();
        MaterialCalculator.MaterialBill bill = MaterialCalculator.calculate(def, v, tier, null);
        cachedBom = new ArrayList<>(bill.totalRequired().entrySet());
    }

    private void syncConfigToServer(int actionCode) {
        PacketDistributor.sendToServer(new C2STerminalActionPacket(actionCode, config.sanitize()));
    }

    private int panelLeft() {
        return (width - PANEL_W) / 2;
    }

    private int panelTop() {
        return Math.max(8, (height - PANEL_H) / 2);
    }

    @Override
    protected void init() {
        super.init();
        int left = panelLeft();
        int top = panelTop();

        // Top 4 Workstation Tabs
        String[] tabKeys = {
                "gui." + MIB.ID + ".terminal.tab_build",
                "gui." + MIB.ID + ".terminal.tab_materials",
                "gui." + MIB.ID + ".terminal.tab_task",
                "gui." + MIB.ID + ".terminal.tab_maintenance"
        };
        int tabW = 84;
        for (int i = 0; i < 4; i++) {
            final int tabIdx = i;
            String prefix = (activeTab == tabIdx) ? "> " : "";
            addRenderableWidget(Button.builder(
                    Component.literal(prefix).append(Component.translatable(tabKeys[i])),
                    b -> {
                        activeTab = tabIdx;
                        if (tabIdx == TAB_MATERIALS) {
                            recomputeLiveBom();
                        }
                        rebuildWidgets();
                    }).bounds(left + 8 + i * (tabW + 2), top + 20, tabW, 18).build());
        }

        switch (activeTab) {
            case TAB_BUILD -> initBuildTab(left, top);
            case TAB_MATERIALS -> initMaterialsTab(left, top);
            case TAB_TASK_BP -> initTaskAndBlueprintTab(left, top);
            case TAB_MAINTENANCE -> initMaintenanceTab(left, top);
            default -> initBuildTab(left, top);
        }
    }

    private void initBuildTab(int left, int top) {
        UnifiedMultiblockDefinition def = currentDef();
        StructureVariant v = currentVariant();
        int y = top + 44;

        // Row 1: Origin filter + Machine selector (< Machine >)
        Component srcName = sourceFilter == null
                ? Component.translatable("gui." + MIB.ID + ".preview.cat_all")
                : switch (sourceFilter) {
                    case MIB -> Component.translatable("gui." + MIB.ID + ".preview.cat_mib");
                    case MI_NATIVE -> Component.translatable("gui." + MIB.ID + ".preview.cat_mi");
                    case ADDON -> Component.translatable("gui." + MIB.ID + ".preview.cat_addon");
                };
        addRenderableWidget(Button.builder(srcName, b -> {
            UnifiedMultiblockDefinition.StructureOrigin[] cycle = {
                    null,
                    UnifiedMultiblockDefinition.StructureOrigin.MIB,
                    UnifiedMultiblockDefinition.StructureOrigin.MI_NATIVE
            };
            int cur = 0;
            for (int i = 0; i < cycle.length; i++) {
                if (cycle[i] == sourceFilter) { cur = i; break; }
            }
            sourceFilter = cycle[(cur + 1) % cycle.length];
            List<UnifiedMultiblockDefinition> nextList = UnifiedStructureRegistry.allByOrigin(sourceFilter);
            if (!nextList.isEmpty()) {
                allDefinitions = new ArrayList<>(nextList);
                machineIndex = 0;
                UnifiedMultiblockDefinition nd = currentDef();
                onStructureSelectionChanged(nd, nd.defaultVariant(), config.targetTier());
            } else {
                rebuildWidgets();
            }
        }).bounds(left + 8, y, 48, 18).build());

        addRenderableWidget(Button.builder(Component.literal("<"), b -> {
            machineIndex = (machineIndex - 1 + allDefinitions.size()) % allDefinitions.size();
            UnifiedMultiblockDefinition nd = currentDef();
            onStructureSelectionChanged(nd, nd.defaultVariant(), config.targetTier());
        }).bounds(left + 58, y, 18, 18).build());

        addRenderableWidget(Button.builder(Component.literal(">"), b -> {
            machineIndex = (machineIndex + 1) % allDefinitions.size();
            UnifiedMultiblockDefinition nd = currentDef();
            onStructureSelectionChanged(nd, nd.defaultVariant(), config.targetTier());
        }).bounds(left + PANEL_W - 26, y, 18, 18).build());

        // Row 2: Localized Variant & Tier buttons
        y += 22;
        List<StructureVariant> pubVars = def.publicVariants();
        Component varLabel = formatVariantLabel(v, pubVars);
        Button varBtn = addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.variant_btn", varLabel),
                b -> {
                    if (pubVars.size() > 1) {
                        int idx = pubVars.indexOf(v);
                        StructureVariant next = pubVars.get((idx + 1) % pubVars.size());
                        onStructureSelectionChanged(def, next, config.targetTier());
                    }
                }).bounds(left + 8, y, 168, 18).build());
        varBtn.active = pubVars.size() > 1;

        Button tierBtn = addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".preview.tier", config.targetTier().code()),
                b -> {
                    if (def.isVanillaAdapted()) return;
                    TechTier[] all = TechTier.values();
                    int idx = (config.targetTier().ordinal() + 1) % all.length;
                    while (!all[idx].isAtLeast(def.minTier())) idx = (idx + 1) % all.length;
                    onStructureSelectionChanged(def, v, all[idx]);
                }).bounds(left + 180, y, 168, 18)
                .tooltip(Tooltip.create(Component.translatable(def.isVanillaAdapted()
                        ? "gui." + MIB.ID + ".preview.fixed_mi_material"
                        : "jei." + MIB.ID + ".multiblock.btn_tier")))
                .build());
        tierBtn.active = !def.isVanillaAdapted();

        // Row 3: Facing & Special Module Tier
        y += 22;
        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.facing_btn", config.facingOverride().toUpperCase(Locale.ROOT)),
                b -> {
                    config = config.withFacingOverride(config.nextFacingOverride());
                    syncConfigToServer(C2STerminalActionPacket.ACTION_SAVE_CONFIG);
                    rebuildWidgets();
                }).bounds(left + 8, y, 168, 18).build());

        Button modBtn = addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.module_btn", formatModuleLevel(v, config)),
                b -> {
                    if (v.specialModuleSpec() == null) return;
                    config = config.withSpecialModuleLevel((config.specialModuleLevel() + 1) % 6);
                    syncConfigToServer(C2STerminalActionPacket.ACTION_SAVE_CONFIG);
                    rebuildWidgets();
                }).bounds(left + 180, y, 168, 18).build());
        modBtn.active = v.specialModuleSpec() != null;

        // Core Construction Modes (7 standard modes — ZERO legacy migration clutter!)
        y += 42;
        TerminalMode[] coreModes = {
                TerminalMode.PREVIEW, TerminalMode.SCAN, TerminalMode.BUILD, TerminalMode.COMPLETE,
                TerminalMode.REPAIR, TerminalMode.DISMANTLE, TerminalMode.UPGRADE
        };
        for (int i = 0; i < coreModes.length; i++) {
            TerminalMode m = coreModes[i];
            int col = i % 4;
            int row = i / 4;
            int bx = left + 8 + col * 86;
            int by = y + row * 21;
            int bw = (row == 1 && col == 2) ? 170 : 83;
            String prefix = (m == config.mode()) ? "> " : "";
            Button mb = addRenderableWidget(Button.builder(
                    Component.literal(prefix).append(m.displayName()),
                    b -> {
                        config = config.withMode(m);
                        syncConfigToServer(C2STerminalActionPacket.ACTION_SAVE_CONFIG);
                        rebuildWidgets();
                    }).bounds(bx, by, bw, 18).build());
            if (def.isVanillaAdapted() && m == TerminalMode.UPGRADE) {
                mb.active = false;
            }
        }

        // Action Strip: Open 3D Preview + Project Hologram
        y += 46;
        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.open_3d_preview"),
                b -> Minecraft.getInstance().setScreen(new MultiblockPreviewScreen(
                        this, def.machineId(), v.variantId(), config.targetTier())))
                .bounds(left + 8, y, 168, 20).build());

        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".preview.project"),
                b -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player != null) {
                        Direction lookDir = mc.player.getDirection();
                        Direction facing = config.resolveFacing(lookDir.getOpposite());
                        BlockPos target = v.anchorProfile().resolveHologramPosInFrontOfPlayer(
                                mc.player.blockPosition(), lookDir, facing, 2);
                        HologramProjectionManager.project(
                                def.machineId(), v.variantId(), target, facing, config.targetTier());
                    }
                    onClose();
                }).bounds(left + 180, y, 168, 20).build());
    }

    private void initMaterialsTab(int left, int top) {
        int rx = left + 216;
        int ry = top + 46;
        int rw = 132;

        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.src_inv", config.useInventory() ? "ON" : "OFF"),
                b -> {
                    config = config.withSources(!config.useInventory(), config.useBackpacks(), config.useAe2(), config.maxBlocksPerTick());
                    syncConfigToServer(C2STerminalActionPacket.ACTION_SAVE_CONFIG);
                    rebuildWidgets();
                }).bounds(rx, ry, rw, 19).build());

        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.src_bp", config.useBackpacks() ? "ON" : "OFF"),
                b -> {
                    config = config.withSources(config.useInventory(), !config.useBackpacks(), config.useAe2(), config.maxBlocksPerTick());
                    syncConfigToServer(C2STerminalActionPacket.ACTION_SAVE_CONFIG);
                    rebuildWidgets();
                }).bounds(rx, ry + 22, rw, 19).build());

        boolean ae2Usable = ae2Status.isUsable();
        String ae2ToggleLabel = ae2Usable
                ? (config.useAe2() ? "ON" : "OFF")
                : ae2Status.displayName().getString();
        Button ae2Btn = addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.src_ae2", ae2ToggleLabel),
                b -> {
                    config = config.withSources(config.useInventory(), config.useBackpacks(), !config.useAe2(), config.maxBlocksPerTick());
                    syncConfigToServer(C2STerminalActionPacket.ACTION_SAVE_CONFIG);
                    rebuildWidgets();
                }).bounds(rx, ry + 44, rw, 19)
                .tooltip(Tooltip.create(Component.translatable("gui." + MIB.ID + ".terminal.ae2_tip." + ae2Status.id())))
                .build());
        ae2Btn.active = ae2Status != AE2LinkStatus.NOT_INSTALLED;

        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.rate_btn", config.maxBlocksPerTick()),
                b -> {
                    int next = config.maxBlocksPerTick() >= 16 ? 2 : config.maxBlocksPerTick() + 2;
                    config = config.withSources(config.useInventory(), config.useBackpacks(), config.useAe2(), next);
                    syncConfigToServer(C2STerminalActionPacket.ACTION_SAVE_CONFIG);
                    rebuildWidgets();
                }).bounds(rx, ry + 66, rw, 19).build());

        // Refresh live AE2 network reachability from server
        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.refresh_btn"),
                b -> syncConfigToServer(C2STerminalActionPacket.ACTION_REFRESH_STATUS))
                .bounds(rx, ry + 150, rw, 19).build());
    }

    private void initTaskAndBlueprintTab(int left, int top) {
        int y = top + 106;
        Button pauseBtn = addRenderableWidget(Button.builder(
                Component.translatable(taskPaused ? "gui." + MIB.ID + ".terminal.resume_task" : "gui." + MIB.ID + ".terminal.pause_task"),
                b -> syncConfigToServer(C2STerminalActionPacket.ACTION_PAUSE_RESUME))
                .bounds(left + 8, y, 82, 19).build());
        pauseBtn.active = hasActiveTask;

        Button cancelBtn = addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.cancel_task"),
                b -> syncConfigToServer(C2STerminalActionPacket.ACTION_CANCEL_TASK))
                .bounds(left + 94, y, 82, 19).build());
        cancelBtn.active = hasActiveTask;

        Button claimBtn = addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.claim_returns", pendingReturns),
                b -> syncConfigToServer(C2STerminalActionPacket.ACTION_CLAIM_RETURNS))
                .bounds(left + 180, y, 102, 19).build());
        claimBtn.active = pendingReturns > 0;

        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.refresh_btn"),
                b -> syncConfigToServer(C2STerminalActionPacket.ACTION_REFRESH_STATUS))
                .bounds(left + 286, y, 62, 19).build());

        // Blueprint section controls
        int bpY = top + 188;
        String bpPrefix = (config.mode() == TerminalMode.BLUEPRINT) ? "> " : "";
        addRenderableWidget(Button.builder(
                Component.literal(bpPrefix).append(TerminalMode.BLUEPRINT.displayName()),
                b -> {
                    config = config.withMode(TerminalMode.BLUEPRINT);
                    syncConfigToServer(C2STerminalActionPacket.ACTION_SAVE_CONFIG);
                    rebuildWidgets();
                }).bounds(left + 8, bpY, 168, 20).build());

        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.open_3d_preview"),
                b -> {
                    UnifiedMultiblockDefinition def = currentDef();
                    StructureVariant v = currentVariant();
                    Minecraft.getInstance().setScreen(new MultiblockPreviewScreen(
                            this, def.machineId(), v.variantId(), config.targetTier()));
                }).bounds(left + 180, bpY, 168, 20).build());
    }

    private void initMaintenanceTab(int left, int top) {
        int y = top + 64;
        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.clear_hologram"),
                b -> {
                    HologramProjectionManager.clear();
                    rebuildWidgets();
                }).bounds(left + 8, y, 168, 20).build()).active = HologramProjectionManager.isActive();

        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.toggle_hide_ok")
                        .append(": " + (HologramProjectionManager.isHideCorrect() ? "ON" : "OFF")),
                b -> {
                    HologramProjectionManager.setHideCorrect(!HologramProjectionManager.isHideCorrect());
                    rebuildWidgets();
                }).bounds(left + 180, y, 168, 20).build());

        // Isolated Legacy Save Migration (strictly inside Maintenance — never clutters normal Build tab!)
        int migY = top + 158;
        UnifiedMultiblockDefinition def = currentDef();
        String migPrefix = (config.mode() == TerminalMode.MIGRATE) ? "> " : "";
        Button migBtn = addRenderableWidget(Button.builder(
                Component.literal(migPrefix).append(Component.translatable("gui." + MIB.ID + ".terminal.legacy_migrate_btn")),
                b -> {
                    config = config.withMode(TerminalMode.MIGRATE);
                    syncConfigToServer(C2STerminalActionPacket.ACTION_SAVE_CONFIG);
                    rebuildWidgets();
                }).bounds(left + 8, migY, 210, 20).build());
        migBtn.active = !def.isVanillaAdapted() && def.legacyV1Variant() != null;

        addRenderableWidget(Button.builder(
                Component.translatable("gui." + MIB.ID + ".terminal.return_build_btn"),
                b -> {
                    if (config.mode().isMaintenanceOnly()) {
                        config = config.withMode(TerminalMode.BUILD);
                        syncConfigToServer(C2STerminalActionPacket.ACTION_SAVE_CONFIG);
                    }
                    activeTab = TAB_BUILD;
                    rebuildWidgets();
                }).bounds(left + 224, migY, 124, 20).build());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (activeTab == TAB_MATERIALS && cachedBom.size() > BOM_VISIBLE_ROWS) {
            int maxOff = Math.max(0, cachedBom.size() - BOM_VISIBLE_ROWS);
            bomScrollOffset = Math.max(0, Math.min(maxOff, bomScrollOffset + (scrollY > 0 ? -1 : 1)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xC4070B11);
        int left = panelLeft();
        int top = panelTop();
        g.fill(left, top, left + PANEL_W, top + PANEL_H, 0xFF121822);
        g.renderOutline(left, top, PANEL_W, PANEL_H, 0xFF4B6E8C);
        // Header & footer separator rules
        g.fill(left + 4, top + 40, left + PANEL_W - 4, top + 41, 0xFF28394C);
        g.fill(left + 4, top + PANEL_H - 22, left + PANEL_W - 4, top + PANEL_H - 21, 0xFF28394C);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int left = panelLeft();
        int top = panelTop();
        int cx = left + PANEL_W / 2;
        super.render(g, mouseX, mouseY, partialTick);

        g.drawString(font, title, left + 10, top + 7, 0xFFE666, false);
        boolean creative = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();
        if (creative) {
            Component badge = Component.translatable("gui." + MIB.ID + ".terminal.creative_badge");
            g.drawString(font, badge, left + PANEL_W - font.width(badge) - 10, top + 7, 0xFF4ADE80, false);
        }

        switch (activeTab) {
            case TAB_BUILD -> renderBuildTabContent(g, left, top);
            case TAB_MATERIALS -> renderMaterialsTabContent(g, left, top);
            case TAB_TASK_BP -> renderTaskAndBlueprintContent(g, left, top);
            case TAB_MAINTENANCE -> renderMaintenanceContent(g, left, top);
            default -> {}
        }

        // Persistent Live Status Footer
        String taskInfo = hasActiveTask
                ? (taskPaused ? "PAUSED" : "RUN") + " " + completedOps + "/" + (completedOps + remainingOps)
                : "IDLE";
        String footerLeft = config.mode().displayName().getString() + " | Task: " + taskInfo + " | Ret: " + pendingReturns;
        g.drawString(font, trim(footerLeft, PANEL_W - 118), left + 10, top + PANEL_H - 15, 0xFFB8C7D9, false);
        String ae2Badge = "AE2: " + ae2Status.displayName().getString();
        g.drawString(font, ae2Badge, left + PANEL_W - font.width(ae2Badge) - 10, top + PANEL_H - 15, ae2Status.color(), false);
    }

    private void renderBuildTabContent(GuiGraphics g, int left, int top) {
        UnifiedMultiblockDefinition def = currentDef();
        StructureVariant v = currentVariant();
        StructureAnchorProfile ap = v.anchorProfile();

        // Machine name inside selector box
        int nameBoxX = left + 78;
        int nameBoxW = PANEL_W - 106;
        g.fill(nameBoxX, top + 44, nameBoxX + nameBoxW, top + 62, 0xFF0C121B);
        g.renderOutline(nameBoxX, top + 44, nameBoxW, 18, 0xFF334155);
        Component mName = Component.translatable(
                "block." + def.machineId().getNamespace() + "." + def.machineId().getPath());
        String originTag = switch (def.origin()) {
            case MIB -> "[MIB] ";
            case MI_NATIVE -> "[MI] ";
            case ADDON -> "[Addon] ";
        };
        g.drawCenteredString(font, trim(originTag + mName.getString(), nameBoxW - 8),
                nameBoxX + nameBoxW / 2, top + 49, 0xFFF8FAFC);

        // Anchor & Capability Telemetry Card
        int cardY = top + 109;
        g.fill(left + 8, cardY, left + PANEL_W - 8, cardY + 18, 0xFF0C121B);
        g.renderOutline(left + 8, cardY, PANEL_W - 16, 18, def.supportsAutoBuild() ? 0xFF2B5B44 : 0xFF78511A);
        String ctrlPos = switch (ap.controllerVerticalPosition()) {
            case BOTTOM -> "Bottom";
            case TOP -> "Top";
            case MIDDLE -> "Mid";
        };
        String telemetry = ap.width() + "x" + ap.height() + "x" + ap.depth()
                + " | Y[" + ap.minY() + ".." + ap.maxY() + "] Ctrl:" + ctrlPos + " (+" + ap.yOffset() + ")"
                + " | " + (v.nonAirBlockCount() + 1) + " blk"
                + (def.supportsAutoBuild() ? " [OK]" : " [Preview]");
        g.drawCenteredString(font, trim(telemetry, PANEL_W - 24), left + PANEL_W / 2, cardY + 5,
                def.supportsAutoBuild() ? 0xFF7DD3FC : 0xFFF59E0B);
    }

    private void renderMaterialsTabContent(GuiGraphics g, int left, int top) {
        // Left: Live BOM Box
        int bx = left + 8;
        int by = top + 46;
        int bw = 202;
        int bh = 168;
        g.fill(bx, by, bx + bw, by + bh, 0xFF0C121B);
        g.renderOutline(bx, by, bw, bh, 0xFF334155);
        g.drawString(font, Component.translatable("gui." + MIB.ID + ".terminal.bom_header", cachedBom.size()),
                bx + 6, by + 5, 0xFFFDE047, false);

        int rowTop = by + 18;
        int rowH = 19;
        for (int i = 0; i < BOM_VISIBLE_ROWS; i++) {
            int idx = bomScrollOffset + i;
            if (idx >= cachedBom.size()) break;
            var e = cachedBom.get(idx);
            int ry = rowTop + i * rowH;
            ItemStack st = new ItemStack(e.getKey());
            g.renderFakeItem(st, bx + 4, ry + 1);
            String line = e.getValue() + "x " + st.getHoverName().getString();
            g.drawString(font, trim(line, bw - 28), bx + 24, ry + 5, 0xFFE2E8F0, false);
        }
        if (cachedBom.size() > BOM_VISIBLE_ROWS) {
            String scrollTxt = (bomScrollOffset + 1) + "-" + Math.min(cachedBom.size(), bomScrollOffset + BOM_VISIBLE_ROWS)
                    + " / " + cachedBom.size();
            g.drawCenteredString(font, scrollTxt, bx + bw / 2, by + bh - 12, 0xFF94A3B8);
        }

        // Right Bottom: Live AE2 Status Card
        int rx = left + 216;
        int ay = top + 136;
        int rw = 132;
        g.fill(rx, ay, rx + rw, ay + 54, 0xFF0C121B);
        g.renderOutline(rx, ay, rw, 54, ae2Status.color());
        g.drawString(font, Component.translatable("gui." + MIB.ID + ".terminal.ae2_card_title"),
                rx + 5, ay + 5, 0xFFCBD5E1, false);
        g.drawString(font, ae2Status.displayName(), rx + 5, ay + 17, ae2Status.color(), false);
        if (!ae2PosSummary.isEmpty()) {
            g.drawString(font, trim(ae2PosSummary, rw - 10), rx + 5, ay + 29, 0xFF94A3B8, false);
        }
        g.drawString(font, trim(Component.translatable("gui." + MIB.ID + ".terminal.ae2_tip." + ae2Status.id()).getString(), rw - 10),
                rx + 5, ay + 41, 0xFF64748B, false);
    }

    private void renderTaskAndBlueprintContent(GuiGraphics g, int left, int top) {
        // Active Task Card
        int ty = top + 46;
        g.fill(left + 8, ty, left + PANEL_W - 8, ty + 54, 0xFF0C121B);
        g.renderOutline(left + 8, ty, PANEL_W - 16, 54, hasActiveTask ? 0xFF38BDF8 : 0xFF334155);

        int total = completedOps + remainingOps;
        String stateStr = hasActiveTask
                ? (taskPaused ? "PAUSED" : "RUNNING") + " (" + completedOps + " / " + total + ")"
                : "IDLE";
        g.drawString(font, Component.translatable("gui." + MIB.ID + ".terminal.task_title").append(": " + stateStr),
                left + 14, ty + 6, hasActiveTask ? 0xFF7DD3FC : 0xFF94A3B8, false);
        if (hasActiveTask && !activeTaskMachineId.isEmpty()) {
            g.drawString(font, trim(activeTaskMachineId + (pauseReason.isEmpty() ? "" : " [" + pauseReason + "]"), PANEL_W - 28),
                    left + 14, ty + 18, 0xFFE2E8F0, false);
        }
        // Progress Bar
        int barX = left + 14;
        int barY = ty + 34;
        int barW = PANEL_W - 28;
        g.fill(barX, barY, barX + barW, barY + 10, 0xFF1E293B);
        if (hasActiveTask && total > 0) {
            int fillW = Math.max(2, (int) ((long) barW * completedOps / total));
            g.fill(barX, barY, barX + Math.min(barW, fillW), barY + 10, taskPaused ? 0xFFF59E0B : 0xFF22C55E);
        }
        g.renderOutline(barX, barY, barW, 10, 0xFF475569);

        // Blueprint Card
        int by = top + 134;
        g.fill(left + 8, by, left + PANEL_W - 8, by + 48, 0xFF0C121B);
        g.renderOutline(left + 8, by, PANEL_W - 16, 48, hasOffhandBlueprint ? 0xFF4ADE80 : 0xFF334155);
        g.drawString(font, Component.translatable("gui." + MIB.ID + ".terminal.bp_card_title"),
                left + 14, by + 6, 0xFFFDE047, false);
        if (hasOffhandBlueprint) {
            g.drawString(font, trim(offhandBlueprintSummary, PANEL_W - 28), left + 14, by + 20, 0xFF86EFAC, false);
            g.drawString(font, Component.translatable("gui." + MIB.ID + ".terminal.bp_ready_hint"),
                    left + 14, by + 33, 0xFF94A3B8, false);
        } else {
            g.drawWordWrap(font, Component.translatable("gui." + MIB.ID + ".terminal.bp_empty_hint"),
                    left + 14, by + 20, PANEL_W - 28, 0xFF94A3B8);
        }
    }

    private void renderMaintenanceContent(GuiGraphics g, int left, int top) {
        g.drawString(font, Component.translatable("gui." + MIB.ID + ".terminal.maint_holo_title"),
                left + 10, top + 48, 0xFF7DD3FC, false);

        // Legacy Compatibility Maintenance Box
        int my = top + 100;
        g.fill(left + 8, my, left + PANEL_W - 8, my + 52, 0xFF1A1412);
        g.renderOutline(left + 8, my, PANEL_W - 16, 52, 0xFFB45309);
        g.drawString(font, Component.translatable("gui." + MIB.ID + ".terminal.legacy_box_title"),
                left + 14, my + 6, 0xFFFBBF24, false);
        g.drawWordWrap(font, Component.translatable("gui." + MIB.ID + ".terminal.legacy_box_desc"),
                left + 14, my + 19, PANEL_W - 28, 0xFFD6D3D1);
    }

    private static Component formatVariantLabel(StructureVariant v, List<StructureVariant> pubVars) {
        Component translated = Component.translatable(v.displayNameKey());
        String s = translated.getString();
        if (s.equals(v.displayNameKey())) {
            // Friendly human-readable fallback if variant has no dedicated lang key (e.g. MI dynamic variants)
            int idx = Math.max(0, pubVars.indexOf(v)) + 1;
            return Component.literal("#" + idx + " (" + v.width() + "x" + v.height() + "x" + v.depth() + ")");
        }
        return translated;
    }

    private static String formatModuleLevel(StructureVariant v, TerminalConfigData cfg) {
        if (v.specialModuleSpec() == null) return "-";
        if (cfg.specialModuleLevel() <= 0) return "Auto";
        return switch (v.specialModuleSpec().type()) {
            case HEATING_COIL -> switch (cfg.specialModuleLevel()) {
                case 1 -> "1800K";
                case 2 -> "2700K";
                case 3 -> "3600K";
                case 4 -> "5400K";
                default -> "9000K";
            };
            case COOLING_MODULE -> cfg.specialModuleLevel() >= 2 ? "Cryo L2" : "Cryo L1";
            case CLEANROOM_FILTER -> "Clean L1";
            case DIMENSIONAL_ANCHOR -> "Anchor L1";
        };
    }

    private String trim(String s, int maxW) {
        if (font.width(s) <= maxW) return s;
        return font.plainSubstrByWidth(s, Math.max(8, maxW - 8)) + "..";
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
