package me.f0reach.magicaldialog.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import me.f0reach.magicaldialog.core.bedrock.BedrockForm;
import me.f0reach.magicaldialog.core.canvas.CanvasComposer;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.DesignStore;
import me.f0reach.magicaldialog.core.design.DesignValidator;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.pack.CompiledDialog;
import me.f0reach.magicaldialog.core.text.FontMetrics;
import me.f0reach.magicaldialog.core.text.LiveTextLayout;
import me.f0reach.magicaldialog.core.text.RenderContext;
import me.f0reach.magicaldialog.core.text.Template;
import net.kyori.adventure.text.event.ClickEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 一覧の枠と、他のプラグインが登録した画像。 */
final class ListTest {
    private static final int W = 200;
    private static final int H = 107;
    private static final Map<String, byte[]> ICONS = Map.of("red", png(Color.RED, 8, 8), "blue", png(Color.BLUE, 16, 8));

    /** 2x2 の枠に、背景、画像、名前、ボタンを置く。 */
    private static final String SHOP = """
        {"format": 1, "id": "shop", "title": "Shop", "width": 200, "height": 107, "scale": 2,
         "lists": [{"key": "item", "columns": 2, "rows": 2, "dx": 60, "dy": 45}],
         "elements": [
           {"id": "bg", "type": "image", "x": 10, "y": 4, "w": 50, "h": 40, "list": "item"},
           {"id": "icon", "type": "picture", "x": 20, "y": 8, "w": 16, "h": 16, "list": "item",
            "set": "icons", "picture": "{item:icon}"},
           {"id": "name", "type": "live", "x": 12, "y": 31, "w": 46, "h": 9, "list": "item", "text": "{item:name}"},
           {"id": "buy", "type": "hotspot", "x": 10, "y": 4, "w": 50, "h": 40, "list": "item",
            "action": {"type": "event", "value": "buy"}},
           {"id": "sold", "type": "hotspot", "x": 50, "y": 4, "w": 10, "h": 10, "list": "item",
            "when": {"type": "equals", "left": "{item:name}", "right": "B"}, "tooltip": "sold"},
           {"id": "next", "type": "hotspot", "x": 180, "y": 90, "w": 16, "h": 16,
            "action": {"type": "next", "value": "item"}}],
         "layers": [{"key": "l0", "x": 10, "y": 4, "w": 50, "h": 40, "element": "bg"}]}
        """;

    @TempDir
    private Path root;
    private DialogLibrary library;

    @Test
    void 画像が何千枚あっても読み込める() throws Exception {
        final Map<String, byte[]> many = new java.util.HashMap<>();
        for (int i = 0; i < 3500; i++) {
            many.put("i" + i, png(new Color(i * 4), 4, 4));
        }
        library.provide(Map.of("shop", new DialogLibrary.Provided(JsonParser.parseString(SHOP).getAsJsonObject(),
            Map.of("l0", png(Color.GRAY, 100, 80)))), Map.of("icons", many));
        library.reload();
        final var glyphs = library.snapshot().dialogs().get("shop").pictures();
        // 2 行あるので 7000 文字。1 つの領域には 6144 文字しか入らない
        assertEquals(7000, glyphs.values().stream().flatMap(m -> m.values().stream()).flatMap(List::stream)
            .map(me.f0reach.magicaldialog.core.pack.Glyph::character).distinct().count());
    }

    @Test
    void 渡されたデザインの誤りは登録の時点で分かる() {
        final JsonObject bad = JsonParser.parseString(SHOP.replace("\"dy\": 45", "\"dy\": 44")).getAsJsonObject();
        assertThrows(InvalidDesignException.class, () -> library.check(new DialogLibrary.Provided(bad, Map.of())));
        final JsonObject upper = JsonParser.parseString(SHOP.replace("\"id\": \"shop\"", "\"id\": \"Shop\"")).getAsJsonObject();
        assertThrows(InvalidDesignException.class, () -> library.check(new DialogLibrary.Provided(upper, Map.of())));
        final JsonObject good = JsonParser.parseString(SHOP).getAsJsonObject();
        assertThrows(IOException.class, () -> library.check(new DialogLibrary.Provided(good, Map.of())));
        assertDoesNotThrow(() ->
            library.check(new DialogLibrary.Provided(good, Map.of("l0", png(Color.GRAY, 100, 80)))));
    }

    @BeforeEach
    void create() {
        library = new DialogLibrary(new DesignStore(root), false, true, true, Logger.getAnonymousLogger());
    }

