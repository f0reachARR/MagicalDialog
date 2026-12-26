package me.f0reach.magicaldialog.core.design;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import me.f0reach.magicaldialog.core.message.Text;

/** {@code dialogs/<id>/design.json} と {@code dialogs/<id>/baked/<layer>.png} の読み書き。 */
public final class DesignStore {
    private static final Gson GSON = new Gson();
    private static final String OLD = ".old-";
    private final Path root;

    public DesignStore(final Path root) {
        this.root = root;
    }

    public static Design parse(final JsonObject json) throws InvalidDesignException {
        try {
            final Design design = GSON.fromJson(json, Design.class);
            if (design == null) {
                throw new InvalidDesignException(Text.EMPTY_DESIGN.of());
            }
            return design;
        } catch (final JsonParseException | NullPointerException | NumberFormatException e) {
            throw new InvalidDesignException(Text.BAD_JSON.of(e.getMessage()));
        }
    }

    public List<String> ids() throws IOException {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> dirs = Files.list(root)) {
            return dirs.filter(d -> Files.isRegularFile(d.resolve("design.json")))
                .map(d -> d.getFileName().toString())
                .filter(id -> DesignValidator.ID.matcher(id).matches())
                .sorted()
                .toList();
        }
    }

    /** 入れ替えの途中で止まった書き込みの後始末。書き込みと同時に呼ばないこと。 */
    public void recover() throws IOException {
        if (!Files.isDirectory(root)) {
            return;
        }
        final List<Path> leftovers;
        try (Stream<Path> dirs = Files.list(root)) {
            leftovers = dirs.filter(d -> d.getFileName().toString().matches("\\.(old|tmp)-.*")).toList();
        }
        for (final Path leftover : leftovers) {
            final String name = leftover.getFileName().toString();
            if (name.startsWith(OLD) && !Files.exists(root.resolve(name.substring(OLD.length())))) {
                Files.move(leftover, root.resolve(name.substring(OLD.length())), StandardCopyOption.ATOMIC_MOVE);
            } else {
                deleteTree(leftover);
            }
        }
    }

    /** 保存内容を見分ける値。保存されていなければ空文字列。 */
    public String version(final String id) throws IOException {
        final Path file = dir(id).resolve("design.json");
        if (!Files.exists(file)) {
            return "";
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(file)));
        } catch (final NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    public JsonObject readRaw(final String id) throws IOException {
        return GSON.fromJson(Files.readString(dir(id).resolve("design.json")), JsonObject.class);
    }

    public byte[] readLayer(final String id, final String key) throws IOException {
        return Files.readAllBytes(dir(id).resolve("baked").resolve(key + ".png"));
    }

    public long modified(final String id) throws IOException {
        return Files.getLastModifiedTime(dir(id).resolve("design.json")).toMillis();
    }

    /** 一時ディレクトリに書き切ってから入れ替えるので、途中で失敗しても元の内容は残る。 */
    public void write(final String id, final JsonObject raw, final Map<String, byte[]> layers) throws IOException {
        Files.createDirectories(root);
        final Path temp = Files.createTempDirectory(root, ".tmp-");
        final Path target = dir(id);
        final Path old = root.resolve(OLD + id);
        try {
            Files.writeString(temp.resolve("design.json"), GSON.toJson(raw), StandardCharsets.UTF_8);
            final Path baked = Files.createDirectory(temp.resolve("baked"));
            for (final Map.Entry<String, byte[]> layer : layers.entrySet()) {
                Files.write(baked.resolve(layer.getKey() + ".png"), layer.getValue());
            }
            deleteTree(old);
            if (Files.exists(target)) {
                Files.move(target, old, StandardCopyOption.ATOMIC_MOVE);
            }
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
            deleteTree(old);
        } catch (final IOException e) {
            if (!Files.exists(target) && Files.exists(old)) {
                Files.move(old, target, StandardCopyOption.ATOMIC_MOVE);
            }
            throw e;
        } finally {
            deleteTree(temp);
        }
    }

    public void delete(final String id) throws IOException {
        if (!Files.exists(dir(id))) {
            throw new NoSuchFileException(id);
        }
        deleteTree(dir(id));
    }

    private Path dir(final String id) {
        if (!DesignValidator.ID.matcher(id).matches()) {
            throw new IllegalArgumentException("invalid dialog id");
        }
        return root.resolve(id);
    }

    private static void deleteTree(final Path path) throws IOException {
        if (!Files.exists(path)) {
            return;
        }
        try (Stream<Path> tree = Files.walk(path)) {
            for (final Path p : tree.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(p);
            }
        }
    }
}
