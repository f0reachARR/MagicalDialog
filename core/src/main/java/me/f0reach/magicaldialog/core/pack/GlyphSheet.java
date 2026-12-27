package me.f0reach.magicaldialog.core.pack;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.message.Text;
import net.kyori.adventure.key.Key;

/**
 * ダイアログ 1 つ分の専用フォント。画像をグリフに分割して文字を割り当てる。
 *
 * <p>キャンバスのグリフはすべて 1 行目に置く。1 行目の文字列は上端から 4px 下にあり、ビットマップの上端は
 * {@code 4 + 7 - ascent} になるので、{@code ascent = 11 - y} で任意の高さに描ける。
 */
final class GlyphSheet {
    private static final int BASELINE = 11;
    /** フォントのアトラスは 256x256 で、これを超えるグリフは描画されない。 */
    private static final int MAX_TEXTURE = 256;
    private static final int MARKER = 0x01000000;
    private static final int FIRST = 0xE000;
    private static final int LAST = 0xF7FF;
    /** 商品ごとの画像は何千にもなるので、足りなければ追加の私用領域も使う。 */
    private static final int EXTRA_FIRST = 0xF0000;
    private static final int EXTRA_LAST = 0xFFFFD;

    private final ResourcePack pack;
    private final Design design;
    private final Key font;
    private final JsonArray providers = new JsonArray();
    /** 一覧の枠のように、同じ絵を何か所にも出すことがある。画像も文字も、同じものは使い回す。 */
    private final Map<Pixels, String> files = new HashMap<>();
    private final Map<Definition, Integer> characters = new HashMap<>();
    private int next = FIRST;

    private record Pixels(IntBuffer argb, int width) {
    }

    private record Definition(String file, int height, int ascent) {
    }

    GlyphSheet(final ResourcePack pack, final Design design) {
        this.pack = pack;
        this.design = design;
        this.font = Key.key(PackBuilder.NAMESPACE, "d_" + design.id());
        providers.add(Spaces.provider());
    }

    /** フォント定義を書き出す。 */
    Key finish() {
        pack.font(font, providers);
        return font;
    }

    List<Glyph> image(final Design.Layer layer, final BufferedImage image) throws IOException, InvalidDesignException {
        final int scale = design.scale();
        final int tile = MAX_TEXTURE / scale;
        final List<Glyph> glyphs = new ArrayList<>();
        for (int ty = 0; ty < layer.h(); ty += tile) {
            for (int tx = 0; tx < layer.w(); tx += tile) {
                final int w = Math.min(tile, layer.w() - tx);
                final int h = Math.min(tile, layer.h() - ty);
                final int[] pixels = image.getRGB(tx * scale, ty * scale, w * scale, h * scale, null, 0, w * scale);
                if (!Images.isBlank(pixels)) {
                    glyphs.add(glyph(layer.x() + tx, layer.y() + ty, w, h, scale, pixels, w * scale - 1, w + 1));
                }
            }
        }
        return glyphs;
    }

