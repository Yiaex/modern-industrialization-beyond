package com.mib.modern_industrialization_beyond.client.ae2;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.Icon;
import appeng.client.gui.style.StyleManager;
import appeng.client.gui.widgets.IconButton;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.integration.ae2.C2SPatternHatchActionPacket;
import com.mib.modern_industrialization_beyond.integration.ae2.C2SPatternHatchActionPacket.Action;
import com.mib.modern_industrialization_beyond.integration.ae2.MEPatternHatchMenu;
import com.mib.modern_industrialization_beyond.integration.ae2.PatternHatchSnapshot;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class PatternProviderHatchScreen extends AEBaseScreen<MEPatternHatchMenu> {
    private int selectedSlot;
    private EditBox priority;
    private Button apply, previous, next;
    private boolean editing;

    public PatternProviderHatchScreen(MEPatternHatchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, StyleManager.loadStyleDoc("/screens/pattern_provider.json"));
        selectedSlot = menu.getInitialSlot();
        toolbar(() -> Icon.PRIORITY, () -> tr("priority", snapshot().priority()), "priority_hint", this::toggleEditor);
        toolbar(() -> snapshot().terminalVisible() ? Icon.PATTERN_ACCESS_SHOW : Icon.PATTERN_ACCESS_HIDE,
                () -> tr(snapshot().terminalVisible() ? "visible" : "hidden"), "terminal_hint",
                () -> send(Action.SET_TERMINAL_VISIBLE, snapshot().terminalVisible() ? 0 : 1));
        toolbar(() -> snapshot().waitForReturn() ? Icon.BLOCKING_MODE_YES : Icon.BLOCKING_MODE_NO,
                () -> tr(snapshot().waitForReturn() ? "wait_on" : "wait_off"), "wait_hint",
                () -> send(Action.SET_WAIT_FOR_RETURN, snapshot().waitForReturn() ? 0 : 1));
    }

    private PatternHatchSnapshot snapshot() {
        return menu.getClientSnapshot();
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("gui." + MIB.ID + ".provider." + key, args);
    }

    private void toolbar(Supplier<Icon> icon, Supplier<Component> caption, String hint, Runnable action) {
        var button = new IconButton(b -> action.run()) {
            @Override protected Icon getIcon() { return icon.get(); }
            @Override public List<Component> getTooltipMessage() { return List.of(caption.get(), tr(hint)); }
            @Override public Component getMessage() { return caption.get(); }
        };
        addToLeftToolbar(button);
    }

    private void send(Action action, int value) {
        PacketDistributor.sendToServer(new C2SPatternHatchActionPacket(menu.containerId, action, value, 0, 0, 0));
    }

    @Override
    protected void init() {
        super.init();
        priority = addRenderableWidget(new EditBox(font, leftPos + 8, topPos + 65, 68, 16, tr("priority_name")));
        priority.setMaxLength(11);
        priority.setFilter(s -> s.matches("-?[0-9]{0,10}"));
        apply = addRenderableWidget(Button.builder(tr("apply"), b -> applyPriority())
                .bounds(leftPos + 79, topPos + 65, 30, 16).build());
        addRenderableWidget(Button.builder(tr("manage"), b -> send(Action.SWITCH_VIEW, selectedSlot))
                .bounds(leftPos + 114, topPos + 65, 54, 16).build());
        previous = addRenderableWidget(Button.builder(Component.literal("<"), b -> page(-1))
                .bounds(leftPos + 117, topPos + 17, 14, 13).build());
        next = addRenderableWidget(Button.builder(Component.literal(">"), b -> page(1))
                .bounds(leftPos + 154, topPos + 17, 14, 13).build());
        editing = false;
        updateControls();
    }

    private void page(int delta) {
        menu.setCurrentPage(menu.getCurrentPage() + delta);
        selectedSlot = menu.getCurrentPage() * MEPatternHatchMenu.SLOTS_PER_PAGE;
    }

    private void toggleEditor() {
        editing = !editing;
        updateControls();
        if (editing) {
            priority.setValue(Integer.toString(snapshot().priority()));
            setFocused(priority);
            priority.setHighlightPos(0);
        } else {
            setFocused(null);
        }
    }

    private Integer enteredPriority() {
        try {
            return Integer.valueOf(priority.getValue());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void applyPriority() {
        var value = enteredPriority();
        if (value != null) {
            send(Action.SET_PRIORITY, value);
            toggleEditor();
        }
    }

    private void updateControls() {
        priority.setVisible(editing);
        apply.visible = editing;
        apply.active = editing && enteredPriority() != null;
        previous.visible = next.visible = menu.getTotalPages() > 1;
        previous.active = menu.getCurrentPage() > 0;
        next.active = menu.getCurrentPage() + 1 < menu.getTotalPages();
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        int first = menu.getCurrentPage() * MEPatternHatchMenu.SLOTS_PER_PAGE + 1;
        setTextContent("dialog_title", Component.literal(font.plainSubstrByWidth(title.getString(), 160)));
        setTextContent("interface_config", tr("range", first, first + 8));
        setTextContent("interface_stored_items", tr("range", first + 9, first + 17));
        updateControls();
    }

    @Override
    public void drawFG(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
        super.drawFG(g, x, y, mouseX, mouseY);
        var s = snapshot();
        var status = tr(s.waitingForReturn() ? "waiting" : !s.gridPowered() ? "offline" : s.channelActive() ? "online" : "no_channel");
        g.drawString(font, status, 8, 20, s.waitingForReturn() ? 0x765400 : s.gridPowered() && s.channelActive() ? 0x245B27 : 0x793931, false);
        if (menu.getTotalPages() > 1) {
            String pages = (menu.getCurrentPage() + 1) + "/" + menu.getTotalPages();
            g.drawString(font, pages, 142 - font.width(pages) / 2, 20, 0x404040, false);
        }
        if (!editing) g.drawString(font, tr("priority", s.priority()), 8, 69, 0x404040, false);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        for (int i = menu.getCurrentPage() * MEPatternHatchMenu.SLOTS_PER_PAGE;
                i < (menu.getCurrentPage() + 1) * MEPatternHatchMenu.SLOTS_PER_PAGE; i++) {
            var slot = menu.getSlot(i);
            if (isHovering(slot.x, slot.y, 16, 16, x, y)) {
                selectedSlot = i;
                break;
            }
        }
        boolean wasEditing = editing;
        boolean handled = super.mouseClicked(x, y, button);
        if (!wasEditing && editing) setFocused(priority);
        return handled;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (editing) {
            if (key == GLFW.GLFW_KEY_ESCAPE) { toggleEditor(); return true; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { applyPriority(); return true; }
            if (priority.isFocused() && key != GLFW.GLFW_KEY_TAB) {
                priority.keyPressed(key, scan, mods);
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }
}
