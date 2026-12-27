package me.f0reach.magicaldialog.core.bedrock;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.awt.AlphaComposite;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import me.f0reach.magicaldialog.core.design.ActionType;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.figure.FigureRenderer;
import me.f0reach.magicaldialog.core.figure.FigureSprite;
import me.f0reach.magicaldialog.core.figure.SkinImage;
import me.f0reach.magicaldialog.core.pack.Images;
import me.f0reach.magicaldialog.core.pack.PackBuilder;
import me.f0reach.magicaldialog.core.pack.PictureSets;
import me.f0reach.magicaldialog.core.pack.ResourcePack;

/**
 * 統合版の標準フォームを、目印付きのときだけキャンバスに差し替えるリソースパックを作る。
 * 差し替えには JSON UI を使う。画像はデザイナーが焼き込んだものをそのまま使う。
 */
public final class BedrockPackBuilder {
    /** 生成する定義を変えたら上げる。目印が変わり、古いパックの相手に新しい番号を送らずに済む。 */
    private static final int REVISION = 7;
    private static final String UI = "magicaldialog";
    private static final String COLLECTION = "form_buttons";
    private static final UUID PACK_ID = id("bedrock-pack");
    private static final UUID MODULE_ID = id("bedrock-module");

    // 画像は最大 256 枚なので、その上に文字、ボタン（最大 512 個）、説明の順で重ねる
    private static final int TEXT_LAYER = 300;
    private static final int BUTTON_LAYER = 310;
    private static final int DESCRIPTION_LAYER = 900;
    /** これより大きな画像は、端末によっては読み込めない。 */
    private static final int MAX_TEXTURE = 4096;
    /** コマの左右に空ける隙間 */
    private static final int GUTTER = 1;
    private static final int TICKS_PER_SECOND = 20;

    /** 立体で描くスキンのコマ。Java 版の一周（48 ティック）と同じ速さになる。 */
    private static final int FIGURE_FRAMES = 24;
    private static final int FIGURE_FRAME_TICKS = 2;

    /**
     * 重ねる絵 1 枚。
     *
     * @param slot どの絵を出すかをフォームから受け取るなら、その番号。いつも同じなら -1
     */
    private record Picture(Design.Layer layer, String texture, int slot) {
    }

    private final ResourcePack pack = new ResourcePack();
    private final JsonObject screens = new JsonObject();
    private final JsonArray roots = new JsonArray();
    private final Map<String, BedrockForm> forms = new TreeMap<>();

    /** 描くのに時間がかかるので、前に作ったものを使い回す。 */
    private final Map<String, byte[]> previousStrips;
    private final Map<String, byte[]> strips = new HashMap<>();

    private final PictureSets pictureSets;

    public BedrockPackBuilder() {
        this(Map.of(), PictureSets.EMPTY);
    }

    /** @param previousStrips 前回の {@link #strips()} */
    public BedrockPackBuilder(final Map<String, byte[]> previousStrips, final PictureSets pictureSets) {
        this.previousStrips = previousStrips;
        this.pictureSets = pictureSets;
        screens.addProperty("namespace", UI);
    }

    /** 今回使った、立体のコマの画像。 */
    public Map<String, byte[]> strips() {
        return strips;
    }

    /** 入力欄と標準ボタンは差し替えの対象外。Geyser の変換に任せる。 */
    public static boolean supports(final Design design) {
        return design.inputs().isEmpty() && design.buttons().isEmpty();
    }

