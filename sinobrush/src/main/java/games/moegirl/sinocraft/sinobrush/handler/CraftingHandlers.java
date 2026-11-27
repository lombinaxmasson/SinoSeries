package games.moegirl.sinocraft.sinobrush.handler;

import games.moegirl.sinocraft.sinobrush.item.SBRItems;
import games.moegirl.sinocraft.sinobrush.item.XuanPaperItem;
import games.moegirl.sinocraft.sinobrush.utility.ColorHelper;
import games.moegirl.sinocraft.sinocore.event.game.CraftingEvents;
import net.minecraft.world.item.ItemStack;

public class CraftingHandlers {
    public static void register() {
        CraftingEvents.CARTOGRAPHY_CRAFT.register(e -> {
            var input = e.getMapInput();
            var other = e.getOtherInput();
            var paper = SBRItems.XUAN_PAPER.get();
            if (!input.is(paper) && !other.is(paper)) {
                return;
            }

            if (!XuanPaperItem.canExpend(input) || !other.is(paper)
                    || XuanPaperItem.getExpend(input) != XuanPaperItem.getExpend(other)
                    || ColorHelper.getColor(input) != ColorHelper.getColor(other)) {
                e.setOutput(ItemStack.EMPTY);
                return;
            }

            var output = input.copyWithCount(1);
            XuanPaperItem.expend(output);
            e.setOutput(output);
        });
    }
}
