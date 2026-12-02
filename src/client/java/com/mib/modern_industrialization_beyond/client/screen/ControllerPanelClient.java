package com.mib.modern_industrialization_beyond.client.screen;

import aztech.modern_industrialization.MI;
import aztech.modern_industrialization.MIText;
import aztech.modern_industrialization.client.machines.gui.ClientComponentRenderer;
import aztech.modern_industrialization.client.machines.gui.GuiComponentClient;
import aztech.modern_industrialization.client.machines.gui.MachineScreen;
import aztech.modern_industrialization.machines.guicomponents.CraftingMultiblockGui;
import aztech.modern_industrialization.util.TextHelper;
import com.mib.modern_industrialization_beyond.MIB;
import com.mib.modern_industrialization_beyond.machine.ControllerPanel;
import com.mib.modern_industrialization_beyond.network.C2SSwitchControllerView;
import com.mib.modern_industrialization_beyond.processing.PauseReason;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ControllerPanelClient extends GuiComponentClient<Unit, ControllerPanel.Status> implements ClientComponentRenderer {
    private static final ResourceLocation DISPLAY = MI.id("textures/gui/container/multiblock_info.png");

    public ControllerPanelClient(Unit params, ControllerPanel.Status status) { super(params, status); }

    private static Component tr(String key, Object... args) {
        return Component.translatable("gui." + MIB.ID + "." + key, args);
    }

    @Override public ClientComponentRenderer createRenderer(MachineScreen screen) { return this; }

    @Override
    public void addButtons(ButtonContainer buttons) {
        var caption = tr("controller.manage");
        buttons.addButton(112, 78, 51, 16, id -> PacketDistributor.sendToServer(new C2SSwitchControllerView(id)),
                () -> List.of(tr("controller.manage_hint")), (screen, button, g, mx, my, tick) -> {
                    var sprite = ResourceLocation.withDefaultNamespace(button.isHoveredOrFocused() ? "widget/button_highlighted" : "widget/button");
                    g.blitSprite(sprite, button.getX(), button.getY(), button.getWidth(), button.getHeight());
                    g.drawCenteredString(Minecraft.getInstance().font, caption, button.getX() + button.getWidth() / 2,
                            button.getY() + 4, 0xFFFFFF);
                });
    }

    @Override
    public void renderBackground(GuiGraphics g, int x, int y) {
        var font = Minecraft.getInstance().font;
        int w = CraftingMultiblockGui.W, h = CraftingMultiblockGui.H;
        g.blit(DISPLAY, x + CraftingMultiblockGui.X, y + CraftingMultiblockGui.Y, 0, 0, w, h, w, h);
        var structure = data.formed() ? MIText.MultiblockShapeValid.text() : MIText.MultiblockShapeInvalid.text();
        g.drawString(font, structure, x + 11, y + 23, data.formed() ? 0xDAF4CD : 0xFF9B88, false);
        var tier = data.tier().code();
        g.drawString(font, tier, x + 161 - font.width(tier), y + 23, 0xE5C783, false);
        var state = data.enabled() ? tr("state." + data.state().name().toLowerCase(Locale.ROOT)) : tr("value.off");
        if (data.enabled() && data.formed() && data.reason() != PauseReason.NONE) {
            state = tr("pause." + data.reason().name().toLowerCase(Locale.ROOT));
        }
        g.drawString(font, tr("status.state", state), x + 11, y + 37, 0xFFFFFF, false);
        g.drawString(font, tr("controller.power", TextHelper.getEuTextTick(data.power())), x + 11, y + 50, 0xFFFFFF, false);
        g.drawString(font, tr("controller.lanes", data.threads(), data.maxThreads(), data.parallel()), x + 11, y + 63, 0xC7D7DC, false);
        if (data.progressPercent() >= 0) {
            g.drawString(font, MIText.Progress.text(data.progressPercent() + "%"), x + 11, y + 77, 0xFFFFFF, false);
            g.fill(x + 11, y + 89, x + 104, y + 92, 0xFF20282B);
            g.fill(x + 11, y + 89, x + 11 + 93 * data.progressPercent() / 100, y + 92, 0xFF85BDA2);
        }
    }
}
