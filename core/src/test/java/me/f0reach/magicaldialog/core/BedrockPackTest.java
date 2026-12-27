package me.f0reach.magicaldialog.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import me.f0reach.magicaldialog.core.bedrock.BedrockForm;
import me.f0reach.magicaldialog.core.bedrock.BedrockPack;
import me.f0reach.magicaldialog.core.bedrock.BedrockPackBuilder;
import me.f0reach.magicaldialog.core.design.ActionType;
import me.f0reach.magicaldialog.core.design.ConditionType;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.ElementType;
import me.f0reach.magicaldialog.core.text.RenderContext;
import org.junit.jupiter.api.Test;

final class BedrockPackTest {
    private static final Design.Action RUN = new Design.Action(ActionType.COMMAND, "spawn", true);

    private static RenderContext context(final boolean permission) {
        return new RenderContext() {
            @Override
            public String apply(final String token) {
                return token.equals("{player}") ? "Steve" : null;
            }

            @Override
            public boolean hasPermission(final String name) {
                return permission;
            }
        };
    }

    private static Design.Element element(
        final String id, final ElementType type, final int x, final int y, final String text,
        final Design.Action action, final Design.Condition when, final String hoverOf
    ) {
        return new Design.Element(id, type, x, y, 40, 20, text, "#ff8000", "right", true, action, null, when, hoverOf);
    }

    private static Design design(final String title) {
        final Design.Condition vip = new Design.Condition(ConditionType.PERMISSION, "vip", null);
        return new Design(1, "test", title, 200, 107, 1, true, List.of(
            element("name", ElementType.LIVE, 5, 6, "<#ffa900>{player}</#ffa900> さん", null, null, null),
            element("a", ElementType.BOX, 10, 10, "A", RUN, null, null),
            element("b", ElementType.BOX, 60, 10, "B", RUN, vip, null),
            element("info", ElementType.BOX, 150, 50, "説明", null, null, "b")
        ), List.of(), List.of(), 1, List.of(
            new Design.Layer("base", 0, 0, 200, 107, null, null),
            new Design.Layer("vip", 60, 10, 40, 20, "b", null),
            new Design.Layer("hover", 150, 50, 40, 20, null, "b")));
    }

    private static BedrockPack build(final Design... designs) throws IOException {
        final BedrockPackBuilder builder = new BedrockPackBuilder();
        for (final Design design : designs) {
            builder.add(design, key -> key.getBytes(StandardCharsets.UTF_8));
        }
        return builder.build();
    }

