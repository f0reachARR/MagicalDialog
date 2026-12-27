package me.f0reach.magicaldialog.core.pack;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.figure.FigureSprite;
import me.f0reach.magicaldialog.core.figure.FigureTable;
import me.f0reach.magicaldialog.core.figure.SkinImage;
import net.kyori.adventure.key.Key;

/** 全ダイアログを 1 つのリソースパックにまとめる。 */
public final class PackBuilder {
    public static final String NAMESPACE = "magicaldialog";
    /** 動的テキスト用。Force Unicode Font の設定に影響されないよう、バニラの定義を直接参照する。 */
    public static final Key TEXT_FONT = Key.key(NAMESPACE, "text");

    private final ResourcePack pack = new ResourcePack();
    private final FigureTable figures = new FigureTable();
    private final boolean hoverEffects;
    private final PictureSets pictures;
    private boolean usesHover;

    public PackBuilder(final boolean hoverEffects) {
        this(hoverEffects, PictureSets.EMPTY);
    }

    /** @param hoverEffects false なら、ホバー表示のレイヤーとシェーダーをパックに入れない */
    public PackBuilder(final boolean hoverEffects, final PictureSets pictures) {
        this.hoverEffects = hoverEffects;
        this.pictures = pictures;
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

    public CompiledDialog add(final Design raw, final LayerSource source) throws IOException, InvalidDesignException {
        final Design design = raw.expanded();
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
        final Map<String, FigureSprite> sprites = new HashMap<>();
        for (final Design.Element element : design.elements()) {
            if (element.isFigure() && hoverEffects) {
                sprites.put(element.id(), figures.add(design, element));
                usesHover = true;
            }
        }
        final Map<String, CompiledDialog.PackedSkin> skins = new HashMap<>();
        for (final String key : design.skins()) {
            final SkinImage skin = SkinImage.decode(key, source.read(key));
            final Key texture = Key.key(NAMESPACE, "skin/" + design.id() + "/" + key);
            skins.put(key, new CompiledDialog.PackedSkin(texture, skin.slim()));
            if (hoverEffects) {
                pack.put("assets/" + NAMESPACE + "/textures/" + texture.value() + ".png", skin.png());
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
        final Map<String, Map<String, List<Glyph>>> pictureGlyphs = new HashMap<>();
        for (final Design.Element e : design.elements()) {
            if (e.isPicture()) {
                final Map<String, List<Glyph>> glyphs = new HashMap<>();
                for (final String name : pictures.names(e.set())) {
                    final BufferedImage image =
                        pictures.fitted(e.set(), name, e.w() * design.scale(), e.h() * design.scale());
                    glyphs.put(name,
                        sheet.image(new Design.Layer(e.id(), e.x(), e.y(), e.w(), e.h(), null, null), image));
                }
                pictureGlyphs.put(e.id(), glyphs);
            }
        }
        return new CompiledDialog(
            design, sheet.finish(), List.copyOf(layers), hovers, hits, skins, sprites, pictureGlyphs);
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
            meta.add("overlays", HoverShader.install(pack, figures));
        }
        pack.json("pack.mcmeta", meta);
        return pack.zip();
    }
}
