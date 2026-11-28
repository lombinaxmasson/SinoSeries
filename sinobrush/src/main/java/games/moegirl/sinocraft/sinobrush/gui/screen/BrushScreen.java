package games.moegirl.sinocraft.sinobrush.gui.screen;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.serialization.JsonOps;
import games.moegirl.sinocraft.sinobrush.SBRConstants;
import games.moegirl.sinocraft.sinobrush.SinoBrush;
import games.moegirl.sinocraft.sinobrush.drawing.MutableDrawing;
import games.moegirl.sinocraft.sinobrush.gui.menu.BrushMenu;
import games.moegirl.sinocraft.sinobrush.gui.widget.CanvasWidget;
import games.moegirl.sinocraft.sinobrush.network.C2SSaveDrawPacket;
import games.moegirl.sinocraft.sinobrush.network.S2CDrawResultPacket;
import games.moegirl.sinocraft.sinobrush.utility.CanvasStashHelper;
import games.moegirl.sinocraft.sinobrush.utility.ColorHelper;
import games.moegirl.sinocraft.sinocore.gui.AbstractWidgetScreen;
import games.moegirl.sinocraft.sinocore.gui.widgets.component.EditBoxWidget;
import games.moegirl.sinocraft.sinocore.gui.widgets.component.ImageButtonWidget;
import games.moegirl.sinocraft.sinocore.gui.widgets.entry.RectEntry;
import games.moegirl.sinocraft.sinocore.network.NetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FastColor;
import net.minecraft.world.ContainerListener;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

public class BrushScreen extends AbstractWidgetScreen<BrushMenu> {

    private Button btnBrush;
    private final ImageButtonWidget[] colorButtons = new ImageButtonWidget[16];

    private EditBoxWidget title;
    private CanvasWidget canvas;
    private ContainerListener containerListener;

    private boolean isSaving = false;
    private int selectedColor = 15;

