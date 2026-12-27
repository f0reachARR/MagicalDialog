package me.f0reach.magicaldialog.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import me.f0reach.magicaldialog.core.bedrock.BedrockForm;
import me.f0reach.magicaldialog.core.bedrock.BedrockPack;
import me.f0reach.magicaldialog.core.bedrock.BedrockPackBuilder;
import me.f0reach.magicaldialog.core.canvas.CanvasComposer;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.DesignValidator;
import me.f0reach.magicaldialog.core.design.ElementType;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.figure.FigureRenderer;
import me.f0reach.magicaldialog.core.figure.FigureSprite;
import me.f0reach.magicaldialog.core.figure.FigureTable;
import me.f0reach.magicaldialog.core.figure.SkinImage;
import me.f0reach.magicaldialog.core.pack.CompiledDialog;
import me.f0reach.magicaldialog.core.pack.PackBuilder;
import me.f0reach.magicaldialog.core.pack.PictureSets;
import me.f0reach.magicaldialog.core.text.FontMetrics;
import me.f0reach.magicaldialog.core.text.LiveTextLayout;
import me.f0reach.magicaldialog.core.text.RenderContext;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ObjectComponent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.text.object.PlayerHeadObjectContents;
import org.junit.jupiter.api.Test;

final class FigureTest {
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

    private static Design.Element figure(
        final String id, final int x, final int y, final int w, final int h, final String hoverOf,
        final String skin, final String player, final boolean spin
    ) {
        return new Design.Element(id, ElementType.FIGURE, x, y, w, h,
            null, null, null, null, null, null, null, hoverOf, skin, player, spin,
            null, null, null, null);
    }

    private static Design design(final Design.Element... elements) {
        return new Design(1, "test", "", 400, 188, 2, true, List.of(elements), List.of(), List.of(), 1, List.of());
    }

    /** 頭は赤、胴は緑、右手足は青、左手足は黄。前面だけを明るくする。 */
    private static byte[] skin(final int size, final boolean slim) throws Exception {
        final BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        final Object[][] parts = {
            {0, 0, 32, 16, 8, 8, 8, 8, Color.RED}, {16, 16, 24, 16, 20, 20, 8, 12, Color.GREEN},
            {40, 16, 16, 16, 44, 20, 4, 12, Color.BLUE}, {0, 16, 16, 16, 4, 20, 4, 12, Color.BLUE},
            {32, 48, 16, 16, 36, 52, 4, 12, Color.YELLOW}, {16, 48, 16, 16, 20, 52, 4, 12, Color.YELLOW}};
        for (final Object[] p : parts) {
            graphics.setColor(((Color) p[8]).darker().darker());
            graphics.fillRect((int) p[0], (int) p[1], (int) p[2], (int) p[3]);
            graphics.setColor((Color) p[8]);
            graphics.fillRect((int) p[4], (int) p[5], (int) p[6], (int) p[7]);
        }
        graphics.dispose();
        if (slim) {
            image.setRGB(54, 20, 2, 12, new int[24], 0, 2);
        }
        return png(image);
    }

