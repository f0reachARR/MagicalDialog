package dev.f0reach.magicaldialog.core.text;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;

/** 動的テキストを幅に合わせて折り返す。クライアント側の折り返しを起こさないため、サーバーで確定させる。 */
public final class LiveTextLayout {
    private final FontMetrics metrics;

    public LiveTextLayout(final FontMetrics metrics) {
        this.metrics = metrics;
    }

    public record Line(Component text, int halfWidth) {
    }

    private record Char(int codepoint, Style style, int halfWidth) {
    }

    public List<Line> layout(final Component text, final int width, final int maxLines) {
        final List<Char> chars = new ArrayList<>();
        flatten(text, Style.empty(), chars);
        final int limit = width * 2;
        final List<Line> lines = new ArrayList<>();
        int start = 0;
        while (start <= chars.size() && lines.size() < maxLines) {
            int used = 0;
            int end = start;
            int space = -1;
            while (end < chars.size() && chars.get(end).codepoint() != '\n') {
                if (used + chars.get(end).halfWidth() > limit) {
                    break;
                }
                if (chars.get(end).codepoint() == ' ') {
                    space = end;
                }
                used += chars.get(end).halfWidth();
                end++;
            }
            final boolean finished = end == chars.size();
            final boolean newline = !finished && chars.get(end).codepoint() == '\n';
            final boolean lastLine = lines.size() == maxLines - 1;
            if (!finished && lastLine) {
                lines.add(ellipsis(chars.subList(start, end), limit));
                break;
            }
            if (finished || newline) {
                lines.add(line(chars.subList(start, end)));
                start = end + 1;
                if (finished) {
                    break;
                }
            } else if (chars.get(end).codepoint() == ' ') {
                lines.add(line(chars.subList(start, end)));
                start = end + 1;
            } else if (space >= start) {
                lines.add(line(chars.subList(start, space)));
                start = space + 1;
            } else if (end == start) {
                // 1 文字も入らない幅
                break;
            } else {
                lines.add(line(chars.subList(start, end)));
                start = end;
            }
        }
        return lines;
    }

    private Line ellipsis(final List<Char> chars, final int limit) {
        final List<Char> out = new ArrayList<>(chars);
        final Style style = out.isEmpty() ? Style.empty() : out.getLast().style();
        final Char dot = new Char('.', style, metrics.halfWidth('.', style.hasDecoration(TextDecoration.BOLD)));
        while (!out.isEmpty() && width(out) + 3 * dot.halfWidth() > limit) {
            out.removeLast();
        }
        if (width(out) + 3 * dot.halfWidth() <= limit) {
            out.addAll(List.of(dot, dot, dot));
        }
        return line(out);
    }

    private static int width(final List<Char> chars) {
        return chars.stream().mapToInt(Char::halfWidth).sum();
    }

    private static Line line(final List<Char> chars) {
        final TextComponent.Builder out = Component.text();
        final StringBuilder run = new StringBuilder();
        Style style = null;
        for (final Char c : chars) {
            if (!c.style().equals(style) && !run.isEmpty()) {
                out.append(Component.text(run.toString(), style));
                run.setLength(0);
            }
            style = c.style();
            run.appendCodePoint(c.codepoint());
        }
        if (!run.isEmpty()) {
            out.append(Component.text(run.toString(), style));
        }
        return new Line(out.build(), width(chars));
    }

    private void flatten(final Component component, final Style parent, final List<Char> out) {
        // 位置計算を壊すフォント変更と、クリック領域と競合するイベントは落とす
        final Style style = parent.merge(component.style()).font(null).clickEvent(null).hoverEvent(null).insertion(null);
        final String content = switch (component) {
            case TextComponent text -> text.content();
            case TranslatableComponent t -> t.fallback() != null ? t.fallback() : t.key();
            default -> "";
        };
        final boolean bold = style.hasDecoration(TextDecoration.BOLD);
        content.codePoints()
            // 制御文字と、旧来の書式コードとして解釈される § は幅の計算が合わなくなる
            .filter(c -> c == '\n' || c >= 0x20 && c != 0x7F && c != '§' && !(c >= 0xE000 && c <= 0xF8FF))
            .forEach(c -> out.add(new Char(c, style, c == '\n' ? 0 : metrics.halfWidth(c, bold))));
        for (final Component child : component.children()) {
            flatten(child, style, out);
        }
    }
}
