package games.moegirl.sinocraft.sinobrush.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import games.moegirl.sinocraft.sinobrush.SBRConstants;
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
import org.joml.Matrix4f;

public class DrawingRenderer {
    public static void renderInGui(GuiGraphics guiGraphics, ScreenRectangle viewport,
                                   double x, double y, double pixelSize, MutableDrawing drawing,
                                   int paperColumns, int paperRows) {
        int width = drawing.getWidth();
        int height = drawing.getHeight();
        double paperWidth = width * pixelSize;
        double paperHeight = height * pixelSize;
        int firstColumn = Math.max(0, (int) Math.floor((viewport.left() - x) / pixelSize));
        int lastColumn = Math.min(width, (int) Math.ceil((viewport.right() - x) / pixelSize));
        int firstRow = Math.max(0, (int) Math.floor((viewport.top() - y) / pixelSize));
        int lastRow = Math.min(height, (int) Math.ceil((viewport.bottom() - y) / pixelSize));
        int[] colors = ColorHelper.getPaperPalette(drawing.getPaperColor(), drawing.getInkColor());

        guiGraphics.enableScissor(viewport.left(), viewport.top(), viewport.right(), viewport.bottom());
        try {
            var matrix = guiGraphics.pose().last().pose();
            var buffer = guiGraphics.bufferSource().getBuffer(RenderType.guiOverlay());
            if (paperWidth < viewport.width() || paperHeight < viewport.height()) {
                fillGuiRect(buffer, matrix, viewport.left(), viewport.top(), viewport.right(), viewport.bottom(), 0xFF776F64);
            }
            fillGuiRect(buffer, matrix, x, y, x + paperWidth, y + paperHeight, colors[0]);
            for (int i = firstColumn; i < lastColumn; i++) {
                double minX = x + i * pixelSize;
                double maxX = x + (i + 1) * pixelSize;
                for (int j = firstRow; j < lastRow; j++) {
                    var ink = drawing.getPixel(i, j);
                    if (ink == 0) {
                        continue;
                    }
                    double minY = y + j * pixelSize;
                    double maxY = y + (j + 1) * pixelSize;
                    fillGuiRect(buffer, matrix, minX, minY, maxX, maxY, colors[ink]);
                }
            }
            int seamColor = 0x30504840;
            for (int column = 1; column < paperColumns; column++) {
                double seamX = x + column * paperWidth / paperColumns;
                fillGuiRect(buffer, matrix, seamX - 0.5, y, seamX + 0.5, y + paperHeight, seamColor);
            }
            for (int row = 1; row < paperRows; row++) {
                double seamY = y + row * paperHeight / paperRows;
                fillGuiRect(buffer, matrix, x, seamY - 0.5, x + paperWidth, seamY + 0.5, seamColor);
            }
            guiGraphics.flush();
        } finally {
            guiGraphics.disableScissor();
        }
    }

    private static void fillGuiRect(VertexConsumer buffer, Matrix4f matrix, double minX, double minY,
                                    double maxX, double maxY, int color) {
        buffer.addVertex(matrix, (float) minX, (float) minY, 0).setColor(color);
        buffer.addVertex(matrix, (float) minX, (float) maxY, 0).setColor(color);
        buffer.addVertex(matrix, (float) maxX, (float) maxY, 0).setColor(color);
        buffer.addVertex(matrix, (float) maxX, (float) minY, 0).setColor(color);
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
        render(poseStack, bufferSource, combinedLight, HANDHELD_PAPER_SIZE, HANDHELD_PAPER_SIZE, 0.01F, drawing);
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
        render(poseStack, bufferSource, light, 128, 128, -0.01F, drawing);
        poseStack.popPose();
    }

    private static int getLightVal(ItemFrame itemFrame, int glowLightVal, int regularLightVal) {
        return itemFrame.getType() == EntityType.GLOW_ITEM_FRAME ? glowLightVal : regularLightVal;
    }

    private static void render(PoseStack poseStack, MultiBufferSource bufferSource, int combinedLight,
                               float width, float height, float z, Drawing drawing) {
        int[] colors = ColorHelper.getPaperPalette(drawing.paperColor(), drawing.inkColor());

        var buffer = bufferSource.getBuffer(RenderType.textBackground());
        try (var ignored1 = GLSwitcher.blend().enable(); var ignored2 = GLSwitcher.depth().enable()) {
            if (drawing.isEmpty()) {
                fillRect(poseStack, buffer, 0, 0, width, height, z, colors[0], combinedLight);
                return;
            }
            float pixelSize = Math.min(width / drawing.width(), height / drawing.height());
            float left = Math.max(0, (width - drawing.width() * pixelSize) / 2);
            float top = Math.max(0, (height - drawing.height() * pixelSize) / 2);
            if (left > 0) {
                fillRect(poseStack, buffer, 0, 0, left, height, z, colors[0], combinedLight);
                fillRect(poseStack, buffer, width - left, 0, width, height, z, colors[0], combinedLight);
            }
            if (top > 0) {
                fillRect(poseStack, buffer, left, 0, width - left, top, z, colors[0], combinedLight);
                fillRect(poseStack, buffer, left, height - top, width - left, height, z, colors[0], combinedLight);
            }
            for (int i = 0; i < drawing.width(); i++) {
                float minX = left + i * pixelSize;
                float maxX = left + (i + 1) * pixelSize;
                for (int row = 0; row < drawing.height();) {
                    int firstRow = row++;
                    byte pixel = drawing.getPixel(i, firstRow);
                    while (row < drawing.height() && drawing.getPixel(i, row) == pixel) {
                        row++;
                    }
                    int ink = Math.clamp(pixel, SBRConstants.DRAWING_COLOR_MIN, SBRConstants.DRAWING_COLOR_MAX);
                    fillRect(poseStack, buffer, minX, top + firstRow * pixelSize, maxX, top + row * pixelSize,
                            z, colors[ink], combinedLight);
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
