package dev.f0reach.magicaldialog.core.pack;

/**
 * ツールチップの文字として送り、シェーダーがキャンバス上の定位置へ動かす 1 枚。
 *
 * <p>シェーダーが知れるのは頂点の色と UV だけなので、行き先は 24 ビットの文字色に詰める。
 * 上位から順に、目印 4、列 4、行 4、解像度 2、中身の高さ 10 ビット。{@code hover.glsl} と揃えること。
 *
 * <p>位置はタイルの大きさを単位とする格子で表す。横は画面中央、縦はキャンバス上端が基準になる。
 */
public record HoverTile(char character, int color) {
    static final int TEXTURE = 256;
    static final int CENTER_COLUMN = 8;
    /** 赤の上位 4 ビット。名前付きの色は 0、5、A、F、その影は 0、1、2、3 なので重ならない。 */
    private static final int MARKER = 0x9;
    private static final int MAX_CONTENT = 1023;

    static int tileSize(final int scale) {
        return TEXTURE / scale;
    }

    static int color(final int column, final int row, final int scale, final int contentHeight) {
        return MARKER << 20 | column << 16 | row << 12 | scale - 1 << 10 | Math.min(contentHeight, MAX_CONTENT);
    }
}
