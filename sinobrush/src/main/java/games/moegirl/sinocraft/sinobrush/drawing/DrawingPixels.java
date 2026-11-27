package games.moegirl.sinocraft.sinobrush.drawing;

import games.moegirl.sinocraft.sinobrush.SBRConstants;

public final class DrawingPixels {
    private DrawingPixels() {
    }

    public static boolean isValidColor(byte value) {
        return value >= SBRConstants.DRAWING_COLOR_MIN && value <= SBRConstants.DRAWING_COLOR_MAX;
    }

    public static int index(int x, int y, int width, int height) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return -1;
        }
        // Columns are contiguous, matching the existing square drawing layout.
        return x * height + y;
    }
}
