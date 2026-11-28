package games.moegirl.sinocraft.sinobrush.client;

import games.moegirl.sinocraft.sinobrush.SBRConstants;
import games.moegirl.sinocraft.sinobrush.drawing.DrawingPixels;
import games.moegirl.sinocraft.sinobrush.drawing.MutableDrawing;
import games.moegirl.sinocraft.sinobrush.item.BrushProfile;

import java.util.SplittableRandom;

public final class BrushStroke {

    private static final double BASE_STAMP_SPACING = 0.35;
    private static final double FULL_SPEED_IN_PAPER_LENGTHS_PER_SECOND = 1.5;
    private static final double DRY_START_SPEED = 0.30;
    private static final double DRY_FULL_SPEED = 0.65;
    private static final double MAX_DRY_INK_LOSS = 0.80;
    private static final int BRISTLE_GAP_COUNT = 4;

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

    private record BristleGap(double offset, double halfWidth, double spacing, double phase, int seed) {
        private double coverage(double distance, double across, double pixelHalfWidth) {
            double cycle = distance / spacing + phase;
            int index = (int) Math.floor(cycle);
            double progress = cycle - index;
            int variation = seed ^ (index * 0x9E3779B9);
            variation = (variation ^ (variation >>> 16)) * 0x7FEB352D;
            variation = (variation ^ (variation >>> 15)) * 0x846CA68B;
            variation ^= variation >>> 16;

            double start = 0.05 + 0.22 * variationAt(variation);
            double end = 0.57 + 0.38 * variationAt(variation >>> 8);
            if (progress <= start || progress >= end) {
                return 0;
            }
            double peak = start + (end - start) * (0.30 + 0.40 * variationAt(variation >>> 24));
            double envelope = smoothstep(Math.min((progress - start) / (peak - start), (end - progress) / (end - peak)));
            double drift = variationAt(variation >>> 16) - 0.5;
            double center = offset + drift * (0.10 + 0.22 * progress);
            double gapHalfWidth = halfWidth * (0.10 + 0.90 * envelope);
            double overlap = gapHalfWidth + pixelHalfWidth - Math.abs(across - center);
            double coverage = Math.clamp(overlap, 0, 2 * Math.min(gapHalfWidth, pixelHalfWidth)) / (2 * pixelHalfWidth);
            return coverage * envelope;
        }

        private static double variationAt(int bits) {
            return (bits & 0xFF) / 255.0;
        }
    }

    private final MutableDrawing drawing;
    private final int width;
    private final int height;
    private final int paperLength;
    private final int ink;
    private final Tip tip;
    private final double paperScale;
    private final double radius;
    private final double stampSpacing;
    private final double tailLength;
    private final double turnRecoveryPerPixel;
    private final BristleGap[] bristleGaps;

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
    private double distanceOnStroke;

    public BrushStroke(MutableDrawing drawing, BrushProfile profile, int ink) {
        this.drawing = drawing;
        width = drawing.getWidth();
        height = drawing.getHeight();
        paperLength = Math.max(width, height);
        this.ink = ink;
        tip = ink == 0 ? Tip.ERASER : Tip.forProfile(profile);

        paperScale = Math.max(1, paperLength / (double) SBRConstants.XUAN_PAPER_BASE_LENGTH);
        radius = tip.radius * paperScale;
        stampSpacing = BASE_STAMP_SPACING * paperScale;
        tailLength = tip.tailLength * paperScale;
        turnRecoveryPerPixel = tip.turnSpread / (2 * radius);
        bristleGaps = tip.dry ? new BristleGap[BRISTLE_GAP_COUNT] : null;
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
            distanceOnStroke = 0;
            if (bristleGaps != null) {
                startBristles(x, y);
            }
            stamp(x, y, 1, 0, 0);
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
            stamp(lastX + distance * directionX, lastY + distance * directionY,
                    1 + spreadAfter(distance), 0, distanceOnStroke + distance);
        }
        turnSpread = spreadAfter(length);
        distanceToStamp = distance - length;
        distanceOnStroke += length;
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

        stamp(lastX, lastY, 1 + turnSpread, 0, distanceOnStroke);
        for (double distance = stampSpacing; distance <= tailLength; distance += stampSpacing) {
            double taper = distance / tailLength;
            double size = (1 - 0.75 * taper) * (1 + spreadAfter(distance));
            stamp(lastX + distance * directionX, lastY + distance * directionY, size, taper, distanceOnStroke + distance);
        }
    }

    public void breakSegment() {
        onPaper = false;
    }

    private void stamp(double x, double y, double size, double taper, double dabDistance) {
        double crossRadius = radius * size * (1 - tip.speedNarrowing * speed);
        double alongRadius = crossRadius * (1 + tip.stretch * speed);
        double darkness = (1 - tip.speedInkLoss * speed) * (1 - 0.7 * taper);
        double dryness = tip.dry ? Math.clamp((speed - DRY_START_SPEED) / (DRY_FULL_SPEED - DRY_START_SPEED), 0, 1) : 0;
        double pixelHalfWidth = 0.5 / crossRadius;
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
                double along = offsetX * directionX + offsetY * directionY;
                double across = (offsetY * directionX - offsetX * directionY) / crossRadius;
                double distance = Math.hypot(along / alongRadius, across);
                double weight = coverageAt(distance);
                if (column == centerX && row == centerY) {
                    weight = 1;
                } else if (weight > 0 && dryness > 0) {
                    // Project onto the stroke, so overlapping dabs on a straight run share the same bristle marks.
                    double position = (dabDistance + along) / paperScale;
                    weight *= 1 - MAX_DRY_INK_LOSS * dryness * bristleLoss(position, across, pixelHalfWidth);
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

    private void startBristles(double x, double y) {
        var random = new SplittableRandom(Double.doubleToLongBits(x) ^ Long.rotateLeft(Double.doubleToLongBits(y), 27));
        for (int i = 0; i < bristleGaps.length; i++) {
            double offset = (i - (BRISTLE_GAP_COUNT - 1) / 2.0) * 0.43 + random.nextDouble(-0.11, 0.11);
            bristleGaps[i] = new BristleGap(offset, random.nextDouble(0.09, 0.17),
                    random.nextDouble(6, 12), random.nextDouble(), random.nextInt());
        }
    }

    private double bristleLoss(double distance, double across, double pixelHalfWidth) {
        double loss = 0;
        for (BristleGap bristleGap : bristleGaps) {
            loss = Math.max(loss, bristleGap.coverage(distance, across, pixelHalfWidth));
        }
        return loss * smoothstep((distance - 0.75) / 3);
    }

    private static double smoothstep(double value) {
        double t = Math.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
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
