package me.f0reach.magicaldialog.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.bukkit.plugin.Plugin;

/** The look of a dialog, made in the web designer or in code. */
public final class DialogDesign {
    private final JsonObject json;
    private final Map<String, byte[]> images;

    private DialogDesign(final JsonObject json, final Map<String, byte[]> images) {
        this.json = json;
        this.images = Map.copyOf(images);
    }

    /**
     * Uses the contents of a dialog folder.
     *
     * @param json   {@code design.json}
     * @param images the PNG files in {@code baked}, by their names without {@code .png}
     */
    public static DialogDesign of(final JsonObject json, final Map<String, byte[]> images) {
        if (!json.has("id")) {
            throw new IllegalArgumentException("the design has no id");
        }
        return new DialogDesign(json.deepCopy(), images);
    }

    /**
     * Reads a dialog folder that is included in a plugin's jar. To make one, copy a folder from
     * {@code plugins/MagicalDialog/dialogs}.
     *
     * @param directory path in the jar, such as {@code dialogs/shop}
     * @throws IllegalArgumentException if a file is missing
     */
    public static DialogDesign fromResources(final Plugin plugin, final String directory) {
        final JsonObject json = JsonParser.parseString(
            new String(resource(plugin, directory + "/design.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        final Map<String, byte[]> images = new HashMap<>();
        for (final String[] source : new String[][] {{"layers", "key"}, {"elements", "skin"}}) {
            if (json.get(source[0]) instanceof JsonArray entries) {
                for (final JsonElement entry : entries) {
                    if (entry.getAsJsonObject().get(source[1]) instanceof JsonElement key && !key.isJsonNull()) {
                        images.computeIfAbsent(key.getAsString(),
                            name -> resource(plugin, directory + "/baked/" + name + ".png"));
                    }
                }
            }
        }
        return of(json, images);
    }

    /**
     * Starts a dialog made in code.
     *
     * @param id     ID used to open it, using {@code a-z}, {@code 0-9}, {@code _} and {@code -}
     * @param width  even number from 40 to 1024. At most 460 fits on common screens
     * @param height a multiple of 9 plus 8, from 26 to 512. At most 222 fits on common screens
     */
    public static Builder builder(final String id, final int width, final int height) {
        return new Builder(id, width, height);
    }

    private static byte[] resource(final Plugin plugin, final String path) {
        try (InputStream in = plugin.getResource(path)) {
            if (in == null) {
                throw new IllegalArgumentException(path + " is not in the jar of " + plugin.getName());
            }
            return in.readAllBytes();
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String id() {
        return json.get("id").getAsString();
    }

    /** The contents of {@code design.json}. */
    public JsonObject json() {
        return json.deepCopy();
    }

    /** The PNG files that {@link #json()} refers to. */
    public Map<String, byte[]> images() {
        return images;
    }

    /** Collects the parts of a dialog. Later elements are drawn over earlier ones. */
    public static final class Builder {
        private final JsonObject json = new JsonObject();
        private final List<DesignElement> elements = new ArrayList<>();
        private final JsonArray lists = new JsonArray();
        private int scale = 2;

        private Builder(final String id, final int width, final int height) {
            json.addProperty("format", 1);
            json.addProperty("id", id);
            json.addProperty("title", id);
            json.addProperty("width", width);
            json.addProperty("height", height);
        }

        /** The name shown by screen readers and on Bedrock Edition. */
        public Builder title(final String title) {
            json.addProperty("title", title);
            return this;
        }

        /** Image pixels per GUI pixel, from 1 to 4. The default is 2. */
        public Builder scale(final int pixels) {
            if (pixels < 1 || pixels > 4) {
                throw new IllegalArgumentException("scale must be from 1 to 4");
            }
            this.scale = pixels;
            return this;
        }

        /** Whether Esc closes the dialog. The default is true. */
        public Builder closeOnEscape(final boolean close) {
            json.addProperty("closeOnEscape", close);
            return this;
        }

        /**
         * Adds a list. Put elements in it with {@link DesignElement#inList}, and fill it with an {@link ItemList}.
         *
         * @param dx distance from one column to the next
         * @param dy distance from one row to the next. Use a multiple of 9 if the cells contain texts
         */
        public Builder list(final String name, final int columns, final int rows, final int dx, final int dy) {
            final JsonObject list = new JsonObject();
            list.addProperty("key", name);
            list.addProperty("columns", columns);
            list.addProperty("rows", rows);
            list.addProperty("dx", dx);
            list.addProperty("dy", dy);
            lists.add(list);
            return this;
        }

        public Builder add(final DesignElement... added) {
            elements.addAll(Arrays.asList(added));
            return this;
        }

        /** @throws IllegalArgumentException if an image is not a readable PNG */
        public DialogDesign build() {
            final JsonObject out = json.deepCopy();
            out.addProperty("scale", scale);
            out.add("lists", lists.deepCopy());
            final JsonArray all = new JsonArray();
            final JsonArray layers = new JsonArray();
            final JsonObject sources = new JsonObject();
            final Map<String, byte[]> images = new HashMap<>();
            for (final DesignElement element : elements) {
                final JsonObject e = element.json.deepCopy();
                all.add(e);
                if (element.png == null) {
                    continue;
                }
                final String key = "l" + layers.size();
                images.put(key, resize(element));
                layers.add(layer(e, key));
                // The web designer edits the original file
                e.addProperty("src", key);
                sources.addProperty(key, "data:image/png;base64," + Base64.getEncoder().encodeToString(element.png));
            }
            out.add("elements", all);
            out.add("layers", layers);
            out.add("images", sources);
            out.add("fonts", new JsonObject());
            out.add("inputs", new JsonArray());
            out.add("buttons", new JsonArray());
            out.addProperty("buttonColumns", 2);
            return new DialogDesign(out, images);
        }

        private static JsonObject layer(final JsonObject element, final String key) {
            final JsonObject layer = new JsonObject();
            layer.addProperty("key", key);
            for (final String side : new String[] {"x", "y", "w", "h"}) {
                layer.add(side, element.get(side));
            }
            layer.add("element", element.get("id"));
            if (element.has("hoverOf")) {
                layer.add("hover", element.get("hoverOf"));
            }
            return layer;
        }

        private byte[] resize(final DesignElement element) {
            final String id = element.json.get("id").getAsString();
            try {
                final BufferedImage source = ImageIO.read(new ByteArrayInputStream(element.png));
                if (source == null) {
                    throw new IllegalArgumentException("the image of " + id + " is not a readable PNG");
                }
                final BufferedImage image = new BufferedImage(element.json.get("w").getAsInt() * scale,
                    element.json.get("h").getAsInt() * scale, BufferedImage.TYPE_INT_ARGB);
                final var graphics = image.createGraphics();
                graphics.drawImage(source, 0, 0, image.getWidth(), image.getHeight(), null);
                graphics.dispose();
                final ByteArrayOutputStream out = new ByteArrayOutputStream();
                ImageIO.write(image, "png", out);
                return out.toByteArray();
            } catch (final IOException e) {
                throw new IllegalArgumentException("the image of " + id + " is not a readable PNG", e);
            }
        }
    }
}
