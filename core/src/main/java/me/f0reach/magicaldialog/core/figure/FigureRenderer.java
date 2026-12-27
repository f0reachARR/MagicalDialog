package me.f0reach.magicaldialog.core.figure;

import java.awt.image.BufferedImage;
import java.util.stream.IntStream;

/**
 * {@code figure.glsl} と同じ絵を画像に描く。独自のシェーダーを使えない統合版に、コマ送りで見せるため。
 * 計算の順序もシェーダーに合わせてあるので、片方を変えたらもう片方も変える。
 */
public final class FigureRenderer {
    private static final double VIEW_W = 22.5;
    private static final double VIEW_H = 36;
    private static final double START = Math.toRadians(-25);
    private static final double PITCH = Math.toRadians(14);
    private static final double[] LIGHT = {-0.35, 0.55, 0.76};
    private static final int SAMPLES = 2;

    /** 部位の展開図の左上、上着の展開図の左上、大きさ、中心、上着の膨らみ */
    private record Part(int u, int v, int outerU, int outerV, int[] size, double[] center, double grow) {
    }

    private final int[] skin;
    private final Part[] parts;

    public FigureRenderer(final SkinImage skin) {
        this.skin = skin.image().getRGB(0, 0, SkinImage.SIZE, SkinImage.SIZE, null, 0, SkinImage.SIZE);
        final int[] arm = {skin.slim() ? 3 : 4, 12, 4};
        final int[] leg = {4, 12, 4};
        final double shoulder = skin.slim() ? 5.5 : 6;
        this.parts = new Part[] {
            new Part(0, 0, 32, 0, new int[] {8, 8, 8}, new double[] {0, 28, 0}, 0.5),
            new Part(16, 16, 16, 32, new int[] {8, 12, 4}, new double[] {0, 18, 0}, 0.25),
            new Part(40, 16, 40, 32, arm, new double[] {-shoulder, 18, 0}, 0.25),
            new Part(32, 48, 48, 48, arm, new double[] {shoulder, 18, 0}, 0.25),
            new Part(0, 16, 0, 32, leg, new double[] {-2, 6, 0}, 0.25),
            new Part(16, 48, 0, 48, leg, new double[] {2, 6, 0}, 0.25),
        };
    }

    /**
     * 一周を等分したコマを横に並べる。
     *
     * @param gutter 各コマの左右に空ける透明な隙間
     */
    public BufferedImage strip(final int frames, final int w, final int h, final int gutter) {
        final int step = w + 2 * gutter;
        final int width = step * frames;
        final int[] pixels = new int[width * h];
        IntStream.range(0, frames * h).parallel().forEach(row -> {
            final int frame = row / h;
            final int y = row % h;
            final double[] toModel = toModel(START + 2 * Math.PI * frame / frames);
            for (int x = 0; x < w; x++) {
                pixels[y * width + frame * step + gutter + x] = pixel(toModel, x, y, w, h);
            }
        });
        final BufferedImage out = new BufferedImage(width, h, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, width, h, pixels, 0, width);
        return out;
    }

    /** 視点の座標をモデルの座標に直す行列。行の順。 */
    private static double[] toModel(final double yaw) {
        final double cy = Math.cos(yaw);
        final double sy = Math.sin(yaw);
        final double cp = Math.cos(PITCH);
        final double sp = Math.sin(PITCH);
        return new double[] {cy, sy * sp, -sy * cp, 0, cp, sp, sy, -cy * sp, cy * cp};
    }

    private static double[] apply(final double[] m, final double x, final double y, final double z) {
        return new double[] {
            m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z};
    }

