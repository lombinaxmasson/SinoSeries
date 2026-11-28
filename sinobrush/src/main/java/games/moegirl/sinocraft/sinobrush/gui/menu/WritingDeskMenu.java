package games.moegirl.sinocraft.sinobrush.gui.menu;

import games.moegirl.sinocraft.sinobrush.block.SBRBlocks;
import games.moegirl.sinocraft.sinobrush.gui.SBRMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;

public class WritingDeskMenu extends BrushMenu {
    private final ContainerLevelAccess access;

    public WritingDeskMenu(int id, Inventory inventory, int brushSlotId, ContainerLevelAccess access) {
        super(SBRMenu.WRITING_DESK.get(), id, inventory, brushSlotId, true);
        this.access = access;
    }

    public WritingDeskMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, buffer.readVarInt(), ContainerLevelAccess.NULL);
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && stillValid(access, player, SBRBlocks.WRITING_DESK.get());
    }
}
