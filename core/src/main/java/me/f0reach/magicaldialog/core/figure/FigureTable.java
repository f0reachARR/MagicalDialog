package me.f0reach.magicaldialog.core.figure;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.message.Text;

/** シェーダーに埋め込む、立体の位置と大きさの表。全ダイアログで共有する。 */
public final class FigureTable {
    private final Map<String, Integer> places = new LinkedHashMap<>();

    public FigureSprite add(final Design design, final Design.Element e) throws InvalidDesignException {
        final FigureSprite.Frame frame = FigureSprite.frame(design, e);
        final double center = frame.x() + frame.w() / 2.0;
        // 常に出すものはキャンバスの左上から、ホバー中のものは画面中央から測る
        final String place = e.hoverOf() == null
            ? place(center, frame, -1) : place(center - design.width() / 2.0, frame, design.contentHeight());
        if (!places.containsKey(place) && places.size() > FigureSprite.MAX_INDEX) {
            throw new InvalidDesignException(Text.TOO_MANY_FIGURE_PLACES.of());
        }
        return new FigureSprite(places.computeIfAbsent(place, key -> places.size()), e.isSpinning());
    }

    private static String place(final double center, final FigureSprite.Frame frame, final int contentHeight) {
        return String.format(Locale.ROOT, "vec4(%.1f, %d.0, %d.0, %d.0)", center, frame.y(), frame.h(), contentHeight);
    }

    public String glsl() {
        // 長さ 0 の配列は書けない
        final int length = Math.max(1, places.size());
        return "const int MAGICALDIALOG_FIGURE_COUNT = " + places.size() + ";\n"
            + "const vec4 MAGICALDIALOG_FIGURES[" + length + "] = vec4[" + length + "](\n    "
            + (places.isEmpty() ? "vec4(0.0)" : String.join(",\n    ", places.keySet())) + "\n);\n";
    }
}
