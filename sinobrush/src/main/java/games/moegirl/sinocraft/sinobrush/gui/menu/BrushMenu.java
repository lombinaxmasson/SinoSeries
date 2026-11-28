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
import java.util.function.IntFunction;

public class BrushMenu extends AbstractWidgetMenu {

    public static final int INK_SLOT = 0;
    public static final int PAPER_SLOT = 1;
    public static final int DRAW_SLOT = 2;

    public static final int DESK_PAPER_GRID_SIZE = SBRConstants.DESK_PAPER_GRID_SIZE;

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

    public boolean hasPaper() {
        for (int slot = PAPER_SLOT; slot < getDrawSlot(); slot++) {
            if (container.getItem(slot).is(SBRItems.XUAN_PAPER.get())) {
                return true;
            }
        }
        return false;
    }

    public @Nullable PaperLayout getPaperLayout() {
        return getPaperLayout(index -> container.getItem(PAPER_SLOT + index));
    }

    private @Nullable PaperLayout getPaperLayout(IntFunction<ItemStack> paperAt) {
        int gridSize = isWritingDesk() ? DESK_PAPER_GRID_SIZE : 1;
        int sheetSize = 0;
        int color = 0;
        int count = 0;
        int left = gridSize;
        int top = gridSize;
        int right = -1;
        int bottom = -1;
        for (int index = 0; index < paperSlotCount; index++) {
            ItemStack paper = paperAt.apply(index);
            if (paper.isEmpty()) {
                continue;
            }
            if (!paper.is(SBRItems.XUAN_PAPER.get())) {
                return null;
            }
            int size = XuanPaperItem.getDrawingSize(paper);
            int paperColor = ColorHelper.getColor(paper);
            if (count == 0) {
                sheetSize = size;
                color = paperColor;
            } else if (size != sheetSize || paperColor != color) {
                return null;
            }
            int column = index % gridSize;
            int row = index / gridSize;
            left = Math.min(left, column);
            top = Math.min(top, row);
            right = Math.max(right, column);
            bottom = Math.max(bottom, row);
            count++;
        }

        if (count == 0) {
            return null;
        }
        int columns = right - left + 1;
        int rows = bottom - top + 1;
        int width = columns * sheetSize;
        int height = rows * sheetSize;
        if (count != columns * rows || !SBRConstants.isValidDrawingSize(width, height)) {
            return null;
        }
        return new PaperLayout(width, height, color, columns, rows);
    }

    public void consumePaper() {
        for (int slot = PAPER_SLOT; slot < getDrawSlot(); slot++) {
            container.removeItem(slot, 1);
        }
    }

    public record PaperLayout(int width, int height, int color, int columns, int rows) {
        public boolean matchesSize(int width, int height) {
            return this.width == width && this.height == height;
        }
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
                    changed = layOutPaper(stack);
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

    private boolean layOutPaper(ItemStack stack) {
        int emptySlots = 0;
        for (int index = 0; index < paperSlotCount; index++) {
            if (container.getItem(PAPER_SLOT + index).isEmpty()) {
                emptySlots |= 1 << index;
            }
        }

        int bestLayout = 0;
        int bestCount = 0;
        // Move as many matching sheets as will form a complete rectangle.
        for (int mask = 1; mask < 1 << paperSlotCount; mask++) {
            int count = Integer.bitCount(mask);
            if ((mask & emptySlots) != mask || count <= bestCount || count > stack.getCount()) {
                continue;
            }
            int candidate = mask;
            if (getPaperLayout(index -> (candidate & (1 << index)) != 0
                    ? stack : container.getItem(PAPER_SLOT + index)) != null) {
                bestLayout = mask;
                bestCount = count;
            }
        }
        for (int index = 0; index < paperSlotCount; index++) {
            if ((bestLayout & (1 << index)) != 0) {
                container.setItem(PAPER_SLOT + index, stack.split(1));
            }
        }
        return bestCount > 0;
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
