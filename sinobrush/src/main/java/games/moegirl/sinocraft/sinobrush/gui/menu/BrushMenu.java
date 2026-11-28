package games.moegirl.sinocraft.sinobrush.gui.menu;

import games.moegirl.sinocraft.sinobrush.SBRConstants;
import games.moegirl.sinocraft.sinobrush.gui.SBRMenu;
import games.moegirl.sinocraft.sinobrush.item.BrushItem;
import games.moegirl.sinocraft.sinobrush.item.BrushProfile;
import games.moegirl.sinocraft.sinobrush.item.SBRItems;
import games.moegirl.sinocraft.sinobrush.item.XuanPaperItem;
import games.moegirl.sinocraft.sinobrush.utility.ColorHelper;
import games.moegirl.sinocraft.sinocore.gui.AbstractWidgetMenu;
import games.moegirl.sinocraft.sinocore.gui.widgets.SlotStrategy;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class BrushMenu extends AbstractWidgetMenu {

    public static final int INK_SLOT = 0;
    public static final int PAPER_SLOT = 1;
    public static final int DRAW_SLOT = 2;

    public static final int DESK_PAPER_GRID_SIZE = 2;

    public final SimpleContainer container;

    public final int brushSlotId;
    private final Inventory inventory;
    private final int playerSlotCount;
    private final int paperSlotCount;

    public BrushMenu(int id, Inventory inventory, int slotId) {
        this(SBRMenu.BRUSH_PAPER.get(), id, inventory, slotId, false);
    }

    protected BrushMenu(MenuType<?> menuType, int id, Inventory inventory, int slotId, boolean writingDesk) {
        super(menuType, id, ResourceLocation.fromNamespaceAndPath("sinobrush", "textures/gui/brush"));
        paperSlotCount = writingDesk ? DESK_PAPER_GRID_SIZE * DESK_PAPER_GRID_SIZE : 1;
        container = new SimpleContainer(getDrawSlot() + 1);

        // qyl27: notice! index of quick slot in player inventory is 0 ~ 8, so it should 0 ~ 8 in container also.
        brushSlotId = slotId;
        this.inventory = inventory;
        addSlotsWithSlotBlocked(inventory, "slot_items", 0, SlotStrategy.simple(), List.of(brushSlotId));
        addSlots(inventory, "slots_inventory", 9, SlotStrategy.simple());
        playerSlotCount = slots.size();
        addSlot(container, "slot_ink", INK_SLOT, SlotStrategy.insertFilter(SBRItems.INK_BOTTLE));
        if (writingDesk) {
            addSlots(container, "slots_desk_paper", PAPER_SLOT, (c, slot, x, y) -> new Slot(c, slot, x, y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.is(SBRItems.XUAN_PAPER.get());
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        } else {
            addSlot(container, "slot_paper", PAPER_SLOT, SlotStrategy.insertFilter(SBRItems.XUAN_PAPER));
        }
        addSlot(container, "slot_drawing", getDrawSlot(), SlotStrategy.onlyTake());
    }

    public BrushMenu(int id, Inventory inventory, FriendlyByteBuf buf) {
        this(id, inventory, buf.readVarInt());
    }

    public boolean isDrawable() {
        return container.getItem(INK_SLOT).is(SBRItems.INK_BOTTLE.get()) && getPaperLayout() != null;
    }

    public boolean isWritingDesk() {
        return paperSlotCount > 1;
    }

    public int getDrawSlot() {
        return PAPER_SLOT + paperSlotCount;
    }

    public boolean hasAllPaper() {
        for (int slot = PAPER_SLOT; slot < getDrawSlot(); slot++) {
            if (!container.getItem(slot).is(SBRItems.XUAN_PAPER.get())) {
                return false;
            }
        }
        return true;
    }

    public @Nullable PaperLayout getPaperLayout() {
        if (!hasAllPaper()) {
            return null;
        }
        ItemStack first = container.getItem(PAPER_SLOT);
        int sheetSize = XuanPaperItem.getDrawingSize(first);
        int color = ColorHelper.getColor(first);
        int size = isWritingDesk() ? sheetSize * DESK_PAPER_GRID_SIZE : sheetSize;
        if (!SBRConstants.isValidDrawingLength(size)) {
            return null;
        }
        for (int slot = PAPER_SLOT + 1; slot < getDrawSlot(); slot++) {
            ItemStack paper = container.getItem(slot);
            if (XuanPaperItem.getDrawingSize(paper) != sheetSize || ColorHelper.getColor(paper) != color) {
                return null;
            }
        }
        return new PaperLayout(size, color);
    }

    public void consumePaper() {
        for (int slot = PAPER_SLOT; slot < getDrawSlot(); slot++) {
            container.removeItem(slot, 1);
        }
    }

    public record PaperLayout(int size, int color) {
    }

    public @Nullable BrushProfile getBrushProfile() {
        return BrushItem.getProfile(inventory.getItem(brushSlotId));
    }

    @Override
    public @NotNull ItemStack quickMoveStack(Player player, int index) {
        var slot = slots.get(index);
        var stack = slot.getItem();
        var changed = false;

        if (index < playerSlotCount) {
            if (stack.is(SBRItems.INK_BOTTLE.get())) {
                changed = insertItemToContainer(stack, INK_SLOT);
            } else if (stack.is(SBRItems.XUAN_PAPER.get())) {
                if (isWritingDesk()) {
                    for (int paperSlot = PAPER_SLOT; paperSlot < getDrawSlot() && !stack.isEmpty(); paperSlot++) {
                        if (container.getItem(paperSlot).isEmpty()) {
                            container.setItem(paperSlot, stack.split(1));
                            changed = true;
                        }
                    }
                } else {
                    changed = insertItemToContainer(stack, PAPER_SLOT);
                }
            }
        } else {
            changed = moveItemStackTo(stack, 0, playerSlotCount, false);
        }

        if (!changed) {
            return ItemStack.EMPTY;
        }

        slot.setChanged();
        slot.onTake(player, stack);
        return stack;
    }

    private boolean insertItemToContainer(ItemStack stack, int slot) {
        ItemStack exist = container.getItem(slot);

        if (exist.isEmpty()) {
            container.setItem(slot, stack.copy());
            stack.setCount(0);
            return true;
        }

        if (ItemStack.isSameItemSameComponents(exist, stack)) {
            int moved = Math.min(stack.getCount(), exist.getMaxStackSize() - exist.getCount());
            if (moved <= 0) {
                return false;
            }

            exist.grow(moved);
            stack.shrink(moved);
            return true;
        }

        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive() && getBrushProfile() != null;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);

        if (!player.level().isClientSide()) {
            this.clearContainer(player, container);
        }
    }
}
