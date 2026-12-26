package dev.f0reach.magicaldialog.core.pack;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.kyori.adventure.key.Key;

/** パックに入れるファイルの集まり。内容が同じなら、zip も SHA-1 も同じになる。 */
public final class ResourcePack {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final long ZIP_TIME = 315_532_800_000L + 86_400_000L;
    private final Map<String, byte[]> files = new TreeMap<>();

    public void put(final String path, final byte[] content) {
        files.put(path, content);
    }

    public void json(final String path, final JsonElement value) {
        put(path, GSON.toJson(value).getBytes(StandardCharsets.UTF_8));
    }

    void font(final Key key, final JsonArray providers) {
        final JsonObject font = new JsonObject();
        font.add("providers", providers);
        json("assets/" + key.namespace() + "/font/" + key.value() + ".json", font);
    }

    /** jar に同梱したファイルをそのまま入れる。 */
    void resource(final String path, final String resource) {
        try (InputStream in = ResourcePack.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException(resource + " is missing");
            }
            put(path, in.readAllBytes());
        } catch (final IOException e) {
            throw new IllegalStateException(resource + " is unreadable", e);
        }
    }

    public byte[] zip() {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (final Map.Entry<String, byte[]> file : files.entrySet()) {
                final ZipEntry entry = new ZipEntry(file.getKey());
                entry.setTime(ZIP_TIME);
                zip.putNextEntry(entry);
                zip.write(file.getValue());
                zip.closeEntry();
            }
        } catch (final IOException e) {
            throw new AssertionError(e);
        }
        return bytes.toByteArray();
    }
}
