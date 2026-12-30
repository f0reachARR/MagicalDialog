package me.f0reach.magicaldialog.pack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import me.f0reach.magicaldialog.core.DialogLibrary;

/** Java 版のリソースパックをファイルに書き出す。別の場所から配るときに使う。 */
public final class PackExporter {
    private final DialogLibrary library;
    private final Path file;

    /** @param changed 前と同じ内容で、書き換えなかったら false */
    public record Result(String hash, boolean changed) {
    }

    public PackExporter(final DialogLibrary library, final Path file) {
        this.library = library;
        this.file = file;
    }

    public Path file() {
        return file;
    }

    /** 今のパックを書き出す。同時に呼ばれても古いもので上書きしないよう、順番が来てから中身を読む。 */
    public synchronized Result write() throws IOException {
        final DialogLibrary.Snapshot snapshot = library.snapshot();
        return new Result(snapshot.hash(), replace(snapshot.pack()));
    }

    private boolean replace(final byte[] pack) throws IOException {
        if (Files.isRegularFile(file) && Arrays.equals(Files.readAllBytes(file), pack)) {
            return false;
        }
        Files.createDirectories(file.getParent());
        // 配布用のプログラムが、書きかけのファイルを読まないようにする
        final Path part = file.resolveSibling(file.getFileName() + ".part");
        Files.write(part, pack);
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        return true;
    }
}
