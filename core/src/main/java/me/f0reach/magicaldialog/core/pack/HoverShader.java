package me.f0reach.magicaldialog.core.pack;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import me.f0reach.magicaldialog.core.figure.FigureTable;
import net.kyori.adventure.key.Key;

/**
 * ホバー表示に使うシェーダーと透明なツールチップ枠。
 * テキスト用シェーダーはゲーム全体の文字に影響するので、使うダイアログがあるときだけパックに入れる。
 */
public final class HoverShader {
    /** アイテムの tooltip_style に指定すると、枠と背景が消える。 */
    public static final Key TOOLTIP_STYLE = Key.key(PackBuilder.NAMESPACE, "hidden");

    private HoverShader() {
    }

    /** @return pack.mcmeta の overlays */
    static JsonObject install(final ResourcePack pack, final FigureTable figures) {
        final JsonArray entries = new JsonArray();
        for (final ClientVersion version : ClientVersion.values()) {
            pack.resource(version.overlayDirectory() + "/assets/minecraft/shaders/core/text.vsh",
                version.shaderResource("vsh"));
            pack.resource(version.overlayDirectory() + "/assets/minecraft/shaders/core/text.fsh",
                version.shaderResource("fsh"));
            final JsonObject entry = new JsonObject();
            entry.addProperty("min_format", version.packFormat());
            entry.addProperty("max_format", version.packFormat());
            entry.addProperty("directory", version.overlayDirectory());
            entries.add(entry);
        }
        for (final String file : new String[] {"hover.glsl", "animation.glsl", "figure.glsl", "figure_place.glsl"}) {
            pack.resource("assets/" + PackBuilder.NAMESPACE + "/shaders/include/" + file, "/shaders/" + file);
        }
        pack.put("assets/" + PackBuilder.NAMESPACE + "/shaders/include/figure_table.glsl",
            figures.glsl().getBytes(StandardCharsets.UTF_8));
        final byte[] blank;
        try {
            blank = Images.encode(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB));
        } catch (final IOException e) {
            throw new AssertionError(e);
        }
        for (final String part : new String[] {"background", "frame"}) {
            pack.put("assets/" + PackBuilder.NAMESPACE + "/textures/gui/sprites/tooltip/"
                + TOOLTIP_STYLE.value() + "_" + part + ".png", blank);
        }
        final JsonObject overlays = new JsonObject();
        overlays.add("entries", entries);
        return overlays;
    }
}
