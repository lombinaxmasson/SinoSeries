package games.moegirl.sinocraft.sinobrush.drawing;

public final class DrawingPixels {
    private DrawingPixels() {
    }

    public static int index(int x, int y, int width, int height) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return -1;
        }
        // Columns are contiguous, matching the existing square drawing layout.
        return x * height + y;
    }
}
