package dev.f0reach.magicaldialog.core.text;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.TreeMap;

/** バニラフォントの送り幅。Unifont が 0.5px 刻みのため、すべて半ピクセル単位で扱う。 */
public final class FontMetrics {
    private static final int MISSING_WIDTH = 12;
    private final TreeMap<Integer, Range> ranges = new TreeMap<>();

    private record Range(int end, int width, int bold) {
    }

    public static FontMetrics load() {
        final FontMetrics metrics = new FontMetrics();
        try (InputStream in = FontMetrics.class.getResourceAsStream("/font-widths.txt")) {
            if (in == null) {
                throw new IllegalStateException("font-widths.txt is missing");
            }
            final BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                final String[] f = line.split(" ");
                metrics.ranges.put(
                    Integer.parseInt(f[0], 16),
                    new Range(Integer.parseInt(f[1], 16), Integer.parseInt(f[2]), f[3].equals("b") ? 2 : 1)
                );
            }
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        return metrics;
    }

    public int halfWidth(final int codepoint, final boolean bold) {
        final var entry = ranges.floorEntry(codepoint);
        if (entry == null || codepoint > entry.getValue().end()) {
            return MISSING_WIDTH;
        }
        return entry.getValue().width() + (bold ? entry.getValue().bold() : 0);
    }
}
