package me.f0reach.magicaldialog.example;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

/** Draws the artwork at startup. You can also load PNG files from the jar or the data folder. */
final class Art {
    /** 0 is transparent, 1 the outline, and 2 to 4 are the shades of the gem. */
    private static final String[] GEM = {
        "0000000000000000", "0000000000000000", "0000111111110000", "0001442233331000", "0014422222333100",
        "0144222222233310", "0142222222223310", "0114422222333110", "0011442223331100", "0001144233311000",
        "0000114233110000", "0000011331100000", "0000001111000000", "0000000110000000", "0000000000000000",
        "0000000000000000",
    };

    private Art() {
    }

    private static byte[] png(final int w, final int h, final Consumer<Graphics2D> draw) {
        final BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        draw.accept(graphics);
        graphics.dispose();
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", out);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** A plate with a light and a dark edge, like the inventory screen. */
    static byte[] plate(final int w, final int h, final int fill, final boolean raised) {
        return png(w, h, g -> {
            g.setColor(new Color(0x1B1B1B));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(raised ? 0xFFFFFF : 0x373737));
            g.fillRect(1, 1, w - 2, h - 2);
            g.setColor(new Color(raised ? 0x555555 : 0xFFFFFF));
            g.fillRect(2, 2, w - 3, h - 3);
            g.setColor(new Color(fill));
            g.fillRect(2, 2, w - 4, h - 4);
        });
    }

    /** A translucent sheet laid over an element while the player points at it. */
    static byte[] glow() {
        return png(1, 1, g -> {
            g.setColor(new Color(255, 255, 255, 70));
            g.fillRect(0, 0, 1, 1);
        });
    }

    static byte[] gem(final Gem gem) {
        final int[] shades = {
            0, 0xFF1B1B1B, Color.HSBtoRGB(gem.hue(), 0.75f, 0.85f), Color.HSBtoRGB(gem.hue(), 0.85f, 0.6f),
            Color.HSBtoRGB(gem.hue(), 0.25f, 1f),
        };
        return png(16, 16, g -> {
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    g.setColor(new Color(shades[GEM[y].charAt(x) - '0'], true));
                    g.fillRect(x, y, 1, 1);
                }
            }
        });
    }
}
