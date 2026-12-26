package dev.f0reach.magicaldialog.core.text;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * {@code {name}} と {@code %papi%} を含む MiniMessage。
 * 置き換えた値は書式として解釈しないので、プレイヤー名などからタグを差し込まれることはない。
 */
public final class Template {
    private static final Pattern TOKEN = Pattern.compile("\\{[a-zA-Z_]+(?::[^{}]+)?}|%[^%\\s]+%");
    private static final Pattern BAD_PERCENT = Pattern.compile("%(?![0-9a-fA-F]{2})");
    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private Template() {
    }

    /** @param resolver 未知のトークンには null を返す。その場合は元の文字列を残す。 */
    public static Component render(final String template, final UnaryOperator<String> resolver) {
        final List<TagResolver> values = new ArrayList<>();
        final Matcher matcher = TOKEN.matcher(template);
        final StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            final String value = resolver.apply(matcher.group());
            if (value == null) {
                matcher.appendReplacement(out, Matcher.quoteReplacement(matcher.group()));
                continue;
            }
            final String tag = "md_" + values.size();
            values.add(Placeholder.component(tag, LEGACY.deserialize(value)));
            matcher.appendReplacement(out, "<" + tag + ">");
        }
        matcher.appendTail(out);
        return MINI.deserialize(out.toString(), TagResolver.resolver(values));
    }

    public static String plain(final String template, final UnaryOperator<String> resolver) {
        return TOKEN.matcher(template).replaceAll(match -> {
            final String value = resolver.apply(match.group());
            return Matcher.quoteReplacement(value == null ? match.group() : value);
        });
    }

    /**
     * 値に空白などが入っても開けるように整えた URL。
     *
     * @return URL として成り立たなければ null
     */
    public static String url(final String template, final UnaryOperator<String> resolver) {
        final StringBuilder out = new StringBuilder();
        BAD_PERCENT.matcher(plain(template, resolver)).replaceAll("%25").codePoints().forEach(c -> {
            final String s = Character.toString(c);
            final boolean illegal = Character.isISOControl(c) || Character.isSpaceChar(c) || "\"<>\\^`{|}".contains(s);
            out.append(illegal ? URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20") : s);
        });
        try {
            return new URI(out.toString()).toString();
        } catch (final URISyntaxException e) {
            return null;
        }
    }
}