    private int pixel(final double[] toModel, final int x, final int y, final int w, final int h) {
        final double[] ray = apply(toModel, 0, 0, -1);
        for (int i = 0; i < 3; i++) {
            ray[i] += Math.abs(ray[i]) < 1e-5 ? 1e-5 : 0;
        }
        final double[] light = apply(toModel, LIGHT[0], LIGHT[1], LIGHT[2]);
        double red = 0;
        double green = 0;
        double blue = 0;
        int hits = 0;
        for (int i = 0; i < SAMPLES * SAMPLES; i++) {
            final double px = ((x + (i % SAMPLES + 0.5) / SAMPLES) / w - 0.5) * VIEW_W;
            final double py = (0.5 - (y + (i / SAMPLES + 0.5) / SAMPLES) / h) * VIEW_H;
            final double[] from = apply(toModel, px, py, 100);
            from[1] += 16;
            final Hit hit = new Hit();
            for (final Part part : parts) {
                box(hit, from, ray, light, part, false);
            }
            for (final Part part : parts) {
                box(hit, from, ray, light, part, true);
            }
            if (hit.brightness > 0) {
                red += (hit.color >> 16 & 255) * hit.brightness;
                green += (hit.color >> 8 & 255) * hit.brightness;
                blue += (hit.color & 255) * hit.brightness;
                hits++;
            }
        }
        if (hits == 0) {
            return 0;
        }
        return Math.round(255f * hits / (SAMPLES * SAMPLES)) << 24
            | channel(red / hits) << 16 | channel(green / hits) << 8 | channel(blue / hits);
    }

    private static int channel(final double value) {
        return (int) Math.clamp(Math.round(value), 0, 255);
    }

    private static final class Hit {
        private double distance = Double.MAX_VALUE;
        private int color;
        private double brightness;
    }

    private void box(
        final Hit hit, final double[] from, final double[] ray, final double[] light, final Part part,
        final boolean outer
    ) {
        double enter = -Double.MAX_VALUE;
        double leave = Double.MAX_VALUE;
        int enterAxis = 0;
        int leaveAxis = 0;
        for (int i = 0; i < 3; i++) {
            final double extent = part.size[i] / 2.0 + (outer ? part.grow : 0);
            final double a = (-extent - from[i] + part.center[i]) / ray[i];
            final double b = (extent - from[i] + part.center[i]) / ray[i];
            if (Math.min(a, b) > enter) {
                enter = Math.min(a, b);
                enterAxis = i;
            }
            if (Math.max(a, b) < leave) {
                leave = Math.max(a, b);
                leaveAxis = i;
            }
        }
        if (enter > leave) {
            return;
        }
        // 上着の透けた所からは、反対側の面の裏が見える
        for (int side = 0; side < (outer ? 2 : 1); side++) {
            final double t = side == 0 ? enter : leave;
            if (t >= hit.distance) {
                return;
            }
            final int axis = side == 0 ? enterAxis : leaveAxis;
            final double normal = side == 0 ? -Math.signum(ray[axis]) : Math.signum(ray[axis]);
            final double[] q = new double[3];
            for (int i = 0; i < 3; i++) {
                final double extent = part.size[i] / 2.0 + (outer ? part.grow : 0);
                q[i] = (from[i] - part.center[i] + ray[i] * t) / extent * 0.5 + 0.5;
            }
            final int texel = face(outer ? part.outerU : part.u, outer ? part.outerV : part.v, part.size, axis, normal > 0, q);
            if (!outer || texel >>> 24 > 25) {
                hit.distance = t;
                hit.color = texel;
                hit.brightness = 0.62 + 0.38 * Math.max(0, normal * light[axis]);
                return;
            }
        }
    }

    /** 箱の面の上の点 q（0 から 1）に当たる、スキン画像の色。展開図はどの部位も同じ並び。 */
    private int face(
        final int u, final int v, final int[] size, final int axis, final boolean positive, final double[] q
    ) {
        final int w = size[0];
        final int h = size[1];
        final int d = size[2];
        return switch (axis) {
            case 2 -> positive
                ? texel(u + d, v + d, w, h, q[0], 1 - q[1]) : texel(u + 2 * d + w, v + d, w, h, 1 - q[0], 1 - q[1]);
            case 0 -> positive
                ? texel(u + d + w, v + d, d, h, 1 - q[2], 1 - q[1]) : texel(u, v + d, d, h, q[2], 1 - q[1]);
            default -> texel(positive ? u + d : u + d + w, v, w, d, q[0], q[2]);
        };
    }

    private int texel(final int u, final int v, final int w, final int h, final double x, final double y) {
        return skin[(v + Math.clamp((int) Math.floor(y * h), 0, h - 1)) * SkinImage.SIZE
            + u + Math.clamp((int) Math.floor(x * w), 0, w - 1)];
    }
}
