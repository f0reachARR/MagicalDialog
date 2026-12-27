package me.f0reach.magicaldialog.core.pack;

import me.f0reach.magicaldialog.core.design.Design;

/**
 * スキンを立体で描く 1 文字。プレイヤーの顔を出す文字として送り、{@code figure.glsl} が全身に置き換える。
 *
 * <p>文字色は 24 ビットしかなく情報が収まらないので、影の色 32 ビットに詰め、影のほうを描かせる。
 * 上位から順に、目印 1、回転 1、細腕 1、高さ 4、横位置 8、縦位置 7、中身の高さ 10 ビット。
 * 不透明度が 255 だと普通の影と区別できないので、高さは 15 段階までにする。
 */
public final class FigureSprite {
    /** 本体の文字色。シェーダーはこの色の顔を描かない。 */
    public static final int HIDDEN = 0x8A6D3C;
    private static final int GRID = 4;
    private static final int HEIGHT_STEP = 16;
    private static final int MAX_HEIGHT_STEPS = 15;

    private FigureSprite() {
    }

    /** 要素の枠に収まる最大の大きさで、中央に置く。 */
    public static int shadow(final Design design, final Design.Element e, final boolean slim) {
        final int steps = Math.clamp(Math.min(e.h(), e.w() * 8 / 5) / HEIGHT_STEP, 1, MAX_HEIGHT_STEPS);
        final int x = Math.clamp(
            Math.round((e.x() + e.w() / 2f - design.width() / 2f) / GRID) + 128, 0, 255);
        final int y = Math.clamp(Math.round((e.y() + (e.h() - steps * HEIGHT_STEP) / 2f) / GRID), 0, 127);
        return 1 << 31 | (e.hoverOf() == null ? 0 : 1 << 30) | (slim ? 1 << 29 : 0) | steps - 1 << 25
            | x << 17 | y << 10 | Math.min(design.contentHeight(), HoverTile.MAX_CONTENT);
    }
}
