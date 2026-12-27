package me.f0reach.magicaldialog.core.figure;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.message.Text;

/** ダイアログに同梱した 64x64 のスキン。シェーダーもこの大きさだけを扱う。 */
public record SkinImage(BufferedImage image, boolean slim) {
    static final int SIZE = 64;

    /** 展開後の大きさをヘッダーで確かめてから画素を読む。 */
    public static SkinImage decode(final String key, final byte[] png) throws IOException, InvalidDesignException {
        final ImageReader reader = ImageIO.getImageReadersByFormatName("png").next();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(png))) {
            reader.setInput(in);
            if (reader.getWidth(0) != SIZE || reader.getHeight(0) != SIZE) {
                throw new InvalidDesignException(Text.BAD_SKIN_SIZE.of(key));
            }
            final BufferedImage image = reader.read(0);
            // 腕が細いスキンは、腕の展開図の右端 2 列を使わない
            final boolean slim = IntStream.range(54, 56).allMatch(
                x -> IntStream.range(20, 32).allMatch(y -> image.getRGB(x, y) >>> 24 == 0));
            return new SkinImage(image, slim);
        } finally {
            reader.dispose();
        }
    }
}
