package games.moegirl.sinocraft.sinobrush.client;

import games.moegirl.sinocraft.sinobrush.drawing.DrawingPixels;
import games.moegirl.sinocraft.sinobrush.drawing.MutableDrawing;
import games.moegirl.sinocraft.sinobrush.item.BrushProfile;

import java.util.SplittableRandom;

/**
 * 记录一次落笔，把鼠标轨迹按固定间距盖印到画布。距离用画布像素，速度用画布像素/秒。
 * 画布宽高只用于裁剪和查找像素，界面缩放由画布控件做坐标换算。
 */
public final class BrushStroke {

    private static final double STAMP_SPACING = 0.35;
    private static final double HALF_RESPONSE_PIXELS_PER_SECOND = 40;
    private static final double TAIL_FULL_RESPONSE = 0.75;
    private static final double TAIL_DECAY_SECONDS = 0.04;
    private static final double DRY_START_RESPONSE = 0.30;
    private static final double DRY_FULL_RESPONSE = 0.85;
    private static final double MAX_DRY_INK_LOSS = 0.80;
    private static final int BRISTLE_GAP_COUNT = 4;

    // radius 和 tailLength 用画布像素，hardCore 是实墨笔芯占半径的比例。
    // responseSeconds 是笔锋跟随速度变化的时间常数。speedInkLoss 控制整体减墨，dry 控制局部飞白。
    private record Tip(double radius, double hardCore, double responseSeconds, double speedNarrowing, double stretch,
                       double speedInkLoss, double turnSpread, double tailLength, boolean dry) {
        private static final Tip ERASER = new Tip(0.75, 1, 0.020, 0, 0, 0, 0, 0, false);
        private static final Tip SHORT_LANGHAO = new Tip(0.9, 0.82, 0.020, 0.12, 0, 0, 0, 0, false);
        private static final Tip SMALL_YANGHAO = new Tip(1.35, 0.42, 0.024, 0.22, 0.08, 0.28, 0, 0.5, false);
        private static final Tip LARGE_YANGHAO = new Tip(2.25, 0.38, 0.036, 0.40, 0.43, 0.19, 0.80, 1.5, false);
        // 榜书快划时只在笔毫缝隙减墨，笔芯保留所选墨量。
        private static final Tip BANGSHU = new Tip(2.75, 0.55, 0.028, 0.11, 0.12, 0, 0, 0.6, true);

        private static Tip forProfile(BrushProfile profile) {
            return switch (profile) {
                case SHORT_LANGHAO -> SHORT_LANGHAO;
                case SMALL_YANGHAO -> SMALL_YANGHAO;
                case LARGE_YANGHAO -> LARGE_YANGHAO;
                case BANGSHU -> BANGSHU;
            };
        }
    }

    // 一条间断的笔毫缝隙。横向偏移和宽度按笔尖半径计，纵向间距按行笔像素计。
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
            // 缝隙从两端向峰值渐宽、渐亮，漂移量决定它的横向偏移。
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
    private final int ink;
    private final Tip tip;
    private final double turnRecoveryPerPixel;
    private final BristleGap[] bristleGaps;

    private boolean onPaper;
    private boolean hasOutsidePoint;
    private boolean hasDirection;
    private double lastX;
    private double lastY;
    private long lastTime;
    private double directionX;
    private double directionY;
    private double filteredSpeed;
    private double turnSpread;
    private double distanceToStamp;
    private double distanceOnStroke;

    public BrushStroke(MutableDrawing drawing, BrushProfile profile, int ink) {
        this.drawing = drawing;
        width = drawing.getWidth();
        height = drawing.getHeight();
        this.ink = ink;
        tip = ink == 0 ? Tip.ERASER : Tip.forProfile(profile);

        turnRecoveryPerPixel = tip.turnSpread / (2 * tip.radius);
        bristleGaps = tip.dry ? new BristleGap[BRISTLE_GAP_COUNT] : null;
    }

