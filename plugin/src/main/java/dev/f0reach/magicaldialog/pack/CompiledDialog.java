package dev.f0reach.magicaldialog.pack;

import dev.f0reach.magicaldialog.design.Design;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.key.Key;

/**
 * パック生成後のダイアログ。
 *
 * @param font   専用フォント
 * @param layers {@link Design#layers()} と同じ順のグリフ
 * @param hits   要素 ID ごとの透明なクリック領域
 */
public record CompiledDialog(Design design, Key font, List<List<Glyph>> layers, Map<String, List<Glyph>> hits) {
}
