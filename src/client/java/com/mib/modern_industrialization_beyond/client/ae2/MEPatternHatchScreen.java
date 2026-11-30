package com.mib.modern_industrialization_beyond.client.ae2;

import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.integration.ae2.C2SPatternHatchActionPacket;
import com.mib.modern_industrialization_beyond.integration.ae2.MEPatternHatchMenu;
import com.mib.modern_industrialization_beyond.integration.ae2.PatternHatchSnapshot;
import com.mib.modern_industrialization_beyond.network.ThreadSlotSummary;
import com.mib.modern_industrialization_beyond.processing.BatchState;
import com.mib.modern_industrialization_beyond.processing.PauseReason;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Full interactive ME Industrial Pattern Hatch GUI:
 * - Left: real interactive 6x3 paginated pattern slots (18/36/54/72 capacity), status pips,
 *   per-slot Enable/Disable, Move Up/Down, slot inspector navigation, and player inventory.
 * - Right: 3 sub-tabs — Recipe Inspector, Independent Logical Threads, and AE2 Network / Stock Maintenance.
 */
public class MEPatternHatchScreen extends AbstractContainerScreen<MEPatternHatchMenu> {
    private static final int TAB_RECIPE = 0;
    private static final int TAB_THREADS = 1;
    private static final int TAB_NETWORK = 2;

    private static final int RIGHT_X = 176;
    private static final int RIGHT_W = 156;
    private static final int THREADS_PER_PAGE = 4;
    private static final int RULES_PER_PAGE = 3;

    private int activeTab = TAB_RECIPE;
    private int selectedSlot = 0;
    private int threadPage = 0;
    private int rulePage = 0;
    private long draftTargetStock = 64L;
    private int draftMaxBatch = 4;

    private Button prevPageBtn;
    private Button nextPageBtn;
    private Button refreshBtn;
    private Button toggleEnableBtn;
    private Button moveUpBtn;
    private Button moveDownBtn;
    private Button prevOccBtn;
    private Button nextOccBtn;

    private final Button[] rightTabBtns = new Button[3];

    // Thread paging
    private Button prevThreadBtn;
    private Button nextThreadBtn;

    // Stock maintain controls
    private Button stockDecBtn;
    private Button stockIncBtn;
    private Button stockIncLargeBtn;
    private Button stockAddBtn;
    private Button prevRuleBtn;
    private Button nextRuleBtn;
    private final Button[] ruleToggleBtns = new Button[RULES_PER_PAGE];
    private final Button[] ruleDeleteBtns = new Button[RULES_PER_PAGE];

    public MEPatternHatchScreen(MEPatternHatchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 340;
        this.imageHeight = 232;
    }

    private static Component tr(String suffix, Object... args) {
        return Component.translatable("gui." + MIB.ID + ".pattern_hatch." + suffix, args);
    }

