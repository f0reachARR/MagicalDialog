package dev.f0reach.magicaldialog.core.pack;

/** 専用フォント内の 1 文字。x はキャンバス左端からの位置で、縦位置はフォント定義の ascent に入っている。 */
public record Glyph(int x, int advance, char character) {
}
