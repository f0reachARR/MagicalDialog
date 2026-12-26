package dev.f0reach.magicaldialog.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.f0reach.magicaldialog.core.design.DesignStore;
import dev.f0reach.magicaldialog.core.design.StaleDesignException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class DialogLibraryTest {
    @TempDir
    private Path root;
    private DialogLibrary library;

    @BeforeEach
    void load() throws IOException {
        library = new DialogLibrary(new DesignStore(root), false, true, true, Logger.getAnonymousLogger());
        library.reload();
    }

    private static JsonObject design(final String title) {
        return JsonParser.parseString("""
            {"format": 1, "id": "menu", "title": "%s", "width": 200, "height": 107, "scale": 1}
            """.formatted(title)).getAsJsonObject();
    }

    private String save(final String title, final String expected) throws Exception {
        return library.save("menu", design(title), Map.of(), expected);
    }

    private String title() {
        return library.snapshot().dialogs().get("menu").design().title();
    }

    @Test
    void someoneElsesChangeIsNotOverwritten() throws Exception {
        final String first = save("1", "");
        assertEquals(first, library.read("menu").version());
        final String second = save("2", first);
        assertNotEquals(first, second);
        assertThrows(StaleDesignException.class, () -> save("3", first));
        assertThrows(StaleDesignException.class, () -> save("3", ""));
        assertEquals("2", title());
        save("3", DialogLibrary.ANY_VERSION);
        assertEquals("3", title());

        library.delete("menu");
        assertThrows(StaleDesignException.class, () -> save("4", second));
        save("4", "");
    }

    @Test
    void interruptedWriteIsRecovered() throws Exception {
        save("1", "");
        // 元の内容を退避した直後に止まった状態
        Files.move(root.resolve("menu"), root.resolve(".old-menu"));
        Files.createDirectory(root.resolve(".tmp-123"));
        library.reload();
        assertEquals("1", title());
        assertFalse(Files.exists(root.resolve(".tmp-123")));

        // 新しい内容を置いた後、退避したものを消す前に止まった状態
        Files.createDirectory(root.resolve(".old-menu"));
        library.reload();
        assertTrue(Files.exists(root.resolve("menu/design.json")));
        assertFalse(Files.exists(root.resolve(".old-menu")));
    }
}