    private static Component trGui(String suffix, Object... args) {
        return Component.translatable("gui." + MIB.ID + "." + suffix, args);
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos;

        // Top-right refresh button
        refreshBtn = addRenderableWidget(Button.builder(Component.literal("↻"), btn ->
                        sendAction(C2SPatternHatchActionPacket.Action.FORCE_REFRESH, 0, 0L, 0L, 0))
                .bounds(x + imageWidth - 22, y + 4, 16, 14)
                .build());

        // Pattern page buttons (only meaningful when capacity > 18)
        prevPageBtn = addRenderableWidget(Button.builder(Component.literal("<"), btn -> {
                    menu.setCurrentPage(menu.getCurrentPage() - 1);
                    selectedSlot = menu.getCurrentPage() * MEPatternHatchMenu.SLOTS_PER_PAGE;
                })
                .bounds(x + 98, y + 22, 16, 13)
                .build());
        nextPageBtn = addRenderableWidget(Button.builder(Component.literal(">"), btn -> {
                    menu.setCurrentPage(menu.getCurrentPage() + 1);
                    selectedSlot = menu.getCurrentPage() * MEPatternHatchMenu.SLOTS_PER_PAGE;
                })
                .bounds(x + 154, y + 22, 16, 13)
                .build());

        // Right-of-grid slot action buttons (x=120..170)
        toggleEnableBtn = addRenderableWidget(Button.builder(tr("btn.toggle"), btn ->
                        sendAction(C2SPatternHatchActionPacket.Action.TOGGLE_ENABLE, selectedSlot, 0L, 0L, 0))
                .bounds(x + 120, y + 38, 50, 16)
                .build());
        moveUpBtn = addRenderableWidget(Button.builder(Component.literal("▲"), btn -> {
                    if (selectedSlot > 0) {
                        sendAction(C2SPatternHatchActionPacket.Action.MOVE_UP, selectedSlot, 0L, 0L, 0);
                        selectedSlot--;
                        menu.setCurrentPage(selectedSlot / MEPatternHatchMenu.SLOTS_PER_PAGE);
                    }
                })
                .bounds(x + 120, y + 56, 24, 16)
                .build());
        moveDownBtn = addRenderableWidget(Button.builder(Component.literal("▼"), btn -> {
                    if (selectedSlot + 1 < menu.getPatternSlotCount()) {
                        sendAction(C2SPatternHatchActionPacket.Action.MOVE_DOWN, selectedSlot, 0L, 0L, 0);
                        selectedSlot++;
                        menu.setCurrentPage(selectedSlot / MEPatternHatchMenu.SLOTS_PER_PAGE);
                    }
                })
                .bounds(x + 146, y + 56, 24, 16)
                .build());
        prevOccBtn = addRenderableWidget(Button.builder(Component.literal("◀"), btn -> selectAdjacentOccupied(-1))
                .bounds(x + 120, y + 74, 24, 16)
                .build());
        nextOccBtn = addRenderableWidget(Button.builder(Component.literal("▶"), btn -> selectAdjacentOccupied(1))
                .bounds(x + 146, y + 74, 24, 16)
                .build());

        // Right panel sub-tabs
        String[] tabKeys = {"tab.recipe", "tab.threads", "tab.network"};
        int tabW = 50;
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            rightTabBtns[i] = addRenderableWidget(Button.builder(tr(tabKeys[i]), btn -> selectRightTab(idx))
                    .bounds(x + RIGHT_X + i * (tabW + 3), y + 22, tabW, 14)
                    .build());
        }

        // Thread tab paging
        prevThreadBtn = addRenderableWidget(Button.builder(Component.literal("<"), btn -> {
                    if (threadPage > 0) threadPage--;
                })
                .bounds(x + RIGHT_X + 4, y + 206, 20, 14)
                .build());
        nextThreadBtn = addRenderableWidget(Button.builder(Component.literal(">"), btn -> {
                    int maxPage = Math.max(0, (menu.getClientSnapshot().threads().size() - 1) / THREADS_PER_PAGE);
                    if (threadPage < maxPage) threadPage++;
                })
                .bounds(x + RIGHT_X + RIGHT_W - 24, y + 206, 20, 14)
                .build());

        // Stock maintenance tab widgets
        prevRuleBtn = addRenderableWidget(Button.builder(Component.literal("<"), btn -> {
                    if (rulePage > 0) rulePage--;
                })
                .bounds(x + RIGHT_X + 4, y + 150, 18, 13)
                .build());
        nextRuleBtn = addRenderableWidget(Button.builder(Component.literal(">"), btn -> {
                    int maxPage = Math.max(0, (menu.getClientSnapshot().stockRules().size() - 1) / RULES_PER_PAGE);
                    if (rulePage < maxPage) rulePage++;
                })
                .bounds(x + RIGHT_X + RIGHT_W - 22, y + 150, 18, 13)
                .build());

