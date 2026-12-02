package com.mib.modern_industrialization_beyond.client.screen;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.client.machines.gui.MachineScreen;
import aztech.modern_industrialization.machines.guicomponents.CraftingMultiblockGui;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.BeyondMachineMenu;
import com.mib.modern_industrialization_beyond.memory.RecipeMemoryDatabase;
import com.mib.modern_industrialization_beyond.memory.RecipeMemoryEntry;
import com.mib.modern_industrialization_beyond.network.C2SQueryMemoryPagePacket;
import com.mib.modern_industrialization_beyond.network.C2SSwitchControllerView;
import com.mib.modern_industrialization_beyond.network.C2SUpdateConfigPacket;
import com.mib.modern_industrialization_beyond.network.MachineStateSnapshot;
import com.mib.modern_industrialization_beyond.network.S2CMemoryPagePacket;
import com.mib.modern_industrialization_beyond.network.ThreadSlotSummary;
import com.mib.modern_industrialization_beyond.processing.BatchState;
import com.mib.modern_industrialization_beyond.processing.PauseReason;
import com.mib.modern_industrialization_beyond.scheduler.SchedulingPolicy;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Fully localized 5-tab industrial dashboard screen for MIB Beyond multiblock controllers.
 * Dynamically switches between Chinese (zh_cn) and English (en_us) according to the player's client language.
 */
public class BeyondMachineScreen extends AbstractContainerScreen<BeyondMachineMenu> {
    private static final int TAB_STATUS = 0;
    private static final int TAB_MEMORY = 1;
    private static final int TAB_PATTERNS = 2;
    private static final int TAB_QUEUE = 3;
    private static final int TAB_CONFIG = 4;

    private static final int MEMORY_PAGE_SIZE = 8;
    private static final int QUEUE_THREADS_PER_PAGE = 4;

    private int activeTab = TAB_STATUS;

    // Tab 1 (Memory) state
    private String memorySearch = "";
    private int memorySortOrdinal = RecipeMemoryDatabase.SortMode.EFFICIENCY_DESC.ordinal();
    private int memoryPage = 0;
    private EditBox searchBox;

    // Tab 3 (Queue / Threads) pagination
    private int queuePage = 0;

    // Tab buttons
    private final Button[] tabButtons = new Button[5];

    // Memory tab widgets
    private Button sortButton;
    private Button prevPageButton;
    private Button nextPageButton;

    // Queue tab widgets
    private Button prevQueuePageButton;
    private Button nextQueuePageButton;

    // Config tab widgets
    private Button toggleEnabledButton;
    private Button toggleLubricantButton;
    private Button cyclePolicyButton;
    private Button decParallelButton;
    private Button incParallelButton;
    private Button resetParallelButton;
    private Button decThreadButton;
    private Button incThreadButton;
    private Button resetThreadButton;
    private Button clearLockButton;

    public BeyondMachineScreen(BeyondMachineMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 256;
        this.imageHeight = 216;
    }

    private static String guiKey(String suffix) {
        return "gui." + MIB.ID + "." + suffix;
    }

    private static Component tr(String suffix, Object... args) {
        return Component.translatable(guiKey(suffix), args);
    }

    private static Component trBatchState(BatchState state) {
        return tr("state." + state.name().toLowerCase(Locale.ROOT));
    }

    private static Component trPauseReason(PauseReason reason) {
        return tr("pause." + reason.name().toLowerCase(Locale.ROOT));
    }

    private static Component trSortMode(RecipeMemoryDatabase.SortMode mode) {
        return tr("sort." + mode.name().toLowerCase(Locale.ROOT));
    }

    private static Component trPolicy(SchedulingPolicy policy) {
        return tr("policy." + policy.name().toLowerCase(Locale.ROOT));
    }

