package me.f0reach.magicaldialog.core.pack;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.message.Text;

public final class Images {
    /** シェーダーは不透明度 0.1 未満の画素を描かない。 */
    private static final int VISIBLE_ALPHA = 26;

    private Images() {
    }

    /** 展開後の大きさをヘッダーで確かめてから画素を読む。 */
    static BufferedImage decode(final byte[] png, final Design.Layer layer, final int scale)
        throws IOException, InvalidDesignException {
        final ImageReader reader = ImageIO.getImageReadersByFormatName("png").next();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(png))) {
            reader.setInput(in);
            if (reader.getWidth(0) != layer.w() * scale || reader.getHeight(0) != layer.h() * scale * layer.frames()) {
                throw new InvalidDesignException(Text.BAD_IMAGE_SIZE.of(layer.key()));
            }
            return reader.read(0);
        } finally {
            reader.dispose();
        }
    }

    /** 縦横比を保って中央に収める。拡大はドット絵のまま行う。 */
    static BufferedImage fit(final BufferedImage source, final int w, final int h) {
        final double ratio = Math.min((double) w / source.getWidth(), (double) h / source.getHeight());
        final int innerW = Math.max(1, (int) Math.round(source.getWidth() * ratio));
        final int innerH = Math.max(1, (int) Math.round(source.getHeight() * ratio));
        final BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        final var graphics = out.createGraphics();
        graphics.drawImage(ratio < 1 ? shrink(source, innerW, innerH) : source,
            (w - innerW) / 2, (h - innerH) / 2, innerW, innerH, null);
        graphics.dispose();
        return out;
    }

    /** 一度に半分までしか縮めない。それ以上だと、読まれない画素ができて細い線が消える。 */
    public static BufferedImage shrink(final BufferedImage source, final int w, final int h) {
        BufferedImage image = source;
        do {
            final int nextW = Math.max(w, (image.getWidth() + 1) / 2);
            final int nextH = Math.max(h, (image.getHeight() + 1) / 2);
            final BufferedImage next = new BufferedImage(nextW, nextH, BufferedImage.TYPE_INT_ARGB_PRE);
            final var graphics = next.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(image, 0, 0, nextW, nextH, null);
            graphics.dispose();
            image = next;
        } while (image.getWidth() > w || image.getHeight() > h);
        return image;
    }

    public static byte[] encode(final BufferedImage image) throws IOException {
        final ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        return png.toByteArray();
    }

    static boolean isBlank(final int[] pixels) {
        for (final int pixel : pixels) {
            if (pixel >>> 24 >= VISIBLE_ALPHA) {
                return false;
            }
        }
        return true;
    }
}