    public void add(final Design raw, final PackBuilder.LayerSource source)
        throws IOException, InvalidDesignException {
        final Design design = raw.expanded();
        final MessageDigest digest = digest("SHA-256");
        digest.update((REVISION + design.toString()).getBytes(StandardCharsets.UTF_8));
        // 一覧の枠は、同じ画像を何度も使う
        final Map<String, byte[]> images = new LinkedHashMap<>();
        for (final Design.Layer layer : design.layers()) {
            if (!images.containsKey(layer.key())) {
                final byte[] png = source.read(layer.key());
                digest.update(png);
                images.put(layer.key(), png);
            }
        }
        for (final String set : design.elements().stream().filter(Design.Element::isPicture)
            .map(Design.Element::set).collect(Collectors.toCollection(TreeSet::new))) {
            for (final String picture : pictureSets.names(set)) {
                digest.update(picture.getBytes(StandardCharsets.UTF_8));
                digest.update(pictureSets.png(set, picture));
            }
        }
        final Map<String, SkinImage> skins = new HashMap<>();
        for (final String key : design.skins()) {
            final byte[] png = source.read(key);
            digest.update(png);
            skins.put(key, SkinImage.decode(key, png));
        }
        final int hash = ByteBuffer.wrap(digest.digest()).getInt();
        final String name = "d" + HexFormat.of().toHexDigits(hash);
        final BedrockForm form = form(design, BedrockForm.marker(hash), pictureTextures(design, name));
        final List<Picture> pictures = new ArrayList<>();
        final List<String> keys = List.copyOf(images.keySet());
        for (final Design.Layer layer : design.layers()) {
            final String texture = "textures/magicaldialog/" + name + "_" + keys.indexOf(layer.key());
            pictures.add(new Picture(layer, texture, -1));
            if (layer.isAnimated()) {
                screens.add(animationName(texture), animation(layer, design.scale()));
            }
        }
        for (final Design.Layer layer : raw.layers()) {
            final String texture = "textures/magicaldialog/" + name + "_" + keys.indexOf(layer.key());
            final byte[] png = images.get(layer.key());
            pack.put(texture + ".png", layer.isAnimated() ? sideBySide(png, layer, design.scale()) : png);
        }
        for (int i = 0; i < form.pictures().size(); i++) {
            final Design.Element e = form.pictures().get(i);
            pictures.add(new Picture(new Design.Layer(e.id(), e.x(), e.y(), e.w(), e.h(),
                e.isConditional() ? e.id() : null, null), "", form.figures().size() + i));
        }
        // Java 版と同じく、立体はどの画像よりも手前に出す
        for (final Design.Element element : design.elements()) {
            if (element.isFigure()) {
                pictures.add(figure(
                    form, element, skins.get(element.skin()), "textures/magicaldialog/" + name + "_" + pictures.size()));
            }
        }
        screens.add(name, screen(form, pictures));
        roots.add(named(name + "@" + UI + "." + name, new JsonObject()));
        forms.put(design.id(), form);
    }

    /** 差し替える絵をパックに入れる。同じ大きさで使う要素どうしは共有する。 */
    private Map<String, Map<String, String>> pictureTextures(final Design design, final String name)
        throws IOException {
        final Map<String, String> known = new HashMap<>();
        final Map<String, Map<String, String>> out = new HashMap<>();
        for (final Design.Element e : design.elements()) {
            if (!e.isPicture()) {
                continue;
            }
            final int w = e.w() * design.scale();
            final int h = e.h() * design.scale();
            final Map<String, String> textures = new HashMap<>();
            for (final String picture : pictureSets.names(e.set())) {
                final String key = w + "x" + h + " " + e.set() + " " + picture;
                String texture = known.get(key);
                if (texture == null) {
                    texture = "textures/magicaldialog/" + name + "_p" + known.size();
                    known.put(key, texture);
                    pack.put(texture + ".png", Images.encode(pictureSets.fitted(e.set(), picture, w, h)));
                }
                textures.put(picture, texture);
            }
            out.put(e.id(), textures);
        }
        return out;
    }

    private static Design.Layer figureLayer(final Design design, final Design.Element element) {
        final FigureSprite.Frame frame = FigureSprite.frame(design, element);
        return new Design.Layer(element.id(), frame.x(), frame.y(), frame.w(), frame.h(),
            element.isConditional() ? element.id() : null, element.hoverOf(),
            element.isSpinning() ? FIGURE_FRAMES : 1, FIGURE_FRAME_TICKS);
    }

    /** パックは全員に共通なので、人によって変わるスキンはフォームから受け取る。 */
    private Picture figure(
        final BedrockForm form, final Design.Element element, final SkinImage skin, final String texture
    ) throws IOException {
        final Design design = form.design();
        final Design.Layer layer = figureLayer(design, element);
        if (layer.isAnimated()) {
            screens.add(animationName(texture), animation(layer, design.scale()));
        }
        if (skin == null) {
            return new Picture(layer, texture,
                indexOf(form.figures().stream().map(BedrockForm.Figure::element).toList(), element.id()));
        }
        final int w = frameWidth(layer, design.scale());
        final int h = frameHeight(layer, design.scale());
        final String key = layer.frames() + "x" + w + "x" + h + ":" + HexFormat.of().formatHex(digest("SHA-256").digest(skin.png()));
        byte[] png = strips.getOrDefault(key, previousStrips.get(key));
        if (png == null) {
            png = strip(skin, layer, design.scale());
        }
        strips.put(key, png);
        pack.put(texture + ".png", png);
        return new Picture(layer, texture, -1);
    }

