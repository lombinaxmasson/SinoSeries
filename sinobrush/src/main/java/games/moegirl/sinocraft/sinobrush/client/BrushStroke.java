package games.moegirl.sinocraft.sinobrush.client;

import games.moegirl.sinocraft.sinobrush.SBRConstants;
import games.moegirl.sinocraft.sinobrush.drawing.DrawingPixels;
import games.moegirl.sinocraft.sinobrush.drawing.MutableDrawing;
import games.moegirl.sinocraft.sinobrush.item.BrushProfile;

public final class BrushStroke {

    private static final double SPACING = 0.35;
    private static final int MAX_COVERAGE = SBRConstants.DRAWING_COLOR_MAX;

    private record Tip(double radius, double hardCore, double speedNarrowing, double stretch,
                       double speedInkLoss, double turnNarrowing, double tailLength, boolean dry) {
        private static final Tip ERASER = new Tip(0.75, 1, 0, 0, 0, 0, 0, false);
        private static final Tip SHORT_LANGHAO = new Tip(0.58, 0.82, 0.19, 0, 0, 0, 0, false);
        private static final Tip SMALL_YANGHAO = new Tip(1.15, 0.42, 0.22, 0.08, 0.28, 0, 0.5, false);
        private static final Tip LARGE_YANGHAO = new Tip(1.45, 0.38, 0.45, 0.43, 0.19, 0.25, 1.5, false);
        private static final Tip BANGSHU = new Tip(1.85, 0.55, 0.11, 0.12, 0.14, 0, 0.6, true);

        private static Tip forProfile(BrushProfile profile) {
            return switch (profile) {
                case SHORT_LANGHAO -> SHORT_LANGHAO;
                case SMALL_YANGHAO -> SMALL_YANGHAO;
                case LARGE_YANGHAO -> LARGE_YANGHAO;
                case BANGSHU -> BANGSHU;
            };
        }
    }

    private final MutableDrawing drawing;
    private final int width;
    private final int height;
    private final byte[] initialInk;
    private final byte[] coverage;
    private final int ink;
    private final Tip tip;

    private boolean onPaper;
    private boolean hasDirection;
    private double lastX;
    private double lastY;
    private long lastTime;
    private double directionX;
    private double directionY;
    private double speed;
    private double distanceToStamp;

    public BrushStroke(MutableDrawing drawing, BrushProfile profile, int ink) {
        this.drawing = drawing;
        width = drawing.getWidth();
        height = drawing.getHeight();
        initialInk = drawing.getPixels().clone();
        coverage = new byte[initialInk.length];
        this.ink = ink;
        tip = ink == 0 ? Tip.ERASER : Tip.forProfile(profile);
    }

    public void sample(double x, double y, long time) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            if (onPaper) {
                // Continue up to the edge, then start a new segment if the pointer re-enters.
                double fraction = Math.min(exitFraction(lastX, x, width), exitFraction(lastY, y, height));
                move(lastX + (x - lastX) * fraction, lastY + (y - lastY) * fraction,
                        lastTime + (long) ((time - lastTime) * fraction));
                onPaper = false;
            }
        } else if (onPaper) {
            move(x, y, time);
        } else {
            onPaper = true;
            hasDirection = false;
            directionX = 1;
            directionY = 0;
            speed = 0;
            lastX = x;
            lastY = y;
            lastTime = time;
            distanceToStamp = SPACING;
            stamp(x, y, 1, 0);
        }
    }

    private static double exitFraction(double from, double to, int limit) {
        if (to < 0) {
            return from / (from - to);
        }
        if (to >= limit) {
            return (limit - from) / (to - from);
        }
        return 1;
    }

    private void move(double x, double y, long time) {
        double dx = x - lastX;
        double dy = y - lastY;
        double length = Math.hypot(dx, dy);
        if (length == 0) {
            return;
        }

        double headingX = dx / length;
        double headingY = dy / length;
        double turn = hasDirection ? 1 - Math.clamp(headingX * directionX + headingY * directionY, 0, 1) : 0;
        directionX = headingX;
        directionY = headingY;
        hasDirection = true;

        double seconds = Math.max(0.001, (time - lastTime) * 1.0e-9);
        speed = Math.clamp(length / seconds / (1.5 * Math.min(width, height)), 0, 1);
        double distance = distanceToStamp;
        for (; distance <= length; distance += SPACING) {
            double turnScale = 1 - tip.turnNarrowing * turn * Math.max(0, 1 - distance / 2);
            stamp(lastX + distance * directionX, lastY + distance * directionY, turnScale, 0);
        }
        distanceToStamp = distance - length;
        lastX = x;
        lastY = y;
        lastTime = time;
    }

    public void finish() {
        if (!onPaper || !hasDirection) {
            return;
        }

        stamp(lastX, lastY, 1, 0);
        for (double distance = SPACING; distance <= tip.tailLength; distance += SPACING) {
            double taper = distance / tip.tailLength;
            stamp(lastX + distance * directionX, lastY + distance * directionY, 1 - 0.75 * taper, taper);
        }
    }

    public void breakSegment() {
        onPaper = false;
    }

    private void stamp(double x, double y, double size, double taper) {
        double radius = tip.radius * size * (1 - tip.speedNarrowing * speed);
        double length = radius * (1 + tip.stretch * speed);
        double darkness = (1 - tip.speedInkLoss * speed) * (1 - 0.7 * taper);
        int centerX = (int) Math.floor(x);
        int centerY = (int) Math.floor(y);
        int minX = Math.max(0, (int) Math.floor(x - length));
        int maxX = Math.min(width - 1, (int) Math.floor(x + length));
        int minY = Math.max(0, (int) Math.floor(y - length));
        int maxY = Math.min(height - 1, (int) Math.floor(y + length));

        for (int column = minX; column <= maxX; column++) {
            for (int row = minY; row <= maxY; row++) {
                double offsetX = column + 0.5 - x;
                double offsetY = row + 0.5 - y;
                double along = (offsetX * directionX + offsetY * directionY) / length;
                double across = (offsetY * directionX - offsetX * directionY) / radius;
                double distance = Math.hypot(along, across);
                double weight = distance <= tip.hardCore ? 1 : Math.max(0, (1 - distance) / (1 - tip.hardCore));
                if (column == centerX && row == centerY) {
                    weight = 1;
                } else if (tip.dry && speed > 0.55 && Math.abs(across) > 0.2) {
                    // Keep grain fixed to the paper so overlapping stamps keep the same gaps.
                    int grain = Integer.rotateLeft(column * 0x9E3779B9, 13) ^ (row * 0x85EBCA6B);
                    weight *= (grain & 7) == 0 ? 0 : 0.86;
                }
                applyInk(column, row, weight * darkness);
            }
        }
    }

    private void applyInk(int column, int row, double weight) {
        int index = DrawingPixels.index(column, row, width, height);
        int amount = (int) Math.round(weight * MAX_COVERAGE);
        // Keep the strongest dab within this stroke, so overlap preserves the selected ink and soft edge.
        if (amount > coverage[index]) {
            coverage[index] = (byte) amount;
            int previous = initialInk[index];
            drawing.setPixel(index, (byte) Math.round(previous + (ink - previous) * (amount / (double) MAX_COVERAGE)));
        }
    }
}