    private static byte[] png(final Color color, final int w, final int h) {
        final BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < w * h; i++) {
            image.setRGB(i % w, i / w, color.getRGB());
        }
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertDoesNotThrow(() -> ImageIO.write(image, "png", out));
        return out.toByteArray();
    }

    private static JsonObject json(final String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static RenderContext items(final List<Map<String, String>> items) {
        return new RenderContext() {
            @Override
            public String apply(final String token) {
                return null;
            }

            @Override
            public boolean hasPermission(final String permission) {
                return false;
            }

            @Override
            public RenderContext cell(final String list, final int index) {
                return index >= items.size() ? null : new RenderContext() {
                    @Override
                    public String apply(final String token) {
                        return items.get(index).get(token.substring("{item:".length(), token.length() - 1));
                    }

                    @Override
                    public boolean hasPermission(final String permission) {
                        return false;
                    }
                };
            }
        };
    }

    private static final RenderContext THREE = items(List.of(
        Map.of("name", "A", "icon", "red"), Map.of("name", "B", "icon", "blue"), Map.of("name", "C", "icon", "none")));

    private DialogLibrary.Snapshot load(final String design) throws IOException {
        library.provide(Map.of("shop", new DialogLibrary.Provided(json(design),
            Map.of("l0", png(Color.GREEN, 100, 80)))), Map.of("icons", ICONS));
        library.reload();
        return library.snapshot();
    }

    @Test
    void cellsAreFilledFromTheItems() throws Exception {
        final DialogLibrary.Snapshot snapshot = load(SHOP);
        final CompiledDialog dialog = snapshot.dialogs().get("shop");
        // ページの計算に使うので、並べた後も定義を残す
        assertEquals(4, dialog.design().list("item").orElseThrow().size());
        assertEquals(dialog.design(), dialog.design().expanded());
        final List<String> clicks = new ArrayList<>();
        final var message = new CanvasComposer(new LiveTextLayout(FontMetrics.load())).compose(dialog, THREE,
            new CanvasComposer.Interactions((e, context) -> {
                final String name = Template.plain("{item:name}", context);
                clicks.add(e.id() + "=" + name);
                return ClickEvent.copyToClipboard(name);
            }, null, (e, context) -> null));
        // 動的テキスト以外を、定義どおりの画素で描けているか
        final ClientSimulator client = new ClientSimulator(snapshot.pack());
        final ClientSimulator.Result result = client.layout(message, W);
        assertEquals(H, result.widgetHeight());
        final BufferedImage image = client.render(result, W, H, 2);
        final int green = Color.GREEN.getRGB();
        for (final int[] point : new int[][] {
            {11, 5, green}, {71, 5, green}, {11, 50, green}, {71, 50, 0},
            {21, 9, Color.RED.getRGB()}, {35, 23, Color.RED.getRGB()},
            // 横長の画像は、縦横比を保って中央に置く
            {81, 9, green}, {81, 13, Color.BLUE.getRGB()}, {81, 19, Color.BLUE.getRGB()}, {81, 21, green},
            // 登録されていない画像は出さない
            {21, 54, green},
        }) {
            assertEquals(Integer.toHexString(point[2]), Integer.toHexString(image.getRGB(point[0] * 2, point[1] * 2)),
                point[0] + "," + point[1]);
        }
        assertEquals(List.of("buy~0=A", "buy~1=B", "buy~2=C", "sold~1=B", "next={item:name}"), clicks);
        assertEquals(ClickEvent.copyToClipboard("C"), ClientSimulator.click(result, 11, 50));
        assertNull(ClientSimulator.click(result, 71, 50));
    }

    @Test
    void sameArtworkIsStoredOnce() throws Exception {
        int glyphs = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(load(SHOP).pack()))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                glyphs += entry.getName().contains("textures/font/shop/") ? 1 : 0;
            }
        }
        // 背景、画像 2 種、ボタン 3 種。上端では余白の分だけ別の絵になることがある
        assertTrue(glyphs <= 8, "glyphs " + glyphs);
    }

    @Test
    void bedrockFormCarriesTheItems() throws Exception {
        final BedrockForm form = load(SHOP).bedrock().forms().get("shop");
        assertEquals(List.of("buy~0", "buy~1", "buy~2", "", "next", "A", "B", "C", ""), form.entries(THREE));
        final List<String> pictures = form.pictures(THREE);
        assertEquals(4, pictures.size());
        assertTrue(pictures.get(0).startsWith("textures/magicaldialog/") && !pictures.get(0).equals(pictures.get(1)));
        assertEquals(List.of("", ""), pictures.subList(2, 4));
        boolean found = false;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(library.snapshot().bedrock().zip()))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (entry.getName().equals(pictures.get(0) + ".png")) {
                    found = true;
                    assertEquals(32, ImageIO.read(zip).getWidth());
                }
            }
        }
        assertTrue(found);
        // 同じ枠の要素は、まとめて 1 つの印で出し入れする
        assertEquals(8, form.conditional().size());
    }

    @Test
    void savedDialogWinsOverTheProvidedOne() throws Exception {
        load(SHOP);
        final DialogLibrary.Stored provided = library.read("shop");
        assertEquals("", provided.version());
        final JsonObject changed = json(SHOP);
        changed.addProperty("title", "Mine");
        library.save("shop", changed, Map.of("l0", png(Color.GREEN, 100, 80)), provided.version());
        assertEquals("Mine", library.snapshot().dialogs().get("shop").design().title());
        library.delete("shop");
        assertEquals("Shop", library.snapshot().dialogs().get("shop").design().title());
        assertEquals(List.of("shop"), List.copyOf(library.ids()));
        assertTrue(Files.notExists(root.resolve("shop")));
    }

    @Test
    void packDoesNotChangeBetweenLoads() throws Exception {
        final byte[] first = load(SHOP).pack();
        create();
        assertArrayEquals(first, load(SHOP).pack());
    }

    @Test
    void brokenListsAreRejected() {
        for (final String[] change : new String[][] {
            {"\"dx\": 60", "\"dx\": 0"}, {"\"rows\": 2", "\"rows\": 40"}, {"\"dy\": 45", "\"dy\": 90"},
            {"\"list\": \"item\", \"text\"", "\"list\": \"other\", \"text\""},
            {"\"type\": \"next\", \"value\": \"item\"", "\"type\": \"next\", \"value\": \"other\""},
            {"\"set\": \"icons\", ", ""}, {"\"tooltip\": \"sold\"", "\"hoverOf\": \"next\", \"type\": \"box\""},
        }) {
            final String broken = SHOP.replace(change[0], change[1]);
            assertTrue(!broken.equals(SHOP), change[0]);
            assertThrows(InvalidDesignException.class, () -> {
                final Design design = DesignStore.parse(json(broken));
                DesignValidator.validate(design, false);
            }, change[1]);
        }
    }
}
