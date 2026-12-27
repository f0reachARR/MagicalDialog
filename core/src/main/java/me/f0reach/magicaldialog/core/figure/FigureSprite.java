package me.f0reach.magicaldialog.core.figure;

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
    /** 高さ 1 段階あたりの幅。縦横比はシェーダーの MAGICALDIALOG_FIGURE_VIEW と揃える。 */
    private static final int WIDTH_STEP = 10;
    private static final int MAX_STEPS = 15;
    private static final int MAX_CONTENT = 1023;

    /** キャンバス上の枠。詰められる刻みに丸めてある。 */
    public record Frame(int x, int y, int w, int h) {
    }

    private FigureSprite() {
    }

    /** 要素の枠に収まる最大の大きさで、中央に置く。 */
    public static Frame frame(final Design design, final Design.Element e) {
        final int steps = Math.clamp(Math.min(e.h() / HEIGHT_STEP, e.w() / WIDTH_STEP), 1, MAX_STEPS);
        final int fromCenter = Math.clamp(Math.round((e.x() + e.w() / 2f - design.width() / 2f) / GRID), -128, 127);
        final int top = Math.clamp(Math.round((e.y() + (e.h() - steps * HEIGHT_STEP) / 2f) / GRID), 0, 127);
        final int w = steps * WIDTH_STEP;
        return new Frame(design.width() / 2 + fromCenter * GRID - w / 2, top * GRID, w, steps * HEIGHT_STEP);
    }

    public static int shadow(final Design design, final Design.Element e, final boolean slim) {
        final Frame frame = frame(design, e);
        final int fromCenter = (frame.x() + frame.w() / 2 - design.width() / 2) / GRID;
        return 1 << 31 | (e.isSpinning() ? 1 << 30 : 0) | (slim ? 1 << 29 : 0) | frame.h() / HEIGHT_STEP - 1 << 25
            | fromCenter + 128 << 17 | frame.y() / GRID << 10 | Math.min(design.contentHeight(), MAX_CONTENT);
    }
}
