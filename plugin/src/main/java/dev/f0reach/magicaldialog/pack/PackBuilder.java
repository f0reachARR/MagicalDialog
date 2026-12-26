package dev.f0reach.magicaldialog.pack;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.f0reach.magicaldialog.design.Design;
import dev.f0reach.magicaldialog.design.InvalidDesignException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import net.kyori.adventure.key.Key;

/**
 * 焼き込み済みの画像をフォントのグリフへ分割し、リソースパックを組み立てる。
 *
 * <p>全グリフはキャンバスの 1 行目に置く。1 行目の文字列は上端から 4px 下にあり、ビットマップの上端は
 * {@code 4 + 7 - ascent} になるので、{@code ascent = 11 - y} で任意の高さに描ける。
 */
public final class PackBuilder {
    public static final String NAMESPACE = "magicaldialog";
    /** 動的テキスト用。Force Unicode Font の設定に影響されないよう、バニラの定義を直接参照する。 */
    public static final Key TEXT_FONT = Key.key(NAMESPACE, "text");

    private static final Gson GSON = new Gson();
    private static final int BASELINE = 11;
    /** フォントのアトラスは 256x256 で、これを超えるグリフは描画されない。 */
    private static final int MAX_TEXTURE = 256;
    private static final int MARKER = 0x01000000;
    private static final char FIRST = '\uE000';
    private static final char LAST = '\uF7FF';
    /** 1980-01-01。内容が同じなら SHA-1 も同じになるよう固定する。 */
    private static final long ZIP_TIME = 315_532_800_000L + 86_400_000L;

    private final Map<String, byte[]> files = new TreeMap<>();

    public PackBuilder() {
        final JsonObject pack = new JsonObject();
        pack.addProperty("description", "MagicalDialog");
        // 88 は 26.2。フォントと画像だけを使うため、以降の版でもそのまま読める。
        pack.addProperty("min_format", 88);
        pack.addProperty("max_format", 9999);
        final JsonObject meta = new JsonObject();
        meta.add("pack", pack);
        json("pack.mcmeta", meta);

        final JsonArray providers = new JsonArray();
        providers.add(Spaces.provider());
        for (final String id : List.of("space", "default", "unifont")) {
            final JsonObject reference = new JsonObject();
            reference.addProperty("type", "reference");
            reference.addProperty("id", "minecraft:include/" + id);
            providers.add(reference);
        }
        font(TEXT_FONT, providers);
    }

    @FunctionalInterface
    public interface LayerSource {
        byte[] read(String key) throws IOException;
    }

    public CompiledDialog add(final Design design, final LayerSource source) throws IOException, InvalidDesignException {
        final Sheet sheet = new Sheet(design);
        final List<List<Glyph>> layers = new ArrayList<>();
        for (final Design.Layer layer : design.layers()) {
            layers.add(sheet.image(layer, decode(source.read(layer.key()), layer, design.scale())));
        }
        final Map<String, List<Glyph>> hits = new LinkedHashMap<>();
        for (final Design.Element element : design.elements()) {
            if (element.isClickable()) {
                final List<Glyph> glyphs = sheet.hit(element);
                if (!glyphs.isEmpty()) {
                    hits.put(element.id(), glyphs);
                }
            }
        }
        final Key font = Key.key(NAMESPACE, "d_" + design.id());
        font(font, sheet.providers);
        files.putAll(sheet.textures);
        return new CompiledDialog(design, font, List.copyOf(layers), hits);
    }