    private static Component trMismatch(String reason) {
        String key = guiKey("mismatch." + reason);
        return I18n.exists(key) ? Component.translatable(key) : Component.literal(reason);
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos;

        String[] tabKeys = {
                guiKey("tab.status"),
                guiKey("tab.memory"),
                guiKey("tab.patterns"),
                guiKey("tab.queue"),
                guiKey("tab.config")
        };
        int tabW = 48;
        for (int i = 0; i < 5; i++) {
            final int tabIdx = i;
            tabButtons[i] = addRenderableWidget(Button.builder(
                            Component.translatable(tabKeys[i]),
                            btn -> selectTab(tabIdx))
                    .bounds(x + 6 + i * (tabW + 1), y + 18, tabW, 16)
                    .build());
        }
        addRenderableWidget(Button.builder(tr("controller.back"), btn -> PacketDistributor.sendToServer(
                new C2SSwitchControllerView(menu.containerId)))
                .bounds(x + 171, y + 3, 54, 13).build());
        // Quick 3D structure preview.
        addRenderableWidget(Button.builder(Component.literal("3D"), btn -> {
            MachineStateSnapshot snap = menu.getClientSnapshot();
            net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(snap.machineId());
            if (id != null) {
                net.minecraft.client.Minecraft.getInstance().setScreen(
                        new com.mib.modern_industrialization_beyond.client.structure.MultiblockPreviewScreen(
                                this, id, "v2_standard", snap.machineTier()));
            }
        }).bounds(x + 228, y + 3, 22, 13).build());

        // Tab 1: Memory search/sort/pagination
        searchBox = addRenderableWidget(new EditBox(
                this.font,
                x + 8,
                y + 40,
                140,
                14,
                tr("memory.search")));
        searchBox.setMaxLength(128);
        searchBox.setValue(memorySearch);
        searchBox.setResponder(text -> {
            if (!text.equals(memorySearch)) {
                memorySearch = text;
                memoryPage = 0;
                requestMemoryPage();
            }
        });

        sortButton = addRenderableWidget(Button.builder(
                        tr("button.sort", trSortMode(RecipeMemoryDatabase.SortMode.byOrdinal(memorySortOrdinal))),
                        btn -> {
                            memorySortOrdinal = (memorySortOrdinal + 1) % RecipeMemoryDatabase.SortMode.values().length;
                            memoryPage = 0;
                            requestMemoryPage();
                        })
                .bounds(x + 152, y + 39, 96, 16)
                .build());

        prevPageButton = addRenderableWidget(Button.builder(
                        Component.literal("<"),
                        btn -> {
                            if (memoryPage > 0) {
                                memoryPage--;
                                requestMemoryPage();
                            }
                        })
                .bounds(x + 8, y + 192, 24, 16)
                .build());

        nextPageButton = addRenderableWidget(Button.builder(
                        Component.literal(">"),
                        btn -> {
                            S2CMemoryPagePacket pageData = menu.getClientMemoryPage();
                            if (pageData != null && memoryPage + 1 < pageData.totalPages()) {
                                memoryPage++;
                                requestMemoryPage();
                            }
                        })
                .bounds(x + 224, y + 192, 24, 16)
                .build());

        // Tab 3: Queue / active thread pagination
        prevQueuePageButton = addRenderableWidget(Button.builder(
                        Component.literal("<"),
                        btn -> {
                            if (queuePage > 0) {
                                queuePage--;
                            }
                        })
                .bounds(x + 8, y + 192, 24, 16)
                .build());

        nextQueuePageButton = addRenderableWidget(Button.builder(
                        Component.literal(">"),
                        btn -> {
                            int totalPages = computeQueuePages(menu.getClientSnapshot());
                            if (queuePage + 1 < totalPages) {
                                queuePage++;
                            }
                        })
                .bounds(x + 224, y + 192, 24, 16)
                .build());

        // Tab 4: Config controls
        toggleEnabledButton = addRenderableWidget(Button.builder(
                        tr("button.power", tr("value.on")),
                        btn -> sendConfigUpdate(s -> new C2SUpdateConfigPacket(
                                menu.containerId,
                                !s.configEnabled(),
                                s.configMaxParallel(),
                                s.configMaxThreads(),
                                s.configPowerCap(),
                                s.configAutoLubricant(),
                                s.configPolicy().ordinal(),
                                s.configLockedRecipeId())))
                .bounds(x + 10, y + 44, 114, 16)
                .build());

        toggleLubricantButton = addRenderableWidget(Button.builder(
                        tr("button.auto_lube", tr("value.on")),
                        btn -> sendConfigUpdate(s -> new C2SUpdateConfigPacket(
                                menu.containerId,
                                s.configEnabled(),
                                s.configMaxParallel(),
                                s.configMaxThreads(),
                                s.configPowerCap(),
                                !s.configAutoLubricant(),
                                s.configPolicy().ordinal(),
                                s.configLockedRecipeId())))
                .bounds(x + 132, y + 44, 114, 16)
                .build());

        cyclePolicyButton = addRenderableWidget(Button.builder(
                        tr("button.policy", trPolicy(SchedulingPolicy.ROUND_ROBIN)),
                        btn -> sendConfigUpdate(s -> new C2SUpdateConfigPacket(
                                menu.containerId,
                                s.configEnabled(),
                                s.configMaxParallel(),
                                s.configMaxThreads(),
                                s.configPowerCap(),
                                s.configAutoLubricant(),
                                (s.configPolicy().ordinal() + 1) % SchedulingPolicy.values().length,
                                s.configLockedRecipeId())))
                .bounds(x + 10, y + 65, 236, 16)
                .build());

        decParallelButton = addRenderableWidget(Button.builder(
                        tr("button.parallel_dec"),
                        btn -> sendConfigUpdate(s -> {
                            int cur = s.configMaxParallel() <= 0 ? s.effectiveMaxParallel() : s.configMaxParallel();
                            int next = Math.max(1, cur - 1);
                            return new C2SUpdateConfigPacket(
                                    menu.containerId,
                                    s.configEnabled(),
                                    next,
                                    s.configMaxThreads(),
                                    s.configPowerCap(),
                                    s.configAutoLubricant(),
                                    s.configPolicy().ordinal(),
                                    s.configLockedRecipeId());
                        }))
                .bounds(x + 10, y + 98, 74, 16)
                .build());

        incParallelButton = addRenderableWidget(Button.builder(
                        tr("button.parallel_inc"),
                        btn -> sendConfigUpdate(s -> {
                            int cur = s.configMaxParallel() <= 0 ? s.effectiveMaxParallel() : s.configMaxParallel();
                            int next = Math.min(s.effectiveMaxParallel(), cur + 1);
                            return new C2SUpdateConfigPacket(
                                    menu.containerId,
                                    s.configEnabled(),
                                    next,
                                    s.configMaxThreads(),
                                    s.configPowerCap(),
                                    s.configAutoLubricant(),
                                    s.configPolicy().ordinal(),
                                    s.configLockedRecipeId());
                        }))
                .bounds(x + 90, y + 98, 74, 16)
                .build());

        resetParallelButton = addRenderableWidget(Button.builder(
                        tr("button.parallel_auto"),
                        btn -> sendConfigUpdate(s -> new C2SUpdateConfigPacket(
                                menu.containerId,
                                s.configEnabled(),
                                0,
                                s.configMaxThreads(),
                                s.configPowerCap(),
                                s.configAutoLubricant(),
                                s.configPolicy().ordinal(),
                                s.configLockedRecipeId())))
                .bounds(x + 170, y + 98, 76, 16)
                .build());

        decThreadButton = addRenderableWidget(Button.builder(
                        tr("button.thread_dec"),
                        btn -> sendConfigUpdate(s -> {
                            int cur = s.configMaxThreads() <= 0 ? s.effectiveMaxThreads() : s.configMaxThreads();
                            int next = Math.max(1, cur - 1);
                            return new C2SUpdateConfigPacket(
                                    menu.containerId,
                                    s.configEnabled(),
                                    s.configMaxParallel(),
                                    next,
                                    s.configPowerCap(),
                                    s.configAutoLubricant(),
                                    s.configPolicy().ordinal(),
                                    s.configLockedRecipeId());
                        }))
                .bounds(x + 10, y + 132, 74, 16)
                .build());

        incThreadButton = addRenderableWidget(Button.builder(
                        tr("button.thread_inc"),
                        btn -> sendConfigUpdate(s -> {
                            int cur = s.configMaxThreads() <= 0 ? s.effectiveMaxThreads() : s.configMaxThreads();
                            int next = Math.min(s.effectiveMaxThreads(), cur + 1);
                            return new C2SUpdateConfigPacket(
                                    menu.containerId,
                                    s.configEnabled(),
                                    s.configMaxParallel(),
                                    next,
                                    s.configPowerCap(),
                                    s.configAutoLubricant(),
                                    s.configPolicy().ordinal(),
                                    s.configLockedRecipeId());
                        }))
                .bounds(x + 90, y + 132, 74, 16)
                .build());

        resetThreadButton = addRenderableWidget(Button.builder(
                        tr("button.max"),
                        btn -> sendConfigUpdate(s -> new C2SUpdateConfigPacket(
                                menu.containerId,
                                s.configEnabled(),
                                s.configMaxParallel(),
                                0,
                                s.configPowerCap(),
                                s.configAutoLubricant(),
                                s.configPolicy().ordinal(),
                                s.configLockedRecipeId())))
                .bounds(x + 170, y + 132, 76, 16)
                .build());

        clearLockButton = addRenderableWidget(Button.builder(
                        tr("button.clear_lock"),
                        btn -> sendConfigUpdate(s -> new C2SUpdateConfigPacket(
                                menu.containerId,
                                s.configEnabled(),
                                s.configMaxParallel(),
                                s.configMaxThreads(),
                                s.configPowerCap(),
                                s.configAutoLubricant(),
                                s.configPolicy().ordinal(),
                                "")))
                .bounds(x + 10, y + 158, 236, 16)
                .build());

        updateTabWidgetVisibility();
    }

