package me.f0reach.magicaldialog.core.pack;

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

final class Images {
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

    static byte[] encode(final BufferedImage image) throws IOException {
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
