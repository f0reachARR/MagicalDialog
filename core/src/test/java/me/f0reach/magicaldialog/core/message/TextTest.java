package me.f0reach.magicaldialog.core.message;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

final class TextTest {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\d}");

    @ParameterizedTest
    @ValueSource(strings = {"messages", "messages_ja"})
    void everyTextHasATranslation(final String file) throws IOException {
        final Properties properties = new Properties();
        try (Reader in = new InputStreamReader(
            Text.class.getResourceAsStream("/messages/" + file + ".properties"), StandardCharsets.UTF_8)) {
            properties.load(in);
        }
        assertEquals(Arrays.stream(Text.values()).map(Text::key).collect(Collectors.toSet()),
            properties.stringPropertyNames());
    }

    @ParameterizedTest
    @EnumSource
    void translationsUseTheSamePlaceholders(final Text text) {
        assertEquals(
            PLACEHOLDER.matcher(text.template(Locale.ENGLISH)).results().map(r -> r.group()).collect(Collectors.toSet()),
            PLACEHOLDER.matcher(text.template(Locale.JAPAN)).results().map(r -> r.group()).collect(Collectors.toSet()));
        assertFalse(text.template(Locale.ENGLISH).codePoints().anyMatch(c -> c >= 0x3000 && c < 0xA000));
    }

    @Test
    void unknownLanguagesAreEnglishAndArgumentsAreTranslatedToo() {
        final Message message = Text.EMPTY_ACTION.of(Text.STANDARD_BUTTON.of("OK"));
        assertEquals("The action is empty: standard button \"OK\"", message.in(Locale.FRENCH));
        assertEquals("動作の内容が空です: 標準ボタン「OK」", message.in(Locale.JAPAN));
    }
}