    static byte[] strip(final SkinImage skin, final Design.Layer layer, final int scale) throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new FigureRenderer(skin).strip(layer.frames(), frameWidth(layer, scale), frameHeight(layer, scale),
            layer.isAnimated() ? GUTTER : 0), "png", out);
        return out.toByteArray();
    }

    private static BedrockForm form(
        final Design design, final String marker, final Map<String, Map<String, String>> pictureTextures
    ) {
        return new BedrockForm(design, marker,
            design.elements().stream()
                .filter(e -> e.hoverOf() == null && (e.hasAction() || design.isHoverTarget(e))).toList(),
            design.elements().stream().filter(Design.Element::isLive).toList(),
            design.elements().stream().filter(e -> e.isFigure() && e.skin() == null)
                .map(e -> new BedrockForm.Figure(e, figureLayer(design, e), design.scale())).toList(),
            design.elements().stream().filter(Design.Element::isPicture).toList(), pictureTextures,
            // 目印の数がそのままタイトルの長さになるので、条件が同じ要素は 1 つにまとめる
            List.copyOf(design.elements().stream().filter(Design.Element::isConditional)
                .collect(Collectors.toMap(BedrockPackBuilder::visibility, e -> e, (a, b) -> a, LinkedHashMap::new))
                .values()));
    }

    private static List<Object> visibility(final Design.Element e) {
        return Arrays.asList(e.when(), e.cell());
    }

    public BedrockPack build() {
        final JsonObject root = control("panel", "100%", "100%");
        root.add("controls", roots);
        screens.add("root", root);
        pack.json("ui/magicaldialog.json", screens);
        final JsonObject defs = new JsonObject();
        defs.add("ui_defs", array("ui/magicaldialog.json"));
        pack.json("ui/_ui_defs.json", defs);
        pack.json("ui/server_form.json", serverForm());

        final MessageDigest digest = digest("SHA-1");
        digest.update(pack.zip());
        final byte[] hash = digest.digest();
        // クライアントは UUID と版でパックを保存するので、内容が変われば版も変える
        final ByteBuffer version = ByteBuffer.wrap(hash);
        pack.json("manifest.json", manifest(array(
            1, Short.toUnsignedInt(version.getShort()), Short.toUnsignedInt(version.getShort()))));
        return new BedrockPack(pack.zip(), HexFormat.of().formatHex(hash), Map.copyOf(forms));
    }

    private static JsonObject manifest(final JsonArray version) {
        final JsonObject header = new JsonObject();
        header.addProperty("name", "MagicalDialog");
        header.addProperty("description", "MagicalDialog");
        header.addProperty("uuid", PACK_ID.toString());
        header.add("version", version);
        header.add("min_engine_version", array(1, 21, 0));
        final JsonObject module = new JsonObject();
        module.addProperty("type", "resources");
        module.addProperty("uuid", MODULE_ID.toString());
        module.add("version", version);
        final JsonObject manifest = new JsonObject();
        manifest.addProperty("format_version", 2);
        manifest.add("header", header);
        manifest.add("modules", array(module));
        return manifest;
    }

    /** 標準の定義への差分。知っている目印があるときだけ標準の画面を隠し、専用の画面を横に足す。 */
    private JsonObject serverForm() {
        final String others = forms.values().stream()
            .map(f -> " - '" + f.marker() + "'").collect(Collectors.joining());
        final JsonObject standard = new JsonObject();
        standard.add("modifications", array(insert("bindings",
            title(), visibleIf("((#title_text" + others + ") = #title_text)"))));

        final JsonObject ids = new JsonObject();
        ids.addProperty("long_form", "@" + UI + ".root");
        final JsonObject factory = new JsonObject();
        factory.addProperty("name", "server_form_factory");
        factory.add("control_ids", ids);
        final JsonObject host = new JsonObject();
        host.addProperty("type", "panel");
        host.add("factory", factory);
        final JsonObject content = new JsonObject();
        content.add("modifications", array(insert("controls", named("magicaldialog_form_factory", host))));

        final JsonObject out = new JsonObject();
        out.addProperty("namespace", "server_form");
        out.add("long_form", standard);
        out.add("main_screen_content", content);
        return out;
    }

    private static JsonObject insert(final String target, final JsonElement... values) {
        final JsonObject out = new JsonObject();
        out.addProperty("array_name", target);
        out.addProperty("operation", "insert_back");
        out.add("value", array((Object[]) values));
        return out;
    }

    private static JsonObject screen(final BedrockForm form, final List<Picture> pictures) {
        final Design design = form.design();
        final JsonArray controls = new JsonArray();
        for (int i = 0; i < pictures.size(); i++) {
            final Design.Layer layer = pictures.get(i).layer();
            final JsonObject image = image(pictures.get(i), form, 0, 0, i + 1);
            if (layer.hover() == null) {
                when(image, conditions(form, layer.element()));
                controls.add(named("image" + i, image));
                continue;
            }
            // 説明を見せるだけの要素を押した後は、印を送って同じ画像を出したままにする
            final int target = indexOf(form.buttons(), layer.hover());
            if (target >= 0) {
                final List<String> conditions = new ArrayList<>(conditions(form, layer.element()));
                conditions.add(BedrockForm.selected(target));
                when(image, conditions);
                image.addProperty("layer", DESCRIPTION_LAYER + i);
                controls.add(named("selected" + i, image));
            }
        }
        for (int i = 0; i < form.live().size(); i++) {
            final Design.Element element = form.live().get(i);
            controls.add(named("text" + i, entry(form, element, form.buttons().size() + i, TEXT_LAYER, label(element))));
        }
        for (int i = 0; i < form.buttons().size(); i++) {
            final Design.Element element = form.buttons().get(i);
            // 重なったときは、Java 版と同じく後に置いた要素を優先する
            controls.add(named("button" + i, entry(form, element, i, BUTTON_LAYER + i, button(form, element, pictures))));
        }
        if (form.buttons().stream().noneMatch(
            e -> e.hasAction() && e.action().type() == ActionType.CLOSE && !e.isConditional())) {
            // いつも出ている閉じるボタンがない画面でも、タッチ操作で閉じられるようにする
            final JsonObject close = new JsonObject();
            close.addProperty("layer", DESCRIPTION_LAYER + 300);
            controls.add(named("close@common.close_button", close));
        }
        final JsonObject screen = control("panel", design.width(), design.height());
        screen.addProperty("anchor_from", "center");
        screen.addProperty("anchor_to", "center");
        screen.addProperty("layer", 2);
        when(screen, List.of(form.marker()));
        screen.add("controls", controls);
        return screen;
    }

    /** フォームの index 番目の項目を読む枠。番号は、collection_name を持つ親の直下に書く必要がある。 */
    private static JsonObject entry(
        final BedrockForm form, final Design.Element element, final int index, final int layer, final JsonObject content
    ) {
        final JsonObject out = cell(index, content);
        out.add("size", array(element.w(), element.h()));
        place(out, element.x(), element.y(), layer);
        when(out, conditions(form, element.id()));
        return out;
    }

    private static JsonObject cell(final int index, final JsonObject content) {
        final JsonObject cell = control("panel", "100%", "100%");
        cell.addProperty("collection_index", index);
        cell.add("controls", array(named("content", content)));
        final JsonObject out = control("stack_panel", "100%", "100%");
        out.addProperty("orientation", "vertical");
        out.addProperty("collection_name", COLLECTION);
        out.add("controls", array(named("cell", cell)));
        return out;
    }

    private static JsonObject collected(final String binding, final String property) {
        final JsonObject out = new JsonObject();
        out.addProperty("binding_name", binding);
        out.addProperty("binding_name_override", property);
        out.addProperty("binding_type", "collection");
        out.addProperty("binding_collection_name", COLLECTION);
        return out;
    }

    private static JsonObject label(final Design.Element element) {
        final int rgb = element.color() == null ? 0xFFFFFF : Integer.parseInt(element.color().substring(1), 16);
        final JsonObject out = control("label", "100%", "default");
        out.addProperty("text", "#form_button_text");
        out.addProperty("text_alignment", element.align() == null ? "left" : element.align());
        out.addProperty("shadow", !Boolean.FALSE.equals(element.shadow()));
        out.add("color", array((rgb >> 16) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f));
        final JsonObject text = new JsonObject();
        text.addProperty("binding_name", "#form_button_text");
        text.addProperty("binding_type", "collection");
        text.addProperty("binding_collection_name", COLLECTION);
        out.add("bindings", array(text));
        return out;
    }

    /** 見た目は画像側にあるので、ボタン自体は透明。指している間だけ、離れた場所にも画像を出す。 */
    private static JsonObject button(
        final BedrockForm form, final Design.Element element, final List<Picture> pictures
    ) {
        final JsonArray hovers = new JsonArray();
        for (int i = 0; i < pictures.size(); i++) {
            final Design.Layer layer = pictures.get(i).layer();
            if (element.id().equals(layer.hover())) {
                final JsonObject image = image(pictures.get(i), form,
                    element.x(), element.y(), DESCRIPTION_LAYER + i);
                when(image, conditions(form, layer.element()));
                hovers.add(named("image" + i, image));
            }
        }
        final JsonObject hover = control("panel", "100%", "100%");
        final JsonObject pressed = control("panel", "100%", "100%");
        if (!hovers.isEmpty()) {
            hover.add("controls", hovers);
            pressed.add("controls", hovers.deepCopy());
        }
        final JsonObject details = new JsonObject();
        details.addProperty("binding_type", "collection_details");
        details.addProperty("binding_collection_name", COLLECTION);

        final JsonObject out = control("button", "100%", "100%");
        out.addProperty("sound_name", "random.click");
        out.addProperty("sound_volume", 1);
        out.addProperty("sound_pitch", 1);
        out.addProperty("focus_enabled", true);
        out.addProperty("focus_magnet_enabled", true);
        out.addProperty("default_control", "default");
        out.addProperty("hover_control", "hover");
        out.addProperty("pressed_control", "pressed");
        out.addProperty("locked_control", "");
        out.add("button_mappings", array(
            mapping("button.menu_select", "pressed"), mapping("button.menu_ok", "focused")));
        out.add("bindings", array(details));
        out.add("controls", array(
            named("default", control("panel", "100%", "100%")), named("hover", hover), named("pressed", pressed)));
        return out;
    }

    private static JsonObject mapping(final String from, final String type) {
        final JsonObject out = new JsonObject();
        out.addProperty("from_button_id", from);
        out.addProperty("to_button_id", "button.form_button_click");
        out.addProperty("mapping_type", type);
        return out;
    }

    private static JsonObject image(
        final Picture picture, final BedrockForm form, final int originX, final int originY, final int z
    ) {
        final Design.Layer layer = picture.layer();
        final String texture = picture.texture();
        final int scale = form.design().scale();
        final JsonObject out = control("image", layer.w(), layer.h());
        if (picture.slot() < 0) {
            place(out, layer.x() - originX, layer.y() - originY, z);
            out.addProperty("texture", texture);
        } else {
            // 読み込みが終わるまでは出さない
            out.add("bindings", array(collected("#form_button_texture", "#texture"),
                collected("#form_button_texture_file_system", "#texture_file_system"),
                visibleIf("(not ((#texture = '') or (#texture = 'loading')))")));
        }
        out.addProperty("keep_ratio", false);
        if (layer.isAnimated()) {
            out.addProperty("uv", "@" + UI + "." + animationName(texture));
            out.add("uv_size", array(frameWidth(layer, scale), frameHeight(layer, scale)));
            // 表示するまでの時間の分だけ、コマを飛ばさない
            out.addProperty("disable_anim_fast_forward", true);
        }
        // 画像は GUI の 4 倍などで焼いてあるので、縮小表示で文字が欠けないようにする
        out.addProperty("bilinear", true);
        if (picture.slot() < 0) {
            return out;
        }
        final JsonObject cell = cell(form.buttons().size() + form.live().size() + picture.slot(), out);
        cell.add("size", array(layer.w(), layer.h()));
        place(cell, layer.x() - originX, layer.y() - originY, z);
        return cell;
    }

    private static String animationName(final String texture) {
        return "anim_" + texture.substring(texture.lastIndexOf('/') + 1);
    }

    /** コマ送りは横方向にしか進まない。 */
    private static JsonObject animation(final Design.Layer layer, final int scale) {
        final JsonObject out = new JsonObject();
        out.addProperty("anim_type", "flip_book");
        out.add("initial_uv", array(GUTTER, 0));
        out.addProperty("frame_count", layer.frames());
        out.addProperty("frame_step", frameWidth(layer, scale) + 2 * GUTTER);
        // 速さは 1 秒あたりのコマ数の整数でしか指定できない
        out.addProperty("fps", Math.round((float) TICKS_PER_SECOND / layer.frameTicks()));
        out.addProperty("easing", "linear");
        return out;
    }

    private static int frameWidth(final Design.Layer layer, final int scale) {
        return Math.min(layer.w() * scale, MAX_TEXTURE / layer.frames() - 2 * GUTTER);
    }

    private static int frameHeight(final Design.Layer layer, final int scale) {
        // 横を縮めたら縦も同じ割合で縮める
        return Math.max(1, Math.round((float) layer.h() * frameWidth(layer, scale) / layer.w()));
    }

    /** 縦に並んだコマを、隙間を空けて横に並べ替える。 */
    private static byte[] sideBySide(final byte[] png, final Design.Layer layer, final int scale) throws IOException {
        final BufferedImage strip = ImageIO.read(new ByteArrayInputStream(png));
        final int w = frameWidth(layer, scale);
        final int h = frameHeight(layer, scale);
        final int sourceHeight = layer.h() * scale;
        final int step = w + 2 * GUTTER;
        final BufferedImage out = new BufferedImage(step * layer.frames(), h, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < layer.frames(); i++) {
            final BufferedImage frame =
                Images.shrink(strip.getSubimage(0, i * sourceHeight, strip.getWidth(), sourceHeight), w, h);
            final int x = i * step + GUTTER;
            final var graphics = out.createGraphics();
            // 端の列を隙間にも描いておくと、なめらかに拡大しても隣のコマや透明が混ざらない
            graphics.drawImage(frame, x - GUTTER, 0, null);
            graphics.drawImage(frame, x + GUTTER, 0, null);
            graphics.setComposite(AlphaComposite.Src);
            graphics.drawImage(frame, x, 0, null);
            graphics.dispose();
        }
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(out, "png", bytes);
        return bytes.toByteArray();
    }

    private static JsonObject control(final String type, final Object w, final Object h) {
        final JsonObject out = new JsonObject();
        out.addProperty("type", type);
        out.add("size", array(w, h));
        return out;
    }

    private static void place(final JsonObject control, final int x, final int y, final int layer) {
        control.addProperty("anchor_from", "top_left");
        control.addProperty("anchor_to", "top_left");
        control.add("offset", array(x, y));
        control.addProperty("layer", layer);
    }

    private static List<String> conditions(final BedrockForm form, final String element) {
        final Design.Element target = form.design().element(element).orElse(null);
        if (target == null || !target.isConditional()) {
            return List.of();
        }
        final List<List<Object>> known = form.conditional().stream().map(BedrockPackBuilder::visibility).toList();
        return List.of(BedrockForm.visible(known.indexOf(visibility(target))));
    }

    /** タイトルに印がすべて含まれるときだけ表示する。JSON UI では、引いて変わるかどうかで包含を調べる。 */
    private static void when(final JsonObject control, final List<String> marks) {
        if (!marks.isEmpty()) {
            control.add("bindings", array(title(), visibleIf(marks.stream()
                .map(mark -> "(not ((#title_text - '" + mark + "') = #title_text))")
                .reduce((a, b) -> "(" + a + " and " + b + ")").orElseThrow())));
        }
    }

    private static JsonObject title() {
        final JsonObject out = new JsonObject();
        out.addProperty("binding_name", "#title_text");
        return out;
    }

    private static JsonObject visibleIf(final String expression) {
        final JsonObject out = new JsonObject();
        out.addProperty("binding_type", "view");
        out.addProperty("source_property_name", expression);
        out.addProperty("target_property_name", "#visible");
        return out;
    }

    private static int indexOf(final List<Design.Element> elements, final String id) {
        for (int i = 0; i < elements.size(); i++) {
            if (elements.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private static JsonObject named(final String name, final JsonObject control) {
        final JsonObject out = new JsonObject();
        out.add(name, control);
        return out;
    }

    private static JsonArray array(final Object... values) {
        final JsonArray out = new JsonArray();
        for (final Object value : values) {
            switch (value) {
                case JsonElement json -> out.add(json);
                case Number number -> out.add(number);
                default -> out.add(value.toString());
            }
        }
        return out;
    }

    private static UUID id(final String name) {
        return UUID.nameUUIDFromBytes(("magicaldialog:" + name).getBytes(StandardCharsets.UTF_8));
    }

    private static MessageDigest digest(final String algorithm) {
        try {
            return MessageDigest.getInstance(algorithm);
        } catch (final NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
