package games.moegirl.sinocraft.sinobrush.network;

import games.moegirl.sinocraft.sinobrush.SBRConstants;
import games.moegirl.sinocraft.sinobrush.SinoBrush;
import games.moegirl.sinocraft.sinobrush.drawing.DrawingPixels;
import games.moegirl.sinocraft.sinobrush.drawing.DrawingVersion;
import games.moegirl.sinocraft.sinobrush.drawing.MutableDrawing;
import games.moegirl.sinocraft.sinobrush.gui.menu.BrushMenu;
import games.moegirl.sinocraft.sinobrush.item.BrushItem;
import games.moegirl.sinocraft.sinobrush.item.SBRItems;
import games.moegirl.sinocraft.sinobrush.item.XuanPaperItem;
import games.moegirl.sinocraft.sinobrush.item.component.Drawing;
import games.moegirl.sinocraft.sinobrush.stat.SBRStats;
import games.moegirl.sinocraft.sinobrush.utility.ColorHelper;
import games.moegirl.sinocraft.sinocore.network.NetworkManager;
import games.moegirl.sinocraft.sinocore.network.context.ServerPlayNetworkContext;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;

public record C2SSaveDrawPacket(String title, int width, int height, byte[] pixels) implements CustomPacketPayload {

    public static final Type<C2SSaveDrawPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(SinoBrush.MODID, "save_draw_v2"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2SSaveDrawPacket> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public void encode(RegistryFriendlyByteBuf buf, C2SSaveDrawPacket packet) {
            buf.writeUtf(packet.title(), SBRConstants.MAX_DRAWING_TITLE_LENGTH);
            buf.writeVarInt(packet.width());
            buf.writeVarInt(packet.height());
            buf.writeByteArray(packet.pixels());
        }

        @Override
        public @NotNull C2SSaveDrawPacket decode(RegistryFriendlyByteBuf buf) {
            String title = buf.readUtf(SBRConstants.MAX_DRAWING_TITLE_LENGTH);
            int width = buf.readVarInt();
            int height = buf.readVarInt();
            if (!SBRConstants.isValidDrawingSize(width, height)) {
                throw new DecoderException("Invalid drawing size: " + width + "x" + height);
            }
            int pixelCount = buf.readVarInt();
            if (pixelCount != width * height) {
                throw new DecoderException("Invalid drawing pixel count: " + pixelCount);
            }
            byte[] pixels = new byte[pixelCount];
            buf.readBytes(pixels);
            for (byte pixel : pixels) {
                if (!DrawingPixels.isValidColor(pixel)) {
                    throw new DecoderException("Invalid drawing pixel value: " + pixel);
                }
            }
            return new C2SSaveDrawPacket(title, width, height, pixels);
        }
    };

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void serverHandle(ServerPlayNetworkContext handler) {
        ServerPlayer player = handler.getPlayer();
        if (player.containerMenu instanceof BrushMenu brushMenu) {
            Container container = brushMenu.container;
            ItemStack paperStack = container.getItem(BrushMenu.PAPER_SLOT);
            ItemStack inkSlot = container.getItem(BrushMenu.INK_SLOT);
            if (paperStack.isEmpty()) {
                NetworkManager.send(S2CDrawResultPacket.noPaper(), player);
            } else if (inkSlot.isEmpty()) {
                NetworkManager.send(S2CDrawResultPacket.noInk(), player);
            } else if (!container.getItem(BrushMenu.DRAW_SLOT).isEmpty()) {
                NetworkManager.send(S2CDrawResultPacket.hasDraw(), player);
            } else if (!brushMenu.stillValid(player)) {
                NetworkManager.send(S2CDrawResultPacket.noBrush(), player);
            } else {
                var drawing = new MutableDrawing(DrawingVersion.latest().getVersion(), Component.literal(title),
                        player.getDisplayName(), Instant.now().getEpochSecond(), pixels, width, height,
                        ColorHelper.getColor(paperStack), ColorHelper.getColor(inkSlot));

                var size = SBRConstants.DRAWING_MIN_LENGTH << XuanPaperItem.getExpend(paperStack);
                drawing.resize(size, size);
                ItemStack drawStack = new ItemStack(SBRItems.FILLED_XUAN_PAPER.get());
                Drawing.set(drawStack, drawing.toImmutable());

                paperStack.shrink(1);
                container.setItem(BrushMenu.PAPER_SLOT, paperStack);
                inkSlot.shrink(1);
                container.setItem(BrushMenu.INK_SLOT, inkSlot);

                int brushSlot = brushMenu.brushSlotId;
                var brush = player.getInventory().getItem(brushSlot);
                BrushItem.damage(brush, player, brushSlot == Inventory.SLOT_OFFHAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND);

                container.setItem(BrushMenu.DRAW_SLOT, drawStack);
                player.awardStat(SBRStats.DRAW_BY_BRUSH);
                NetworkManager.send(S2CDrawResultPacket.ok(), player);
            }
        }
    }
}
