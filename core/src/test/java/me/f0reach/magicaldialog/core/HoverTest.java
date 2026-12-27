package me.f0reach.magicaldialog.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import me.f0reach.magicaldialog.core.canvas.CanvasComposer;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.DesignValidator;
import me.f0reach.magicaldialog.core.design.ElementType;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.pack.ClientVersion;
import me.f0reach.magicaldialog.core.pack.CompiledDialog;
import me.f0reach.magicaldialog.core.pack.HoverTile;
import me.f0reach.magicaldialog.core.pack.PackBuilder;
import me.f0reach.magicaldialog.core.text.FontMetrics;
import me.f0reach.magicaldialog.core.text.LiveTextLayout;
import me.f0reach.magicaldialog.core.text.RenderContext;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

final class HoverTest {
    private static final RenderContext CONTEXT = new RenderContext() {
        @Override
        public String apply(final String token) {
            return null;
        }

        @Override
        public boolean hasPermission(final String permission) {
            return false;
        }
    };

    private static final byte[] SMALL = png(40, 20);

    private static Design.Element box(final String id, final String tooltip, final String hoverOf) {
        return new Design.Element(id, ElementType.BOX, 10, 10, 40, 20, null, null, null, null, null, tooltip, null, hoverOf);
    }

    private static Design design(final int w, final int h, final int scale, final Design.Layer... layers) {
        return new Design(1, "test", "", w, h, scale, true,
            List.of(box("a", "text", null), box("b", null, "a")), List.of(), List.of(), 1, List.of(layers));
    }

