package com.mib.modern_industrialization_beyond.client.integration.jei;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/** A press in a viewport owns the entire left-button gesture. */
// Adapted from Yiaex/multiblock-viewer (MIT); see project LICENSE.
final class PreviewMouse {
    private static final double DRAG_THRESHOLD_SQUARED = 16;
    private static final List<Viewport> viewports = new ArrayList<>();
    private static Screen screen;
    private static Gesture gesture;
    private static boolean ownsRelease;
    private static boolean installed;

    private PreviewMouse() {}

    @FunctionalInterface
    interface Selection {
        void select(double localX, double localY);
    }

    private record Viewport(MIBMultiblockJeiRecipe recipe, Object variant, boolean layered, int localX, int localY, int width, int height,
                            float left, float top, float right, float bottom, Selection selection) {
        boolean contains(double x, double y) {
            return x >= left && x < right && y >= top && y < bottom;
        }

        boolean sameView(Viewport other) {
            return other.recipe == recipe && other.variant == variant && other.layered == layered
                    && other.left == left && other.top == top && other.right == right && other.bottom == bottom;
        }
    }

    private static final class Gesture {
        final Viewport viewport;
        final double startX;
        final double startY;
        double x;
        double y;
        boolean dragging;

        Gesture(Viewport viewport, double x, double y) {
            this.viewport = viewport;
            this.startX = this.x = x;
            this.startY = this.y = y;
        }

        void move(double nextX, double nextY) {
            double dx = nextX - x;
            double dy = nextY - y;
            if (!dragging) {
                if (dx * dx + dy * dy < DRAG_THRESHOLD_SQUARED) {
                    return;
                }
                dragging = true;
            }
            var recipe = viewport.recipe;
            recipe.rotate((float) dx, (float) dy);
            x = nextX;
            y = nextY;
        }

        void release(double nextX, double nextY) {
            move(nextX, nextY);
            if (!dragging && viewport.contains(nextX, nextY)) {
                viewport.selection.select(viewport.localX + (nextX - viewport.left) * viewport.width
                                / (viewport.right - viewport.left),
                        viewport.localY + (nextY - viewport.top) * viewport.height / (viewport.bottom - viewport.top));
            }
        }
    }

    static void install() {
        if (installed) {
            return;
        }
        installed = true;
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.HIGHEST, PreviewMouse::mouseButton);
        bus.addListener(EventPriority.HIGHEST, PreviewMouse::mouseDragged);
        bus.addListener(PreviewMouse::beginFrame);
        bus.addListener(PreviewMouse::endFrame);
        bus.addListener(PreviewMouse::checkFocus);
        bus.addListener(PreviewMouse::close);
    }

    static void addViewport(MIBMultiblockJeiRecipe recipe, GuiGraphics graphics, int x, int y, int width, int height,
                            Selection selection) {
        var pose = graphics.pose().last().pose();
        var topLeft = pose.transformPosition(new Vector3f(x, y, 0));
        var bottomRight = pose.transformPosition(new Vector3f(x + width, y + height, 0));
        viewports.add(new Viewport(recipe, recipe.currentVariant(), recipe.singleLayerOnly(), x, y, width, height,
                topLeft.x, topLeft.y, bottomRight.x, bottomRight.y, selection));
    }

    static Optional<ITypedIngredient<?>> typedIngredientAt(double x, double y) {
        if (!(screen instanceof IRecipesGui) || Minecraft.getInstance().screen != screen) return Optional.empty();
        for (int i = viewports.size() - 1; i >= 0; i--) {
            var v = viewports.get(i);
            double localX = v.localX + (x - v.left) * v.width / (v.right - v.left);
            double localY = v.localY + (y - v.top) * v.height / (v.bottom - v.top);
            var hit = MIBMultiblockJeiCategory.ingredientAt(v.recipe, localX, localY);
            if (hit.isPresent()) return hit;
        }
        return Optional.empty();
    }

    private static void beginFrame(ScreenEvent.Render.Pre event) {
        if (screen != event.getScreen()) {
            gesture = null;
            screen = event.getScreen();
        }
        viewports.clear();
    }

    private static void endFrame(ScreenEvent.Render.Post event) {
        if (gesture != null) {
            if (!Minecraft.getInstance().isWindowActive() || viewports.stream().noneMatch(gesture.viewport::sameView)) {
                gesture = null;
            }
        }
    }

    private static void mouseDragged(ScreenEvent.MouseDragged.Pre event) {
        if (!ownsRelease || event.getMouseButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return;
        }
        event.setCanceled(true);
        if (gesture != null && event.getScreen() == screen && Minecraft.getInstance().isWindowActive()) {
            gesture.move(event.getMouseX(), event.getMouseY());
        }
    }

    private static void close(ScreenEvent.Closing event) {
        if (screen == event.getScreen()) {
            reset();
        }
    }

    private static void checkFocus(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (gesture != null && (!minecraft.isWindowActive() || minecraft.screen != screen)) {
            gesture = null;
        }
    }

    static void reset() {
        // The original press was consumed. Still consume its eventual release after cancellation.
        gesture = null;
        screen = null;
        viewports.clear();
    }

    private static void mouseButton(InputEvent.MouseButton.Pre event) {
        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return;
        }
        if (event.getAction() == GLFW.GLFW_RELEASE && ownsRelease) {
            event.setCanceled(true);
            ownsRelease = false;
            var ended = gesture;
            gesture = null;
            var minecraft = Minecraft.getInstance();
            if (ended != null && minecraft.screen == screen && minecraft.isWindowActive()
                    && viewports.stream().anyMatch(ended.viewport::sameView)) {
                ended.release(mouseX(), mouseY());
            }
            return;
        }
        if (event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        gesture = null;
        ownsRelease = false;
        var minecraft = Minecraft.getInstance();
        if (minecraft.screen != screen || minecraft.getOverlay() != null || !minecraft.isWindowActive()) {
            return;
        }
        double x = mouseX();
        double y = mouseY();
        for (int i = viewports.size() - 1; i >= 0; i--) {
            var viewport = viewports.get(i);
            if (viewport.contains(x, y)) {
                gesture = new Gesture(viewport, x, y);
                ownsRelease = true;
                event.setCanceled(true);
                break;
            }
        }
    }

    private static double mouseX() {
        var minecraft = Minecraft.getInstance();
        var window = minecraft.getWindow();
        return minecraft.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
    }

    private static double mouseY() {
        var minecraft = Minecraft.getInstance();
        var window = minecraft.getWindow();
        return minecraft.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
    }
}
