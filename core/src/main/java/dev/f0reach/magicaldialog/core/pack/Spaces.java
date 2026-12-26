package dev.f0reach.magicaldialog.core.pack;

import com.google.gson.JsonObject;

/** 書き始めの位置を動かす文字。2 の累乗の組み合わせで任意の距離を作る。 */
public final class Spaces {
    private static final char NEGATIVE = '\uF800';
    private static final char POSITIVE = '\uF820';
    private static final char HALF = '\uF840';
    private static final int BITS = 11;

    private Spaces() {
    }

    /** 負の移動を先に済ませる必要はない。呼び出し側が折り返し幅を超えない目標だけを渡す。 */
    public static String move(final int halfPixels) {
        final StringBuilder out = new StringBuilder();
        int pixels = Math.floorDiv(halfPixels, 2);
        final char base = pixels < 0 ? NEGATIVE : POSITIVE;
        final boolean half = Math.floorMod(halfPixels, 2) == 1;
        pixels = Math.abs(pixels);
        if (pixels >= 1 << BITS) {
            throw new IllegalArgumentException("move out of range: " + halfPixels);
        }
        for (int bit = BITS - 1; bit >= 0; bit--) {
            if ((pixels & 1 << bit) != 0) {
                out.append((char) (base + bit));
            }
        }
        if (half) {
            out.append(HALF);
        }
        return out.toString();
    }

    static JsonObject provider() {
        final JsonObject advances = new JsonObject();
        for (int bit = 0; bit < BITS; bit++) {
            advances.addProperty(String.valueOf((char) (NEGATIVE + bit)), -(1 << bit));
            advances.addProperty(String.valueOf((char) (POSITIVE + bit)), 1 << bit);
        }
        advances.addProperty(String.valueOf(HALF), 0.5);
        final JsonObject provider = new JsonObject();
        provider.addProperty("type", "space");
        provider.add("advances", advances);
        return provider;
    }

    /** 文字の送り幅（半ピクセル単位）。スペース文字でなければ null。 */
    public static Integer halfAdvance(final char c) {
        if (c == HALF) {
            return 1;
        }
        if (c >= NEGATIVE && c < NEGATIVE + BITS) {
            return -2 << c - NEGATIVE;
        }
        if (c >= POSITIVE && c < POSITIVE + BITS) {
            return 2 << c - POSITIVE;
        }
        return null;
    }
}
