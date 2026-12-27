package me.f0reach.magicaldialog.core.pack;

import java.awt.image.BufferedImage;

/**
 * アニメーションのコマを敷き詰めた 1 枚。{@code animation.glsl} が時刻に合うコマだけを描く。
 *
 * <p>最下行の左から 3 画素に、描かれない不透明度で次の値を入れる。シェーダーと揃えること。
 * <ol>
 *   <li>キャンバス中央からの横位置に 512 を足した値 15 ビット、縦位置 9 ビット
 *   <li>1 コマの幅 - 1、高さ - 1（GUI ピクセル）、1 コマのティック数 - 1
 *   <li>この画像の最初のコマの番号、この画像にあるコマの数、全体のコマの数
 * </ol>
 */
final class AnimationTile {
    /** 赤が 0x8A、緑の上位 4 ビットが 5。続く 12 ビットは解像度と中身の高さで、{@link HoverTile} と同じ。 */
    private static final int MARKER = 0x8A5;
    /** 最下行は情報に使う。 */
    static final int USABLE_HEIGHT = HoverTile.TEXTURE - 1;

    private AnimationTile() {
    }

    static int color(final int scale, final int contentHeight) {
        return MARKER << 12 | scale - 1 << 10 | Math.min(contentHeight, HoverTile.MAX_CONTENT);
    }

    static void describe(
        final BufferedImage sheet, final int fromCenter, final int y, final int w, final int h,
        final int frameTicks, final int first, final int count, final int total
    ) {
        put(sheet, 0, fromCenter + 512 << 9 | y);
        put(sheet, 1, w - 1 << 16 | h - 1 << 8 | frameTicks - 1);
        put(sheet, 2, first << 16 | count << 8 | total);
    }

    private static void put(final BufferedImage sheet, final int index, final int rgb) {
        sheet.setRGB(index, USABLE_HEIGHT, 1 << 24 | rgb);
    }
}
