package games.moegirl.sinocraft.sinobrush.client;

import com.google.common.base.Suppliers;
import com.mojang.blaze3d.vertex.PoseStack;
import games.moegirl.sinocraft.sinobrush.SBRConstants;
import games.moegirl.sinocraft.sinobrush.SinoBrush;
import games.moegirl.sinocraft.sinobrush.item.FanItem;
import games.moegirl.sinocraft.sinobrush.item.SBRItems;
import games.moegirl.sinocraft.sinocore.gui.widgets.WidgetLoader;
import games.moegirl.sinocraft.sinocore.gui.widgets.Widgets;
import games.moegirl.sinocraft.sinocore.gui.widgets.entry.TextureEntry;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Supplier;

/**
 * 扇子渲染：模型本体按默认方式绘制，额外把扇面上的题字渲染在扇形平面上。
 */
public class FanRenderer extends BlockEntityWithoutLevelRenderer {

    public static final int MAX_DISPLAY_LINES = SBRConstants.MAX_FAN_LINES;
    public static final ModelResourceLocation MODEL_FAN = ModelResourceLocation.inventory(SBRItems.FAN.getId());
    public static BakedModel DEFAULT_FAN_MODEL;

    private static final EnumSet<ItemDisplayContext> TEXT_TO_RENDER = EnumSet.of(
            ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
            ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
            ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
            ItemDisplayContext.THIRD_PERSON_LEFT_HAND);

    public static final Supplier<Widgets> TEXTURE = Suppliers.memoize(() -> WidgetLoader.loadWidgets(ResourceLocation.fromNamespaceAndPath(SinoBrush.MODID, "textures/gui/fan")));

    public static final double[] LINE_X_IN_HAND = {0.440, 0.400, 0.350, 0.310, 0.270, 0.220, 0.170, 0.110, 0.050, -0.010, -0.080, -0.150, -0.220, -0.280, -0.330, -0.380, -0.420, -0.450, -0.470, -0.510, -0.540};
    public static final double[] LINE_Y_IN_HAND = {0.060, 0.080, 0.090, 0.110, 0.140, 0.160, 0.180, 0.200, 0.220, 0.220, 0.210, 0.200, 0.170, 0.150, 0.130, 0.120, 0.080, 0.060, 0.030, 0.010, -0.030};
    public static final double[] LINE_R_IN_HAND = {45, 41, 38, 36, 33, 30, 28, 22, 17, 14, 7, 1, -7, -13, -17, -21, -25, -26, -30, -34, -42};

    private static final float[] LINE_X_IN_GUI = {231, 223, 213, 203, 191, 181, 165, 152, 138, 117, 102, 89, 77, 67, 56, 46, 37, 28, 20, 14, 9,};
    private static final float[] LINE_Y_IN_GUI = {64, 54, 43, 35, 27, 22, 17, 13, 10, 11, 13, 18, 22, 28, 34, 43, 52, 62, 72, 83, 95,};
    private static final float[] LINE_R_IN_GUI = {45, 41, 35, 30, 25, 22, 14, 9, 4, -6, -13, -19, -23, -26, -30, -35, -39, -45, -50, -55, -58,};

    public FanRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        BakedModel model = DEFAULT_FAN_MODEL;
        if (stack.isEmpty() || model == null) return;

        boolean leftHand = displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || displayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        Minecraft minecraft = Minecraft.getInstance();
        poseStack.pushPose();
        try {
            // 外层模型已滤掉展示变换，物品渲染器只移动了模型原点。恢复原点后由原模型施加展示变换。
            poseStack.translate(0.5f, 0.5f, 0.5f);
            minecraft.getItemRenderer().render(stack, displayContext, leftHand, poseStack, buffer, packedLight, packedOverlay, model);

            if (TEXT_TO_RENDER.contains(displayContext)) {
                List<Component> lines = FanItem.getLines(stack);
                if (!lines.isEmpty()) {
                    model.getTransforms().getTransform(displayContext).apply(leftHand, poseStack);
                    renderLinesInHand(lines, minecraft.font, poseStack, buffer, packedLight);
                }
            }
        } finally {
            poseStack.popPose();
        }
    }

    private void renderLinesInHand(List<Component> lines, Font font, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.mulPose(new Matrix4f().rotate((float) Math.toRadians(-45), 0, 0, 1));
        for (int i = 0; i < Math.min(lines.size(), MAX_DISPLAY_LINES); i++) {
            float r = (float) Math.toRadians(LINE_R_IN_HAND[i]);
            poseStack.pushPose();
            try {
                poseStack.translate(LINE_X_IN_HAND[i], LINE_Y_IN_HAND[i], 0.05);
                poseStack.scale(0.003f, -0.003f, 1);
                poseStack.mulPose(new Matrix4f().rotate(r, 0, 0, 1));
                drawCharactersInHand(lines.get(i), font, poseStack, buffer, packedLight);
            } finally {
                poseStack.popPose();
            }
        }
    }

    private void drawCharactersInHand(Component text, Font font, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        String line = FanItem.getLineText(text);
        int y = 0;
        for (int offset = 0; offset < line.length();) {
            int codePoint = line.codePointAt(offset);
            font.drawInBatch(Character.toString(codePoint), 0, y, 0xFF414141, false, poseStack.last().pose(), buffer,
                    Font.DisplayMode.NORMAL, 0, packedLight, font.isBidirectional());
            offset += Character.charCount(codePoint);
            y += font.lineHeight;
        }
    }

    public static void renderInGui(GuiGraphics guiGraphics, Font font, int x, int y,
                                   List<Component> lines, int currentLine, long focusedTime) {
        TextureEntry background = (TextureEntry) TEXTURE.get().getWidget("background");
        guiGraphics.blit(TEXTURE.get().getTexture(), x, y,
                background.getWidth(), background.getHeight(),
                background.getTextureX(), background.getTextureY(),
                background.getTextureWidth(), background.getTextureHeight(),
                TEXTURE.get().getWidth(), TEXTURE.get().getHeight());
        PoseStack pose = guiGraphics.pose();
        for (int i = 0; i < MAX_DISPLAY_LINES; i++) {
            if (i >= lines.size() && currentLine != i)
                continue;

            pose.pushPose();
            pose.translate(x + LINE_X_IN_GUI[i], y + LINE_Y_IN_GUI[i], 0);
            pose.scale(0.6f, 0.6f, 1);
            pose.mulPose(new Matrix4f().rotate((float) Math.toRadians(LINE_R_IN_GUI[i]), 0, 0, 1));
            String line = i < lines.size() ? FanItem.getLineText(lines.get(i)) : "";
            int nextY = drawCharactersInGui(guiGraphics, font, line);
            if (currentLine == i && nextY < SBRConstants.MAX_FAN_LINE_LENGTH * font.lineHeight
                    && (Util.getMillis() - focusedTime) / 300L % 2L == 0L) {
                guiGraphics.drawString(font, "_", 0, nextY, 0x414141);
            }
            pose.popPose();
        }
    }

    private static int drawCharactersInGui(GuiGraphics guiGraphics, Font font, String line) {
        int y = 0;
        for (int offset = 0; offset < line.length();) {
            int codePoint = line.codePointAt(offset);
            guiGraphics.drawString(font, Character.toString(codePoint), 0, y, 0x414141, false);
            offset += Character.charCount(codePoint);
            y += font.lineHeight;
        }
        return y;
    }
}
