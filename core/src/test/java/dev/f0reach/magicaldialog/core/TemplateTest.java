package dev.f0reach.magicaldialog.core;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.f0reach.magicaldialog.core.design.ActionType;
import dev.f0reach.magicaldialog.core.design.Design;
import dev.f0reach.magicaldialog.core.design.DesignValidator;
import dev.f0reach.magicaldialog.core.design.ElementType;
import dev.f0reach.magicaldialog.core.design.InvalidDesignException;
import dev.f0reach.magicaldialog.core.text.Template;
import java.util.List;
import net.kyori.adventure.text.event.ClickEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 保存できたダイアログは必ず開けること。 */
final class TemplateTest {
    private static void validate(final ElementType type, final String text, final String tooltip, final String url)
        throws InvalidDesignException {
        DesignValidator.validate(new Design(1, "test", "", 40, 26, 1, true, List.of(new Design.Element(
            "a", type, 0, 0, 40, 9, text, null, null, null,
            url == null ? null : new Design.Action(ActionType.URL, url, false), tooltip, null, null)),
            List.of(), List.of(), 1, List.of()), false);
    }

    @ParameterizedTest
    @CsvSource({
        "https://x/{player}, https://x/a%20%22b%22%25",
        "https://x/%zz?q=100%, https://x/%25zz?q=100%25",
        "https://x/%20#top, https://x/%20#top",
        "https://例え.jp/道, https://例え.jp/道",
    })
    void urlsCanAlwaysBeOpened(final String template, final String expected) {
        final String url = Template.url(template, token -> token.equals("{player}") ? "a \"b\"%" : null);
        assertEquals(expected, url);
        assertDoesNotThrow(() -> ClickEvent.openUrl(url));
    }

    @Test
    void impossibleUrlsAreReported() {
        assertNull(Template.url("https://", token -> null));
        assertThrows(InvalidDesignException.class, () -> validate(ElementType.BOX, null, null, "https://"));
        assertDoesNotThrow(() -> validate(ElementType.BOX, null, null, "https://x/%player_name%?a=b c"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"§aHello", "%papi% §l"})
    void legacyCodesAreRejectedWhereTheyWouldFail(final String text) {
        assertThrows(InvalidDesignException.class, () -> validate(ElementType.LIVE, text, null, null));
        assertThrows(InvalidDesignException.class, () -> validate(ElementType.BOX, null, text, null));
        // 焼き込む文字は画像になるので、何を書いても開ける
        assertDoesNotThrow(() -> validate(ElementType.BOX, text, null, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"<click:open_url:'a b'>x", "<red", "</b>", "<hover:show_text:'<red>'>x", "<gradient:#zz>x", "a < b"})
    void acceptedTemplatesCanBeRendered(final String text) {
        try {
            validate(ElementType.LIVE, text, null, null);
        } catch (final InvalidDesignException e) {
            return;
        }
        assertDoesNotThrow(() -> Template.render(text, token -> null));
    }
}