    private void selectTab(int tab) {
        this.activeTab = tab;
        updateTabWidgetVisibility();
        if (tab == TAB_MEMORY) {
            requestMemoryPage();
        }
    }

    private void updateTabWidgetVisibility() {
        for (int i = 0; i < tabButtons.length; i++) {
            tabButtons[i].active = (i != activeTab);
        }

        boolean mem = activeTab == TAB_MEMORY;
        searchBox.setVisible(mem);
        searchBox.active = mem;
        sortButton.visible = mem;
        prevPageButton.visible = mem;
        nextPageButton.visible = mem;

        boolean queue = activeTab == TAB_QUEUE;
        prevQueuePageButton.visible = queue;
        nextQueuePageButton.visible = queue;

        boolean cfg = activeTab == TAB_CONFIG;
        toggleEnabledButton.visible = cfg;
        toggleLubricantButton.visible = cfg;
        cyclePolicyButton.visible = cfg;
        decParallelButton.visible = cfg;
        incParallelButton.visible = cfg;
        resetParallelButton.visible = cfg;
        decThreadButton.visible = cfg;
        incThreadButton.visible = cfg;
        resetThreadButton.visible = cfg;
        clearLockButton.visible = cfg;
    }

    private void requestMemoryPage() {
        PacketDistributor.sendToServer(new C2SQueryMemoryPagePacket(
                menu.containerId,
                memorySearch,
                memorySortOrdinal,
                memoryPage,
                MEMORY_PAGE_SIZE));
    }

