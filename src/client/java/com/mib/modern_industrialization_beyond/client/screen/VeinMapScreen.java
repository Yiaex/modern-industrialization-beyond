package com.mib.modern_industrialization_beyond.client.screen;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.network.C2SRequestVeinMapPacket;
import com.mib.modern_industrialization_beyond.network.C2SSaveVeinSurveyPacket;
import com.mib.modern_industrialization_beyond.prospecting.VeinMapSnapshot;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Pixel-sharp GregTech-style interactive 12x12 Geological Vein Map Prospector GUI (v0.2.3+):
 * - Overrides {@link #renderBackground} to prevent Minecraft 1.21.1's Gaussian blur shader from blurring
 *   foreground map cells, icons, labels, and legend entries.
 * - Responsive integer-aligned layout that stays sharp and unclipped across GUI Scale 2, 3, and 4.
 * - Distinct per-mineral color + crisp geometric pattern + real 1:2 integer-scaled ore block icon
 *   + density shading + rare enrichment glow + hatched UNKNOWN cells for unloaded chunks.
 * - Dynamic vertical Y-layer slicing (Projection / Current Y / Dimension-aware Y Bands),
 *   Zoom In (2x2m) / Zoom Out (3x3 regions = 144x144m), Ore-Tier Filter, Refresh Scan,
 *   and Save to Geological Survey Report.
 */
public final class VeinMapScreen extends Screen {
    private static final int FILTER_ALL = 0;
    private static final int FILTER_PRIMARY = 1;
    private static final int FILTER_SECONDARY = 2;
    private static final int FILTER_RARE = 3;

    private VeinMapSnapshot snapshot;
    private int filterMode = FILTER_ALL;

    // Integer-snapped responsive geometry computed in init()
    private int panelW = 392;
    private int panelH = 246;
    private int cellPx = 14;
    private int mapPx = VeinMapSnapshot.GRID_SIZE * 14;
    private int leftPos;
    private int topPos;
    private int mapX;
    private int mapY;
    private int row1Y;
    private int row2Y;

    private Button projBtn;
    private Button curYBtn;
    private Button bandPrevBtn;
    private Button bandNextBtn;
    private Button zoomOutBtn;
    private Button zoomInBtn;
    private Button filterBtn;
    private Button refreshBtn;
    private Button saveBtn;

    public VeinMapScreen(VeinMapSnapshot initialSnapshot) {
        super(Component.translatable("gui." + MIB.ID + ".vein_map.title"));
        this.snapshot = initialSnapshot;
    }

    public void updateSnapshot(VeinMapSnapshot updated) {
        this.snapshot = updated;
        if (projBtn != null) {
            updateButtons();
        }
    }

    private static net.minecraft.network.chat.MutableComponent tr(String suffix, Object... args) {
        return Component.translatable("gui." + MIB.ID + ".vein_map." + suffix, args);
    }

    @Override
    protected void init() {
        super.init();
        boolean compact = width < 400 || height < 252;
        this.cellPx = compact ? 12 : 14;
        this.mapPx = VeinMapSnapshot.GRID_SIZE * this.cellPx;
        this.panelW = compact ? Math.min(368, Math.max(320, width - 8)) : 392;
        this.panelH = compact ? Math.min(222, Math.max(214, height - 8)) : 246;
        this.leftPos = Math.max(2, (width - panelW) / 2);
        this.topPos = Math.max(2, (height - panelH) / 2);
        this.mapX = leftPos + 15;
        this.mapY = topPos + 31;

        int btnH = 16;
        this.row2Y = topPos + panelH - 21;
        this.row1Y = row2Y - 19;
        int bx = leftPos + 8;

        // Row 1: Y-layer controls (Projection / Current Y / Band < >) + Filter
        projBtn = addRenderableWidget(Button.builder(tr("btn.projection"), btn ->
                        requestScan(snapshot.zoomLevel(), VeinMapSnapshot.Y_MODE_PROJECTION, snapshot.selectedBandIndex()))
                .bounds(bx, row1Y, 54, btnH).build());
        curYBtn = addRenderableWidget(Button.builder(tr("btn.current_y"), btn ->
                        requestScan(snapshot.zoomLevel(), VeinMapSnapshot.Y_MODE_CURRENT, snapshot.selectedBandIndex()))
                .bounds(bx + 56, row1Y, 52, btnH).build());
        bandPrevBtn = addRenderableWidget(Button.builder(Component.literal("Y<"), btn -> {
                    int n = Math.max(1, snapshot.yBands().size());
                    int next = (snapshot.selectedBandIndex() - 1 + n) % n;
                    requestScan(snapshot.zoomLevel(), VeinMapSnapshot.Y_MODE_BAND, next);
                })
                .bounds(bx + 110, row1Y, 24, btnH).build());
        bandNextBtn = addRenderableWidget(Button.builder(Component.literal("Y>"), btn -> {
                    int n = Math.max(1, snapshot.yBands().size());
                    int next = (snapshot.selectedBandIndex() + 1) % n;
                    requestScan(snapshot.zoomLevel(), VeinMapSnapshot.Y_MODE_BAND, next);
                })
                .bounds(bx + 136, row1Y, 24, btnH).build());

        filterBtn = addRenderableWidget(Button.builder(filterLabel(), btn -> {
                    filterMode = (filterMode + 1) % 4;
                    btn.setMessage(filterLabel());
                })
                .bounds(bx + 164, row1Y, 72, btnH).build());

        // Row 2: Zoom Out / Zoom In / Refresh / Save Report / Close
        zoomOutBtn = addRenderableWidget(Button.builder(Component.literal("Zoom -"), btn ->
                        requestScan(snapshot.zoomLevel() - 1, snapshot.yMode(), snapshot.selectedBandIndex()))
                .bounds(bx, row2Y, 54, btnH).build());
        zoomInBtn = addRenderableWidget(Button.builder(Component.literal("Zoom +"), btn ->
                        requestScan(snapshot.zoomLevel() + 1, snapshot.yMode(), snapshot.selectedBandIndex()))
                .bounds(bx + 56, row2Y, 54, btnH).build());
        refreshBtn = addRenderableWidget(Button.builder(tr("btn.refresh"), btn ->
                        requestScan(snapshot.zoomLevel(), snapshot.yMode(), snapshot.selectedBandIndex()))
                .bounds(bx + 114, row2Y, 62, btnH).build());
        int saveW = Math.min(108, Math.max(76, panelW - 252));
        saveBtn = addRenderableWidget(Button.builder(tr("btn.save_report"), btn ->
                        PacketDistributor.sendToServer(new C2SSaveVeinSurveyPacket(snapshot.toolTierLevel() >= 4)))
                .bounds(bx + 180, row2Y, saveW, btnH).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), btn -> onClose())
                .bounds(leftPos + panelW - 60, row2Y, 52, btnH).build());

        updateButtons();
    }

    private void requestScan(int zoom, int yMode, int bandIdx) {
        PacketDistributor.sendToServer(new C2SRequestVeinMapPacket(zoom, yMode, bandIdx));
    }

    private void updateButtons() {
        boolean tierAllowsY = snapshot.toolTierLevel() >= 2;
        projBtn.active = snapshot.yMode() != VeinMapSnapshot.Y_MODE_PROJECTION;
        curYBtn.active = tierAllowsY && snapshot.yMode() != VeinMapSnapshot.Y_MODE_CURRENT;
        bandPrevBtn.active = tierAllowsY && !snapshot.yBands().isEmpty();
        bandNextBtn.active = tierAllowsY && !snapshot.yBands().isEmpty();

        int minZoom = snapshot.toolTierLevel() >= 3 ? -1 : 0;
        int maxZoom = snapshot.toolTierLevel() >= 2 ? 1 : 0;
        zoomOutBtn.active = snapshot.zoomLevel() > minZoom;
        zoomInBtn.active = snapshot.zoomLevel() < maxZoom;

        saveBtn.active = snapshot.toolTierLevel() >= 3 && snapshot.hasSurveyReport();
        filterBtn.setMessage(filterLabel());

        if (!tierAllowsY) {
            Tooltip needT2 = Tooltip.create(tr("tip.need_t2"));
            curYBtn.setTooltip(needT2);
            bandPrevBtn.setTooltip(needT2);
            bandNextBtn.setTooltip(needT2);
            zoomInBtn.setTooltip(needT2);
        } else {
            curYBtn.setTooltip(null);
            bandPrevBtn.setTooltip(null);
            bandNextBtn.setTooltip(null);
            zoomInBtn.setTooltip(null);
        }
        if (snapshot.toolTierLevel() < 3) {
            Tooltip needT3 = Tooltip.create(tr("tip.need_t3"));
            zoomOutBtn.setTooltip(needT3);
            saveBtn.setTooltip(needT3);
        } else {
            zoomOutBtn.setTooltip(null);
            saveBtn.setTooltip(snapshot.hasSurveyReport() ? null : Tooltip.create(tr("tip.need_report")));
        }
    }

    private Component filterLabel() {
        return switch (filterMode) {
            case FILTER_PRIMARY -> tr("filter.primary");
            case FILTER_SECONDARY -> tr("filter.secondary");
            case FILTER_RARE -> tr("filter.rare");
            default -> tr("filter.all");
        };
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= mapX && mouseX <= mapX + mapPx && mouseY >= mapY && mouseY <= mapY + mapPx) {
            int minZoom = snapshot.toolTierLevel() >= 3 ? -1 : 0;
            int maxZoom = snapshot.toolTierLevel() >= 2 ? 1 : 0;
            int nextZoom = scrollY > 0 ? snapshot.zoomLevel() + 1 : snapshot.zoomLevel() - 1;
            nextZoom = Math.max(minZoom, Math.min(maxZoom, nextZoom));
            if (nextZoom != snapshot.zoomLevel()) {
                requestScan(nextZoom, snapshot.yMode(), snapshot.selectedBandIndex());
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Crisp dark industrial scrim WITHOUT MC 1.21.1's Gaussian blur shader over foreground UI!
        g.fill(0, 0, width, height, 0xC805090F);
        renderConsoleAndMap(g, mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Calls our crisp renderBackground() ONCE, then draws crisp interactive widgets on top
        super.render(g, mouseX, mouseY, partialTick);
        // Render crisp high-contrast hover tooltip on top of widgets
        renderMapHoverTooltip(g, mouseX, mouseY);
    }

    private void renderConsoleAndMap(GuiGraphics g, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        // Solid opaque dark slate industrial chassis (100% crisp edges, zero blur bleed-through)
        g.fill(x, y, x + panelW, y + panelH, 0xFF0E141C);
        g.renderOutline(x, y, panelW, panelH, 0xFF4B647F);
        g.fill(x + 1, y + 1, x + panelW - 1, y + 21, 0xFF17212E);
        g.fill(x + 1, y + 21, x + panelW - 1, y + 22, 0xFF38BDF8);

        // Header: Title + Tier + Dimension + Region + Compass N
        g.drawString(font, tr("header", snapshot.toolTierLevel()), x + 8, y + 7, 0xFFF8FAFC, false);
        String dimShort = snapshot.dimensionId().contains(":")
                ? snapshot.dimensionId().substring(snapshot.dimensionId().indexOf(':') + 1)
                : snapshot.dimensionId();
        String coords = dimShort + " | R(" + snapshot.regionX() + "," + snapshot.regionZ() + ") | Y=" + snapshot.playerY();
        g.drawString(font, trim(coords, panelW - 184), x + 148, y + 7, 0xFFCBD5E1, false);
        g.drawString(font, "N ↑", x + panelW - 26, y + 7, 0xFFFDE047, false);

        // Map viewport
        renderVeinMapGrid(g, mouseX, mouseY);

        // Right-hand analytics & legend panel
        int sideX = mapX + mapPx + 10;
        int sideW = (x + panelW - 8) - sideX;
        int sideH = row1Y - (y + 26) - 4;
        renderSidebar(g, sideX, y + 26, sideW, sideH);

        // Active Y-slice status readout right of filter button
        String activeYText = snapshot.yMode() == VeinMapSnapshot.Y_MODE_PROJECTION
                ? tr("y_proj", snapshot.activeMinY(), snapshot.activeMaxY()).getString()
                : ("Y: " + snapshot.activeMinY() + ".." + snapshot.activeMaxY());
        g.drawString(font, trim(activeYText, Math.max(40, (x + panelW - 8) - (x + 248))),
                x + 248, row1Y + 4, 0xFF38BDF8, false);
    }

    private void renderVeinMapGrid(GuiGraphics g, int mouseX, int mouseY) {
        // Crisp compass edge labels around map
        g.drawCenteredString(font, "N", mapX + mapPx / 2, mapY - 9, 0xFFFDE047);
        g.drawString(font, "W", mapX - 9, mapY + mapPx / 2 - 4, 0xFFCBD5E1, false);
        g.drawString(font, "E", mapX + mapPx + 3, mapY + mapPx / 2 - 4, 0xFFCBD5E1, false);

        g.fill(mapX - 1, mapY - 1, mapX + mapPx + 1, mapY + mapPx + 1, 0xFF070B10);
        g.renderOutline(mapX - 1, mapY - 1, mapPx + 2, mapPx + 2, 0xFF64748B);

        List<VeinMapSnapshot.MapCell> cells = snapshot.cells();
        List<VeinMapSnapshot.MineralLegendEntry> legend = snapshot.legend();

        for (int gz = 0; gz < VeinMapSnapshot.GRID_SIZE; gz++) {
            for (int gx = 0; gx < VeinMapSnapshot.GRID_SIZE; gx++) {
                int idx = gz * VeinMapSnapshot.GRID_SIZE + gx;
                if (idx >= cells.size()) continue;
                VeinMapSnapshot.MapCell cell = cells.get(idx);
                int cx = mapX + gx * cellPx;
                int cy = mapY + gz * cellPx;

                if (cell.state() == VeinMapSnapshot.CELL_UNKNOWN) {
                    // Crisp diagonal hatched unknown/unloaded chunk cell
                    g.fill(cx, cy, cx + cellPx, cy + cellPx, 0xFF151B24);
                    for (int k = 1; k < cellPx - 1; k += 4) {
                        g.fill(cx + k, cy + k, cx + Math.min(cellPx - 1, k + 2), cy + Math.min(cellPx - 1, k + 2), 0xFF334155);
                    }
                } else if (cell.state() == VeinMapSnapshot.CELL_EMPTY) {
                    g.fill(cx, cy, cx + cellPx, cy + cellPx, ((gx + gz) & 1) == 0 ? 0xFF111720 : 0xFF151C26);
                } else {
                    int lIdx = cell.dominantLegendIdx();
                    VeinMapSnapshot.MineralLegendEntry leg = (lIdx >= 0 && lIdx < legend.size()) ? legend.get(lIdx) : null;
                    int baseColor = leg != null ? leg.argbColor() : 0xFF94A3B8;
                    int pattern = leg != null ? leg.patternSymbol() : 0;

                    boolean filteredOut = !matchesFilter(cell);
                    int fillColor = filteredOut
                            ? blendWithDark(baseColor, 0.22f)
                            : blendWithDark(baseColor, 0.42f + (cell.densityPct() * 0.58f) / 100.0f);

                    // Solid opaque fill (crisp pixel boundaries, zero muddy alpha compounding)
                    g.fill(cx, cy, cx + cellPx, cy + cellPx, 0xFF0D1219);
                    g.fill(cx + 1, cy + 1, cx + cellPx - 1, cy + cellPx - 1, fillColor);

                    if (!filteredOut) {
                        drawPatternOverlay(g, cx, cy, cellPx, pattern, brighten(baseColor));
                    }
                    // Highlight enrichment hot-spots with sharp gold frame + magenta corner pip
                    if (cell.enriched() && !filteredOut) {
                        g.renderOutline(cx + 1, cy + 1, cellPx - 2, cellPx - 2, 0xFFFACC15);
                        g.fill(cx + cellPx - 4, cy + 1, cx + cellPx - 1, cy + 4, 0xFFE879F9);
                    }
                }
            }
        }

        // Crisp cell grid + unmistakable 3x3 chunk / region boundaries every 4 cells
        for (int i = 1; i < VeinMapSnapshot.GRID_SIZE; i++) {
            boolean major = (i % 4 == 0);
            int lineColor = major ? 0xFF60A5FA : 0xFF232E3E;
            int px = mapX + i * cellPx;
            int py = mapY + i * cellPx;
            g.fill(px, mapY, px + 1, mapY + mapPx, lineColor);
            g.fill(mapX, py, mapX + mapPx, py + 1, lineColor);
        }

        // Highlight player's current chunk (when zoom == 0, each 4x4 cell block = 16x16 chunk!)
        int totalBlocks = VeinMapSnapshot.GRID_SIZE * snapshot.cellSizeBlocks();
        int relPx = snapshot.playerX() - snapshot.originBlockX();
        int relPz = snapshot.playerZ() - snapshot.originBlockZ();
        if (relPx >= 0 && relPx < totalBlocks && relPz >= 0 && relPz < totalBlocks) {
            if (snapshot.zoomLevel() == 0) {
                int chunkCol = Math.min(2, relPx / 16);
                int chunkRow = Math.min(2, relPz / 16);
                int hx = mapX + chunkCol * 4 * cellPx;
                int hy = mapY + chunkRow * 4 * cellPx;
                g.renderOutline(hx, hy, 4 * cellPx, 4 * cellPx, 0xFF22D3EE);
            }
            // Crisp pixel-snapped player crosshair dot
            int dotX = mapX + (relPx * mapPx) / totalBlocks;
            int dotY = mapY + (relPz * mapPx) / totalBlocks;
            g.fill(dotX - 3, dotY, dotX + 4, dotY + 1, 0xFFFFFFFF);
            g.fill(dotX, dotY - 3, dotX + 1, dotY + 4, 0xFFFFFFFF);
            g.fill(dotX - 1, dotY - 1, dotX + 2, dotY + 2, 0xFF00FFFF);
        }

        // Crisp white hover cell selection outline
        int hgx = (mouseX - mapX) / cellPx;
        int hgz = (mouseY - mapY) / cellPx;
        if (mouseX >= mapX && mouseX < mapX + mapPx && mouseY >= mapY && mouseY < mapY + mapPx
                && hgx >= 0 && hgx < VeinMapSnapshot.GRID_SIZE && hgz >= 0 && hgz < VeinMapSnapshot.GRID_SIZE) {
            g.renderOutline(mapX + hgx * cellPx, mapY + hgz * cellPx, cellPx, cellPx, 0xFFFFFFFF);
        }
    }

    private void renderSidebar(GuiGraphics g, int sx, int sy, int sw, int sh) {
        g.fill(sx, sy, sx + sw, sy + sh, 0xFF141C26);
        g.renderOutline(sx, sy, sw, sh, 0xFF3B4D63);

        int y = sy + 5;
        int x = sx + 6;

        // Vein title
        Component veinTitle = snapshot.veinNameKey().isEmpty()
                ? (snapshot.toolTierLevel() == 1 ? tr("basic_coarse") : tr("no_vein"))
                : Component.translatable(snapshot.veinNameKey());
        g.drawString(font, trim(veinTitle.getString(), sw - 12), x, y, 0xFFFDE047, false);
        y += 11;

        // Stage / Richness / Scale
        String scaleStr = snapshot.cellSizeBlocks() + "x" + snapshot.cellSizeBlocks() + "m/cell";
        if (snapshot.toolTierLevel() >= 3 && !snapshot.veinStageCode().isEmpty()) {
            g.drawString(font, trim("[" + snapshot.veinStageCode() + "] " + snapshot.veinRichnessPct() + "% | " + scaleStr, sw - 12),
                    x, y, 0xFF38BDF8, false);
        } else if (snapshot.toolTierLevel() >= 2 && !snapshot.veinStageCode().isEmpty()) {
            g.drawString(font, trim("[" + snapshot.veinStageCode() + "] | " + scaleStr, sw - 12),
                    x, y, 0xFF38BDF8, false);
        } else {
            g.drawString(font, scaleStr, x, y, 0xFFCBD5E1, false);
        }
        y += 12;

        // Vertical Y Distribution Bar (shows world Y vs Vein Y vs Active Slice vs Player Y!)
        g.drawString(font, tr("y_profile", snapshot.veinMinY(), snapshot.veinMaxY()), x, y, 0xFFCBD5E1, false);
        y += 10;
        int barW = sw - 12;
        g.fill(x, y, x + barW, y + 8, 0xFF0A0F16);
        g.renderOutline(x, y, barW, 8, 0xFF475569);
        int span = Math.max(1, snapshot.worldMaxY() - snapshot.worldMinY());
        if (snapshot.veinMaxY() > snapshot.veinMinY()) {
            int vx0 = x + ((snapshot.veinMinY() - snapshot.worldMinY()) * barW) / span;
            int vx1 = x + ((snapshot.veinMaxY() - snapshot.worldMinY()) * barW) / span;
            g.fill(Math.max(x + 1, vx0), y + 1, Math.min(x + barW - 1, Math.max(vx0 + 2, vx1)), y + 7, 0xFF22C55E);
        }
        int ax0 = x + ((snapshot.activeMinY() - snapshot.worldMinY()) * barW) / span;
        int ax1 = x + ((snapshot.activeMaxY() - snapshot.worldMinY()) * barW) / span;
        g.renderOutline(Math.max(x, ax0), y, Math.max(3, Math.min(x + barW, ax1) - Math.max(x, ax0)), 8, 0xFF38BDF8);
        int pyMark = x + Math.max(1, Math.min(barW - 2, ((snapshot.playerY() - snapshot.worldMinY()) * barW) / span));
        g.fill(pyMark, y - 1, pyMark + 1, y + 9, 0xFFFDE047);
        y += 13;

        // Mineral Legend (color + pattern swatch + crisp 8x8 real ore icon + tier tag)
        g.drawString(font, tr("legend_title"), x, y, 0xFFF1F5F9, false);
        y += 10;
        int fluidBoxY = sy + sh - 32;
        int maxLegendRows = Math.max(2, (fluidBoxY - y - 3) / 11);
        List<VeinMapSnapshot.MineralLegendEntry> legend = snapshot.legend();
        if (legend.isEmpty()) {
            g.drawString(font, tr("legend_empty"), x, y, 0xFF94A3B8, false);
        } else {
            for (int i = 0; i < Math.min(maxLegendRows, legend.size()); i++) {
                VeinMapSnapshot.MineralLegendEntry m = legend.get(i);
                // Crisp 9x9 color + geometric pattern badge
                g.fill(x, y, x + 9, y + 9, m.argbColor() | 0xFF000000);
                g.renderOutline(x, y, 9, 9, 0xFF0F172A);
                drawPatternOverlay(g, x, y, 9, m.patternSymbol(), brighten(m.argbColor()));

                // Exact 0.5x (8x8) integer-divisor mini ore block icon beside the swatch
                int textX = x + 12;
                Item oreItem = resolveOreItem(m.blockId());
                if (oreItem != Items.AIR) {
                    PoseStack pose = g.pose();
                    pose.pushPose();
                    pose.translate(x + 11, y + 0.5f, 0.0f);
                    pose.scale(0.5f, 0.5f, 1.0f);
                    g.renderFakeItem(new ItemStack(oreItem), 0, 0);
                    pose.popPose();
                    textX = x + 21;
                }

                String tierTag = shortTierTag(m.oreTierOrdinal());
                g.drawString(font, trim(tierTag + " " + m.displayName(), (sx + sw - 5) - textX),
                        textX, y + 1, 0xFFF8FAFC, false);
                y += 11;
            }
        }

        // Underground Fluid Reservoir box at bottom of sidebar
        g.fill(x - 2, fluidBoxY, sx + sw - 4, sy + sh - 4, 0xFF0F1622);
        g.renderOutline(x - 2, fluidBoxY, sw - 8, 28, 0xFF334155);
        if (snapshot.toolTierLevel() < 2) {
            g.drawString(font, trim(tr("fluid_locked").getString(), sw - 14), x + 2, fluidBoxY + 9, 0xFF94A3B8, false);
        } else if (!snapshot.fluidDetected()) {
            g.drawString(font, trim(tr("fluid_none").getString(), sw - 14), x + 2, fluidBoxY + 9, 0xFF94A3B8, false);
        } else if (snapshot.toolTierLevel() == 2) {
            g.drawString(font, trim(tr("fluid_present_t2").getString(), sw - 14), x + 2, fluidBoxY + 9, 0xFF60A5FA, false);
        } else {
            Component fName = Component.translatable(snapshot.fluidNameKey());
            g.drawString(font, trim(fName.getString(), sw - 14), x + 2, fluidBoxY + 4, 0xFF60A5FA, false);
            g.drawString(font, trim(tr("fluid_stats", snapshot.fluidRemainingPct(), snapshot.fluidYieldMb()).getString(), sw - 14),
                    x + 2, fluidBoxY + 15, 0xFFBAE6FD, false);
        }
    }

    private static Item resolveOreItem(String blockId) {
        if (blockId == null || blockId.isEmpty()) return Items.AIR;
        ResourceLocation rl = ResourceLocation.tryParse(blockId);
        if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) return Items.AIR;
        return BuiltInRegistries.ITEM.get(rl);
    }

    private void renderMapHoverTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (mouseX < mapX || mouseX >= mapX + mapPx || mouseY < mapY || mouseY >= mapY + mapPx) {
            return;
        }
        int gx = (mouseX - mapX) / cellPx;
        int gz = (mouseY - mapY) / cellPx;
        int idx = gz * VeinMapSnapshot.GRID_SIZE + gx;
        if (idx < 0 || idx >= snapshot.cells().size()) return;

        VeinMapSnapshot.MapCell cell = snapshot.cells().get(idx);
        int bx0 = snapshot.originBlockX() + gx * snapshot.cellSizeBlocks();
        int bz0 = snapshot.originBlockZ() + gz * snapshot.cellSizeBlocks();
        int bx1 = bx0 + snapshot.cellSizeBlocks() - 1;
        int bz1 = bz0 + snapshot.cellSizeBlocks() - 1;

        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal("X: " + bx0 + ".." + bx1 + " | Z: " + bz0 + ".." + bz1)
                .withStyle(ChatFormatting.AQUA));

        if (cell.state() == VeinMapSnapshot.CELL_UNKNOWN) {
            lines.add(tr("tip.unknown").withStyle(ChatFormatting.GRAY));
        } else if (cell.state() == VeinMapSnapshot.CELL_EMPTY) {
            lines.add(tr("tip.empty").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            if (!cell.veinNameKey().isEmpty()) {
                lines.add(Component.translatable(cell.veinNameKey()).withStyle(ChatFormatting.GOLD));
            }
            if (cell.dominantLegendIdx() >= 0 && cell.dominantLegendIdx() < snapshot.legend().size()) {
                var dom = snapshot.legend().get(cell.dominantLegendIdx());
                lines.add(tr("tip.mineral", dom.displayName(), trTierName(cell.oreTierOrdinal()))
                        .withStyle(ChatFormatting.WHITE));
            }
            if (cell.secondaryLegendIdx() >= 0 && cell.secondaryLegendIdx() < snapshot.legend().size()) {
                var sec = snapshot.legend().get(cell.secondaryLegendIdx());
                lines.add(tr("tip.minor", sec.displayName()).withStyle(ChatFormatting.GRAY));
            }
            if (snapshot.toolTierLevel() >= 2) {
                lines.add(tr("tip.density_y", cell.densityPct(), cell.cellMinY(), cell.cellMaxY())
                        .withStyle(ChatFormatting.GREEN));
            }
            if (cell.enriched()) {
                lines.add(tr("tip.enriched").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        g.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    private boolean matchesFilter(VeinMapSnapshot.MapCell cell) {
        return switch (filterMode) {
            case FILTER_PRIMARY -> cell.oreTierOrdinal() == 0;
            case FILTER_SECONDARY -> cell.oreTierOrdinal() == 1 || cell.oreTierOrdinal() == 2;
            case FILTER_RARE -> cell.oreTierOrdinal() >= 3 || cell.enriched();
            default -> true;
        };
    }

    private static void drawPatternOverlay(GuiGraphics g, int x, int y, int size, int pattern, int col) {
        int mid = size / 2;
        switch (pattern) {
            case 1 -> { // Diagonal stripe
                for (int i = 2; i < size - 2; i += 3) {
                    g.fill(x + i, y + size - 1 - i, x + i + 2, y + size - i + 1, col);
                }
            }
            case 2 -> { // Cross-hatch
                g.fill(x + mid, y + 2, x + mid + 1, y + size - 2, col);
                g.fill(x + 2, y + mid, x + size - 2, y + mid + 1, col);
            }
            case 3 -> { // Diamond gem
                g.fill(x + mid, y + 2, x + mid + 1, y + size - 2, col);
                g.fill(x + mid - 2, y + mid, x + mid + 3, y + mid + 1, col);
                g.fill(x + mid - 1, y + mid - 1, x + mid + 2, y + mid + 2, col);
            }
            case 4 -> { // Star rare marker
                g.fill(x + mid - 1, y + mid - 1, x + mid + 2, y + mid + 2, 0xFFFFFFFF);
                g.fill(x + mid, y + 1, x + mid + 1, y + size - 1, col);
                g.fill(x + 1, y + mid, x + size - 1, y + mid + 1, col);
            }
            case 5 -> { // Dot cluster
                g.fill(x + 3, y + 3, x + 5, y + 5, col);
                g.fill(x + size - 5, y + size - 5, x + size - 3, y + size - 3, col);
            }
            default -> { // Solid core bevel highlight
                g.fill(x + 2, y + 2, x + 4, y + 4, col);
            }
        }
    }

    private static int blendWithDark(int argb, float factor) {
        float f = Math.max(0.15f, Math.min(1.0f, factor));
        int bgR = 0x12, bgG = 0x18, bgB = 0x20;
        int r = Math.round(bgR + (((argb >> 16) & 0xFF) - bgR) * f);
        int g = Math.round(bgG + (((argb >> 8) & 0xFF) - bgG) * f);
        int b = Math.round(bgB + ((argb & 0xFF) - bgB) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int brighten(int argb) {
        int r = Math.min(255, ((argb >> 16) & 0xFF) + 75);
        int g = Math.min(255, ((argb >> 8) & 0xFF) + 75);
        int b = Math.min(255, (argb & 0xFF) + 75);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static String shortTierTag(int ord) {
        return switch (ord) {
            case 0 -> "[P]";
            case 1 -> "[S]";
            case 2 -> "[B]";
            case 3 -> "[R]";
            default -> "[U]";
        };
    }

    private static Component trTierName(int ord) {
        return switch (ord) {
            case 0 -> tr("tier.primary");
            case 1 -> tr("tier.secondary");
            case 2 -> tr("tier.byproduct");
            case 3 -> tr("tier.rare");
            default -> tr("tier.ultra_rare");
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