        for (int i = 0; i < RULES_PER_PAGE; i++) {
            final int row = i;
            int ry = y + 84 + row * 21;
            ruleToggleBtns[i] = addRenderableWidget(Button.builder(Component.literal("ON"), btn -> {
                        int ruleIdx = rulePage * RULES_PER_PAGE + row;
                        sendAction(C2SPatternHatchActionPacket.Action.TOGGLE_STOCK_RULE, ruleIdx, 0L, 0L, 0);
                    })
                    .bounds(x + RIGHT_X + RIGHT_W - 44, ry, 24, 15)
                    .build());
            ruleDeleteBtns[i] = addRenderableWidget(Button.builder(Component.literal("X"), btn -> {
                        int ruleIdx = rulePage * RULES_PER_PAGE + row;
                        sendAction(C2SPatternHatchActionPacket.Action.REMOVE_STOCK_RULE, ruleIdx, 0L, 0L, 0);
                    })
                    .bounds(x + RIGHT_X + RIGHT_W - 18, ry, 14, 15)
                    .build());
        }

        stockDecBtn = addRenderableWidget(Button.builder(Component.literal("-64"), btn ->
                        draftTargetStock = Math.max(16L, draftTargetStock - 64L))
                .bounds(x + RIGHT_X + 4, y + 188, 28, 14)
                .build());
        stockIncBtn = addRenderableWidget(Button.builder(Component.literal("+64"), btn ->
                        draftTargetStock = Math.min(100_000_000L, draftTargetStock + 64L))
                .bounds(x + RIGHT_X + 34, y + 188, 28, 14)
                .build());
        stockIncLargeBtn = addRenderableWidget(Button.builder(Component.literal("+1k"), btn ->
                        draftTargetStock = Math.min(100_000_000L, draftTargetStock + 1024L))
                .bounds(x + RIGHT_X + 64, y + 188, 28, 14)
                .build());
        stockAddBtn = addRenderableWidget(Button.builder(tr("btn.save_rule"), btn ->
                        sendAction(
                                C2SPatternHatchActionPacket.Action.UPSERT_STOCK_RULE,
                                selectedSlot,
                                draftTargetStock,
                                Math.max(1L, draftTargetStock * 3L / 4L),
                                draftMaxBatch))
                .bounds(x + RIGHT_X + 94, y + 188, 58, 14)
                .build());