    private void sendConfigUpdate(java.util.function.Function<MachineStateSnapshot, C2SUpdateConfigPacket> builder) {
        PacketDistributor.sendToServer(builder.apply(menu.getClientSnapshot()));
    }

    private static int computeQueuePages(MachineStateSnapshot s) {
        int size = s.activeThreads().size();
        return Math.max(1, (size + QUEUE_THREADS_PER_PAGE - 1) / QUEUE_THREADS_PER_PAGE);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        MachineStateSnapshot s = menu.getClientSnapshot();
        if (activeTab == TAB_MEMORY) {
            sortButton.setMessage(tr("button.sort", trSortMode(RecipeMemoryDatabase.SortMode.byOrdinal(memorySortOrdinal))));
            S2CMemoryPagePacket pageData = menu.getClientMemoryPage();
            prevPageButton.active = memoryPage > 0;
            nextPageButton.active = pageData != null && memoryPage + 1 < pageData.totalPages();
        } else if (activeTab == TAB_QUEUE) {
            int totalPages = computeQueuePages(s);
            if (queuePage >= totalPages) {
                queuePage = totalPages - 1;
            }
            prevQueuePageButton.active = queuePage > 0;
            nextQueuePageButton.active = queuePage + 1 < totalPages;
        } else if (activeTab == TAB_CONFIG) {
            toggleEnabledButton.setMessage(tr("button.power", tr(s.configEnabled() ? "value.on" : "value.off")));
            toggleLubricantButton.setMessage(tr("button.auto_lube", tr(s.configAutoLubricant() ? "value.on" : "value.off")));
            cyclePolicyButton.setMessage(tr("button.policy", trPolicy(s.configPolicy())));
            boolean multi = s.effectiveMaxThreads() > 1;
            decThreadButton.active = multi;
            incThreadButton.active = multi;
            resetThreadButton.active = multi;
            clearLockButton.active = !s.configLockedRecipeId().isEmpty();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (activeTab == TAB_MEMORY && searchBox.isFocused()) {
            if (searchBox.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
            if (keyCode != 256) {
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        var frame = MachineScreen.BACKGROUND;
        var display = MI.id("textures/gui/container/multiblock_info.png");
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(imageWidth / 176f, 1, 1);
        graphics.blit(frame, 0, 0, 0, 0, 176, 4);
        graphics.blit(frame, 0, 4, 0, 260 - imageHeight, 176, imageHeight - 4);
        graphics.pose().popPose();
        int w = CraftingMultiblockGui.W;
        int h = CraftingMultiblockGui.H;
        graphics.blit(display, x + 4, y + 36, imageWidth - 8, imageHeight - 40, 0, 0, w, h, w, h);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), 158), 8, 6, 0x404040, false);

        MachineStateSnapshot s = menu.getClientSnapshot();
        switch (activeTab) {
            case TAB_STATUS -> renderStatusTab(graphics, s);
            case TAB_MEMORY -> renderMemoryTab(graphics);
            case TAB_PATTERNS -> renderPatternsTab(graphics, s);
            case TAB_QUEUE -> renderQueueTab(graphics, s);
            case TAB_CONFIG -> renderConfigTab(graphics, s);
            default -> {}
        }
    }

    private void renderStatusTab(GuiGraphics g, MachineStateSnapshot s) {
        int y = 44;
        Component structComp = s.shapeValid()
                ? tr("status.structure_valid")
                : tr("status.structure_invalid", trMismatch(s.mismatchReason()));
        g.drawString(font, structComp, 10, y, s.shapeValid() ? 0xFF56D364 : 0xFFF85149, false);
        y += 13;
        g.drawString(font, tr("status.tier_core", s.machineTier().code(), s.parallelCoreTier().code()), 10, y, 0xFFE6EDF3, false);
        y += 13;
        int effParallel = s.configMaxParallel() <= 0 ? s.effectiveMaxParallel() : Math.min(s.effectiveMaxParallel(), s.configMaxParallel());
        int effThreads = s.configMaxThreads() <= 0 ? s.effectiveMaxThreads() : Math.min(s.effectiveMaxThreads(), s.configMaxThreads());
        g.drawString(font, tr("status.parallel_threads", effParallel, s.effectiveMaxParallel(), s.activeThreadCount(), effThreads),
                10, y, 0xFF79C0FF, false);
        y += 13;
        g.drawString(font, tr("status.active_ops", s.totalActiveParallelOps(), s.queuedRecipeCount()), 10, y, 0xFFA5D6FF, false);
        y += 13;
        g.drawString(font, tr("status.power", s.lastTickTotalPower(), s.structureMaxEuPerTick()), 10, y, 0xFFE3B341, false);
        y += 13;
        g.drawString(font, tr("status.stored_eu", s.availableEnergyInHatches()), 10, y, 0xFFA5D6FF, false);
        y += 13;
        Component stateLine = s.pauseReason().ordinal() > 0
                ? tr("status.state_paused", trBatchState(s.batchState()), trPauseReason(s.pauseReason()))
                : tr("status.state", trBatchState(s.batchState()));
        g.drawString(font, stateLine, 10, y, 0xFFD2A8FF, false);
        y += 14;

        String recipeText = s.activeRecipeId().isEmpty() ? I18n.get(guiKey("value.idle")) : s.activeRecipeId();
        if (recipeText.length() > 34) {
            recipeText = "..." + recipeText.substring(recipeText.length() - 31);
        }
        g.drawString(font, tr("status.primary_recipe", recipeText), 10, y, 0xFFE6EDF3, false);
        y += 13;
        g.drawString(font, tr("status.batch_eff", s.activeBatchParallel(), s.activeBatchEffTicks(), s.activeBatchMaxEffTicks()),
                10, y, 0xFF56D364, false);
        y += 13;

        int barX = 10;
        int barW = 236;
        int barH = 10;
        g.fill(barX, y, barX + barW, y + barH, 0xFF30363D);
        if (s.activeBatchTotalEu() > 0L) {
            double frac = Math.min(1.0d, (double) s.activeBatchUsedEu() / (double) s.activeBatchTotalEu());
            int filled = (int) Math.round(frac * barW);
            g.fill(barX, y, barX + filled, y + barH, 0xFF2EA043);
            String pct = String.format("%.1f%% (%d / %d EU)", frac * 100.0, s.activeBatchUsedEu(), s.activeBatchTotalEu());
            g.drawString(font, pct, barX + 4, y + 1, 0xFFFFFFFF, false);
        }
        y += 15;

        g.drawString(font, tr("status.permanent_memory", s.rememberedRecipeCount()), 10, y, 0xFF39C5CF, false);
        y += 12;
        if (s.shapeValid() && s.structureVersion() == 1) {
            g.drawString(font, tr("status.legacy_v1_banner"), 10, y, 0xFFFFB84D, false);
        } else if (!s.propertySummary().isEmpty()) {
            String ps = s.propertySummary().length() > 38 ? s.propertySummary().substring(0, 35) + "..." : s.propertySummary();
            g.drawString(font, tr("status.v2_properties", ps), 10, y, 0xFF79C0FF, false);
        } else {
            g.drawString(font, tr("status.single_recipe_cap", s.singleRecipeMaxEu()), 10, y, 0xFF8B949E, false);
        }
        if (s.overclockBonusEu() > 0) {
            g.drawString(font, tr("status.overclock", s.overclockBonusEu(), s.completedLastTick()), 10, y + 12, 0xFF79C0FF, false);
        }
    }

    private void renderMemoryTab(GuiGraphics g) {
        S2CMemoryPagePacket data = menu.getClientMemoryPage();
        if (data == null) {
            g.drawString(font, tr("memory.loading"), 10, 62, 0xFF8B949E, false);
            return;
        }
        List<RecipeMemoryEntry> items = data.entries();
        if (items.isEmpty()) {
            g.drawString(font, tr("memory.empty"), 10, 66, 0xFF8B949E, false);
        } else {
            int y = 60;
            for (RecipeMemoryEntry entry : items) {
                String path = entry.recipeId().getPath();
                if (path.length() > 22) {
                    path = path.substring(0, 19) + "...";
                }
                g.drawString(font, path, 10, y, 0xFFE6EDF3, false);
                g.drawString(font, tr("memory.entry_stats", entry.accumulatedEfficiencyTicks(), entry.totalOperationsCompleted()),
                        144, y, 0xFF56D364, false);
                y += 15;
            }
        }
        g.drawString(font, tr("memory.footer", data.page() + 1, data.totalPages(), data.totalMatched(), data.totalStored()),
                40, 196, 0xFF8B949E, false);
    }

    private void renderPatternsTab(GuiGraphics g, MachineStateSnapshot s) {
        int y = 48;
        if (!s.ae2Loaded()) {
            g.drawString(font, tr("patterns.standalone_title"), 10, y, 0xFFE3B341, false);
            y += 16;
            g.drawString(font, tr("patterns.standalone_line1"), 10, y, 0xFF8B949E, false);
            y += 12;
            g.drawString(font, tr("patterns.standalone_line2"), 10, y, 0xFF8B949E, false);
            return;
        }
        g.drawString(font, tr("patterns.hatches", s.patternHatchCount(), s.patternHatchOnlineCount()), 10, y, 0xFF56D364, false);
        y += 15;
        g.drawString(font, tr("patterns.installed", s.installedPatternCount()), 10, y, 0xFFE6EDF3, false);
        y += 14;
        g.drawString(font, tr("patterns.queued", s.queuedRecipeCount()), 10, y, 0xFF79C0FF, false);
        y += 14;
        g.drawString(font, tr("patterns.return_buffer_title"), 10, y, 0xFF39C5CF, false);
        y += 13;
        g.drawString(font, tr("patterns.return_buffer_stats", s.pendingMeReturnItems(), s.pendingMeReturnFluidMb()),
                10, y, 0xFFE6EDF3, false);
        y += 18;
        g.drawString(font, tr("patterns.hint_merge"), 10, y, 0xFF8B949E, false);
        y += 12;
        g.drawString(font, tr("patterns.hint_terminal"), 10, y, 0xFF8B949E, false);
        y += 14;
        g.drawString(font, tr("patterns.stock_maintain", s.stockMaintainRules()), 10, y, 0xFF56D364, false);
    }

    private void renderQueueTab(GuiGraphics g, MachineStateSnapshot s) {
        List<ThreadSlotSummary> threads = s.activeThreads();
        int y = 42;
        g.drawString(font, tr("queue.header", threads.size(), s.effectiveMaxThreads(), s.queuedRecipeCount()),
                10, y, 0xFF79C0FF, false);
        y += 12;
        g.drawString(font, tr("queue.pending_out", s.pendingItemCount(), s.pendingFluidMb()), 10, y, 0xFF39C5CF, false);
        y += 14;

        if (threads.isEmpty()) {
            g.drawString(font, tr("queue.all_idle", trPauseReason(s.pauseReason())), 10, y + 6, 0xFF8B949E, false);
        } else {
            int totalPages = computeQueuePages(s);
            int clampedPage = Math.max(0, Math.min(queuePage, totalPages - 1));
            int start = clampedPage * QUEUE_THREADS_PER_PAGE;
            int end = Math.min(threads.size(), start + QUEUE_THREADS_PER_PAGE);
            for (int i = start; i < end; i++) {
                ThreadSlotSummary t = threads.get(i);
                String rec = t.recipeId();
                int slash = rec.lastIndexOf('/');
                if (slash >= 0 && slash + 1 < rec.length()) {
                    rec = rec.substring(slash + 1);
                }
                if (rec.length() > 18) {
                    rec = rec.substring(0, 15) + "...";
                }
                g.drawString(font, tr("queue.thread_line1", t.slotIndex(), trBatchState(t.state()), rec),
                        10, y, 0xFFE6EDF3, false);
                y += 11;
                int pctInt = t.totalEu() > 0L ? (int) Math.min(100L, (100L * t.usedEu()) / t.totalEu()) : 0;
                g.drawString(font, tr("queue.thread_line2", t.batchParallel(), pctInt, t.consumedEu(), t.effTicks(), t.maxEffTicks()),
                        10, y, 0xFF56D364, false);
                y += 18;
            }
        }

        int totalPages = computeQueuePages(s);
        g.drawString(font, tr("queue.page_footer", Math.min(queuePage, totalPages - 1) + 1, totalPages),
                40, 196, 0xFF8B949E, false);
    }

    private void renderConfigTab(GuiGraphics g, MachineStateSnapshot s) {
        int curParallel = s.configMaxParallel() <= 0 ? s.effectiveMaxParallel() : Math.min(s.effectiveMaxParallel(), s.configMaxParallel());
        Component parallelLabel = s.configMaxParallel() <= 0 ? tr("config.parallel_auto", curParallel)
                : tr("config.parallel_label", curParallel, s.effectiveMaxParallel());
        g.drawString(font, parallelLabel, 10, 86, 0xFFE6EDF3, false);

        int curThreads = s.configMaxThreads() <= 0 ? s.effectiveMaxThreads() : Math.min(s.effectiveMaxThreads(), s.configMaxThreads());
        Component threadLine = s.effectiveMaxThreads() <= 1
                ? tr("config.threads_locked", curThreads)
                : tr("config.threads_label", curThreads, s.effectiveMaxThreads());
        g.drawString(font, threadLine, 10, 120, 0xFF79C0FF, false);

        String lockText = s.configLockedRecipeId().isEmpty() ? I18n.get(guiKey("value.unlocked")) : s.configLockedRecipeId();
        g.drawString(font, tr("config.locked_recipe", lockText), 10, 180, 0xFF8B949E, false);
        g.drawString(font, tr("config.server_clamp_note"), 10, 194, 0xFF6E7681, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }
}