    List<Glyph> hit(final Design.Element e) throws IOException, InvalidDesignException {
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

    /** レイヤーを {@link HoverTile} の格子で切り分ける。テクスチャは必ずアトラスいっぱいの大きさにする。 */
    List<HoverTile> hover(final Design.Layer layer, final BufferedImage image)
        throws IOException, InvalidDesignException {
        final int scale = design.scale();
        final int tile = HoverTile.tileSize(scale);
        final int gridLeft = design.width() / 2 - HoverTile.CENTER_COLUMN * tile;
        final List<HoverTile> tiles = new ArrayList<>();
        for (int row = layer.y() / tile; row * tile < layer.y() + layer.h(); row++) {
            final int first = Math.floorDiv(layer.x() - gridLeft, tile);
            for (int column = first; gridLeft + column * tile < layer.x() + layer.w(); column++) {
                final int offsetX = (layer.x() - gridLeft - column * tile) * scale;
                final int offsetY = (layer.y() - row * tile) * scale;
                // 格子の外にはみ出した画素は、隣のタイルと重ならないよう描かない
                final BufferedImage out =
                    new BufferedImage(HoverTile.TEXTURE, HoverTile.TEXTURE, BufferedImage.TYPE_INT_ARGB);
                final var graphics = out.createGraphics();
                graphics.clipRect(0, 0, tile * scale, tile * scale);
                graphics.drawImage(image, offsetX, offsetY, null);
                graphics.dispose();
                if (Images.isBlank(out.getRGB(0, 0, out.getWidth(), out.getHeight(), null, 0, out.getWidth()))) {
                    continue;
                }
                // 大きさと位置はシェーダーが決めるので、フォント上の寸法は仮の値でよい
                final int character = define(out, 8, 7);
                tiles.add(new HoverTile(character, HoverTile.color(column, row, scale, design.contentHeight())));
            }
        }
        return tiles;
    }

    /** 縦に並んだコマを、キャンバス上の区画ごとに、なるべく少ない枚数へ敷き詰める。 */
    List<HoverTile> animation(final Design.Layer layer, final BufferedImage strip)
        throws IOException, InvalidDesignException {
        final int scale = design.scale();
        final int tileW = HoverTile.TEXTURE / scale;
        final int tileH = AnimationTile.USABLE_HEIGHT / scale;
        final int color = AnimationTile.color(scale, design.contentHeight());
        final List<HoverTile> tiles = new ArrayList<>();
        for (int ty = 0; ty < layer.h(); ty += tileH) {
            for (int tx = 0; tx < layer.w(); tx += tileW) {
                final int w = Math.min(tileW, layer.w() - tx);
                final int h = Math.min(tileH, layer.h() - ty);
                final int columns = tileW / w;
                final int perSheet = columns * (tileH / h);
                for (int first = 0; first < layer.frames(); first += perSheet) {
                    final int count = Math.min(perSheet, layer.frames() - first);
                    final BufferedImage sheet =
                        new BufferedImage(HoverTile.TEXTURE, HoverTile.TEXTURE, BufferedImage.TYPE_INT_ARGB);
                    for (int i = 0; i < count; i++) {
                        final int[] pixels = strip.getRGB(tx * scale, ((first + i) * layer.h() + ty) * scale,
                            w * scale, h * scale, null, 0, w * scale);
                        sheet.setRGB(i % columns * w * scale, i / columns * h * scale,
                            w * scale, h * scale, pixels, 0, w * scale);
                    }
                    if (Images.isBlank(sheet.getRGB(0, 0, sheet.getWidth(), sheet.getHeight(), null, 0, sheet.getWidth()))) {
                        continue;
                    }
                    AnimationTile.describe(sheet, layer.x() + tx - design.width() / 2, layer.y() + ty, w, h,
                        layer.frameTicks(), first, count, layer.frames());
                    tiles.add(new HoverTile(define(sheet, 8, 7), color));
                }
            }
        }
        return tiles;
    }

    /**
     * 送り幅は、不透明度が 0 でない右端の列から決まる。描画時に捨てられる不透明度 1/255 の点を
     * markerColumn に置き、絵柄に関係なく送り幅を固定する。
     */
    private Glyph glyph(
        final int x, final int y, final int w, final int h, final int scale,
        final int[] pixels, final int markerColumn, final int advance
    ) throws IOException, InvalidDesignException {
        // ascent は height を超えられない。上端付近の低いグリフは下に透明な余白を足す。
        final int height = Math.max(h, BASELINE - y);
        final BufferedImage out = new BufferedImage(w * scale, height * scale, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, w * scale, h * scale, pixels, 0, w * scale);
        if (out.getRGB(markerColumn, 0) >>> 24 == 0) {
            out.setRGB(markerColumn, 0, MARKER);
        }
        return new Glyph(x, advance, define(out, height, BASELINE - y));
    }

    private int define(final BufferedImage image, final int height, final int ascent)
        throws IOException, InvalidDesignException {
        final int w = image.getWidth();
        final Pixels pixels =
            new Pixels(IntBuffer.wrap(image.getRGB(0, 0, w, image.getHeight(), null, 0, w)), w);
        String name = files.get(pixels);
        if (name == null) {
            name = "font/" + design.id() + "/" + Integer.toHexString(next) + ".png";
            files.put(pixels, name);
            pack.put("assets/" + PackBuilder.NAMESPACE + "/textures/" + name, Images.encode(image));
        }
        final Definition definition = new Definition(name, height, ascent);
        final Integer known = characters.get(definition);
        if (known != null) {
            return known;
        }
        if (next > EXTRA_LAST) {
            throw new InvalidDesignException(Text.TOO_MANY_GLYPHS.of());
        }
        final int character = next;
        next = next == LAST ? EXTRA_FIRST : next + 1;
        characters.put(definition, character);
        final JsonArray chars = new JsonArray();
        chars.add(Character.toString(character));
        final JsonObject provider = new JsonObject();
        provider.addProperty("type", "bitmap");
        provider.addProperty("file", PackBuilder.NAMESPACE + ":" + name);
        provider.addProperty("height", height);
        provider.addProperty("ascent", ascent);
        provider.add("chars", chars);
        providers.add(provider);
        return character;
    }
}
