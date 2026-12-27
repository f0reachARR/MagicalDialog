package me.f0reach.magicaldialog.core.pack;

import java.util.List;
import java.util.Map;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.figure.FigureSprite;
import net.kyori.adventure.key.Key;

/**
 * パック生成後のダイアログ。
 *
 * @param font   専用フォント
 * @param layers 常に表示するレイヤー（重なり順）
 * @param hovers ホバー元の要素 ID ごとの、ホバー中だけ表示するレイヤー
 * @param hits   要素 ID ごとの透明なクリック領域
 * @param skins  パックに同梱したスキン
 * @param figures 要素 ID ごとの、立体で描く文字
 * @param pictures 要素 ID と画像の名前ごとの、差し替える絵
 */
public record CompiledDialog(
    Design design,
    Key font,
    List<Layer<Glyph>> layers,
    Map<String, List<Layer<HoverTile>>> hovers,
    Map<String, List<Glyph>> hits,
    Map<String, PackedSkin> skins,
    Map<String, FigureSprite> figures,
    Map<String, Map<String, List<Glyph>>> pictures
) {
    /** @param texture textures/ と拡張子を除いた場所 */
    public record PackedSkin(Key texture, boolean slim) {
    }

    /** @param element 表示条件を持つ要素の ID。無条件なら null */
    public record Layer<T>(String element, List<T> glyphs) {
    }
}
