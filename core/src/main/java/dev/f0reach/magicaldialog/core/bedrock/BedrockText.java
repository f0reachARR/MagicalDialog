package dev.f0reach.magicaldialog.core.bedrock;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * 統合版の書式コードへの変換。Java 版とは次の点が違うので、Adventure の変換は使えない。
 *
 * <ul>
 * <li>色を変えても太字などは解除されない。そこで、書式が変わるたびに解除から書き直す。
 * <li>{@code §m} と {@code §n} は取り消し線と下線ではなく、色を表す。
 * </ul>
 */
final class BedrockText {
    static final String RESET = "§r";
    /** 書式コード 0〜f の順。 */
    private static final List<NamedTextColor> COLORS = List.of(
        NamedTextColor.BLACK, NamedTextColor.DARK_BLUE, NamedTextColor.DARK_GREEN, NamedTextColor.DARK_AQUA,
        NamedTextColor.DARK_RED, NamedTextColor.DARK_PURPLE, NamedTextColor.GOLD, NamedTextColor.GRAY,
        NamedTextColor.DARK_GRAY, NamedTextColor.BLUE, NamedTextColor.GREEN, NamedTextColor.AQUA,
        NamedTextColor.RED, NamedTextColor.LIGHT_PURPLE, NamedTextColor.YELLOW, NamedTextColor.WHITE);

    private final StringBuilder out = new StringBuilder();
    private String current = "";

    private BedrockText() {
    }

    static String of(final Component component) {
        final BedrockText text = new BedrockText();
        text.append(component, Style.empty());
        return text.out.toString();
    }

    private void append(final Component component, final Style parent) {
        final Style style = parent.merge(component.style());
        final String content = switch (component) {
            case TextComponent text -> text.content();
            case TranslatableComponent t -> t.fallback() != null ? t.fallback() : t.key();
            default -> "";
        };
        if (!content.isEmpty()) {
            final String codes = codes(style);
            if (!codes.equals(current)) {
                out.append(current.isEmpty() ? "" : RESET).append(codes);
                current = codes;
            }
            out.append(content.replace("§", ""));
        }
        component.children().forEach(child -> append(child, style));
    }

    private static String codes(final Style style) {
        final StringBuilder codes = new StringBuilder();
        if (style.color() != null) {
            // 決まった色しか表せないので、近い色に置き換える
            codes.append('§').append(Character.forDigit(COLORS.indexOf(NamedTextColor.nearestTo(style.color())), 16));
        }
        if (style.hasDecoration(TextDecoration.BOLD)) {
            codes.append("§l");
        }
        if (style.hasDecoration(TextDecoration.ITALIC)) {
            codes.append("§o");
        }
        if (style.hasDecoration(TextDecoration.OBFUSCATED)) {
            codes.append("§k");
        }
        return codes.toString();
    }
}
