package me.f0reach.magicaldialog.core;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import me.f0reach.magicaldialog.core.design.ActionType;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.DesignValidator;
import me.f0reach.magicaldialog.core.design.ElementType;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.text.Template;
import net.kyori.adventure.text.event.ClickEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 保存できたダイアログは必ず開けること。 */
final class TemplateTest {
    @Test
    void 渡す引数は今の値を引き継いで上書きする() {
        final Design.Action open = new Design.Action(ActionType.OPEN, "confirm", false,
            Map.of("price", "{arg:base}0", "item", "sword"));
        final Map<String, String> current = Map.of("base", "5", "item", "old", "page", "2");
        assertEquals(Map.of("base", "5", "item", "sword", "page", "2", "price", "50"), open.passedArgs(
            current, token -> token.equals("{arg:base}") ? "5" : null));
        final Design.Action growing = new Design.Action(ActionType.OPEN, "x", false, Map.of("a", "b".repeat(5000)));
        assertEquals(1024, growing.passedArgs(Map.of(), token -> null).get("a").length());
    }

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
