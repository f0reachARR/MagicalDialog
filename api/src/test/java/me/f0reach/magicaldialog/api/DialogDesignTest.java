package me.f0reach.magicaldialog.api;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.design.DesignStore;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** API が作るデザインを、プラグイン本体が読めること。 */
final class DialogDesignTest {
    @TempDir
    private Path root;

    private static byte[] png(final int w, final int h) throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB), "png", out);
        return out.toByteArray();
    }

    /** すべての種類の要素と動作を使う。 */
    private static DialogDesign everything() throws IOException {
        return DialogDesign.builder("all", 200, 107)
            .title("All").scale(3).closeOnEscape(false)
            .list("item", 2, 2, 60, 45)
            .add(
                DesignElement.image("card", 10, 4, 50, 40, png(25, 20)).inList("item").event("buy").tooltip("Buy"),
                DesignElement.image("glow", 10, 4, 50, 40, png(50, 40)).inList("item").onHover("card"),
                DesignElement.picture("icon", 20, 8, 16, 16, "icons", "{item:icon}").inList("item"),
                DesignElement.text("name", 12, 31, 46, 9, "{item:name}").inList("item")
                    .color("#ffffff").align("center").shadow(false).whenNotEquals("{item:name}", ""),
                DesignElement.hotspot("next", 180, 80, 16, 16).nextPage("item").whenPermission("shop.next"),
                DesignElement.hotspot("back", 160, 80, 16, 16).previousPage("item").whenEquals("{page:item}", "2"),
                DesignElement.hotspot("run", 140, 80, 16, 16).command("say hi"),
                DesignElement.hotspot("other", 140, 60, 16, 16).open("all", Map.of("tab", "a")),
                DesignElement.hotspot("close", 140, 40, 16, 16).close())
            .build();
    }

    @Test
    void コードで作ったデザインを本体が読める() throws IOException {
        final DialogDesign design = everything();
        final DialogLibrary library = new DialogLibrary(
            new DesignStore(root), false, true, true, Logger.getAnonymousLogger());
        library.provide(Map.of(design.id(), new DialogLibrary.Provided(design.json(), design.images())),
            Map.of("icons", Map.of("ruby", png(16, 16))));
        library.reload();
        assertNotNull(library.snapshot().dialogs().get("all"));
        final BufferedImage card = ImageIO.read(new ByteArrayInputStream(design.images().get("l0")));
        assertEquals(150, card.getWidth());
        assertEquals(120, card.getHeight());
    }

    @Test
    void jarの中のフォルダーから読める() throws IOException {
        final DialogDesign design = everything();
        final Map<String, byte[]> files = new HashMap<>();
        files.put("dialogs/all/design.json", design.json().toString().getBytes(StandardCharsets.UTF_8));
        design.images().forEach((key, image) -> files.put("dialogs/all/baked/" + key + ".png", image));
        final Plugin plugin = (Plugin) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[] {Plugin.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getResource" -> files.containsKey((String) args[0])
                    ? new ByteArrayInputStream(files.get((String) args[0])) : null;
                case "getName" -> "Test";
                default -> throw new UnsupportedOperationException(method.getName());
            });

        final DialogDesign loaded = DialogDesign.fromResources(plugin, "dialogs/all");
        assertEquals(design.json(), loaded.json());
        assertEquals(design.images().keySet(), loaded.images().keySet());
        assertArrayEquals(design.images().get("l0"), loaded.images().get("l0"));

        files.remove("dialogs/all/baked/l1.png");
        assertThrows(IllegalArgumentException.class, () -> DialogDesign.fromResources(plugin, "dialogs/all"));
    }

    @Test
    void 使えないデザインはその場で分かる() {
        assertThrows(IllegalArgumentException.class, () -> DialogDesign.of(new JsonObject(), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> DialogDesign.builder("x", 200, 107).scale(5));
        assertThrows(IllegalArgumentException.class, () -> DialogDesign.builder("x", 200, 107)
            .add(DesignElement.image("bad", 0, 0, 10, 10, new byte[] {1, 2})).build());
    }
}