    public byte[] build() {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (final Map.Entry<String, byte[]> file : files.entrySet()) {
                final ZipEntry entry = new ZipEntry(file.getKey());
                entry.setTime(ZIP_TIME);
                zip.putNextEntry(entry);
                zip.write(file.getValue());
                zip.closeEntry();
            }
        } catch (final IOException e) {
            throw new AssertionError(e);
        }
        return bytes.toByteArray();
    }

    private void font(final Key key, final JsonArray providers) {
        final JsonObject font = new JsonObject();
        font.add("providers", providers);
        json("assets/" + key.namespace() + "/font/" + key.value() + ".json", font);
    }

    private void json(final String path, final JsonObject value) {
        files.put(path, GSON.toJson(value).getBytes(StandardCharsets.UTF_8));
    }

    /** 展開後の大きさをヘッダーで確かめてから画素を読む。 */
    private static BufferedImage decode(final byte[] png, final Design.Layer layer, final int scale)
        throws IOException, InvalidDesignException {
        final Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("png");
        final ImageReader reader = readers.next();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(png))) {
            reader.setInput(in);
            if (reader.getWidth(0) != layer.w() * scale || reader.getHeight(0) != layer.h() * scale) {
                throw new InvalidDesignException("レイヤー " + layer.key() + " の画像サイズが合いません");
            }
            return reader.read(0);
        } finally {
            reader.dispose();
        }
    }

    private static final class Sheet {
        private final String id;
        private final Design design;
        private final JsonArray providers = new JsonArray();
        private final Map<String, byte[]> textures = new TreeMap<>();
        private char next = FIRST;

        private Sheet(final Design design) {
            this.id = design.id();
            this.design = design;
            providers.add(Spaces.provider());
        }

        private List<Glyph> image(final Design.Layer layer, final BufferedImage image)
            throws IOException, InvalidDesignException {
            final int scale = design.scale();
            final int tile = MAX_TEXTURE / scale;
            final List<Glyph> glyphs = new ArrayList<>();
            for (int ty = 0; ty < layer.h(); ty += tile) {
                for (int tx = 0; tx < layer.w(); tx += tile) {
                    final int w = Math.min(tile, layer.w() - tx);
                    final int h = Math.min(tile, layer.h() - ty);
                    final int[] pixels =
                        image.getRGB(tx * scale, ty * scale, w * scale, h * scale, null, 0, w * scale);
                    if (isBlank(pixels)) {
                        continue;
                    }
                    glyphs.add(glyph(layer.x() + tx, layer.y() + ty, w, h, scale, pixels, w * scale - 1, w + 1));
                }
            }
            return glyphs;
        }

        private List<Glyph> hit(final Design.Element e) throws IOException, InvalidDesignException {
            final int left = Math.max(0, e.x());
            final int top = Math.max(0, e.y());
            final int right = Math.min(design.width(), e.x() + e.w());
            final int bottom = Math.min(design.height(), e.y() + e.h());
            final List<Glyph> glyphs = new ArrayList<>();
            for (int y = top; y < bottom; y += MAX_TEXTURE) {
                for (int x = left; x < right; x += MAX_TEXTURE) {
                    final int w = Math.min(MAX_TEXTURE, right - x);
                    final int h = Math.min(MAX_TEXTURE, bottom - y);
                    // クリック判定の幅は送り幅で決まる。右から 2 列目に印を置き、送り幅を w に合わせる。
                    final int marker = Math.max(0, w - 2);
                    glyphs.add(glyph(x, y, w, h, 1, new int[w * h], marker, marker + 2));
                }
            }
            return glyphs;
        }

        /**
         * 送り幅は、不透明度が 0 でない右端の列から決まる。描画時に捨てられる不透明度 1/255 の点を
         * markerColumn に置き、絵柄に関係なく送り幅を固定する。
         */
        private Glyph glyph(
            final int x, final int y, final int w, final int h, final int scale,
            final int[] pixels, final int markerColumn, final int advance
        ) throws IOException, InvalidDesignException {
            if (next > LAST) {
                throw new InvalidDesignException("画像の分割数が上限を超えました。解像度を下げてください");
            }
            // ascent は height を超えられない。上端付近の低いグリフは下に透明な余白を足す。
            final int height = Math.max(h, BASELINE - y);
            final BufferedImage out = new BufferedImage(w * scale, height * scale, BufferedImage.TYPE_INT_ARGB);
            out.setRGB(0, 0, w * scale, h * scale, pixels, 0, w * scale);
            if (out.getRGB(markerColumn, 0) >>> 24 == 0) {
                out.setRGB(markerColumn, 0, MARKER);
            }
            final ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(out, "png", png);

            final char character = next++;
            final String name = "font/" + id + "/" + Integer.toHexString(character) + ".png";
            textures.put("assets/" + NAMESPACE + "/textures/" + name, png.toByteArray());
            final JsonArray chars = new JsonArray();
            chars.add(String.valueOf(character));
            final JsonObject provider = new JsonObject();
            provider.addProperty("type", "bitmap");
            provider.addProperty("file", NAMESPACE + ":" + name);
            provider.addProperty("height", height);
            provider.addProperty("ascent", BASELINE - y);
            provider.add("chars", chars);
            providers.add(provider);
            return new Glyph(x, advance, character);
        }

        /** シェーダーは不透明度 0.1 未満を描かないので、それだけのタイルは省ける。 */
        private static boolean isBlank(final int[] pixels) {
            for (final int pixel : pixels) {
                if (pixel >>> 24 >= 26) {
                    return false;
                }
            }
            return true;
        }
    }
}
