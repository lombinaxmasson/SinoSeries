package games.moegirl.sinocraft.sinobrush.utility;

import games.moegirl.sinocraft.sinobrush.drawing.MutableDrawing;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.NbtIo;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

public class CanvasStashHelper {
    public static Path getStashCanvas(Minecraft minecraft) {
        return getStashCanvas(minecraft, false);
    }

    private static Path getStashCanvas(Minecraft minecraft, boolean writingDesk) {
        var dir = new File(minecraft.gameDirectory, "sinoseries/sinobrush");
        if (!dir.exists()) {
            dir.mkdirs();
        }

        return new File(dir, writingDesk ? "desk_canvas.nbt" : "canvas.nbt").toPath();
    }

    public static void stashCanvas(Minecraft minecraft, MutableDrawing drawing) {
        stashCanvas(minecraft, drawing, false);
    }

    public static void stashCanvas(Minecraft minecraft, MutableDrawing drawing, boolean writingDesk) {
        try {
            NbtIo.write(drawing.writeToCompound(minecraft.level.registryAccess()), getStashCanvas(minecraft, writingDesk));
        } catch (IOException ex) {
            ex.printStackTrace();
        }
    }

    public static MutableDrawing unstashCanvas(Minecraft minecraft) {
        return unstashCanvas(minecraft, false);
    }

    public static MutableDrawing unstashCanvas(Minecraft minecraft, boolean writingDesk) {
        try {
            var tag = NbtIo.read(getStashCanvas(minecraft, writingDesk));
            if (tag != null) {
                var drawing = new MutableDrawing();
                drawing.readFromCompound(tag, minecraft.level.registryAccess());
                return drawing;
            }
            return null;
        } catch (IOException ex) {
            ex.printStackTrace();
        }
        return null;
    }
}
