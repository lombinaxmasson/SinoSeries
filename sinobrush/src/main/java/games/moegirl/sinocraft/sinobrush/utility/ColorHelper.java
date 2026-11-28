package games.moegirl.sinocraft.sinobrush.utility;

import games.moegirl.sinocraft.sinobrush.SBRConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

public class ColorHelper {
    public static int[] getPaperPalette(int paperColor, int inkColor) {
        int paperRed = FastColor.ARGB32.red(paperColor);
        int paperGreen = FastColor.ARGB32.green(paperColor);
        int paperBlue = FastColor.ARGB32.blue(paperColor);
        int inkRed = FastColor.ARGB32.red(inkColor);
        int inkGreen = FastColor.ARGB32.green(inkColor);
        int inkBlue = FastColor.ARGB32.blue(inkColor);
        int[] palette = new int[SBRConstants.DRAWING_COLOR_MAX + 1];
        for (int ink = 0; ink < palette.length; ink++) {
            palette[ink] = FastColor.ARGB32.color(255,
                    mixChannel(paperRed, inkRed, ink),
                    mixChannel(paperGreen, inkGreen, ink),
                    mixChannel(paperBlue, inkBlue, ink));
        }
        return palette;
    }

    private static int mixChannel(int paper, int ink, int amount) {
        int max = SBRConstants.DRAWING_COLOR_MAX;
        return (paper * (max - amount) + ink * amount + max / 2) / max;
    }

    public static int getColor(ItemStack stack) {
        var component = stack.getOrDefault(DataComponents.DYED_COLOR, stack.getPrototype().getOrDefault(DataComponents.DYED_COLOR, new DyedItemColor(-1, false)));
        return component.rgb();
    }
}
