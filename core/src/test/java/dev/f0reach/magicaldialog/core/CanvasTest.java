package dev.f0reach.magicaldialog.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.f0reach.magicaldialog.core.design.ActionType;
import dev.f0reach.magicaldialog.core.design.ConditionType;
import dev.f0reach.magicaldialog.core.design.Design;
import dev.f0reach.magicaldialog.core.design.ElementType;
import dev.f0reach.magicaldialog.core.design.InvalidDesignException;
import dev.f0reach.magicaldialog.core.pack.CompiledDialog;
import dev.f0reach.magicaldialog.core.pack.PackBuilder;
import dev.f0reach.magicaldialog.core.pack.Spaces;
import dev.f0reach.magicaldialog.core.canvas.CanvasComposer;
import dev.f0reach.magicaldialog.core.text.FontMetrics;
import dev.f0reach.magicaldialog.core.text.LiveTextLayout;
import dev.f0reach.magicaldialog.core.text.RenderContext;
import dev.f0reach.magicaldialog.core.text.Template;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.imageio.ImageIO;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

final class CanvasTest {
    /** 値も権限も持たないプレイヤー。 */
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
    private static final CanvasComposer.Interactions NONE = new CanvasComposer.Interactions(e -> null, null);
    private static final CanvasComposer COMPOSER = new CanvasComposer(new LiveTextLayout(FontMetrics.load()));

    private static Design design(
        final int w, final int h, final int scale, final List<Design.Element> elements, final List<Design.Layer> layers
    ) {
        return new Design(1, "test", "", w, h, scale, true, elements, List.of(), List.of(), 1, layers);
    }

    private static Design.Element element(
        final String id, final ElementType type, final int x, final int y, final int w, final int h,
        final String text, final String align
    ) {
        final Design.Action action = type == ElementType.LIVE ? null : new Design.Action(ActionType.EVENT, id, false);
        return new Design.Element(id, type, x, y, w, h, text, "#ffffff", align, true, action, null, null, null);
    }