    private static Map<String, byte[]> files(final BedrockPack pack) throws IOException {
        final Map<String, byte[]> out = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(pack.zip()))) {
            for (ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                out.put(e.getName(), zip.readAllBytes());
            }
        }
        return out;
    }

    private static JsonObject json(final Map<String, byte[]> files, final String path) {
        return JsonParser.parseString(new String(files.get(path), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static JsonObject child(final JsonObject control, final String name) {
        for (final JsonElement item : control.getAsJsonArray("controls")) {
            for (final Map.Entry<String, JsonElement> entry : item.getAsJsonObject().entrySet()) {
                if (entry.getKey().equals(name)) {
                    return entry.getValue().getAsJsonObject();
                }
            }
        }
        throw new AssertionError("no control " + name);
    }

    private static void walk(final JsonElement json, final Consumer<JsonObject> visit) {
        if (json instanceof JsonObject object) {
            visit.accept(object);
            object.asMap().values().forEach(v -> walk(v, visit));
        } else if (json instanceof JsonArray array) {
            array.forEach(v -> walk(v, visit));
        }
    }

    private static JsonObject screen(final JsonObject ui) {
        return ui.entrySet().stream().filter(e -> e.getKey().matches("d[0-9a-f]{8}"))
            .findFirst().orElseThrow().getValue().getAsJsonObject();
    }

    /** JSON UI の「引いて変わるか」による判定と同じ結果になるか。 */
    private static boolean shown(final JsonObject control, final String title) {
        if (!control.has("bindings")) {
            return true;
        }
        final String source = control.getAsJsonArray("bindings").get(1).getAsJsonObject()
            .get("source_property_name").getAsString();
        return java.util.regex.Pattern.compile("#title_text - '([^']+)'").matcher(source).results()
            .allMatch(m -> title.contains(m.group(1)));
    }

    @Test
    void entriesMatchTheIndexesInThePack() throws IOException {
        final BedrockPack pack = build(design("t"));
        final BedrockForm form = pack.forms().get("test");
        final JsonObject screen = screen(json(files(pack), "ui/magicaldialog.json"));
        assertEquals(List.of("A", "B", "§6Steve§r さん"), form.entries(context(true)));
        // 権限のない人には、番号を保ったまま中身を送らない
        assertEquals(List.of("A", "", "§6Steve§r さん"), form.entries(context(false)));
        assertEquals(0, child(child(screen, "button0"), "cell").get("collection_index").getAsInt());
        assertEquals(1, child(child(screen, "button1"), "cell").get("collection_index").getAsInt());
        assertEquals(2, child(child(screen, "text0"), "cell").get("collection_index").getAsInt());
        assertEquals("[60,10]", child(screen, "button1").get("offset").toString());
    }

    @Test
    void hoverImageIsPlacedRelativeToItsButton() throws IOException {
        final JsonObject screen = screen(json(files(build(design("t"))), "ui/magicaldialog.json"));
        final JsonObject button = child(child(child(screen, "button1"), "cell"), "content");
        assertEquals("[90,40]", child(child(button, "hover"), "image2").get("offset").toString());
        assertEquals("[150,50]", child(screen, "selected2").get("offset").toString());
        assertFalse(child(button, "default").has("controls"));
    }

    @Test
    void animationFramesAreLaidOutSideBySide() throws IOException {
        // 横に並べると 4096 を超えるので、1 コマを 126x63 に縮める。左右に 1px ずつ隙間が付く
        final Design.Layer layer = new Design.Layer("l0", 0, 0, 160, 80, null, "a", 32, 2);
        final Design design = new Design(1, "test", "", 200, 107, 1, true, List.of(
            element("a", ElementType.BOX, 10, 10, "A", RUN, null, null),
            element("b", ElementType.BOX, 0, 0, "B", null, null, "a")), List.of(), List.of(), 1, List.of(layer));
        final BufferedImage strip = new BufferedImage(160, 80 * 32, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 32; i++) {
            final var graphics = strip.createGraphics();
            graphics.setColor(new Color(i * 8, 0, 0));
            graphics.fillRect(0, i * 80, 160, 80);
        }
        final ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(strip, "png", png);
        final BedrockPackBuilder builder = new BedrockPackBuilder();
        builder.add(design, key -> png.toByteArray());
        final Map<String, byte[]> files = files(builder.build());
        final JsonObject ui = json(files, "ui/magicaldialog.json");
        final JsonObject image =
            child(child(child(child(child(screen(ui), "button0"), "cell"), "content"), "hover"), "image0");
        assertEquals("[126,63]", image.get("uv_size").toString());
        final JsonObject animation = ui.getAsJsonObject(image.get("uv").getAsString().replace("@magicaldialog.", ""));
        assertEquals(32, animation.get("frame_count").getAsInt());
        assertEquals("[1,0]", animation.get("initial_uv").toString());
        assertEquals(128, animation.get("frame_step").getAsInt());
        assertEquals(10, animation.get("fps").getAsInt());
        final BufferedImage out =
            ImageIO.read(new ByteArrayInputStream(files.get(image.get("texture").getAsString() + ".png")));
        assertEquals(List.of(4096, 63), List.of(out.getWidth(), out.getHeight()));
        for (int i = 0; i < 32; i++) {
            assertEquals(i * 8, out.getRGB(i * 128, 0) >> 16 & 255);
            assertEquals(i * 8, out.getRGB(i * 128 + 127, 62) >> 16 & 255);
        }
    }

    @Test
    void thinLinesSurviveShrinking() throws IOException {
        // 704x896 のコマを 168 px 幅まで縮める。8 px おきの線は、どの列でも均等な灰色になるはず
        final BufferedImage strip = new BufferedImage(704, 896 * 24, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < strip.getHeight(); y++) {
            for (int x = 0; x < 704; x++) {
                strip.setRGB(x, y, x % 8 == 0 ? 0xFF000000 : 0xFFFFFFFF);
            }
        }
        final ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(strip, "png", png);
        final Design design = new Design(1, "test", "", 200, 233, 4, true, List.of(
            element("a", ElementType.BOX, 10, 10, "A", RUN, null, null),
            element("b", ElementType.BOX, 0, 0, "B", null, null, "a")), List.of(), List.of(), 1,
            List.of(new Design.Layer("l0", 0, 0, 176, 224, null, "a", 24, 2)));
        final BedrockPackBuilder builder = new BedrockPackBuilder();
        builder.add(design, key -> png.toByteArray());
        final Map<String, byte[]> files = files(builder.build());
        final BufferedImage out = ImageIO.read(new ByteArrayInputStream(files.entrySet().stream()
            .filter(e -> e.getKey().startsWith("textures/magicaldialog/")).findFirst().orElseThrow().getValue()));
        for (int x = 1; x < 168; x++) {
            // 2 列で 1 本の線を分け合うので、明るさは隣との平均で見る
            final int mean = ((out.getRGB(x, 100) & 255) + (out.getRGB(x + 1, 100) & 255)) / 2;
            assertTrue(mean > 195 && mean < 245, x + ": " + mean);
        }
    }

    @Test
    void titleControlsWhatIsVisible() throws IOException {
        final BedrockPack pack = build(design("t"));
        final BedrockForm form = pack.forms().get("test");
        final JsonObject screen = screen(json(files(pack), "ui/magicaldialog.json"));
        final String member = form.title(context(true), null);
        final String guest = form.title(context(false), null);
        final String tapped = form.title(context(true), "b");
        assertTrue(member.endsWith("§rt"));
        assertTrue(shown(screen, member));
        assertFalse(shown(screen, "普通のフォーム"));
        assertTrue(shown(child(screen, "button1"), member));
        assertFalse(shown(child(screen, "button1"), guest));
        assertFalse(shown(child(screen, "image1"), guest));
        assertTrue(shown(child(screen, "button0"), guest));
        assertFalse(shown(child(screen, "selected2"), member));
        assertTrue(shown(child(screen, "selected2"), tapped));
    }

    @Test
    void changedDesignGetsAnotherMarkerAndPackVersion() throws IOException {
        final BedrockPack one = build(design("t"));
        final BedrockPack two = build(design("u"));
        assertNotEquals(one.forms().get("test").marker(), two.forms().get("test").marker());
        assertNotEquals(json(files(one), "manifest.json").getAsJsonObject("header").get("version"),
            json(files(two), "manifest.json").getAsJsonObject("header").get("version"));
        assertEquals(one.hash(), build(design("t")).hash());
    }

    @Test
    void textFormatIsRestartedAtEveryChange() throws IOException {
        final Design design = new Design(1, "test", "", 200, 107, 1, true, List.of(
            element("t", ElementType.LIVE, 0, 0, "<b>A</b><red>B</red><u><st>C</st></u> <b><i>D", null, null, null)),
            List.of(), List.of(), 1, List.of());
        assertEquals(List.of("§lA§r§cB§rC §l§oD"), build(design).forms().get("test").entries(context(true)));
    }

    @Test
    void laterButtonsAreOnTopAndDescriptionsAboveAll() throws IOException {
        final JsonObject screen = screen(json(files(build(design("t"))), "ui/magicaldialog.json"));
        final int first = child(screen, "button0").get("layer").getAsInt();
        final int second = child(screen, "button1").get("layer").getAsInt();
        assertTrue(first < second);
        assertTrue(first + 511 < child(screen, "selected2").get("layer").getAsInt());
    }

    @Test
    void closeButtonIsAddedUnlessOneIsAlwaysVisible() throws IOException {
        final Design.Action close = new Design.Action(ActionType.CLOSE, "", true);
        final Design.Condition vip = new Design.Condition(ConditionType.PERMISSION, "vip", null);
        for (final Design.Condition when : new Design.Condition[] {vip, null}) {
            final Design design = new Design(1, "test", "", 200, 107, 1, true,
                List.of(element("x", ElementType.BOX, 0, 0, "×", close, when, null)), List.of(), List.of(), 1, List.of());
            assertEquals(when != null,
                screen(json(files(build(design)), "ui/magicaldialog.json")).toString().contains("common.close_button"));
        }
    }

    @Test
    void definitionsAvoidWhatTheClientRejects() throws IOException {
        final BedrockPack pack = build(design("t"));
        final Map<String, byte[]> files = files(pack);
        final String standard = json(files, "ui/server_form.json").getAsJsonObject("long_form").toString();
        assertTrue(standard.contains(pack.forms().get("test").marker()));
        walk(json(files, "ui/magicaldialog.json"), control -> {
            if (control.has("texture")) {
                assertNotNull(files.get(control.get("texture").getAsString() + ".png"));
            }
            // 空文字列との比較は、クライアントが落ちるという報告がある
            assertFalse(control.has("source_property_name")
                && control.get("source_property_name").getAsString().contains("''"));
        });
    }
}
