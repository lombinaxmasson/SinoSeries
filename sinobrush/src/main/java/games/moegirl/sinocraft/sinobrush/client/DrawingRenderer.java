package games.moegirl.sinocraft.sinobrush.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import games.moegirl.sinocraft.sinobrush.SinoBrush;
import games.moegirl.sinocraft.sinobrush.drawing.MutableDrawing;
import games.moegirl.sinocraft.sinobrush.item.component.Drawing;
import games.moegirl.sinocraft.sinobrush.utility.ColorHelper;
import games.moegirl.sinocraft.sinocore.utility.GLSwitcher;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ItemFrame;

public class DrawingRenderer {
    public static void renderInGui(GuiGraphics guiGraphics, ScreenRectangle viewport,
                                   double offsetX, double offsetY, double zoom, MutableDrawing drawing,
                                   int paperGridSize) {
        double x = viewport.left() + offsetX;
        double y = viewport.top() + offsetY;
        int width = drawing.getWidth();
        int height = drawing.getHeight();
        double pixelWidth = getGuiPixelSize(viewport.width(), width, zoom);
        double pixelHeight = getGuiPixelSize(viewport.height(), height, zoom);
        int firstColumn = Math.max(0, (int) Math.floor(-offsetX / pixelWidth));
        int lastColumn = Math.min(width, (int) Math.ceil((viewport.width() - offsetX) / pixelWidth));
        int firstRow = Math.max(0, (int) Math.floor(-offsetY / pixelHeight));
        int lastRow = Math.min(height, (int) Math.ceil((viewport.height() - offsetY) / pixelHeight));

        guiGraphics.enableScissor(viewport.left(), viewport.top(), viewport.right(), viewport.bottom());
        try {
            guiGraphics.fill(viewport.left(), viewport.top(), viewport.right(), viewport.bottom(),
                    ColorHelper.rgbToARGB(drawing.getPaperColor()));

            var matrix = guiGraphics.pose().last().pose();
            var buffer = guiGraphics.bufferSource().getBuffer(RenderType.guiOverlay());
            int inkColor = drawing.getInkColor();
            for (int i = firstColumn; i < lastColumn; i++) {
                float minX = (float) (x + i * pixelWidth);
                float maxX = (float) (x + (i + 1) * pixelWidth);
                for (int j = firstRow; j < lastRow; j++) {
                    var ink = drawing.getPixel(i, j);
                    if (ink == 0) {
                        continue;
                    }
                    float minY = (float) (y + j * pixelHeight);
                    float maxY = (float) (y + (j + 1) * pixelHeight);
                    var color = ColorHelper.pixelColorToARGB(ink, inkColor);
                    buffer.addVertex(matrix, minX, minY, 0).setColor(color);
                    buffer.addVertex(matrix, minX, maxY, 0).setColor(color);
                    buffer.addVertex(matrix, maxX, maxY, 0).setColor(color);
                    buffer.addVertex(matrix, maxX, minY, 0).setColor(color);
                }
            }
            guiGraphics.flush();

            for (int i = 1; i < paperGridSize; i++) {
                int seamX = (int) Math.round(x + i * width * pixelWidth / paperGridSize);
                int seamY = (int) Math.round(y + i * height * pixelHeight / paperGridSize);
                int seamColor = 0x30504840;
                if (seamX > viewport.left() && seamX < viewport.right()) {
                    guiGraphics.fill(seamX, viewport.top(), seamX + 1, viewport.bottom(), seamColor);
                }
                if (seamY > viewport.top() && seamY < viewport.bottom()) {
                    guiGraphics.fill(viewport.left(), seamY, viewport.right(), seamY + 1, seamColor);
                }
            }
        } finally {
            guiGraphics.disableScissor();
        }
    }

    public static double getGuiPixelSize(int guiSize, int pixelCount, double zoom) {
        return guiSize * zoom / pixelCount;
    }

    private static final float HANDHELD_PAPER_SIZE = 16;