    /** 采样坐标已经换算为画布像素，time 是单调时钟的纳秒值。 */
    public void sample(double x, double y, long time) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            if (onPaper) {
                // 先写到纸边。纸外只记录最后一点，供下一次重入时定位。
                double fraction = Math.min(exitFraction(lastX, x, width), exitFraction(lastY, y, height));
                move(lastX + (x - lastX) * fraction, lastY + (y - lastY) * fraction,
                        lastTime + (long) ((time - lastTime) * fraction));
                onPaper = false;
            }
            hasOutsidePoint = true;
            lastX = x;
            lastY = y;
            lastTime = time;
        } else if (onPaper) {
            move(x, y, time);
        } else if (hasOutsidePoint) {
            // 从纸内点反向找到纸边，只补回在纸面以内的那段轨迹。
            double fraction = Math.min(exitFraction(x, lastX, width), exitFraction(y, lastY, height));
            begin(x + (lastX - x) * fraction, y + (lastY - y) * fraction,
                    time - (long) ((time - lastTime) * fraction));
            move(x, y, time);
        } else {
            begin(x, y, time);
        }
    }

    private void begin(double x, double y, long time) {
        onPaper = true;
        hasOutsidePoint = false;
        hasDirection = false;
        directionX = 1;
        directionY = 0;
        filteredSpeed = 0;
        turnSpread = 0;
        lastX = x;
        lastY = y;
        lastTime = time;
        distanceToStamp = STAMP_SPACING;
        distanceOnStroke = 0;
        if (bristleGaps != null) {
            startBristles(x, y);
        }
        stamp(x, y, 1, 0, 0, 0);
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

        double elapsedSeconds = Math.max(1L, time - lastTime) * 1.0e-9;
        double pixelsPerSecond = length / elapsedSeconds;
        // 转折处按入弯时的笔速铺毫，出弯后随行程恢复。
        turnSpread = Math.max(turnSpread, tip.turnSpread * turn * speedResponse(filteredSpeed));
        double distance = distanceToStamp;
        for (; distance <= length; distance += STAMP_SPACING) {
            double stampSpeed = speedAfter(pixelsPerSecond, elapsedSeconds * distance / length);
            stamp(lastX + distance * directionX, lastY + distance * directionY,
                    1 + spreadAfter(distance), 0, distanceOnStroke + distance, speedResponse(stampSpeed));
        }
        filteredSpeed = speedAfter(pixelsPerSecond, elapsedSeconds);
        turnSpread = spreadAfter(length);
        distanceToStamp = distance - length;
        distanceOnStroke += length;
        lastX = x;
        lastY = y;
        lastTime = time;
    }

    // 段内按匀速运动求每个笔印时刻的指数平滑值，分段采样时也保持相同的提按过程。
    private double speedAfter(double pixelsPerSecond, double seconds) {
        double weight = -Math.expm1(-seconds / tip.responseSeconds);
        return filteredSpeed + (pixelsPerSecond - filteredSpeed) * weight;
    }

    private static double speedResponse(double pixelsPerSecond) {
        double ratio = pixelsPerSecond / HALF_RESPONSE_PIXELS_PER_SECOND;
        return ratio * ratio / (1 + ratio * ratio);
    }

    private double spreadAfter(double distance) {
        return Math.max(0, turnSpread - distance * turnRecoveryPerPixel);
    }

    /** 不提供抬笔时间时，按最后一次移动后立即抬笔处理。 */
    public void finish() {
        finish(lastTime);
    }

    /** time 是实际抬笔时刻。停顿只缩短收锋，终点仍按最后一次行笔补印。 */
    public void finish(long time) {
        if (!onPaper || !hasDirection) {
            return;
        }

        double response = speedResponse(filteredSpeed);
        stamp(lastX, lastY, 1 + turnSpread, 0, distanceOnStroke, response);
        // lastTime 只随移动更新，因此原地等待后抬笔也能算出停顿时间。
        double pauseSeconds = Math.max(0, time - lastTime) * 1.0e-9;
        double releaseResponse = response * Math.exp(-pauseSeconds / TAIL_DECAY_SECONDS);
        double tailLength = tip.tailLength * Math.min(1, releaseResponse / TAIL_FULL_RESPONSE);
        for (double distance = STAMP_SPACING; distance <= tailLength; distance += STAMP_SPACING) {
            double taper = distance / tailLength;
            double size = (1 - 0.75 * taper) * (1 + spreadAfter(distance));
            stamp(lastX + distance * directionX, lastY + distance * directionY,
                    size, taper, distanceOnStroke + distance, response);
        }
    }

    public void breakSegment() {
        onPaper = false;
        hasOutsidePoint = false;
    }

    private void stamp(double x, double y, double size, double taper, double dabDistance, double response) {
        double crossRadius = tip.radius * size * (1 - tip.speedNarrowing * response);
        double alongRadius = crossRadius * (1 + tip.stretch * response);
        double darkness = (1 - tip.speedInkLoss * response) * (1 - 0.7 * taper);
        double dryness = tip.dry ? smoothstep((response - DRY_START_RESPONSE) / (DRY_FULL_RESPONSE - DRY_START_RESPONSE)) : 0;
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
                    // 把像素投影到整笔的行程，直线上的重叠笔印会对齐同一段飞白。
                    double position = dabDistance + along;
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
        // 叠墨取两者中较深的档位，选 0 档才清除经过的墨迹。
        int next = ink == 0 ? 0 : Math.max(previous, (int) Math.round(ink * weight));
        if (next != previous) {
            drawing.setPixel(index, (byte) next);
        }
    }
}
