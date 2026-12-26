package dev.f0reach.magicaldialog.core.pack;

import dev.f0reach.magicaldialog.core.design.Design;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.key.Key;

/**
 * パック生成後のダイアログ。
 *
 * @param font   専用フォント
 * @param layers 常に表示するレイヤー（重なり順）
 * @param hovers ホバー元の要素 ID ごとの、ホバー中だけ表示するレイヤー
 * @param hits   要素 ID ごとの透明なクリック領域
 */
public record CompiledDialog(
    Design design,
    Key font,
    List<Layer<Glyph>> layers,
    Map<String, List<Layer<HoverTile>>> hovers,
    Map<String, List<Glyph>> hits
) {
    /** @param element 表示条件を持つ要素の ID。無条件なら null */
    public record Layer<T>(String element, List<T> glyphs) {
    }
}