    private static byte[] png(final BufferedImage image) throws Exception {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    /** 表の値から figure_place.glsl と同じ計算で枠を求め、要素の枠と比べる。 */
    @Test
    void placesTheFigureInsideTheElement() throws Exception {
        final FigureTable table = new FigureTable();
        final Design.Element still = figure("a", 41, 41, 71, 114, null, null, null, false);
        final Design.Element hover = figure("b", 41, 41, 71, 114, "card", null, null, true);
        final Design design = design(still, hover);
        assertEquals(new FigureSprite.Frame(41, 42, 70, 112), FigureSprite.frame(design, still));
        final FigureSprite first = table.add(design, still);
        final FigureSprite second = table.add(design, hover);
        assertEquals(0x9D6BA000, first.shadow(false));
        assertEquals(0x9D6BA000 | 3 << 11 | 1, second.shadow(true));
        assertTrue(table.glsl().contains("vec4(76.0, 42.0, 112.0, -1.0)"), table.glsl());
        assertTrue(table.glsl().contains("vec4(-124.0, 42.0, 112.0, 198.0)"), table.glsl());
        assertEquals(first, table.add(design, still), "同じ場所は使い回す");
    }

    @Test
    void keepsTheFigureInsideTheCanvas() {
        final Design.Element above = figure("a", -90, -100, 100, 160, null, null, null, false);
        assertEquals(new FigureSprite.Frame(0, 0, 100, 160), FigureSprite.frame(design(above), above));
        final Design.Element huge = figure("a", 399, 0, 2048, 2048, null, null, null, false);
        assertEquals(new FigureSprite.Frame(285, 4, 115, 184), FigureSprite.frame(design(huge), huge));
    }

    @Test
    void convertsOldSkinsLikeTheClient() throws Exception {
        final BufferedImage old = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 64; x++) {
                old.setRGB(x, y, 0xFF000000 | x << 8 | y);
            }
        }
        final SkinImage opaque = SkinImage.decode("s", png(old));
        assertFalse(opaque.slim());
        assertEquals(0, opaque.image().getRGB(40, 8) >>> 24, "帽子はない扱い");
        // 左腕の正面の左端は、右腕の正面の右端
        assertEquals(old.getRGB(47, 25), opaque.image().getRGB(36, 57));
        old.setRGB(60, 20, 0x00123456);
        final SkinImage hat = SkinImage.decode("s", png(old));
        assertEquals(old.getRGB(40, 8), hat.image().getRGB(40, 8));
        assertEquals(0x00123456, hat.image().getRGB(60, 20), "透明な画素の色も残す");
        assertFalse(hat.slim());
    }

    @Test
    void keepsTheBrightnessOfGraySkins() throws Exception {
        final BufferedImage gray = new BufferedImage(64, 64, BufferedImage.TYPE_BYTE_GRAY);
        gray.getRaster().setSample(8, 8, 0, 128);
        assertEquals(0xFF808080, SkinImage.decode("s", png(gray)).image().getRGB(8, 8));
    }

    @Test
    void sendsEachSkinAsOneCharacter() throws Exception {
        final Design design = design(
            new Design.Element("card", ElementType.HOTSPOT, 0, 0, 80, 120, null, null, null, null, null, null, null, null),
            figure("own", 0, 0, 80, 120, null, null, null, false),
            figure("file", 0, 0, 80, 120, "card", "s0", null, true),
            figure("nobody", 100, 0, 80, 120, null, null, "{arg:x}", false));
        DesignValidator.validate(design, false);
        final byte[] skin = skin(64, true);
        final PackBuilder pack = new PackBuilder(true);
        final CompiledDialog dialog = pack.add(design, key -> skin);
        final Map<String, byte[]> files = new ClientSimulator(pack.build()).files();
        assertTrue(files.containsKey("assets/magicaldialog/textures/skin/test/s0.png"));
        assertTrue(files.keySet().stream().anyMatch(name -> name.endsWith("shaders/core/text.fsh")));

        final Component[] overlay = new Component[1];
        final Component canvas = new CanvasComposer(new LiveTextLayout(FontMetrics.load())).compose(dialog, CONTEXT,
            new CanvasComposer.Interactions((e, context) -> null, tiles -> {
                overlay[0] = tiles;
                return HoverEvent.showText(tiles);
            }, (e, context) -> e.isViewer() ? new CanvasComposer.Skin(ObjectContents.playerHead("Steve"), false) : null));
        final List<ObjectComponent> shown = heads(canvas);
        assertEquals(1, shown.size());
        assertEquals(0, shown.getFirst().shadowColor().value() >>> 11 & 3);
        final ObjectComponent hovered = heads(overlay[0]).getFirst();
        assertEquals(3, hovered.shadowColor().value() >>> 11 & 3, "回転と細腕");
        assertEquals("magicaldialog:skin/test/s0",
            ((PlayerHeadObjectContents) hovered.contents()).texture().asString());
        // 帽子を含めると、同じ立体が二重に描かれる
        assertFalse(((PlayerHeadObjectContents) shown.getFirst().contents()).hat());
    }

    private static List<ObjectComponent> heads(final Component component) {
        return component.children().stream().filter(ObjectComponent.class::isInstance).map(ObjectComponent.class::cast).toList();
    }

    @Test
    void rejectsBadSkins() throws Exception {
        final Design design = design(figure("f", 0, 0, 80, 120, null, "s0", null, false));
        final byte[] large = skin(128, false);
        assertThrows(InvalidDesignException.class, () -> new PackBuilder(true).add(design, key -> large));
        assertThrows(InvalidDesignException.class, () -> DesignValidator.validate(
            design(figure("f", 0, 0, 80, 120, null, "../x", null, false)), false));
        assertThrows(InvalidDesignException.class, () -> DesignValidator.validate(design(IntStream.range(0, 33)
            .mapToObj(i -> figure("f" + i, 0, 0, 80, 120, null, null, null, false)).toArray(Design.Element[]::new)), false));
    }

    @Test
    void turnsTheSameWayAsTheShader() throws Exception {
        final BufferedImage strip = new FigureRenderer(SkinImage.decode("s0", skin(64, false))).strip(4, 100, 160, 1);
        assertEquals(List.of(408, 160), List.of(strip.getWidth(), strip.getHeight()));
        // 最初のコマは少し左を向いた前面。顔は上、胴は中央、右腕（青）は向かって左
        assertBright(strip, 45, 28, Color.RED);
        assertBright(strip, 50, 80, Color.GREEN);
        assertBright(strip, 25, 75, Color.BLUE);
        assertBright(strip, 73, 75, Color.YELLOW);
        // 半周後は背面で、左右が入れ替わる
        final int back = 2 * 102 + 1;
        assertTrue(new Color(strip.getRGB(back + 50, 28)).getRed() < 150);
        assertTrue(new Color(strip.getRGB(back + 27, 75)).getRed() > 40, "左腕");
        assertTrue(new Color(strip.getRGB(back + 75, 75)).getBlue() > 40, "右腕");
        assertEquals(0, strip.getRGB(1, 1) >>> 24);
    }

    private static void assertBright(final BufferedImage image, final int x, final int y, final Color hue) {
        final Color c = new Color(image.getRGB(x, y), true);
        assertEquals(255, c.getAlpha());
        assertEquals(List.of(hue.getRed() > 0, hue.getGreen() > 0, hue.getBlue() > 0),
            List.of(c.getRed() > 150, c.getGreen() > 150, c.getBlue() > 150), x + "," + y + ": " + c);
    }

    @Test
    void bedrockGetsFrames() throws Exception {
        final Design design = design(
            new Design.Element("card", ElementType.HOTSPOT, 0, 0, 80, 120, null, null, null, null, null, null, null, null),
            figure("file", 0, 0, 80, 120, "card", "s0", null, true),
            figure("own", 100, 0, 80, 120, null, null, null, true),
            figure("named", 200, 0, 80, 120, null, null, "Steve", false));
        final byte[] skin = skin(64, false);
        final BedrockPackBuilder builder = new BedrockPackBuilder();
        builder.add(design, key -> skin);
        final BedrockPackBuilder again = new BedrockPackBuilder(builder.strips(), PictureSets.EMPTY);
        again.add(design, key -> skin);
        assertSame(builder.strips().values().iterator().next(), again.strips().values().iterator().next());
        final BedrockPack pack = builder.build();
        final Map<String, byte[]> files = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(pack.zip()))) {
            for (ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                files.put(e.getName(), zip.readAllBytes());
            }
        }
        final String ui = new String(files.get("ui/magicaldialog.json"), StandardCharsets.UTF_8);
        assertTrue(JsonParser.parseString(ui).isJsonObject());
        // 人によって変わるスキンは、押せる要素（1 個）の後ろに並べて URL で受け取る
        final BedrockForm form = pack.forms().get("test");
        assertEquals(List.of("own", "named"), form.figures().stream().map(f -> f.element().id()).toList());
        assertEquals(2, ui.split("#form_button_texture_file_system", -1).length - 1);
        assertTrue(ui.contains("\"collection_index\":1") && ui.contains("\"collection_index\":2"), ui);
        final BufferedImage own = ImageIO.read(new ByteArrayInputStream(form.figures().getFirst().png(SkinImage.decode("s", skin))));
        assertEquals((75 * 2 + 2) * 24, own.getWidth());
        final List<byte[]> textures = files.entrySet().stream()
            .filter(e -> e.getKey().startsWith("textures/magicaldialog/")).map(Map.Entry::getValue).toList();
        assertEquals(1, textures.size());
        final BufferedImage strip = ImageIO.read(new ByteArrayInputStream(textures.getFirst()));
        assertEquals(List.of((75 * 2 + 2) * 24, 120 * 2), List.of(strip.getWidth(), strip.getHeight()));
    }
}
