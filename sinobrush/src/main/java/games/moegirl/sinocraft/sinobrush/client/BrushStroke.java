package games.moegirl.sinocraft.sinobrush.client;

import games.moegirl.sinocraft.sinobrush.SBRConstants;
import games.moegirl.sinocraft.sinobrush.drawing.DrawingPixels;
import games.moegirl.sinocraft.sinobrush.drawing.MutableDrawing;
import games.moegirl.sinocraft.sinobrush.item.BrushProfile;

public final class BrushStroke {

    private static final double BASE_STAMP_SPACING = 0.35;
    private static final double FULL_SPEED_IN_PAPER_LENGTHS_PER_SECOND = 1.5;
    private static final double DRY_START_SPEED = 0.30;
    private static final double DRY_FULL_SPEED = 0.65;

    private record Tip(double radius, double hardCore, double speedNarrowing, double stretch,
                       double speedInkLoss, double turnSpread, double tailLength, boolean dry) {
        private static final Tip ERASER = new Tip(0.75, 1, 0, 0, 0, 0, 0, false);
        private static final Tip SHORT_LANGHAO = new Tip(0.9, 0.82, 0.19, 0, 0, 0, 0, false);
        private static final Tip SMALL_YANGHAO = new Tip(1.35, 0.42, 0.22, 0.08, 0.28, 0, 0.5, false);
        private static final Tip LARGE_YANGHAO = new Tip(2.25, 0.38, 0.30, 0.43, 0.19, 0.80, 1.5, false);
        private static final Tip BANGSHU = new Tip(2.75, 0.55, 0.11, 0.12, 0.14, 0, 0.6, true);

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
    private final int paperLength;
    private final int ink;
    private final Tip tip;
    private final double radius;
    private final double stampSpacing;
    private final double tailLength;
    private final double turnRecoveryPerPixel;
    private final int grainSize;

    private boolean onPaper;
    private boolean hasDirection;
    private double lastX;
    private double lastY;
    private long lastTime;
    private double directionX;
    private double directionY;
    private double speed;
    private double turnSpread;
    private double distanceToStamp;

    public BrushStroke(MutableDrawing drawing, BrushProfile profile, int ink) {
        this.drawing = drawing;
        width = drawing.getWidth();
        height = drawing.getHeight();
        paperLength = Math.max(width, height);
        this.ink = ink;
        tip = ink == 0 ? Tip.ERASER : Tip.forProfile(profile);

        double paperScale = Math.max(1, paperLength / (double) SBRConstants.XUAN_PAPER_BASE_LENGTH);
        radius = tip.radius * paperScale;
        stampSpacing = BASE_STAMP_SPACING * paperScale;
        tailLength = tip.tailLength * paperScale;
        turnRecoveryPerPixel = tip.turnSpread / (2 * radius);
        grainSize = (int) Math.round(paperScale);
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
            turnSpread = 0;
            lastX = x;
            lastY = y;
            lastTime = time;
            distanceToStamp = stampSpacing;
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
        double alignment = hasDirection ? headingX * directionX + headingY * directionY : 1;
        double turn = (1 - Math.clamp(alignment, -1, 1)) / 2;
        directionX = headingX;
        directionY = headingY;
        hasDirection = true;

        double elapsedSeconds = Math.max(0.001, (time - lastTime) * 1.0e-9);
        double paperLengthsPerSecond = length / paperLength / elapsedSeconds;
        speed = Math.clamp(paperLengthsPerSecond / FULL_SPEED_IN_PAPER_LENGTHS_PER_SECOND, 0, 1);
        // The bristles spread on a fast turn and recover as the tip travels.
        turnSpread = Math.max(turnSpread, tip.turnSpread * turn * speed);
        double distance = distanceToStamp;
        for (; distance <= length; distance += stampSpacing) {
            stamp(lastX + distance * directionX, lastY + distance * directionY, 1 + spreadAfter(distance), 0);
        }
        turnSpread = spreadAfter(length);
        distanceToStamp = distance - length;
        lastX = x;
        lastY = y;
        lastTime = time;
    }

    private double spreadAfter(double distance) {
        return Math.max(0, turnSpread - distance * turnRecoveryPerPixel);
    }

    public void finish() {
        if (!onPaper || !hasDirection) {
            return;
        }

        stamp(lastX, lastY, 1 + turnSpread, 0);
        for (double distance = stampSpacing; distance <= tailLength; distance += stampSpacing) {
            double taper = distance / tailLength;
            double size = (1 - 0.75 * taper) * (1 + spreadAfter(distance));
            stamp(lastX + distance * directionX, lastY + distance * directionY, size, taper);
        }
    }

    public void breakSegment() {
        onPaper = false;
    }

    private void stamp(double x, double y, double size, double taper) {
        double crossRadius = radius * size * (1 - tip.speedNarrowing * speed);
        double alongRadius = crossRadius * (1 + tip.stretch * speed);
        double darkness = (1 - tip.speedInkLoss * speed) * (1 - 0.7 * taper);
        double dryness = tip.dry ? Math.clamp((speed - DRY_START_SPEED) / (DRY_FULL_SPEED - DRY_START_SPEED), 0, 1) : 0;
        int centerX = (int) Math.floor(x);
        int centerY = (int) Math.floor(y);
        int minX = Math.max(0, (int) Math.floor(x - alongRadius));
        int maxX = Math.min(width - 1, (int) Math.floor(x + alongRadius));
        int minY = Math.max(0, (int) Math.floor(y - alongRadius));
        int maxY = Math.min(height - 1, (int) Math.floor(y + alongRadius));

        for (int column = minX; column <= maxX; column++) {
            for (int row = minY; row <= maxY; row++) {
                double offsetX = column + 0.5 - x;
                double offsetY = row + 0.5 - y;
                double along = (offsetX * directionX + offsetY * directionY) / alongRadius;
                double across = (offsetY * directionX - offsetX * directionY) / crossRadius;
                double distance = Math.hypot(along, across);
                double weight = coverageAt(distance);
                if (column == centerX && row == centerY) {
                    weight = 1;
                } else if (dryness > 0 && Math.abs(across) > 0.25 && isDryGrain(column, row)) {
                    weight *= 1 - dryness;
                }
                if (weight > 0) {
                    applyInk(column, row, weight * darkness);
                }
            }
        }
    }

    private double coverageAt(double distance) {
        if (distance <= tip.hardCore) {
            return 1;
        }
        return distance < 1 ? (1 - distance) / (1 - tip.hardCore) : 0;
    }

    private boolean isDryGrain(int column, int row) {
        // Anchor the grain to the paper so successive stamps leave gaps in the same places.
        int grain = Integer.rotateLeft((column / grainSize) * 0x9E3779B9, 13) ^ ((row / grainSize) * 0x85EBCA6B);
        return (grain & 3) == 0;
    }

    private void applyInk(int column, int row, double weight) {
        int index = DrawingPixels.index(column, row, width, height);
        int previous = drawing.getPixel(index);
        int next = ink == 0 ? 0 : Math.max(previous, (int) Math.round(ink * weight));
        if (next != previous) {
            drawing.setPixel(index, (byte) next);
        }
    }
}