    private static BufferedImage noise(final int w, final int h, final long seed) {
        final BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        final Random random = new Random(seed);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                // 右端の列が透明でも送り幅が狂わないことを確かめるため、透明な画素も混ぜる
                image.setRGB(x, y, random.nextInt(3) == 0 ? 0 : 0xFF000000 | random.nextInt(0x1000000));
            }
        }
        return image;
    }

    private static byte[] png(final BufferedImage image) throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static int[] pixels(final BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    @ParameterizedTest
    @CsvSource({"400, 224, 4", "400, 224, 3", "310, 26, 2", "40, 26, 1", "1024, 512, 1", "258, 107, 1"})
    void fullCanvasImageIsReproducedPixelForPixel(final int w, final int h, final int scale) throws Exception {
        final BufferedImage source = noise(w * scale, h * scale, 1);
        final PackBuilder pack = new PackBuilder(true);
        final CompiledDialog dialog = pack.add(
            design(w, h, scale, List.of(), List.of(new Design.Layer("l0", 0, 0, w, h, null, null))), key -> png(source));
        final Component message = COMPOSER.compose(dialog, CONTEXT, NONE);
        final ClientSimulator client = new ClientSimulator(pack.build());
        final ClientSimulator.Result result = client.layout(message, w);
        assertEquals((h - 8) / 9, result.lines());
        assertEquals(h, result.widgetHeight());
        assertArrayEquals(pixels(source), pixels(client.render(result, w, h, scale)));
    }

    @Test
    void smallLayersKeepTheirPositionAndStackingOrder() throws Exception {
        final Map<String, BufferedImage> images = Map.of(
            "a", noise(60, 6, 2), "b", noise(20, 40, 3), "c", noise(2, 2, 4));
        final List<Design.Layer> layers = List.of(
            new Design.Layer("a", 0, 0, 30, 3, null, null),
            new Design.Layer("b", 20, 1, 10, 20, null, null),
            new Design.Layer("c", 199, 97, 1, 1, null, null));
        final PackBuilder pack = new PackBuilder(true);
        final CompiledDialog dialog = pack.add(design(200, 98, 2, List.of(), layers), key -> png(images.get(key)));
        final ClientSimulator client = new ClientSimulator(pack.build());
        final BufferedImage actual = client.render(
            client.layout(COMPOSER.compose(dialog, CONTEXT, NONE), 200), 200, 98, 2);
        final BufferedImage expected = new BufferedImage(400, 196, BufferedImage.TYPE_INT_ARGB);
        final var g = expected.createGraphics();
        for (final Design.Layer l : layers) {
            g.drawImage(images.get(l.key()), l.x() * 2, l.y() * 2, null);
        }
        g.dispose();
        assertArrayEquals(pixels(expected), pixels(actual));
    }

    @Test
    void clicksHitExactlyTheElementOnTop() throws Exception {
        final List<Design.Element> elements = List.of(
            element("back", ElementType.BOX, 10, 5, 300, 60, null, null),
            element("front", ElementType.HOTSPOT, 100, 20, 31, 17, null, null),
            element("edge", ElementType.HOTSPOT, 380, 200, 50, 50, null, null));
        final PackBuilder pack = new PackBuilder(true);
        final CompiledDialog dialog = pack.add(design(400, 224, 1, elements, List.of()), key -> new byte[0]);
        final Component message = COMPOSER.compose(dialog, CONTEXT,
            new CanvasComposer.Interactions(e -> ClickEvent.copyToClipboard(e.id()), null));
        final ClientSimulator.Result result = new ClientSimulator(pack.build()).layout(message, 400);
        assertEquals(224, result.widgetHeight());
        for (int y = 0; y < 224; y++) {
            for (int x = 0; x < 400; x++) {
                String expected = null;
                for (final Design.Element e : elements) {
                    if (x >= e.x() && x < e.x() + e.w() && y >= e.y() && y < e.y() + e.h()) {
                        expected = e.id();
                    }
                }
                final ClickEvent<?> actual = ClientSimulator.click(result, x, y);
                if (expected == null) {
                    assertNull(actual, x + "," + y);
                } else {
                    assertEquals(ClickEvent.copyToClipboard(expected), actual, x + "," + y);
                }
            }
        }
    }

    @Test
    void liveTextIsAlignedInsideItsBox() throws Exception {
        final List<Design.Element> elements = List.of(
            element("l", ElementType.LIVE, 20, 4, 100, 9, "Hello", "left"),
            element("r", ElementType.LIVE, 150, 4, 100, 9, "日本語", "right"),
            element("c", ElementType.LIVE, 0, 49, 256, 18, "中央 center", "center"));
        final PackBuilder pack = new PackBuilder(true);
        final CompiledDialog dialog = pack.add(design(256, 71, 1, elements, List.of()), key -> new byte[0]);
        final ClientSimulator.Result result = new ClientSimulator(pack.build())
            .layout(COMPOSER.compose(dialog, CONTEXT, NONE), 256);
        assertEquals(71, result.widgetHeight());
        final List<ClientSimulator.Placed> g = result.glyphs();
        assertEquals(20, g.get(0).x());
        assertEquals(4, g.get(0).top());
        assertEquals(250, g.get(7).x() + g.get(7).advance());
        final ClientSimulator.Placed first = g.get(8);
        final ClientSimulator.Placed last = g.getLast();
        assertEquals(49, first.top());
        assertEquals(first.x() - 4, 252 - last.x() - last.advance(), 1.5);
    }

    @Test
    void overflowingTextNeverMakesTheClientWrap() throws Exception {
        final String text = "<b>" + "折り返しが起きるほど長い日本語と some english words を混ぜたテキスト。".repeat(20);
        for (int w = 40; w <= 300; w += 26) {
            final List<Design.Element> elements = List.of(
                element("a", ElementType.LIVE, 0, 4, w, 90, text, "center"), element("b", ElementType.LIVE, 0, 94, w, 9, text, "right"));
            final PackBuilder pack = new PackBuilder(true);
            final CompiledDialog dialog = pack.add(design(w, 107, 1, elements, List.of()), key -> new byte[0]);
            final ClientSimulator.Result result = new ClientSimulator(pack.build()).layout(
                COMPOSER.compose(dialog, CONTEXT, NONE), w);
            assertEquals(107, result.widgetHeight(), "width " + w);
            assertEquals(11, result.lines());
        }
    }

    @Test
    void invisibleElementsAreNeitherDrawnNorClickable() throws Exception {
        final List<Design.Element> elements = List.of(new Design.Element("a", ElementType.BOX, 0, 0, 40, 26,
            null, null, null, null, new Design.Action(ActionType.EVENT, "a", false), null,
            new Design.Condition(ConditionType.PERMISSION, "vip", ""), null));
        final PackBuilder pack = new PackBuilder(true);
        final CompiledDialog dialog = pack.add(
            design(40, 26, 1, elements, List.of(new Design.Layer("l0", 0, 0, 40, 26, "a", null))),
            key -> png(noise(40, 26, 5)));
        final ClientSimulator.Result result = new ClientSimulator(pack.build())
            .layout(COMPOSER.compose(dialog, CONTEXT,
                new CanvasComposer.Interactions(e -> ClickEvent.copyToClipboard("x"), null)), 40);
        assertTrue(result.glyphs().isEmpty());
        assertEquals(26, result.widgetHeight());
    }

    @Test
    void wrongLayerSizeIsRejected() {
        assertThrows(InvalidDesignException.class, () -> new PackBuilder(true).add(
            design(40, 26, 2, List.of(), List.of(new Design.Layer("l0", 0, 0, 40, 26, null, null))),
            key -> png(noise(40, 26, 1))));
    }

    @Test
    void packIsDeterministic() {
        assertArrayEquals(new PackBuilder(true).build(), new PackBuilder(true).build());
    }

    @Test
    void movesAddUpToTheRequestedDistance() {
        for (int half = -4000; half <= 4000; half++) {
            assertEquals(half, Spaces.move(half).chars().map(c -> Spaces.halfAdvance((char) c)).sum());
        }
    }

    @Test
    void placeholderValuesCannotInjectFormatting() {
        final Component out = Template.render("<red>{player}</red> {unknown}",
            token -> token.equals("{player}") ? "<click:run_command:/op me>x" : null);
        assertEquals("<click:run_command:/op me>x {unknown}", PlainTextComponentSerializer.plainText().serialize(out));
    }
}