    private static byte[] png(final int w, final int h) {
        final BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                image.setRGB(x, y, 0xFF000000 | x << 12 | y);
            }
        }
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", out);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** hover.glsl と同じ計算で、タイルをキャンバス座標の画素に戻す。 */
    private static BufferedImage decode(
        final List<HoverTile> tiles, final Map<String, byte[]> files, final int w, final int h, final int scale
    ) throws Exception {
        final BufferedImage out = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_ARGB);
        for (final HoverTile tile : tiles) {
            final int r = tile.color() >> 16;
            final int g = tile.color() >> 8 & 255;
            assertEquals(9, r >> 4);
            assertTrue(Math.abs((r & 15) - 8) <= 2 * scale && (g >> 4) < 2 * scale);
            assertEquals(scale, (g >> 2 & 3) + 1);
            assertEquals(h + 10, (g & 3) << 8 | tile.color() & 255);
            final int size = 256 / scale;
            final BufferedImage texture = ImageIO.read(new ByteArrayInputStream(files.get(
                "assets/magicaldialog/textures/font/test/" + Integer.toHexString(tile.character()) + ".png")));
            assertEquals(256, texture.getWidth());
            assertEquals(256, texture.getHeight());
            final int x = w / 2 + ((r & 15) - 8) * size;
            out.createGraphics().drawImage(texture, x * scale, (g >> 4) * size * scale, null);
        }
        return out;
    }

    @ParameterizedTest
    @CsvSource({"300, 215, 4", "300, 215, 3", "1024, 512, 1", "1024, 512, 4", "310, 26, 2"})
    void tilesLandWhereTheLayerWasDrawn(final int w, final int h, final int scale) throws Exception {
        final byte[] image = png((w - 7) * scale, (h - 5) * scale);
        final PackBuilder pack = new PackBuilder(true);
        final CompiledDialog dialog = pack.add(
            design(w, h, scale, new Design.Layer("l0", 7, 5, w - 7, h - 5, null, "a")), key -> image);
        final List<HoverTile> tiles = dialog.hovers().get("a").getFirst().glyphs();
        final BufferedImage expected = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_ARGB);
        expected.createGraphics().drawImage(ImageIO.read(new ByteArrayInputStream(image)), 7 * scale, 5 * scale, null);
        final BufferedImage actual = decode(tiles, new ClientSimulator(pack.build()).files(), w, h, scale);
        assertArrayEquals(
            expected.getRGB(0, 0, w * scale, h * scale, null, 0, w * scale),
            actual.getRGB(0, 0, w * scale, h * scale, null, 0, w * scale));
    }

    /** animation.glsl と同じ計算で、各コマをキャンバス座標の画素に戻す。 */
    @ParameterizedTest
    @CsvSource({"300, 215, 4, 70, 130, 5", "300, 215, 2, 64, 100, 16", "1024, 512, 1, 300, 300, 3", "60, 26, 4, 7, 5, 64"})
    void everyFrameLandsWhereTheLayerWasDrawn(
        final int w, final int h, final int scale, final int lw, final int lh, final int frames
    ) throws Exception {
        final int x = w - lw;
        final int y = h - lh;
        final byte[] strip = png(lw * scale, lh * scale * frames);
        final PackBuilder pack = new PackBuilder(true);
        final CompiledDialog dialog = pack.add(
            design(w, h, scale, new Design.Layer("l0", x, y, lw, lh, null, "a", frames, 3)), key -> strip);
        final BufferedImage expected = ImageIO.read(new ByteArrayInputStream(strip));
        final BufferedImage actual = new BufferedImage(lw * scale, lh * scale * frames, BufferedImage.TYPE_INT_ARGB);
        final Map<String, byte[]> files = new ClientSimulator(pack.build()).files();
        for (final HoverTile tile : dialog.hovers().get("a").getFirst().glyphs()) {
            assertEquals(0x8A5, tile.color() >> 12);
            assertEquals(scale, (tile.color() >> 10 & 3) + 1);
            assertEquals(h + 10, tile.color() & 1023);
            final BufferedImage sheet = ImageIO.read(new ByteArrayInputStream(files.get(
                "assets/magicaldialog/textures/font/test/" + Integer.toHexString(tile.character()) + ".png")));
            assertEquals(1, sheet.getRGB(0, 255) >>> 24);
            final int place = sheet.getRGB(0, 255) & 0xFFFFFF;
            final int size = sheet.getRGB(1, 255) & 0xFFFFFF;
            final int range = sheet.getRGB(2, 255) & 0xFFFFFF;
            assertEquals(3, (size & 255) + 1);
            assertEquals(frames, range & 255);
            final int cw = ((size >> 16) + 1) * scale;
            final int ch = ((size >> 8 & 255) + 1) * scale;
            final int left = ((place >> 9) - 512 + w / 2 - x) * scale;
            final int top = ((place & 511) - y) * scale;
            for (int i = 0; i < (range >> 8 & 255); i++) {
                final int columns = 256 / cw;
                actual.createGraphics().drawImage(
                    sheet.getSubimage(i % columns * cw, i / columns * ch, cw, ch),
                    left, top + ((range >> 16) + i) * lh * scale, null);
            }
        }
        final int width = expected.getWidth();
        assertArrayEquals(
            expected.getRGB(0, 0, width, expected.getHeight(), null, 0, width),
            actual.getRGB(0, 0, width, expected.getHeight(), null, 0, width));
    }

    @Test
    void onlyHoverLayersCanBeAnimated() {
        final Design still = design(300, 215, 1, new Design.Layer("l0", 0, 0, 40, 20, null, null, 4, 2));
        assertThrows(InvalidDesignException.class, () -> DesignValidator.validate(still, false));
    }

    @ParameterizedTest
    @CsvSource({"2147483647, 0, 40, 20", "0, 2147483647, 40, 20", "1, 1, 2147483647, 2147483647", "261, 0, 40, 20"})
    void layersOutsideTheCanvasAreRejected(final int x, final int y, final int w, final int h) {
        final Design outside = design(300, 215, 4, new Design.Layer("l0", x, y, w, h, null, "a", 2, 2));
        assertThrows(InvalidDesignException.class, () -> DesignValidator.validate(outside, false));
    }

    @Test
    void overlayReplacesTheTooltipOnlyForSupportedClients() throws Exception {
        final CompiledDialog dialog = new PackBuilder(true).add(
            design(300, 215, 1, new Design.Layer("l0", 0, 0, 40, 20, null, "a")), key -> SMALL);
        final CanvasComposer composer = new CanvasComposer(new LiveTextLayout(FontMetrics.load()));
        final AtomicReference<Component> tiles = new AtomicReference<>();
        final HoverEvent<?> marker = HoverEvent.showText(Component.text("overlay"));
        final Component supported = composer.compose(dialog, CONTEXT, new CanvasComposer.Interactions(e -> null, c -> {
            tiles.set(c);
            return marker;
        }));
        assertTrue(supported.children().stream().anyMatch(c -> marker.equals(c.hoverEvent())));
        assertEquals(1, tiles.get().children().size());
        assertEquals(1, assertInstanceOf(TextComponent.class, tiles.get().children().getFirst()).content().length());

        final Component fallback = composer.compose(dialog, CONTEXT, new CanvasComposer.Interactions(e -> null, null));
        assertTrue(fallback.children().stream()
            .anyMatch(c -> HoverEvent.showText(Component.text("text")).equals(c.hoverEvent())));
    }

    @Test
    void shadersAreOnlyIncludedWhenUsedAndNeverForUnknownVersions() throws Exception {
        final Design design = design(300, 215, 1, new Design.Layer("l0", 0, 0, 40, 20, null, "a"));
        final PackBuilder disabled = new PackBuilder(false);
        disabled.add(design, key -> SMALL);
        assertFalse(files(disabled).keySet().stream().anyMatch(f -> f.contains("shaders")));

        final PackBuilder enabled = new PackBuilder(true);
        enabled.add(design, key -> SMALL);
        final Map<String, byte[]> files = files(enabled);
        assertFalse(files.containsKey("assets/minecraft/shaders/core/text.vsh"));
        final var entries = JsonParser.parseString(new String(files.get("pack.mcmeta"), StandardCharsets.UTF_8))
            .getAsJsonObject().getAsJsonObject("overlays").getAsJsonArray("entries");
        assertEquals(ClientVersion.values().length, entries.size());
        for (final var entry : entries) {
            final String directory = entry.getAsJsonObject().get("directory").getAsString();
            assertTrue(files.containsKey(directory + "/assets/minecraft/shaders/core/text.vsh"), directory);
        }
        assertEquals(List.of(88, 97, 104), entries.asList().stream()
            .map(e -> e.getAsJsonObject().get("max_format").getAsInt()).collect(Collectors.toList()));
        assertTrue(ClientVersion.ofProtocol(779).isPresent());
        assertTrue(ClientVersion.ofProtocol(780).isEmpty());
    }

    private static Map<String, byte[]> files(final PackBuilder pack) throws Exception {
        return new ClientSimulator(pack.build()).files();
    }

    @Test
    void markerNeverMatchesNamedColorsOrTheirShadows() throws Exception {
        final HoverTile tile = new PackBuilder(true).add(
            design(300, 215, 1, new Design.Layer("l0", 0, 0, 40, 20, null, "a")), key -> SMALL)
            .hovers().get("a").getFirst().glyphs().getFirst();
        for (final NamedTextColor color : NamedTextColor.NAMES.values()) {
            assertNotEquals(tile.color() >> 20, color.red() >> 4, color.toString());
            assertNotEquals(tile.color() >> 20, color.red() / 4 >> 4, color.toString());
        }
    }

    @Test
    void hoverElementsCannotBeNested() {
        final Design nested = new Design(1, "test", "", 300, 215, 1, true,
            List.of(box("a", null, null), box("b", null, "a"), box("c", null, "b")),
            List.of(), List.of(), 1, List.of());
        assertThrows(InvalidDesignException.class, () -> DesignValidator.validate(nested, false));
    }
}
