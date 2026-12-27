package me.f0reach.magicaldialog.core.figure;

import me.f0reach.magicaldialog.core.design.Design;

/**
 * スキンを立体で描く 1 文字。プレイヤーの顔を出す文字として送り、シェーダーが全身に置き換える。
 *
 * <p>位置と大きさは文字色に収まらないので、パックに入れた表（{@link FigureTable}）に置き、番号で指す。
 * 影の色なら不透明度まで自由に選べるので、影のほうを描かせて本体は消す。{@code figure_place.glsl} と揃えること。
 *
 * @param index 表の何番目か
 */
public record FigureSprite(int index, boolean spin) {
    /** 本体の文字色。シェーダーはこの色の顔を描かない。 */
    public static final int HIDDEN = 0x8A6D3C;
    static final int MAX_INDEX = 2047;
    /** 不透明度、赤、緑の上位 3 ビット。残りは回転 1、細腕 1、番号 11 ビット。 */
    private static final int MARKER = 0x9D6BA000;

    /** 高さ 8 に対して幅 5。シェーダーの MAGICALDIALOG_FIGURE_VIEW の比と揃える。 */
    private static final int HEIGHT_STEP = 8;
    private static final int WIDTH_STEP = 5;

    /** キャンバス上の枠。 */
    public record Frame(int x, int y, int w, int h) {
    }

    /** 要素の枠に収まる最大の大きさで、中央に置く。キャンバスからはみ出す分は内側へ寄せる。 */
    public static Frame frame(final Design design, final Design.Element e) {
        final int steps = Math.max(1, Math.min(
            Math.min(e.h(), design.height()) / HEIGHT_STEP, Math.min(e.w(), design.width()) / WIDTH_STEP));
        final int w = steps * WIDTH_STEP;
        final int h = steps * HEIGHT_STEP;
        return new Frame(
            Math.clamp(e.x() + Math.floorDiv(e.w() - w, 2), 0, design.width() - w),
            Math.clamp(e.y() + Math.floorDiv(e.h() - h, 2), 0, design.height() - h), w, h);
    }

    public int shadow(final boolean slim) {
        return MARKER | (spin ? 1 << 12 : 0) | (slim ? 1 << 11 : 0) | index;
    }
}
