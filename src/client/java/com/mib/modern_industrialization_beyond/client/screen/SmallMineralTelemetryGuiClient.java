package com.mib.modern_industrialization_beyond.client.screen;

import aztech.modern_industrialization.client.machines.gui.ClientComponentRenderer;
import aztech.modern_industrialization.client.machines.gui.GuiComponentClient;
import aztech.modern_industrialization.client.machines.gui.MachineScreen;
import aztech.modern_industrialization.inventory.SlotGroup;
import aztech.modern_industrialization.machines.gui.GuiComponent;
import aztech.modern_industrialization.util.Rectangle;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMachineType;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMachineUpgradeItem;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMachineUpgradeType;
import com.mib.modern_industrialization_beyond.smallmachine.SmallMineralTelemetryGuiComponent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Native MI {@link GuiComponentClient} renderer that integrates MIB's machine-specific telemetry
 * and single-block specialization module slot directly into Modern Industrialization's native
 * {@link MachineScreen} (exact MI steel palette, native slot atlas, JEI exclusion box, and rich tooltips).
 */
public final class SmallMineralTelemetryGuiClient
        extends GuiComponentClient<SmallMineralTelemetryGuiComponent.Params, SmallMineralTelemetryGuiComponent.Data> {

    private static final int SIDE_BOX_X = -25;
    private static final int SIDE_BOX_Y = 11;
    private static final int SIDE_BOX_W = 25;
    private static final int SIDE_BOX_H = 30;

    private Slot specSlot;

    public SmallMineralTelemetryGuiClient(
            SmallMineralTelemetryGuiComponent.Params params,
            SmallMineralTelemetryGuiComponent.Data data) {
        super(params, data);
    }

    @Override
    public void setupMenu(GuiComponent.MenuFacade menu) {
        SimpleContainer clientContainer = new SimpleContainer(1);
        this.specSlot = new Slot(
                clientContainer,
                0,
                SmallMineralTelemetryGuiComponent.SPEC_SLOT_X,
                SmallMineralTelemetryGuiComponent.SPEC_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof SmallMachineUpgradeItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        };
        menu.addSlotToMenu(this.specSlot, SlotGroup.UPGRADES);
    }

    @Override
    public ClientComponentRenderer createRenderer(MachineScreen screen) {
        return new ClientComponentRenderer() {
            @Override
            public void renderBackground(GuiGraphics g, int leftPos, int topPos) {
                Font font = Minecraft.getInstance().font;
                SmallMachineType type = SmallMachineType.byOrdinal(params.machineTypeOrdinal());

                // 1. Left MI-native steel side-tab housing the MIB Specialization Module slot
                int sx = leftPos + SIDE_BOX_X;
                int sy = topPos + SIDE_BOX_Y;
                g.fill(sx, sy, sx + SIDE_BOX_W, sy + SIDE_BOX_H, 0xFFC6C6C6);
                // Crisp MI-style light/dark bevel border (left, top, bottom; joins main panel cleanly on right)
                g.fill(sx, sy, sx + SIDE_BOX_W, sy + 1, 0xFFFFFFFF);
                g.fill(sx, sy, sx + 1, sy + SIDE_BOX_H, 0xFFFFFFFF);
                g.fill(sx, sy + SIDE_BOX_H - 1, sx + SIDE_BOX_W, sy + SIDE_BOX_H, 0xFF555555);
                // Native MI slot socket from MachineScreen.SLOT_ATLAS
                g.blit(MachineScreen.SLOT_ATLAS,
                        leftPos + SmallMineralTelemetryGuiComponent.SPEC_SLOT_X - 1,
                        topPos + SmallMineralTelemetryGuiComponent.SPEC_SLOT_Y - 1,
                        0, 0, 18, 18);
                // Subtle gold indicator pip above slot when an MIB specialization upgrade is active
                int pipCol = data.upgradeOrdinal() >= 0 ? 0xFFD97706 : 0xFF7A7A7A;
                g.fill(sx + 5, sy + 3, sx + SIDE_BOX_W - 4, sy + 5, pipCol);

                // 2. Native MI-styled recessed telemetry strip inside main steel panel
                int bx = leftPos + params.barX();
                int by = topPos + params.barY();
                int bw = params.barWidth();
                int bh = 13;
                g.fill(bx, by, bx + bw, by + bh, 0xFF8B8B8B);
                g.fill(bx, by, bx + bw, by + 1, 0xFF373737);
                g.fill(bx, by, bx + 1, by + bh, 0xFF373737);
                g.fill(bx + 1, by + bh - 1, bx + bw, by + bh, 0xFFFFFFFF);
                g.fill(bx + bw - 1, by + 1, bx + bw, by + bh, 0xFFFFFFFF);
                g.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, 0xFF2B313B);

                // Status LED dot
                int ledColor = data.active() ? 0xFF4ADE80 : 0xFF94A3B8;
                g.fill(bx + 4, by + 4, bx + 8, by + 9, ledColor);

                // Concise machine-specific telemetry summary line
                String line = buildCompactTelemetryLine(type, data);
                if (font.width(line) > bw - 14) {
                    line = font.plainSubstrByWidth(line, Math.max(8, bw - 20)) + "..";
                }
                g.drawString(font, line, bx + 11, by + 3, 0xFFE2E8F0, false);
            }

            @Override
            public boolean renderTooltip(MachineScreen screen, Font font, GuiGraphics g, int x, int y, int cursorX, int cursorY) {
                int bx = x + params.barX();
                int by = y + params.barY();
                int bw = params.barWidth();
                if (cursorX >= bx && cursorX <= bx + bw && cursorY >= by && cursorY <= by + 13) {
                    SmallMachineType type = SmallMachineType.byOrdinal(params.machineTypeOrdinal());
                    List<Component> lines = buildDetailedTooltip(type, data);
                    g.renderComponentTooltip(font, lines, cursorX, cursorY);
                    return true;
                }
                int slotX = x + SmallMineralTelemetryGuiComponent.SPEC_SLOT_X - 1;
                int slotY = y + SmallMineralTelemetryGuiComponent.SPEC_SLOT_Y - 1;
                boolean specEmpty = specSlot != null ? !specSlot.hasItem() : data.upgradeOrdinal() < 0;
                if (cursorX >= slotX && cursorX <= slotX + 18 && cursorY >= slotY && cursorY <= slotY + 18
                        && specEmpty) {
                    List<Component> lines = List.of(
                            Component.translatable("gui." + MIB.ID + ".small_machine.upgrade_slot")
                                    .withStyle(ChatFormatting.GOLD),
                            Component.translatable("tooltip." + MIB.ID + ".small_upgrade.boundary")
                                    .withStyle(ChatFormatting.GRAY));
                    g.renderComponentTooltip(font, lines, cursorX, cursorY);
                    return true;
                }
                return false;
            }

            @Override
            public void addExtraBoxes(List<Rectangle> rectangles, int leftPos, int topPos) {
                rectangles.add(new Rectangle(leftPos + SIDE_BOX_X, topPos + SIDE_BOX_Y, SIDE_BOX_W, SIDE_BOX_H));
            }
        };
    }

    private static String buildCompactTelemetryLine(SmallMachineType type, SmallMineralTelemetryGuiComponent.Data d) {
        String key = "gui." + MIB.ID + ".telemetry." + type.id() + ".bar";
        String base = Component.translatable(key, d.primaryMetric(), d.secondaryMetric()).getString();
        if (d.byproductBonusPct() > 0) {
            base += " | +" + d.byproductBonusPct() + "%BYP";
        } else if (d.energySavingsPct() > 0) {
            base += " | -" + d.energySavingsPct() + "%EU";
        } else if (d.autoExtractActive()) {
            base += " | AUTO";
        }
        return base;
    }

    private static List<Component> buildDetailedTooltip(SmallMachineType type, SmallMineralTelemetryGuiComponent.Data d) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui." + MIB.ID + ".telemetry." + type.id() + ".title")
                .withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("gui." + MIB.ID + ".telemetry." + type.id() + ".detail",
                d.primaryMetric(), d.secondaryMetric()).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("gui." + MIB.ID + ".telemetry.common_stats",
                d.currentEuPerTick(), d.effectiveMaxEu(), d.completedCycles()).withStyle(ChatFormatting.WHITE));
        if (d.upgradeOrdinal() >= 0 && d.upgradeOrdinal() < SmallMachineUpgradeType.values().length) {
            SmallMachineUpgradeType up = SmallMachineUpgradeType.values()[d.upgradeOrdinal()];
            lines.add(Component.translatable("item." + MIB.ID + "." + up.id()).withStyle(ChatFormatting.GREEN));
            lines.add(Component.translatable("tooltip." + MIB.ID + "." + up.id() + ".summary")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("gui." + MIB.ID + ".small_machine.single_thread")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }
}