    public BrushScreen(BrushMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void init() {
        var previousCanvas = canvas;
        var previousTitle = title;
        super.init();
        LocalPlayer player = Minecraft.getInstance().player;
        assert player != null;
        addButton("button_clear", this::clearCanvas);
        btnBrush = addButton("button_brush", this::saveCanvas);
        addButton("button_save", this::saveCanvasToPng);
        addButton("button_copy", this::copyCanvas).setOnRightClick(this::pasteCanvas);
        colorButtons[0] = addButton("button_color_0", btn -> selectColor(0));
        colorButtons[1] = addButton("button_color_1", btn -> selectColor(1));
        colorButtons[2] = addButton("button_color_2", btn -> selectColor(2));
        colorButtons[3] = addButton("button_color_3", btn -> selectColor(3));
        colorButtons[4] = addButton("button_color_4", btn -> selectColor(4));
        colorButtons[5] = addButton("button_color_5", btn -> selectColor(5));
        colorButtons[6] = addButton("button_color_6", btn -> selectColor(6));
        colorButtons[7] = addButton("button_color_7", btn -> selectColor(7));
        colorButtons[8] = addButton("button_color_8", btn -> selectColor(8));
        colorButtons[9] = addButton("button_color_9", btn -> selectColor(9));
        colorButtons[10] = addButton("button_color_10", btn -> selectColor(10));
        colorButtons[11] = addButton("button_color_11", btn -> selectColor(11));
        colorButtons[12] = addButton("button_color_12", btn -> selectColor(12));
        colorButtons[13] = addButton("button_color_13", btn -> selectColor(13));
        colorButtons[14] = addButton("button_color_14", btn -> selectColor(14));
        colorButtons[15] = addButton("button_color_15", btn -> selectColor(15));
        title = addEditBox("file_name");
        title.setMaxLength(SBRConstants.MAX_DRAWING_TITLE_LENGTH);

        var rect = (RectEntry) widgets.getWidget("canvas");
        canvas = new CanvasWidget(this, rect.getX() + leftPos, rect.getY() + topPos, rect.getWidth(), rect.getHeight());

        addFitViewButton();
        addRenderableWidget(canvas);
        selectColor(selectedColor);

        if (containerListener != null) {
            menu.container.removeListener(containerListener);
        }
        containerListener = container -> updateCanvasMaterials();
        menu.container.addListener(containerListener);

        if (previousCanvas != null) {
            canvas.setDrawing(previousCanvas.getDrawing());
            canvas.restoreView(previousCanvas);
            title.setValue(previousTitle.getValue());
        } else {
            var drawing = CanvasStashHelper.unstashCanvas(Minecraft.getInstance(), menu.isWritingDesk());
            if (drawing != null) {
                canvas.getDrawing().setWidth(drawing.getWidth());
                canvas.getDrawing().setHeight(drawing.getHeight());
                canvas.getDrawing().setPixels(drawing.getPixels());
            }
        }

        btnBrush.active = !isSaving;
        updateCanvasMaterials();
    }

    private void addFitViewButton() {
        var button = Button.builder(Component.translatable(SBRConstants.Translation.GUI_BRUSH_FIT_VIEW),
                        ignored -> canvas.resetView())
                .tooltip(Tooltip.create(Component.translatable(SBRConstants.Translation.GUI_BRUSH_VIEW_CONTROLS)));
        if (widgets.containsWidget("fit_view") && widgets.getWidget("fit_view") instanceof RectEntry bounds) {
            button.bounds(leftPos + bounds.getX(), topPos + bounds.getY(), bounds.getWidth(), bounds.getHeight());
        } else {
            button.bounds(leftPos + imageWidth - 34, topPos + 8, 32, 20);
        }
        addRenderableWidget(button.build());
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        super.renderBg(guiGraphics, partialTick, mouseX, mouseY);
        if (menu.isWritingDesk()) {
            for (var slot : menu.slots) {
                if (!isPaperSlot(slot)) {
                    continue;
                }

                int x = leftPos + slot.x;
                int y = topPos + slot.y;
                guiGraphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF37332E);
                guiGraphics.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
                guiGraphics.fill(x + 16, y, x + 17, y + 17, 0xFFDCDCDC);
                guiGraphics.fill(x, y + 16, x + 16, y + 17, 0xFFDCDCDC);
            }
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderTooltip(guiGraphics, mouseX, mouseY);
        if (menu.isWritingDesk() && hoveredSlot != null && isPaperSlot(hoveredSlot)
                && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            guiGraphics.renderTooltip(font, Component.translatable(SBRConstants.Translation.GUI_BRUSH_DESK_PAPER_HINT,
                    SBRConstants.DRAWING_MAX_LENGTH), mouseX, mouseY);
        }
    }

    private boolean isPaperSlot(Slot slot) {
        int index = slot.getContainerSlot();
        return slot.container == menu.container && index >= BrushMenu.PAPER_SLOT && index < menu.getDrawSlot();
    }

    @Override
    public void removed() {
        if (containerListener != null) {
            menu.container.removeListener(containerListener);
            containerListener = null;
        }
        super.removed();
    }

    @Override
    public void onClose() {
        var drawing = new MutableDrawing();
        drawing.setWidth(canvas.getDrawing().getWidth());
        drawing.setHeight(canvas.getDrawing().getHeight());
        drawing.setPixels(canvas.getDrawing().getPixels());
        CanvasStashHelper.stashCanvas(Minecraft.getInstance(), drawing, menu.isWritingDesk());
        super.onClose();
    }

    private void updateCanvas(@Nullable BrushMenu.PaperLayout paper) {
        var drawing = canvas.getDrawing();
        boolean fitsPaper = paper != null && paper.matchesSize(drawing.getWidth(), drawing.getHeight());
        canvas.setPaperGrid(fitsPaper ? paper.columns() : 1, fitsPaper ? paper.rows() : 1);
        canvas.active = !isSaving && fitsPaper && menu.isDrawable();
        if (!canvas.active) {
            canvas.cancelStroke();
        }
    }

    private void updateCanvasMaterials() {
        var drawing = canvas.getDrawing();
        var ink = menu.container.getItem(BrushMenu.INK_SLOT);
        if (!ink.isEmpty()) {
            int color = ColorHelper.getColor(ink);
            if (drawing.getInkColor() != color) {
                canvas.cancelStroke();
                drawing.setInkColor(color);
            }
        }

        var paper = menu.getPaperLayout();
        if (paper != null) {
            if (!paper.matchesSize(drawing.getWidth(), drawing.getHeight())
                    && (!menu.isWritingDesk() || !hasInkOutside(drawing, paper))) {
                canvas.resizeDrawing(paper.width(), paper.height());
            }
            if (drawing.getPaperColor() != paper.color()) {
                canvas.cancelStroke();
                drawing.setPaperColor(paper.color());
            }
        }

        updateCanvas(paper);
    }

    private static boolean hasInkOutside(MutableDrawing drawing, BrushMenu.PaperLayout paper) {
        for (int x = 0; x < drawing.getWidth(); x++) {
            int firstOutsideRow = x < paper.width() ? paper.height() : 0;
            for (int y = firstOutsideRow; y < drawing.getHeight(); y++) {
                if (drawing.getPixel(x, y) != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    public int getSelectedColor() {
        return selectedColor;
    }

    private void clearCanvas(Button button) {
        canvas.cancelStroke();
        canvas.getDrawing().clear();
        updateCanvasMaterials();
    }

    private void saveCanvas(Button button) {
        var drawing = canvas.getDrawing();
        if (menu.isWritingDesk() && menu.hasPaper()) {
            var paper = menu.getPaperLayout();
            if (paper == null || !paper.matchesSize(drawing.getWidth(), drawing.getHeight())) {
                sendMessage(Component.translatable(SBRConstants.Translation.GUI_BRUSH_SAVE_FAILED_INVALID_DESK_PAPER), false);
                return;
            }
        }
        String name = title.getValue();
        drawing.setTitle(name);
        var packet = new C2SSaveDrawPacket(name, drawing.getWidth(), drawing.getHeight(), drawing.getPixels().clone());
        NetworkManager.sendToServer(packet);
        beginSaving();
    }

    private void saveCanvasToPng(Button button) {
        try {
            var saveTarget = prepareSaveFile(".png");
            if (!RenderSystem.isOnRenderThread()) {
                RenderSystem.recordRenderCall(() -> saveDrawFile(saveTarget));
            } else {
                saveDrawFile(saveTarget);
            }
        } catch (IOException e) {
            SinoBrush.LOGGER.error("BrushScreen downloadCanvas", e);
            sendErrorMessage(e.getMessage());
        }
    }

    private Path prepareSaveFile(String ext) throws IOException {
        if (!ext.startsWith(".")) {
            ext = "." + ext;
        }

        if (minecraft == null || minecraft.player == null) {
            throw new IOException("Player is not available");
        }
        var player = minecraft.player;
        var saveDir = new File(minecraft.gameDirectory, "sinoseries/sinobrush/drawings")
                .toPath().toAbsolutePath().normalize();
        Files.createDirectories(saveDir);
        var title = this.title.getValue();
        if (title.isBlank()) {
            title = "untitled";
        }
        var author = player.getName().getString();
        if (author.isBlank()) {
            author = "anonymous";
        }
        var fileName = sanitizeFileName(title) + "-" + sanitizeFileName(author) + "-"
                + Instant.now().getEpochSecond() + ext;
        var saveTarget = saveDir.resolve(fileName).normalize();
        if (!saveTarget.startsWith(saveDir)) {
            throw new IOException("Invalid file name: " + fileName);
        }
        Files.createFile(saveTarget);
        return saveTarget;
    }

    private static String sanitizeFileName(String name) {
        var sanitized = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        return sanitized.isEmpty() ? "_" : sanitized;
    }

    private void saveDrawFile(Path file) {
        var drawing = canvas.getDrawing();
        int width = drawing.getWidth();
        int height = drawing.getHeight();
        int[] colors = ColorHelper.getPaperPalette(drawing.getPaperColor(), drawing.getInkColor());
        for (int ink = 0; ink < colors.length; ink++) {
            colors[ink] = FastColor.ABGR32.fromArgb32(colors[ink]);
        }
        try (var image = new NativeImage(width, height, false)) {
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    image.setPixelRGBA(x, y, colors[drawing.getPixel(x, y)]);
                }
            }
            image.writeToFile(file);
        } catch (IOException ex) {
            throw new RuntimeException(ex);
        }
    }

    private void copyCanvas(Button button) {
        assert minecraft != null;
        try {
            minecraft.keyboardHandler.setClipboard(drawToString());
            sendMessage(Component.translatable(SBRConstants.Translation.GUI_BRUSH_CANVAS_COPIED), true);
        } catch (Exception e) {
            SinoBrush.LOGGER.error("BrushScreen copyCanvas", e);
            sendErrorMessage(e.getMessage());
        }
    }

    private void pasteCanvas(Button button) {
        assert minecraft != null;
        try {
            var str = minecraft.keyboardHandler.getClipboard();
            drawFromString(str);
            sendMessage(Component.translatable(SBRConstants.Translation.GUI_BRUSH_CANVAS_PASTED), true);
        } catch (Exception e) {
            SinoBrush.LOGGER.error("BrushScreen pasteCanvas", e);
            sendErrorMessage(e.getMessage());
        }
    }

    public void selectColor(int color) {
        for (ImageButtonWidget button : colorButtons) {
            button.active = true;
        }
        colorButtons[color].active = false;
        selectedColor = color;
    }

    public void handleServiceData(S2CDrawResultPacket.Status status) {
        if (isSaving) {
            switch (status) {
                case S2CDrawResultPacket.Status.SUCCEED: {
                    sendMessage(Component.translatable(SBRConstants.Translation.GUI_BRUSH_SAVE_SUCCESSFUL), true);
                    break;
                }
                case S2CDrawResultPacket.Status.FAILED_MISSING_PAPER: {
                    sendMessage(Component.translatable(SBRConstants.Translation.GUI_BRUSH_SAVE_FAILED_NO_PAPER), false);
                    break;
                }
                case S2CDrawResultPacket.Status.FAILED_MISSING_INK: {
                    sendMessage(Component.translatable(SBRConstants.Translation.GUI_BRUSH_SAVE_FAILED_NO_INK), false);
                    break;
                }
                case S2CDrawResultPacket.Status.FAILED_DRAW: {
                    sendMessage(Component.translatable(SBRConstants.Translation.GUI_BRUSH_SAVE_FAILED_OUTPUT_OCCUPIED), false);
                    break;
                }
                case S2CDrawResultPacket.Status.FAILED_MISSING_BRUSH: {
                    sendMessage(Component.translatable(SBRConstants.Translation.GUI_BRUSH_SAVE_FAILED_NO_BRUSH_ON_HAND), false);
                    break;
                }
                case S2CDrawResultPacket.Status.FAILED_INVALID_DESK_PAPER: {
                    sendMessage(Component.translatable(SBRConstants.Translation.GUI_BRUSH_SAVE_FAILED_INVALID_DESK_PAPER), false);
                    break;
                }
            }
            afterSaved();
        }
    }

    private void beginSaving() {
        isSaving = true;
        btnBrush.active = false;
        updateCanvas(menu.getPaperLayout());
    }

    private void afterSaved() {
        isSaving = false;
        btnBrush.active = true;
        updateCanvas(menu.getPaperLayout());
    }

    private void sendErrorMessage(String message) {
        sendMessage(Component.literal(message), false);
    }

    private void sendMessage(MutableComponent message, boolean ok) {
        assert minecraft != null;
        assert minecraft.player != null;
        message.withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED);
        minecraft.player.sendSystemMessage(message);
    }

    private String drawToString() {
        CompoundTag tag = canvas.getDrawing().writeToCompound(Minecraft.getInstance().level.registryAccess());
        return NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, tag).toString();
    }

    private void drawFromString(String value) {
        CompoundTag tag = (CompoundTag) JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, JsonParser.parseString(value));
        var drawing = new MutableDrawing();
        drawing.readFromCompound(tag, Minecraft.getInstance().level.registryAccess());
        canvas.setDrawing(drawing);
        updateCanvasMaterials();
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (canvas.mouseReleased(mouseX, mouseY, button)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                setDragging(false);
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return canvas.mouseDragged(mouseX, mouseY, button, dragX, dragY)
                || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && Screen.hasControlDown() && canvas.containsPoint(mouseX, mouseY)) {
            canvas.zoomAt(mouseX, mouseY, scrollY);
            return true;
        }

        if (canvas.isMouseOver(mouseX, mouseY)) {
            if (scrollY != 0) {
                int change = scrollY > 0 ? 1 : -1;
                selectColor(Math.floorMod(getSelectedColor() + change, colorButtons.length));
                return true;
            }
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (title.isFocused() && Minecraft.getInstance().options.keyInventory.matches(keyCode, scanCode)) {
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
