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
    private static final int RIGHT_W = 138;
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
        this.imageWidth = 320;
        this.selectedSlot = menu.getInitialSlot();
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

        addRenderableWidget(Button.builder(trGui("controller.back"), btn ->
                        sendAction(C2SPatternHatchActionPacket.Action.SWITCH_VIEW, selectedSlot, 0, 0, 0))
                .bounds(x + imageWidth - 96, y + 4, 41, 14).build());
        addRenderableWidget(Button.builder(trGui("terminal.refresh_btn"), btn ->
                        sendAction(C2SPatternHatchActionPacket.Action.FORCE_REFRESH, 0, 0L, 0L, 0))
                .bounds(x + imageWidth - 53, y + 4, 47, 14)
                .build());

        // Pattern page buttons (only meaningful when capacity > 18)
        prevPageBtn = addRenderableWidget(Button.builder(Component.literal("<"), btn -> {
                    menu.setCurrentPage(menu.getCurrentPage() - 1);
                    selectedSlot = menu.getCurrentPage() * MEPatternHatchMenu.SLOTS_PER_PAGE;
                })
                .bounds(x + 119, y + 22, 15, 13)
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
        int tabW = (RIGHT_W - 4) / 3;
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            rightTabBtns[i] = addRenderableWidget(Button.builder(tr(tabKeys[i]), btn -> selectRightTab(idx))
                    .bounds(x + RIGHT_X + i * (tabW + 2), y + 22, tabW, 14)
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
                .bounds(x + RIGHT_X + 94, y + 188, RIGHT_W - 96, 14)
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

        // Sample the frame and slot wells from AE2's active resource pack.
        var texture = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ae2", "textures/guis/pattern_provider.png");
        int w = imageWidth, h = imageHeight;
        g.blit(texture, x + 4, y + 4, w - 8, h - 8, 16, 25, 8, 4, 256, 256);
        g.blit(texture, x + 4, y, w - 8, 4, 8, 0, 8, 4, 256, 256);
        g.blit(texture, x + 4, y + h - 4, w - 8, 4, 8, 211, 8, 4, 256, 256);
        g.blit(texture, x, y + 4, 4, h - 8, 0, 16, 4, 8, 256, 256);
        g.blit(texture, x + w - 4, y + 4, 4, h - 8, 172, 16, 4, 8, 256, 256);
        g.blit(texture, x, y, 0, 0, 4, 4);
        g.blit(texture, x + w - 4, y, 172, 0, 4, 4);
        g.blit(texture, x, y + h - 4, 0, 211, 4, 4);
        g.blit(texture, x + w - 4, y + h - 4, 172, 211, 4, 4);
        g.fill(x + 173, y + 23, x + 174, y + 224, 0xFF9D9D9D);
        g.fill(x + 174, y + 23, x + 175, y + 224, 0xFFE2E2E2);

        // Draw pattern slot backgrounds & status indicators
        PatternHatchSnapshot snap = menu.getClientSnapshot();
        Map<Integer, PatternHatchSnapshot.PatternSlotEntry> bySlot = indexSlots(snap);
        int pageStart = menu.getCurrentPage() * MEPatternHatchMenu.SLOTS_PER_PAGE;
        int pageEnd = Math.min(menu.getPatternSlotCount(), pageStart + MEPatternHatchMenu.SLOTS_PER_PAGE);

        for (int i = pageStart; i < pageEnd; i++) {
            Slot slot = menu.getSlot(i);
            int sx = x + slot.x - 1;
            int sy = y + slot.y - 1;
            g.blit(texture, sx, sy, 7, 44, 18, 18);
            PatternHatchSnapshot.PatternSlotEntry entry = bySlot.get(i);
            if (i == selectedSlot) g.renderOutline(sx, sy, 18, 18, 0xFF37568E);
            if (entry != null) {
                int pip = statusColor(entry.status());
                g.fill(sx + 1, sy + 1, sx + 5, sy + 5, pip);
            }
        }

        // Player inventory & hotbar slots
        for (int i = menu.getPatternSlotCount(); i < menu.slots.size(); i++) {
            Slot slot = menu.getSlot(i);
            int sx = x + slot.x - 1;
            int sy = y + slot.y - 1;
            g.blit(texture, sx, sy, 7, 130, 18, 18);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        PatternHatchSnapshot snap = menu.getClientSnapshot();

        // Header title + AE2 network status pill
        Component netPill = !snap.gridPresent()
                ? tr("net.offline")
                : (snap.channelActive() ? tr("net.online") : tr("net.no_channel"));
        int netColor = !snap.gridPresent() ? 0xFF932F2F : (snap.channelActive() ? 0xFF276132 : 0xFF74520A);
        int pillX = imageWidth - 101 - font.width(netPill);
        g.drawString(font, trimText(title.getString(), pillX - 12), 8, 7, 0xFF343434, false);
        g.drawString(font, netPill, pillX, 7, netColor, false);

        // Left grid header
        g.drawString(font, tr("slots_header", snap.validPatterns(), snap.installedPatterns(), snap.slotCapacity()),
                8, 25, 0xFF4B4B4B, false);
        if (menu.getTotalPages() > 1) {
            String pg = (menu.getCurrentPage() + 1) + "/" + menu.getTotalPages();
            g.drawString(font, pg, 134 + (20 - font.width(pg)) / 2, 25, 0xFF343434, false);
        }

        // Selected slot compact strip below grid (y=96..136)
        PatternHatchSnapshot.PatternSlotEntry sel = findSlotEntry(snap, selectedSlot);
        g.drawString(font, tr("selected_slot", selectedSlot + 1), 8, 97, 0xFF304883, false);
        if (sel != null) {
            Component stComp = trStatus(sel.status());
            g.drawString(font, stComp, 72, 97, statusColor(sel.status()), false);
            g.drawString(font, trimText(sel.primaryOutputName(), 156), 8, 109, 0xFF343434, false);
            if (!sel.recipeId().isEmpty()) {
                g.drawString(font, tr("eff_brief", sel.multiplier(), sel.efficiencyTicks(), sel.maxEfficiencyTicks()),
                        8, 121, 0xFF4B4B4B, false);
            }
        } else {
            g.drawString(font, tr("empty_slot"), 8, 110, 0xFF52565D, false);
        }

        // Bound controller badge at bottom of left status area
        if (snap.bound()) {
            int bColor = snap.controllerShapeValid() ? 0xFF276132 : 0xFF74520A;
            g.drawString(font, trimText(snap.boundControllerName() + " [" + snap.boundControllerTier() + "]", 158),
                    8, 130, bColor, false);
        } else {
            g.drawString(font, tr("unbound_hint"), 8, 130, 0xFF932F2F, false);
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
            g.drawString(font, tr("inspector.none"), rx, ry, 0xFF4B4B4B, false);
            drawWrappedLines(g, tr("inspector.hint").getString(), rx, ry + 14, RIGHT_W - 10, 3, 0xFF52565D);
            return;
        }
        g.drawString(font, tr("inspector.status"), rx, ry, 0xFF4B4B4B, false);
        ry = drawWrappedLines(g, trStatus(sel.status()).getString(), rx + 40, ry, RIGHT_W - 50, 2, statusColor(sel.status())) + 3;

        if (!sel.recipeId().isEmpty()) {
            g.drawString(font, tr("inspector.recipe"), rx, ry, 0xFF4B4B4B, false);
            ry += 10;
            g.drawString(font, trimText(shortRecipeId(sel.recipeId()), RIGHT_W - 10), rx, ry, 0xFF304883, false);
            ry += 12;

            ry = drawWrappedLines(g, tr("inspector.energy", sel.baseEuPerTick(), sel.durationTicks(), sel.requiredTierName()).getString(),
                    rx, ry, RIGHT_W - 10, 2, 0xFF74520A) + 3;

            ry = drawWrappedLines(g, tr("inspector.memory", sel.efficiencyTicks(), sel.maxEfficiencyTicks(), sel.multiplier()).getString(),
                    rx, ry, RIGHT_W - 10, 2, 0xFF276132) + 4;
        }

        g.drawString(font, tr("inspector.inputs"), rx, ry, 0xFF4B4B4B, false);
        ry += 10;
        ry = drawWrappedLines(g, sel.inputsSummary().isEmpty() ? "-" : sel.inputsSummary(), rx, ry, RIGHT_W - 10, 3, 0xFF343434);
        ry += 4;

        g.drawString(font, tr("inspector.outputs"), rx, ry, 0xFF4B4B4B, false);
        ry += 10;
        ry = drawWrappedLines(g, sel.outputsSummary().isEmpty() ? "-" : sel.outputsSummary(), rx, ry, RIGHT_W - 10, 3, 0xFF20563A);
        ry += 4;

        if (!sel.conditionsSummary().isEmpty() && ry < 204) {
            g.drawString(font, tr("inspector.conditions"), rx, ry, 0xFF74520A, false);
            ry += 10;
            drawWrappedLines(g, sel.conditionsSummary(), rx, ry, RIGHT_W - 10, 2, 0xFF715309);
        }
    }

    private void renderThreadsPanel(GuiGraphics g, PatternHatchSnapshot snap) {
        int rx = RIGHT_X + 5;
        int ry = 43;
        ry = drawWrappedLines(g, tr("threads.summary", snap.activeThreadCount(), snap.maxThreads(), snap.maxParallelPerThread()).getString(),
                rx, ry, RIGHT_W - 10, 2, 0xFF304883) + 1;
        ry = drawWrappedLines(g, tr("threads.queue", snap.queuedOperations(), snap.queueCapacity()).getString(),
                rx, ry, RIGHT_W - 10, 2, 0xFF4B4B4B) + 2;

        if (!snap.bound()) {
            drawWrappedLines(g, tr("unbound_hint").getString(), rx, ry, RIGHT_W - 10, 3, 0xFF932F2F);
            return;
        }
        List<ThreadSlotSummary> threads = snap.threads();
        int start = threadPage * THREADS_PER_PAGE;
        int end = Math.min(threads.size(), start + THREADS_PER_PAGE);
        for (int i = start; i < end; i++) {
            ThreadSlotSummary t = threads.get(i);
            int cardHeight = Math.min(34, (204 - ry) / THREADS_PER_PAGE);
            int cardY = ry + (i - start) * cardHeight;
            g.fill(rx - 1, cardY, rx + RIGHT_W - 9, cardY + cardHeight - 2, 0xFFB3B4B7);
            g.renderOutline(rx - 1, cardY, RIGHT_W - 8, cardHeight - 2, t.state() == BatchState.RUNNING ? 0xFF276132 : 0xFF8D8D8D);

            String header = "#" + (t.slotIndex() + 1) + " [" + trGui("state." + t.state().name().toLowerCase(Locale.ROOT)).getString() + "]";
            int headerWidth = RIGHT_W - 14;
            if (!t.recipeId().isEmpty()) {
                int pct = t.totalEu() > 0L ? (int) Math.min(100, t.usedEu() * 100.0 / t.totalEu()) : 0;
                String pText = "x" + t.batchParallel() + "/" + snap.maxParallelPerThread() + " " + pct + "%";
                headerWidth -= font.width(pText) + 3;
                g.drawString(font, pText, rx + RIGHT_W - 12 - font.width(pText), cardY + 2, 0xFF74520A, false);
                g.drawString(font, trimText(shortRecipeId(t.recipeId()), RIGHT_W - 14), rx + 2, cardY + 12, 0xFF343434, false);
                // Progress bar
                int barW = RIGHT_W - 16;
                g.fill(rx + 2, cardY + 23, rx + 2 + barW, cardY + 27, 0xFF999B9E);
                g.fill(rx + 2, cardY + 23, rx + 2 + (barW * pct / 100), cardY + 27, 0xFF304883);
            } else {
                Component reason = t.pauseReason() != PauseReason.NONE
                        ? trGui("pause." + t.pauseReason().name().toLowerCase(Locale.ROOT))
                        : tr("threads.idle_ready");
                g.drawString(font, trimText(reason.getString(), RIGHT_W - 14), rx + 2, cardY + 14, 0xFF52565D, false);
            }
            if (headerWidth > 10) g.drawString(font, trimText(header, headerWidth), rx + 2, cardY + 2,
                    t.state() == BatchState.RUNNING ? 0xFF276132 : 0xFF4B4B4B, false);
        }

        int totalPages = Math.max(1, (threads.size() + THREADS_PER_PAGE - 1) / THREADS_PER_PAGE);
        String pageLabel = (threadPage + 1) + "/" + totalPages;
        g.drawString(font, pageLabel, RIGHT_X + (RIGHT_W - font.width(pageLabel)) / 2, 209, 0xFF4B4B4B, false);
    }

    private void renderNetworkAndStockPanel(GuiGraphics g, PatternHatchSnapshot snap, @Nullable PatternHatchSnapshot.PatternSlotEntry sel) {
        int rx = RIGHT_X + 5;
        int ry = 43;
        g.drawString(font, tr("net.power", snap.gridPowered() ? "OK" : "NO"),
                rx, ry, snap.gridPowered() ? 0xFF276132 : 0xFF932F2F, false);
        drawWrappedLines(g, tr("net.returns", snap.pendingReturnItems(), snap.pendingReturnFluidMb()).getString(),
                rx, ry + 10, RIGHT_W - 10, 2, (snap.pendingReturnItems() > 0 || snap.pendingReturnFluidMb() > 0) ? 0xFF74520A : 0xFF4B4B4B);

        g.drawString(font, tr("stock.header", snap.stockRules().size()), rx, 70, 0xFF304883, false);

        List<PatternHatchSnapshot.StockRuleEntry> rules = snap.stockRules();
        if (rules.isEmpty()) {
            g.drawString(font, tr("stock.empty"), rx, 86, 0xFF52565D, false);
        } else {
            int start = rulePage * RULES_PER_PAGE;
            int end = Math.min(rules.size(), start + RULES_PER_PAGE);
            for (int i = start; i < end; i++) {
                PatternHatchSnapshot.StockRuleEntry r = rules.get(i);
                int rowY = 84 + (i - start) * 21;
                g.fill(rx - 1, rowY, rx + RIGHT_W - 50, rowY + 18, 0xFFB3B4B7);
                g.drawString(font, trimText(r.targetName(), RIGHT_W - 56), rx + 1, rowY + 1,
                        r.enabled() ? 0xFF343434 : 0xFF52565D, false);
                String qty = r.currentStock() + "/" + r.targetStock();
                g.drawString(font, qty, rx + 1, rowY + 10,
                        r.currentStock() >= r.stopThreshold() ? 0xFF276132 : 0xFF74520A, false);
            }
        }

        int totalRulePages = Math.max(1, (rules.size() + RULES_PER_PAGE - 1) / RULES_PER_PAGE);
        String rPage = (rulePage + 1) + "/" + totalRulePages;
        g.drawString(font, rPage, RIGHT_X + (RIGHT_W - font.width(rPage)) / 2, 152, 0xFF4B4B4B, false);

        // Bottom Add/Update stock rule box
        g.drawString(font, tr("stock.draft", draftTargetStock), rx, 174, 0xFF343434, false);
        if (sel != null && sel.canMaintainStock()) {
            g.drawString(font, trimText("-> " + sel.primaryOutputName(), RIGHT_W - 10), rx, 206, 0xFF276132, false);
        } else {
            drawWrappedLines(g, tr("stock.select_valid").getString(), rx, 206, RIGHT_W - 10, 2, 0xFF52565D);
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
        var lines = font.getSplitter().splitLines(text, maxW, net.minecraft.network.chat.Style.EMPTY);
        for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
            String line = lines.get(i).getString();
            if (i == maxLines - 1 && lines.size() > maxLines) line = trimText(line + "...", maxW);
            g.drawString(font, line, x, y, color, false);
            y += 9;
        }
        return y;
    }

    private String trimText(String s, int maxW) {
        if (font.width(s) <= maxW) return s;
        return font.plainSubstrByWidth(s, Math.max(0, maxW - font.width("..."))) + "...";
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
            case "VALID" -> 0xFF276132;
            case "DISABLED" -> 0xFF52565D;
            case "UNBOUND", "TIER_OR_CONDITION_BLOCKED" -> 0xFF74520A;
            default -> 0xFF932F2F;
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
