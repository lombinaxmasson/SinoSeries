package games.moegirl.sinocraft.sinobrush.network;

import games.moegirl.sinocraft.sinobrush.SBRConstants;
import games.moegirl.sinocraft.sinobrush.SinoBrush;
import games.moegirl.sinocraft.sinobrush.client.ClientHelper;
import games.moegirl.sinocraft.sinobrush.item.BrushItem;
import games.moegirl.sinocraft.sinobrush.item.FanItem;
import games.moegirl.sinocraft.sinobrush.item.SBRItems;
import games.moegirl.sinocraft.sinocore.network.context.ClientPlayNetworkContext;
import games.moegirl.sinocraft.sinocore.network.context.ServerPlayNetworkContext;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public record Common2FanLines(List<String> lines) implements CustomPacketPayload {

    private static final int MAX_ENCODED_LINE_LENGTH = 64; // UTF-16 units accepted by the existing protocol.

    public Common2FanLines {
        lines = List.copyOf(lines);
    }

    public static final Type<Common2FanLines> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(SinoBrush.MODID, "fan_lines_v2"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Common2FanLines> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public @NotNull Common2FanLines decode(RegistryFriendlyByteBuf buffer) {
            int count = buffer.readVarInt();
            if (count < 0 || count > SBRConstants.MAX_FAN_LINES) {
                throw new DecoderException("Invalid fan line count: " + count);
            }
            List<String> text = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                text.add(buffer.readUtf(MAX_ENCODED_LINE_LENGTH));
            }
            return new Common2FanLines(text);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buffer, Common2FanLines payload) {
            int count = Math.min(payload.lines.size(), SBRConstants.MAX_FAN_LINES);
            buffer.writeVarInt(count);
            for (int i = 0; i < count; i++) {
                buffer.writeUtf(payload.lines.get(i), MAX_ENCODED_LINE_LENGTH);
            }
        }
    };

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * Save.
     * @param context Server play context
     */
    public void serverHandle(ServerPlayNetworkContext context) {
        ServerPlayer player = context.getPlayer();
        // Look, no hand!
        ItemStack brush = player.getMainHandItem();
        ItemStack fan = player.getOffhandItem();
        if (BrushItem.getProfile(brush) != null && fan.is(SBRItems.FAN.get())) {
            FanItem.setLines(fan, literalLines());
            player.setItemInHand(InteractionHand.OFF_HAND, fan);
            BrushItem.damage(brush, player, EquipmentSlot.MAINHAND);
        }
    }

    /**
     * Open client screen.
     * @param context Client play context
     */
    public void clientHandle(ClientPlayNetworkContext context) {
        ClientHelper.showEditingFanScreen(literalLines());
    }

    private List<Component> literalLines() {
        return lines.stream().<Component>map(Component::literal).toList();
    }
}