    public static void renderInHand(PoseStack poseStack, MultiBufferSource bufferSource, int combinedLight,
                                    Drawing drawing) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        poseStack.scale(0.38F, 0.38F, 0.38F);
        poseStack.translate(-0.5D, -0.5D, 0);
        poseStack.scale(0.0625F, 0.0625F, 0.0078125F);
        // Todo: qyl27: handheld background texture.
//            blitHandheldBackground(poseStack, buffer, 0, 0, drawing.getWidth(), drawing.getHeight(), combinedLight);
        render(poseStack, bufferSource, combinedLight, HANDHELD_PAPER_SIZE, HANDHELD_PAPER_SIZE, 0.01F, 0, drawing);
        poseStack.popPose();
    }

    public static void renderInFrame(PoseStack poseStack, MultiBufferSource bufferSource, int combinedLight,
                                     ItemFrame frame, Drawing drawing) {
        var i = frame.getRotation() % 4 * 2;
        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(i * 360.0F / 8.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        poseStack.scale(0.0078125F, 0.0078125F, 0.0078125F);
        poseStack.translate(-64.0F, -64.0F, 0.0F);
        poseStack.translate(0.0F, 0.0F, -1.0F);
        var light = getLightVal(frame, 15728850, combinedLight);
        render(poseStack, bufferSource, light, 128, 128, -0.01F, -0.02F, drawing);
        poseStack.popPose();
    }

    private static int getLightVal(ItemFrame itemFrame, int glowLightVal, int regularLightVal) {
        return itemFrame.getType() == EntityType.GLOW_ITEM_FRAME ? glowLightVal : regularLightVal;
    }

    private static void render(PoseStack poseStack, MultiBufferSource bufferSource, int combinedLight,
                               float width, float height, float backZ, float foreZ, Drawing drawing) {
        var pW = width / Math.max(1, drawing.width());
        var pH = height / Math.max(1, drawing.height());

        var buffer = bufferSource.getBuffer(RenderType.textBackground());
        try (var ignored1 = GLSwitcher.blend().enable(); var ignored2 = GLSwitcher.depth().enable()) {
            fillRect(poseStack, buffer, 0, 0, width, height, backZ,
                    ColorHelper.rgbToARGB(drawing.paperColor()), combinedLight);
            if (!drawing.isEmpty()) {
                for (var i = 0; i < drawing.width(); i++) {
                    for (var j = 0; j < drawing.height(); j++) {
                        var pX = i * pW;
                        var pY = j * pH;
                        var color = ColorHelper.pixelColorToARGB(drawing.getPixel(i, j), drawing.inkColor());
                        fillRect(poseStack, buffer, pX, pY, pX + pW, pY + pH, foreZ, color, combinedLight);
                    }
                }
            }
        }
    }

    private static void fillRect(PoseStack poseStack, VertexConsumer buffer,
                                 float minX, float minY, float maxX, float maxY,
                                 float zIndex,
                                 int color, int combinedLight) {
        buffer.addVertex(poseStack.last().pose(), minX, minY, zIndex).setColor(color).setLight(combinedLight);
        buffer.addVertex(poseStack.last().pose(), minX, maxY, zIndex).setColor(color).setLight(combinedLight);
        buffer.addVertex(poseStack.last().pose(), maxX, maxY, zIndex).setColor(color).setLight(combinedLight);
        buffer.addVertex(poseStack.last().pose(), maxX, minY, zIndex).setColor(color).setLight(combinedLight);
    }

    public static final ResourceLocation HANDHELD_BACKGROUND = ResourceLocation.fromNamespaceAndPath(SinoBrush.MODID, "paper_backrgound");

    private static void blitHandheldBackground(PoseStack poseStack, MultiBufferSource bufferSource,
                                               float minX, float minY, float maxX, float maxY, int combinedLight) {
        var buffer = bufferSource.getBuffer(RenderType.text(HANDHELD_BACKGROUND));
        var color = 0xFF000000;
        buffer.addVertex(poseStack.last().pose(), minX, minY, 0).setColor(color).setUv(0, 0).setLight(combinedLight);
        buffer.addVertex(poseStack.last().pose(), minX, maxY, 0).setColor(color).setUv(0, 1).setLight(combinedLight);
        buffer.addVertex(poseStack.last().pose(), maxX, maxY, 0).setColor(color).setUv(1, 1).setLight(combinedLight);
        buffer.addVertex(poseStack.last().pose(), maxX, minY, 0).setColor(color).setUv(1, 0).setLight(combinedLight);
    }
}
