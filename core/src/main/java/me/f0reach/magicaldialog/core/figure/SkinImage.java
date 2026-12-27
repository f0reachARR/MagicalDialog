package me.f0reach.magicaldialog.core.figure;

import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.message.Text;

/** ダイアログに同梱したスキン。シェーダーに渡す 64x64 の配置に揃えてある。 */
public record SkinImage(BufferedImage image, boolean slim) {
    static final int SIZE = 64;
    private static final int OLD_HEIGHT = 32;
    /** 古い配置の手足の面。元の横位置、反転後の横位置、縦位置、幅、高さ */
    private static final int[][] LIMB_FACES = {
        {4, 4, 0, 4, 4}, {8, 8, 0, 4, 4}, {0, 8, 4, 4, 12}, {4, 4, 4, 4, 12}, {8, 0, 4, 4, 12}, {12, 12, 4, 4, 12}};

    /** 展開後の大きさをヘッダーで確かめてから画素を読む。 */
    public static SkinImage decode(final String key, final byte[] png) throws IOException, InvalidDesignException {
        final ImageReader reader = ImageIO.getImageReadersByFormatName("png").next();
        final BufferedImage source;
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(png))) {
            reader.setInput(in);
            final int height = reader.getHeight(0);
            if (reader.getWidth(0) != SIZE || height != SIZE && height != OLD_HEIGHT) {
                throw new InvalidDesignException(Text.BAD_SKIN_SIZE.of(key));
            }
            source = reader.read(0);
        } finally {
            reader.dispose();
        }
        final BufferedImage image = square(source);
        if (source.getHeight() == OLD_HEIGHT) {
            modernize(image);
            return new SkinImage(image, false);
        }
        // 腕が細いスキンは、腕の展開図の右端 2 列を使わない
        return new SkinImage(image, matches(image, 54, 20, 56, 32, alpha -> alpha == 0));
    }

    public byte[] png() throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    /** 透明な画素の色も残す。いちばん下の層の透明は、ゲームでも無視されて色だけが使われる。 */
    private static BufferedImage square(final BufferedImage source) {
        final BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        // 白黒の PNG は getRGB で明るさが変換されてしまうので、値をそのまま読む
        final boolean gray = source.getColorModel().getColorSpace().getType() == ColorSpace.TYPE_GRAY;
        final int max = (1 << source.getSampleModel().getSampleSize(0)) - 1;
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < SIZE; x++) {
                final int argb = source.getRGB(x, y);
                image.setRGB(x, y, gray
                    ? argb & 0xFF000000 | source.getRaster().getSample(x, y, 0) * 255 / max * 0x010101 : argb);
            }
        }
        return image;
    }

    /** 左の手足がない配置を、クライアントと同じ規則で直す。 */
    private static void modernize(final BufferedImage image) {
        for (final int[] limb : new int[][] {{0, 16, 16, 48}, {40, 16, 32, 48}}) {
            for (final int[] face : LIMB_FACES) {
                for (int y = 0; y < face[4]; y++) {
                    for (int x = 0; x < face[3]; x++) {
                        image.setRGB(limb[2] + face[1] + face[3] - 1 - x, limb[3] + face[2] + y,
                            image.getRGB(limb[0] + face[0] + x, limb[1] + face[2] + y));
                    }
                }
            }
        }
        // 右半分に透けた画素がなければ、帽子はないものとして扱われる
        if (matches(image, 32, 0, 64, 32, alpha -> alpha >= 128)) {
            image.setRGB(32, 0, 32, 16, new int[32 * 16], 0, 32);
        }
    }

    private static boolean matches(
        final BufferedImage image, final int x0, final int y0, final int x1, final int y1, final IntPredicate alpha
    ) {
        return IntStream.range(x0, x1).allMatch(
            x -> IntStream.range(y0, y1).allMatch(y -> alpha.test(image.getRGB(x, y) >>> 24)));
    }
}