        updateWidgetVisibility();
    }

    private void selectRightTab(int tab) {
        this.activeTab = tab;
        updateWidgetVisibility();
    }

    private void selectAdjacentOccupied(int delta) {
        List<PatternHatchSnapshot.PatternSlotEntry> entries = menu.getClientSnapshot().slots();
        if (entries.isEmpty()) {
            return;
        }
        int curPos = -1;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).slotIndex() == selectedSlot) {
                curPos = i;
                break;
            }
        }
        int nextPos = curPos < 0 ? 0 : Math.floorMod(curPos + delta, entries.size());
        selectedSlot = entries.get(nextPos).slotIndex();
        menu.setCurrentPage(selectedSlot / MEPatternHatchMenu.SLOTS_PER_PAGE);
    }

    private void sendAction(C2SPatternHatchActionPacket.Action action, int slot, long pA, long pB, int pC) {
        PacketDistributor.sendToServer(new C2SPatternHatchActionPacket(menu.containerId, action, slot, pA, pB, pC));
    }

    private void updateWidgetVisibility() {
        PatternHatchSnapshot snap = menu.getClientSnapshot();
        boolean multiPage = menu.getTotalPages() > 1;
        prevPageBtn.visible = multiPage;
        nextPageBtn.visible = multiPage;
        prevPageBtn.active = menu.getCurrentPage() > 0;
        nextPageBtn.active = menu.getCurrentPage() + 1 < menu.getTotalPages();

        PatternHatchSnapshot.PatternSlotEntry selEntry = findSlotEntry(snap, selectedSlot);
        toggleEnableBtn.active = selEntry != null;
        if (selEntry != null) {
            toggleEnableBtn.setMessage(selEntry.enabled() ? tr("btn.disable") : tr("btn.enable"));
        } else {
            toggleEnableBtn.setMessage(tr("btn.toggle"));
        }
        moveUpBtn.active = selectedSlot > 0;
        moveDownBtn.active = selectedSlot + 1 < menu.getPatternSlotCount();

        for (int i = 0; i < 3; i++) {
            rightTabBtns[i].active = (i != activeTab);
        }

        boolean threadTab = (activeTab == TAB_THREADS);
        prevThreadBtn.visible = threadTab;
        nextThreadBtn.visible = threadTab;
        int maxThreadPage = Math.max(0, (snap.threads().size() - 1) / THREADS_PER_PAGE);
        prevThreadBtn.active = threadPage > 0;
        nextThreadBtn.active = threadPage < maxThreadPage;

        boolean netTab = (activeTab == TAB_NETWORK);
        prevRuleBtn.visible = netTab;
        nextRuleBtn.visible = netTab;
        stockDecBtn.visible = netTab;
        stockIncBtn.visible = netTab;
        stockIncLargeBtn.visible = netTab;
        stockAddBtn.visible = netTab;
        stockAddBtn.active = netTab && selEntry != null && selEntry.canMaintainStock();

        int ruleCount = snap.stockRules().size();
        int maxRulePage = Math.max(0, (ruleCount - 1) / RULES_PER_PAGE);
        if (rulePage > maxRulePage) rulePage = maxRulePage;
        prevRuleBtn.active = rulePage > 0;
        nextRuleBtn.active = rulePage < maxRulePage;

        for (int i = 0; i < RULES_PER_PAGE; i++) {
            int ruleIdx = rulePage * RULES_PER_PAGE + i;
            boolean show = netTab && ruleIdx < ruleCount;
            ruleToggleBtns[i].visible = show;
            ruleDeleteBtns[i].visible = show;
            if (show) {
                boolean en = snap.stockRules().get(ruleIdx).enabled();
                ruleToggleBtns[i].setMessage(Component.literal(en ? "ON" : "OFF"));
            }
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        PatternHatchSnapshot snap = menu.getClientSnapshot();
        if (findSlotEntry(snap, selectedSlot) == null && !snap.slots().isEmpty()) {
            // Keep selectedSlot if player deliberately selected an empty slot on this page,
            // only auto-select first occupied if selectedSlot is out of bounds.
            if (selectedSlot < 0 || selectedSlot >= menu.getPatternSlotCount()) {
                selectedSlot = snap.slots().getFirst().slotIndex();
            }
        }
        updateWidgetVisibility();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Update selectedSlot whenever clicking over a visible pattern slot
        int localX = (int) mouseX - leftPos;
        int localY = (int) mouseY - topPos;
        for (int i = 0; i < menu.getPatternSlotCount(); i++) {
            Slot slot = menu.getSlot(i);
            if (!slot.isActive()) continue;
            if (localX >= slot.x - 1 && localX < slot.x + 17 && localY >= slot.y - 1 && localY < slot.y + 17) {
                selectedSlot = i;
                updateWidgetVisibility();
                break;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        // Outer industrial dark frame
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF14181F);
        g.renderOutline(x, y, imageWidth, imageHeight, 0xFF3E4B5E);

        // Header bar
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + 20, 0xFF1E2632);
        g.fill(x + 1, y + 20, x + imageWidth - 1, y + 21, 0xFF3B82F6);

        // Left pattern panel & right inspector panel
        g.fill(x + 5, y + 22, x + 172, y + 139, 0xFF1A2029);
        g.renderOutline(x + 5, y + 22, 167, 117, 0xFF2F3A4A);

        g.fill(x + RIGHT_X, y + 38, x + RIGHT_X + RIGHT_W, y + 226, 0xFF1A2029);
        g.renderOutline(x + RIGHT_X, y + 38, RIGHT_W, 188, 0xFF2F3A4A);

        // Draw pattern slot backgrounds & status indicators
        PatternHatchSnapshot snap = menu.getClientSnapshot();
        Map<Integer, PatternHatchSnapshot.PatternSlotEntry> bySlot = indexSlots(snap);
        int pageStart = menu.getCurrentPage() * MEPatternHatchMenu.SLOTS_PER_PAGE;
        int pageEnd = Math.min(menu.getPatternSlotCount(), pageStart + MEPatternHatchMenu.SLOTS_PER_PAGE);

        for (int i = pageStart; i < pageEnd; i++) {
            Slot slot = menu.getSlot(i);
            int sx = x + slot.x - 1;
            int sy = y + slot.y - 1;
            g.fill(sx, sy, sx + 18, sy + 18, 0xFF0E1218);
            PatternHatchSnapshot.PatternSlotEntry entry = bySlot.get(i);
            int border = (i == selectedSlot) ? 0xFF38BDF8 : 0xFF364254;
            g.renderOutline(sx, sy, 18, 18, border);
            if (entry != null) {
                int pip = statusColor(entry.status());
                g.fill(sx + 1, sy + 1, sx + 5, sy + 5, pip);
            }
        }

        // Player inventory & hotbar slots
        g.fill(x + 5, y + 142, x + 172, y + 226, 0xFF1A2029);
        g.renderOutline(x + 5, y + 142, 167, 84, 0xFF2F3A4A);
        for (int i = menu.getPatternSlotCount(); i < menu.slots.size(); i++) {
            Slot slot = menu.getSlot(i);
            int sx = x + slot.x - 1;
            int sy = y + slot.y - 1;
            g.fill(sx, sy, sx + 18, sy + 18, 0xFF0E1218);
            g.renderOutline(sx, sy, 18, 18, 0xFF2E3847);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        PatternHatchSnapshot snap = menu.getClientSnapshot();

        // Header title + AE2 network status pill
        g.drawString(font, title, 8, 7, 0xFFE2E8F0, false);

        Component netPill = !snap.gridPresent()
                ? tr("net.offline")
                : (snap.channelActive() ? tr("net.online") : tr("net.no_channel"));
        int netColor = !snap.gridPresent() ? 0xFFEF4444 : (snap.channelActive() ? 0xFF22C55E : 0xFFF59E0B);
        int pillW = font.width(netPill);
        g.drawString(font, netPill, imageWidth - 28 - pillW, 7, netColor, false);

        // Left grid header
        g.drawString(font, tr("slots_header", snap.validPatterns(), snap.installedPatterns(), snap.slotCapacity()),
                8, 25, 0xFF94A3B8, false);
        if (menu.getTotalPages() > 1) {
            String pg = (menu.getCurrentPage() + 1) + "/" + menu.getTotalPages();
            g.drawString(font, pg, 118 + (34 - font.width(pg)) / 2, 25, 0xFFE2E8F0, false);
        }

        // Selected slot compact strip below grid (y=96..136)
        PatternHatchSnapshot.PatternSlotEntry sel = findSlotEntry(snap, selectedSlot);
        g.drawString(font, tr("selected_slot", selectedSlot + 1), 8, 97, 0xFF38BDF8, false);
        if (sel != null) {
            Component stComp = trStatus(sel.status());
            g.drawString(font, stComp, 72, 97, statusColor(sel.status()), false);
            g.drawString(font, trimText(sel.primaryOutputName(), 156), 8, 109, 0xFFE2E8F0, false);
            if (!sel.recipeId().isEmpty()) {
                g.drawString(font, tr("eff_brief", sel.multiplier(), sel.efficiencyTicks(), sel.maxEfficiencyTicks()),
                        8, 121, 0xFF94A3B8, false);
            }
        } else {
            g.drawString(font, tr("empty_slot"), 8, 110, 0xFF64748B, false);
        }

        // Bound controller badge at bottom of left status area
        if (snap.bound()) {
            int bColor = snap.controllerShapeValid() ? 0xFF4ADE80 : 0xFFF59E0B;
            g.drawString(font, trimText(snap.boundControllerName() + " [" + snap.boundControllerTier() + "]", 158),
                    8, 130, bColor, false);
        } else {
            g.drawString(font, tr("unbound_hint"), 8, 130, 0xFFF87171, false);
        }

        // Right panel content
        if (activeTab == TAB_RECIPE) {
            renderRecipeInspector(g, snap, sel);
        } else if (activeTab == TAB_THREADS) {
            renderThreadsPanel(g, snap);
        } else {
            renderNetworkAndStockPanel(g, snap, sel);
        }
    }

    private void renderRecipeInspector(GuiGraphics g, PatternHatchSnapshot snap, @Nullable PatternHatchSnapshot.PatternSlotEntry sel) {
        int rx = RIGHT_X + 5;
        int ry = 43;
        if (sel == null) {
            g.drawString(font, tr("inspector.none"), rx, ry, 0xFF94A3B8, false);
            g.drawString(font, tr("inspector.hint"), rx, ry + 14, 0xFF64748B, false);
            return;
        }
        g.drawString(font, tr("inspector.status"), rx, ry, 0xFF94A3B8, false);
        g.drawString(font, trStatus(sel.status()), rx + 44, ry, statusColor(sel.status()), false);
        ry += 12;

        if (!sel.recipeId().isEmpty()) {
            g.drawString(font, tr("inspector.recipe"), rx, ry, 0xFF94A3B8, false);
            ry += 10;
            g.drawString(font, trimText(shortRecipeId(sel.recipeId()), RIGHT_W - 10), rx, ry, 0xFF38BDF8, false);
            ry += 12;

            g.drawString(font, tr("inspector.energy", sel.baseEuPerTick(), sel.durationTicks(), sel.requiredTierName()),
                    rx, ry, 0xFFFACC15, false);
            ry += 12;

            g.drawString(font, tr("inspector.memory", sel.efficiencyTicks(), sel.maxEfficiencyTicks(), sel.multiplier()),
                    rx, ry, 0xFF4ADE80, false);
            ry += 13;
        }

        g.drawString(font, tr("inspector.inputs"), rx, ry, 0xFF94A3B8, false);
        ry += 10;
        ry = drawWrappedLines(g, sel.inputsSummary().isEmpty() ? "-" : sel.inputsSummary(), rx, ry, RIGHT_W - 10, 3, 0xFFE2E8F0);
        ry += 4;

        g.drawString(font, tr("inspector.outputs"), rx, ry, 0xFF94A3B8, false);
        ry += 10;
        ry = drawWrappedLines(g, sel.outputsSummary().isEmpty() ? "-" : sel.outputsSummary(), rx, ry, RIGHT_W - 10, 3, 0xFFA7F3D0);
        ry += 4;

        if (!sel.conditionsSummary().isEmpty() && ry < 204) {
            g.drawString(font, tr("inspector.conditions"), rx, ry, 0xFFF59E0B, false);
            ry += 10;
            drawWrappedLines(g, sel.conditionsSummary(), rx, ry, RIGHT_W - 10, 2, 0xFFFDE68A);
        }
    }

    private void renderThreadsPanel(GuiGraphics g, PatternHatchSnapshot snap) {
        int rx = RIGHT_X + 5;
        int ry = 43;
        g.drawString(font, tr("threads.summary", snap.activeThreadCount(), snap.maxThreads(), snap.maxParallelPerThread()),
                rx, ry, 0xFF38BDF8, false);
        ry += 11;
        g.drawString(font, tr("threads.queue", snap.queuedOperations(), snap.queueCapacity()),
                rx, ry, 0xFFCBD5E1, false);
        ry += 13;

        if (!snap.bound()) {
            g.drawString(font, tr("unbound_hint"), rx, ry, 0xFFF87171, false);
            return;
        }
        List<ThreadSlotSummary> threads = snap.threads();
        int start = threadPage * THREADS_PER_PAGE;
        int end = Math.min(threads.size(), start + THREADS_PER_PAGE);
        for (int i = start; i < end; i++) {
            ThreadSlotSummary t = threads.get(i);
            int cardY = ry + (i - start) * 34;
            g.fill(rx - 1, cardY, rx + RIGHT_W - 9, cardY + 31, 0xFF11161D);
            g.renderOutline(rx - 1, cardY, RIGHT_W - 8, 31, t.state() == BatchState.RUNNING ? 0xFF22C55E : 0xFF334155);

            String header = "#" + (t.slotIndex() + 1) + " [" + trGui("state." + t.state().name().toLowerCase(Locale.ROOT)).getString() + "]";
            g.drawString(font, header, rx + 2, cardY + 2, t.state() == BatchState.RUNNING ? 0xFF4ADE80 : 0xFF94A3B8, false);
            if (!t.recipeId().isEmpty()) {
                int pct = t.totalEu() > 0L ? (int) Math.min(100L, (t.usedEu() * 100L) / t.totalEu()) : 0;
                String pText = "x" + t.batchParallel() + "/" + snap.maxParallelPerThread() + " " + pct + "%";
                g.drawString(font, pText, rx + RIGHT_W - 12 - font.width(pText), cardY + 2, 0xFFFACC15, false);
                g.drawString(font, trimText(shortRecipeId(t.recipeId()), RIGHT_W - 14), rx + 2, cardY + 12, 0xFFE2E8F0, false);
                // Progress bar
                int barW = RIGHT_W - 16;
                g.fill(rx + 2, cardY + 23, rx + 2 + barW, cardY + 27, 0xFF1E293B);
                g.fill(rx + 2, cardY + 23, rx + 2 + (barW * pct / 100), cardY + 27, 0xFF38BDF8);
            } else {
                Component reason = t.pauseReason() != PauseReason.NONE
                        ? trGui("pause." + t.pauseReason().name().toLowerCase(Locale.ROOT))
                        : tr("threads.idle_ready");
                g.drawString(font, trimText(reason.getString(), RIGHT_W - 14), rx + 2, cardY + 14, 0xFF64748B, false);
            }
        }

        int totalPages = Math.max(1, (threads.size() + THREADS_PER_PAGE - 1) / THREADS_PER_PAGE);
        String pageLabel = (threadPage + 1) + "/" + totalPages;
        g.drawString(font, pageLabel, RIGHT_X + (RIGHT_W - font.width(pageLabel)) / 2, 209, 0xFF94A3B8, false);
    }

    private void renderNetworkAndStockPanel(GuiGraphics g, PatternHatchSnapshot snap, @Nullable PatternHatchSnapshot.PatternSlotEntry sel) {
        int rx = RIGHT_X + 5;
        int ry = 43;
        g.drawString(font, tr("net.power", snap.gridPowered() ? "OK" : "NO"),
                rx, ry, snap.gridPowered() ? 0xFF4ADE80 : 0xFFF87171, false);
        g.drawString(font, tr("net.returns", snap.pendingReturnItems(), snap.pendingReturnFluidMb()),
                rx, ry + 11, (snap.pendingReturnItems() > 0 || snap.pendingReturnFluidMb() > 0) ? 0xFFF59E0B : 0xFF94A3B8, false);

        g.drawString(font, tr("stock.header", snap.stockRules().size()), rx, 70, 0xFF38BDF8, false);

        List<PatternHatchSnapshot.StockRuleEntry> rules = snap.stockRules();
        if (rules.isEmpty()) {
            g.drawString(font, tr("stock.empty"), rx, 86, 0xFF64748B, false);
        } else {
            int start = rulePage * RULES_PER_PAGE;
            int end = Math.min(rules.size(), start + RULES_PER_PAGE);
            for (int i = start; i < end; i++) {
                PatternHatchSnapshot.StockRuleEntry r = rules.get(i);
                int rowY = 84 + (i - start) * 21;
                g.fill(rx - 1, rowY, rx + RIGHT_W - 50, rowY + 18, 0xFF11161D);
                g.drawString(font, trimText(r.targetName(), RIGHT_W - 56), rx + 1, rowY + 1,
                        r.enabled() ? 0xFFE2E8F0 : 0xFF64748B, false);
                String qty = r.currentStock() + "/" + r.targetStock();
                g.drawString(font, qty, rx + 1, rowY + 10,
                        r.currentStock() >= r.stopThreshold() ? 0xFF4ADE80 : 0xFFFACC15, false);
            }
        }

        int totalRulePages = Math.max(1, (rules.size() + RULES_PER_PAGE - 1) / RULES_PER_PAGE);
        String rPage = (rulePage + 1) + "/" + totalRulePages;
        g.drawString(font, rPage, RIGHT_X + (RIGHT_W - font.width(rPage)) / 2, 152, 0xFF94A3B8, false);

        // Bottom Add/Update stock rule box
        g.drawString(font, tr("stock.draft", draftTargetStock), rx, 174, 0xFFE2E8F0, false);
        if (sel != null && sel.canMaintainStock()) {
            g.drawString(font, trimText("-> " + sel.primaryOutputName(), RIGHT_W - 10), rx, 206, 0xFF4ADE80, false);
        } else {
            g.drawString(font, tr("stock.select_valid"), rx, 206, 0xFF64748B, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (hoveredSlot != null && hoveredSlot.index < menu.getPatternSlotCount() && hoveredSlot.hasItem()) {
            PatternHatchSnapshot.PatternSlotEntry entry = findSlotEntry(menu.getClientSnapshot(), hoveredSlot.index);
            if (entry != null) {
                List<Component> lines = new ArrayList<>();
                lines.add(hoveredSlot.getItem().getHoverName());
                lines.add(tr("tooltip.slot_status", hoveredSlot.index + 1, trStatus(entry.status())));
                if (!entry.recipeId().isEmpty()) {
                    lines.add(Component.literal(shortRecipeId(entry.recipeId())));
                    lines.add(tr("eff_brief", entry.multiplier(), entry.efficiencyTicks(), entry.maxEfficiencyTicks()));
                }
                g.renderComponentTooltip(font, lines, mouseX, mouseY);
                return;
            }
        }
        super.renderTooltip(g, mouseX, mouseY);
    }

    private int drawWrappedLines(GuiGraphics g, String text, int x, int y, int maxW, int maxLines, int color) {
        List<String> lines = wrap(text, maxW, maxLines);
        for (String line : lines) {
            g.drawString(font, line, x, y, color, false);
            y += 9;
        }
        return y;
    }

    private List<String> wrap(String text, int maxW, int maxLines) {
        List<String> out = new ArrayList<>();
        String rem = text;
        while (!rem.isEmpty() && out.size() < maxLines) {
            if (font.width(rem) <= maxW) {
                out.add(rem);
                break;
            }
            int cut = rem.length();
            while (cut > 1 && font.width(rem.substring(0, cut)) > maxW) {
                cut--;
            }
            int space = rem.lastIndexOf(' ', cut);
            if (space > cut / 2) {
                cut = space;
            }
            String line = rem.substring(0, cut).trim();
            rem = rem.substring(cut).trim();
            if (out.size() == maxLines - 1 && !rem.isEmpty()) {
                line = trimText(line + "...", maxW);
            }
            out.add(line);
        }
        return out;
    }

    private String trimText(String s, int maxW) {
        if (font.width(s) <= maxW) return s;
        String dots = "...";
        int cut = s.length();
        while (cut > 1 && font.width(s.substring(0, cut) + dots) > maxW) {
            cut--;
        }
        return s.substring(0, Math.max(1, cut)) + dots;
    }

    private static String shortRecipeId(String id) {
        int colon = id.indexOf(':');
        return colon >= 0 ? id.substring(colon + 1) : id;
    }

    private static Component trStatus(String status) {
        return tr("status." + status.toLowerCase(Locale.ROOT));
    }

    private static int statusColor(String status) {
        return switch (status) {
            case "VALID" -> 0xFF22C55E;
            case "DISABLED" -> 0xFF64748B;
            case "UNBOUND", "TIER_OR_CONDITION_BLOCKED" -> 0xFFF59E0B;
            default -> 0xFFEF4444;
        };
    }

    private static Map<Integer, PatternHatchSnapshot.PatternSlotEntry> indexSlots(PatternHatchSnapshot snap) {
        Map<Integer, PatternHatchSnapshot.PatternSlotEntry> map = new HashMap<>();
        for (PatternHatchSnapshot.PatternSlotEntry e : snap.slots()) {
            map.put(e.slotIndex(), e);
        }
        return map;
    }

    @Nullable
    private static PatternHatchSnapshot.PatternSlotEntry findSlotEntry(PatternHatchSnapshot snap, int slotIndex) {
        for (PatternHatchSnapshot.PatternSlotEntry e : snap.slots()) {
            if (e.slotIndex() == slotIndex) {
                return e;
            }
        }
        return null;
    }
}
