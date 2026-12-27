package me.f0reach.magicaldialog.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.ElementType;
import me.f0reach.magicaldialog.core.pack.FigureSprite;
import org.junit.jupiter.api.Test;

final class FigureTest {
    private static int shadow(final int x, final int y, final int w, final int h, final String hoverOf, final boolean slim) {
        final Design.Element figure = new Design.Element(
            "f", ElementType.FIGURE, x, y, w, h, "", null, null, null, null, null, null, hoverOf);
        final Design design = new Design(1, "test", "", 400, 188, 1, true, List.of(figure), List.of(), List.of(), 1, List.of());
        return FigureSprite.shadow(design, figure, slim);
    }

    /** figure.glsl の読み方で取り出す。 */
    @Test
    void placesTheFigureInsideTheElement() {
        final int bits = shadow(40, 40, 88, 112, "card", true);
        assertEquals(3, bits >>> 29 & 3, "細腕と回転");
        assertEquals(112, ((bits >>> 25 & 15) + 1) * 16);
        assertEquals(40 + 88 / 2 - 400 / 2, (bits >>> 17 & 255) * 4 - 512);
        assertEquals(40, (bits >>> 10 & 127) * 4);
        assertEquals(188 + 10, bits & 1023);
    }

    @Test
    void neverLooksLikeAnOpaqueShadow() {
        for (int h = 1; h <= 2048; h *= 2) {
            final int alpha = shadow(399, 0, 2048, h, "card", true) >>> 24;
            assertNotEquals(255, alpha);
            assertEquals(1, alpha >>> 7);
        }
    }
}
