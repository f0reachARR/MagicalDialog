package me.f0reach.magicaldialog.core.pack;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import net.kyori.adventure.key.Key;

/** 全ダイアログを 1 つのリソースパックにまとめる。 */
public final class PackBuilder {
    public static final String NAMESPACE = "magicaldialog";
    /** 動的テキスト用。Force Unicode Font の設定に影響されないよう、バニラの定義を直接参照する。 */
    public static final Key TEXT_FONT = Key.key(NAMESPACE, "text");

    /** スキンの指定が同梱の画像であることを示す。 */
    public static final String SKIN_PREFIX = "pack:";

    private final ResourcePack pack = new ResourcePack();
    private final boolean hoverEffects;
    private boolean usesHover;

    /** @param hoverEffects false なら、ホバー表示のレイヤーとシェーダーをパックに入れない */
    public PackBuilder(final boolean hoverEffects) {
        this.hoverEffects = hoverEffects;
        final JsonArray providers = new JsonArray();
        providers.add(Spaces.provider());
        for (final String id : List.of("space", "default", "unifont")) {
            final JsonObject reference = new JsonObject();
            reference.addProperty("type", "reference");
            reference.addProperty("id", "minecraft:include/" + id);
            providers.add(reference);
        }
        pack.font(TEXT_FONT, providers);
    }

    @FunctionalInterface
    public interface LayerSource {
        byte[] read(String key) throws IOException;
    }

    public CompiledDialog add(final Design design, final LayerSource source) throws IOException, InvalidDesignException {
        final GlyphSheet sheet = new GlyphSheet(pack, design);
        final List<CompiledDialog.Layer<Glyph>> layers = new ArrayList<>();
        final Map<String, List<CompiledDialog.Layer<HoverTile>>> hovers = new LinkedHashMap<>();
        for (final Design.Layer layer : design.layers()) {
            final BufferedImage image = Images.decode(source.read(layer.key()), layer, design.scale());
            if (layer.hover() == null) {
                layers.add(new CompiledDialog.Layer<>(layer.element(), sheet.image(layer, image)));
            } else if (hoverEffects) {
                hovers.computeIfAbsent(layer.hover(), id -> new ArrayList<>())
                    .add(new CompiledDialog.Layer<>(layer.element(), layer.isAnimated() ? sheet.animation(layer, image) : sheet.hover(layer, image)));
                usesHover = true;
            }
        }
        for (final Design.Element element : design.elements()) {
            if (element.isFigure() && hoverEffects) {
                usesHover = true;
                if (element.text() != null && element.text().startsWith(SKIN_PREFIX)) {
                    final String key = element.text().substring(SKIN_PREFIX.length());
                    pack.put("assets/" + NAMESPACE + "/textures/" + skin(design, key).value() + ".png", source.read(key));
                }
            }
        }
        final Map<String, List<Glyph>> hits = new LinkedHashMap<>();
        for (final Design.Element element : design.elements()) {
            final boolean interactive =
                element.hasAction() || element.hasTooltip() || design.isHoverTarget(element);
            if (interactive && element.hoverOf() == null) {
                hits.put(element.id(), sheet.hit(element));
            }
        }
        return new CompiledDialog(design, sheet.finish(), List.copyOf(layers), hovers, hits);
    }

    /** パックに同梱したスキンの、textures/ と拡張子を除いた場所。 */
    public static Key skin(final Design design, final String key) {
        return Key.key(NAMESPACE, "skin/" + design.id() + "/" + key.toLowerCase(java.util.Locale.ROOT));
    }

    public byte[] build() {
        final JsonObject description = new JsonObject();
        description.addProperty("description", "MagicalDialog");
        // 88 は 26.2。版に依存するシェーダーは overlays に分けてあり、残りは以降の版でもそのまま読める。
        description.addProperty("min_format", ClientVersion.V26_2.packFormat());
        description.addProperty("max_format", 9999);
        final JsonObject meta = new JsonObject();
        meta.add("pack", description);
        if (usesHover) {
            meta.add("overlays", HoverShader.install(pack));
        }
        pack.json("pack.mcmeta", meta);
        return pack.zip();
    }
}
