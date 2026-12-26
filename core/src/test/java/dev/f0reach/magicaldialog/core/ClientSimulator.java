package dev.f0reach.magicaldialog.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.f0reach.magicaldialog.core.pack.PackBuilder;
import dev.f0reach.magicaldialog.core.text.FontMetrics;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * 26.2 のクライアントが plain_message を配置する手順の再現。
 * FocusableTextWidget / MultiLineLabel / StringSplitter / BitmapProvider の計算に対応する。
 */
final class ClientSimulator {
    record Placed(int codepoint, Style style, double x, double top, double width, double height, double advance) {
    }

    record Result(List<Placed> glyphs, int lines, int widgetHeight) {
    }

    private record Bitmap(BufferedImage image, int height, int ascent, double advance) {
    }

    private record Char(int codepoint, Style style, double advance) {
    }

    private final Map<String, byte[]> files = new HashMap<>();
    private final Map<Key, Map<Integer, Bitmap>> bitmaps = new HashMap<>();
    private final Map<Key, Map<Integer, Double>> spaces = new HashMap<>();
    private final FontMetrics metrics = FontMetrics.load();

    ClientSimulator(final byte[] pack) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(pack))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                files.put(entry.getName(), zip.readAllBytes());
            }
        }
    }

    Map<String, byte[]> files() {
        return files;
    }

    Result layout(final Component message, final int width) throws IOException {
        final List<Char> chars = new ArrayList<>();
        flatten(message, Style.empty(), chars);
        final List<List<Char>> lines = split(chars, width - 8);
        final int label = Math.min(width - 8,
            lines.stream().mapToInt(ClientSimulator::width).max().orElse(0));
        final int height = 9 * split(chars, label).size() + 8;
        final List<Placed> placed = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            double x = width / 2 - width(lines.get(i)) / 2;
            for (final Char c : lines.get(i)) {
                final Key font = c.style().font();
                final Bitmap bitmap = font == null ? null : bitmaps.get(font).get(c.codepoint());
                final double y = 4 + 9 * i;
                if (bitmap != null) {
                    final double w = bitmap.image().getWidth() * (double) bitmap.height() / bitmap.image().getHeight();
                    placed.add(new Placed(c.codepoint(), c.style(), x, y + 7 - bitmap.ascent(), w, bitmap.height(),
                        c.advance()));
                } else if (font != null && !spaces.get(font).containsKey(c.codepoint())) {
                    placed.add(new Placed(c.codepoint(), c.style(), x, y, c.advance(), 9, c.advance()));
                }
                x += c.advance();
            }
        }
        return new Result(placed, lines.size(), height);
    }

    /** 同じ点に重なる文字のうち、クリックイベントを持つ最後のものが選ばれる。 */
    static ClickEvent<?> click(final Result result, final double x, final double y) {
        ClickEvent<?> found = null;
        for (final Placed g : result.glyphs()) {
            if (g.style().clickEvent() != null && x >= g.x() && x < g.x() + g.advance()
                && y >= g.top() && y < g.top() + g.height()) {
                found = g.style().clickEvent();
            }
        }
        return found;
    }

    BufferedImage render(final Result result, final int width, final int height, final int scale) {
        final BufferedImage out = new BufferedImage(width * scale, height * scale, BufferedImage.TYPE_INT_ARGB);
        for (final Placed g : result.glyphs()) {
            final Bitmap bitmap = bitmaps.get(g.style().font()).get(g.codepoint());
            if (bitmap == null) {
                continue;
            }
            for (int py = 0; py < bitmap.image().getHeight(); py++) {
                for (int px = 0; px < bitmap.image().getWidth(); px++) {
                    final int argb = bitmap.image().getRGB(px, py);
                    if (argb >>> 24 >= 26) {
                        out.setRGB((int) (g.x() * scale) + px, (int) (g.top() * scale) + py, argb);
                    }
                }
            }
        }
        return out;
    }

    private static int width(final List<Char> line) {
        return (int) Math.ceil(line.stream().mapToDouble(Char::advance).sum());
    }

    private static List<List<Char>> split(final List<Char> chars, final int maxWidth) {
        final double limit = Math.max(maxWidth, 1);
        final List<List<Char>> lines = new ArrayList<>();
        List<Char> line = new ArrayList<>();
        double width = 0;
        for (final Char c : chars) {
            if (c.codepoint() == '\n') {
                lines.add(line);
                line = new ArrayList<>();
                width = 0;
                continue;
            }
            width += c.advance();
            if (!line.isEmpty() && width > limit) {
                lines.add(line);
                line = new ArrayList<>();
                width = c.advance();
            }
            line.add(c);
        }
        lines.add(line);
        return lines;
    }

    private void flatten(final Component component, final Style parent, final List<Char> out) throws IOException {
        final Style style = parent.merge(component.style());
        for (final int c : ((TextComponent) component).content().codePoints().toArray()) {
            out.add(new Char(c, style, c == '\n' ? 0 : advance(style, c)));
        }
        for (final Component child : component.children()) {
            flatten(child, style, out);
        }
    }

    private double advance(final Style style, final int c) throws IOException {
        final Key font = style.font();
        if (font == null) {
            throw new AssertionError("character without font: " + Integer.toHexString(c));
        }
        load(font);
        final Double space = spaces.get(font).get(c);
        if (space != null) {
            return space;
        }
        final Bitmap bitmap = bitmaps.get(font).get(c);
        if (bitmap != null) {
            return bitmap.advance();
        }
        if (!font.equals(PackBuilder.TEXT_FONT)) {
            throw new AssertionError("missing glyph: " + Integer.toHexString(c));
        }
        return metrics.halfWidth(c, style.hasDecoration(TextDecoration.BOLD)) / 2.0;
    }

    private void load(final Key font) throws IOException {
        if (bitmaps.containsKey(font)) {
            return;
        }
        final Map<Integer, Bitmap> glyphs = new HashMap<>();
        final Map<Integer, Double> advances = new HashMap<>();
        final byte[] json = files.get("assets/" + font.namespace() + "/font/" + font.value() + ".json");
        final JsonArray providers = JsonParser.parseString(new String(json, StandardCharsets.UTF_8))
            .getAsJsonObject().getAsJsonArray("providers");
        for (final JsonElement element : providers) {
            final JsonObject p = element.getAsJsonObject();
            switch (p.get("type").getAsString()) {
                case "space" -> p.getAsJsonObject("advances").entrySet()
                    .forEach(e -> advances.put(e.getKey().codePointAt(0), e.getValue().getAsDouble()));
                case "bitmap" -> {
                    final String file = p.get("file").getAsString().replace("magicaldialog:", "");
                    final BufferedImage image = ImageIO.read(new ByteArrayInputStream(
                        files.get("assets/magicaldialog/textures/" + file)));
                    if (image.getWidth() > 256 || image.getHeight() > 256) {
                        throw new AssertionError("glyph does not fit in the 256x256 atlas");
                    }
                    final int height = p.get("height").getAsInt();
                    final int ascent = p.get("ascent").getAsInt();
                    if (ascent > height) {
                        throw new AssertionError("ascent higher than height");
                    }
                    final float scale = (float) height / image.getHeight();
                    glyphs.put(p.getAsJsonArray("chars").get(0).getAsString().codePointAt(0),
                        new Bitmap(image, height, ascent, (int) (0.5 + used(image) * scale) + 1));
                }
                default -> {
                }
            }
        }
        bitmaps.put(font, glyphs);
        spaces.put(font, advances);
    }

    private static int used(final BufferedImage image) {
        for (int x = image.getWidth() - 1; x >= 0; x--) {
            for (int y = 0; y < image.getHeight(); y++) {
                if (image.getRGB(x, y) >>> 24 != 0) {
                    return x + 1;
                }
            }
        }
        return 0;
    }
}
