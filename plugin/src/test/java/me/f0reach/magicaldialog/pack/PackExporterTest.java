package me.f0reach.magicaldialog.pack;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.design.DesignStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PackExporterTest {
    @TempDir
    Path root;

    @Test
    void 内容が変わったときだけ書き換える() throws IOException {
        final DialogLibrary library = new DialogLibrary(
            new DesignStore(root.resolve("dialogs")), false, true, false, Logger.getAnonymousLogger());
        final PackExporter exporter = new PackExporter(library, root.resolve("export/pack.zip"));
        assertTrue(exporter.write().changed());
        assertEquals(new PackExporter.Result(library.snapshot().hash(), false), exporter.write());
        Files.write(exporter.file(), new byte[] {1});
        assertTrue(exporter.write().changed());
        assertArrayEquals(library.snapshot().pack(), Files.readAllBytes(exporter.file()));
        try (var files = Files.list(root.resolve("export"))) {
            assertEquals(1, files.count());
        }
    }
}
