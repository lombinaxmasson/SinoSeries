package games.moegirl.sinocraft.sinobrush.gui.widget;

import games.moegirl.sinocraft.sinobrush.SBRConstants;
import games.moegirl.sinocraft.sinobrush.client.BrushStroke;
import games.moegirl.sinocraft.sinobrush.client.DrawingRenderer;
import games.moegirl.sinocraft.sinobrush.drawing.MutableDrawing;
import games.moegirl.sinocraft.sinobrush.gui.screen.BrushScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import org.lwjgl.glfw.GLFW;

public class CanvasWidget extends AbstractWidget {

    private final BrushScreen screen;
    private MutableDrawing drawing;
    private BrushStroke stroke;
    private int strokeButton = -1;
    private int capturedButtons;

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

    @Override
    protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        DrawingRenderer.renderInGui(guiGraphics, getX(), getY(), getWidth(), getHeight(), getDrawing(), partialTick);

        if (!this.active) {
            guiGraphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), FastColor.ARGB32.color(64, 200, 200, 200));
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isValidClickButton(button) || !isMouseOver(mouseX, mouseY)) {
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

        if (stroke != null) {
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
        return button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
    }

    public void cancelStroke() {
        stroke = null;
    }

    private void sampleStroke(double mouseX, double mouseY) {
        stroke.sample(getCanvasX(mouseX), getCanvasY(mouseY), System.nanoTime());
    }

    private byte pickColor(double mouseX, double mouseY) {
        return drawing.getPixel((int) Math.floor(getCanvasX(mouseX)), (int) Math.floor(getCanvasY(mouseY)));
    }

    private double getCanvasX(double mouseX) {
        return (mouseX - getX()) * drawing.getWidth() / getWidth();
    }

    private double getCanvasY(double mouseY) {
        return (mouseY - getY()) * drawing.getHeight() / getHeight();
    }
}
