package games.moegirl.sinocraft.sinobrush.gui.widget;

import games.moegirl.sinocraft.sinobrush.SBRConstants;
import games.moegirl.sinocraft.sinobrush.client.BrushStroke;
import games.moegirl.sinocraft.sinobrush.client.DrawingRenderer;
import games.moegirl.sinocraft.sinobrush.drawing.MutableDrawing;
import games.moegirl.sinocraft.sinobrush.gui.menu.BrushMenu;
import games.moegirl.sinocraft.sinobrush.gui.screen.BrushScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import org.lwjgl.glfw.GLFW;

public class CanvasWidget extends AbstractWidget {

    private static final double ZOOM_STEP = 1.5;
    private static final double MAX_ZOOM = 8;

    private final BrushScreen screen;
    private MutableDrawing drawing;
    private BrushStroke stroke;
    private int strokeButton = -1;
    private int capturedButtons;
    private boolean strokeInViewport;
    private double lastStrokeX;
    private double lastStrokeY;
    private double zoom = 1;
    private double offsetX;
    private double offsetY;

    public CanvasWidget(BrushScreen screen, int x, int y, int width, int height) {
        super(x, y, width, height, Component.empty());
        this.screen = screen;
        int size = SBRConstants.XUAN_PAPER_BASE_LENGTH;
        this.drawing = new MutableDrawing(size, size);
    }

    public MutableDrawing getDrawing() {
        return drawing;
    }

    public void setDrawing(MutableDrawing drawing) {
        cancelStroke();
        this.drawing = drawing;
    }

    public void restoreView(CanvasWidget previous) {
        zoom = previous.zoom;
        moveView(previous.offsetX * getWidth() / previous.getWidth(),
                previous.offsetY * getHeight() / previous.getHeight());
    }

    public void zoomAt(double mouseX, double mouseY, double scroll) {
        double newZoom = Math.clamp(zoom * Math.pow(ZOOM_STEP, scroll), 1, MAX_ZOOM);
        if (newZoom == zoom) {
            return;
        }

        cancelStroke();
        double localX = mouseX - getX();
        double localY = mouseY - getY();
        double ratio = newZoom / zoom;
        zoom = newZoom;
        moveView(localX - (localX - offsetX) * ratio, localY - (localY - offsetY) * ratio);
    }

    public void resetView() {
        cancelStroke();
        zoom = 1;
        moveView(0, 0);
    }

    private void moveView(double x, double y) {
        offsetX = Math.clamp(x, getWidth() * (1 - zoom), 0);
        offsetY = Math.clamp(y, getHeight() * (1 - zoom), 0);
    }

    public boolean containsPoint(double mouseX, double mouseY) {
        return mouseX >= getX() && mouseX < getRight() && mouseY >= getY() && mouseY < getBottom();
    }

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int paperGridSize = screen.getMenu().isWritingDesk() ? BrushMenu.DESK_PAPER_GRID_SIZE : 1;
        DrawingRenderer.renderInGui(guiGraphics, new ScreenRectangle(getX(), getY(), getWidth(), getHeight()),
                offsetX, offsetY, zoom, drawing, paperGridSize);

        if (!this.active) {
            guiGraphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), FastColor.ARGB32.color(64, 200, 200, 200));
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible || !isValidClickButton(button) || !containsPoint(mouseX, mouseY)) {
            return false;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            cancelStroke();
            capturedButtons |= 1 << button;
            return true;
        }

        if (!active || capturesButton(GLFW.GLFW_MOUSE_BUTTON_MIDDLE)) {
            return false;
        }

        var profile = screen.getMenu().getBrushProfile();
        if (profile == null) {
            return false;
        }

        capturedButtons |= 1 << button;
        if (strokeButton != -1 && strokeButton != button) {
            return true;
        }

        strokeButton = button;
        playDownSound(Minecraft.getInstance().getSoundManager());
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && Screen.hasAltDown()) {
            cancelStroke();
            screen.selectColor(pickColor(mouseX, mouseY));
            return true;
        }

        int color = button == GLFW.GLFW_MOUSE_BUTTON_RIGHT ? 0 : screen.getSelectedColor();
        stroke = new BrushStroke(drawing, profile, color);
        sampleStroke(mouseX, mouseY);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!capturesButton(button)) {
            return false;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            moveView(offsetX + dragX, offsetY + dragY);
        } else if (button == strokeButton && stroke != null) {
            sampleStroke(mouseX, mouseY);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!capturesButton(button)) {
            return false;
        }

        capturedButtons &= ~(1 << button);
        if (button == strokeButton) {
            if (stroke != null) {
                sampleStroke(mouseX, mouseY);
                stroke.finish();
                cancelStroke();
            }
            strokeButton = -1;
        }
        return true;
    }

    private boolean capturesButton(int button) {
        return isValidClickButton(button) && (capturedButtons & (1 << button)) != 0;
    }

    @Override
    protected boolean isValidClickButton(int button) {
        return button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT
                || button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
    }

    public void cancelStroke() {
        stroke = null;
        strokeInViewport = false;
    }

    private void sampleStroke(double mouseX, double mouseY) {
        long now = System.nanoTime();
        if (containsPoint(mouseX, mouseY)) {
            stroke.sample(getCanvasX(mouseX), getCanvasY(mouseY), now);
            lastStrokeX = mouseX;
            lastStrokeY = mouseY;
            strokeInViewport = true;
        } else if (strokeInViewport) {
            // End the segment at the visible edge, even when the paper continues beyond it.
            double fraction = Math.min(exitFraction(lastStrokeX, mouseX, getX(), getRight()),
                    exitFraction(lastStrokeY, mouseY, getY(), getBottom()));
            double edgeX = lastStrokeX + (mouseX - lastStrokeX) * fraction;
            double edgeY = lastStrokeY + (mouseY - lastStrokeY) * fraction;
            stroke.sample(getCanvasX(edgeX), getCanvasY(edgeY), now);
            stroke.breakSegment();
            strokeInViewport = false;
        }
    }

    private static double exitFraction(double from, double to, int min, int max) {
        if (to < min) {
            return (min - from) / (to - from);
        }
        if (to >= max) {
            return (max - from) / (to - from);
        }
        return 1;
    }

    private byte pickColor(double mouseX, double mouseY) {
        return drawing.getPixel((int) Math.floor(getCanvasX(mouseX)), (int) Math.floor(getCanvasY(mouseY)));
    }

    private double getCanvasX(double mouseX) {
        return (mouseX - getX() - offsetX) / DrawingRenderer.getGuiPixelSize(getWidth(), drawing.getWidth(), zoom);
    }

    private double getCanvasY(double mouseY) {
        return (mouseY - getY() - offsetY) / DrawingRenderer.getGuiPixelSize(getHeight(), drawing.getHeight(), zoom);
    }
}
