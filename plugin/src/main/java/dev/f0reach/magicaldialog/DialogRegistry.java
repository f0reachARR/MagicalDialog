package dev.f0reach.magicaldialog;

import com.google.gson.JsonObject;
import dev.f0reach.magicaldialog.design.Design;
import dev.f0reach.magicaldialog.design.DesignStore;
import dev.f0reach.magicaldialog.design.DesignValidator;
import dev.f0reach.magicaldialog.design.InvalidDesignException;
import dev.f0reach.magicaldialog.pack.CompiledDialog;
import dev.f0reach.magicaldialog.pack.PackBuilder;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/** 保存済みダイアログと、そこから作ったリソースパック。両者は常に同じ版の組で公開する。 */
public final class DialogRegistry {
    public record Snapshot(Map<String, CompiledDialog> dialogs, byte[] pack, String hash) {
    }

    private final DesignStore store;
    private final boolean allowConsole;
    private final Logger logger;
    private volatile Snapshot snapshot;
    private volatile Snapshot previous;

    public DialogRegistry(final DesignStore store, final boolean allowConsole, final Logger logger) {
        this.store = store;
        this.allowConsole = allowConsole;
        this.logger = logger;
        this.snapshot = snapshot(new PackBuilder(), Map.of());
    }

    public Snapshot snapshot() {
        return snapshot;
    }

    /** 送信からダウンロードまでの間に更新されても失敗しないよう、1 つ前の版も返す。無ければ null。 */
    public byte[] pack(final String hash) {
        for (final Snapshot candidate : new Snapshot[] {snapshot, previous}) {
            if (candidate != null && candidate.hash().equals(hash)) {
                return candidate.pack();
            }
        }
        return null;
    }

    public DesignStore store() {
        return store;
    }

    public synchronized void reload() throws IOException {
        final PackBuilder pack = new PackBuilder();
        final Map<String, CompiledDialog> dialogs = new TreeMap<>();
        for (final String id : store.ids()) {
            try {
                final Design design = DesignStore.parse(store.readRaw(id));
                DesignValidator.validate(design, allowConsole);
                if (!id.equals(design.id())) {
                    throw new InvalidDesignException("ディレクトリ名と ID が一致しません: " + design.id());
                }
                dialogs.put(id, pack.add(design, key -> store.readLayer(id, key)));
            } catch (final InvalidDesignException | IOException | RuntimeException e) {
                logger.log(Level.WARNING, "ダイアログ " + id + " を読み込めません: " + e.getMessage());
            }
        }
        final Snapshot next = snapshot(pack, dialogs);
        if (!next.hash().equals(snapshot.hash())) {
            previous = snapshot;
        }
        snapshot = next;
    }

    public synchronized void save(final String id, final JsonObject raw, final Map<String, byte[]> layers)
        throws IOException, InvalidDesignException {
        final Design design = DesignStore.parse(raw);
        DesignValidator.validate(design, allowConsole);
        if (!id.equals(design.id())) {
            throw new InvalidDesignException("URL と本文の ID が一致しません");
        }
        for (final Design.Layer layer : design.layers()) {
            if (!layers.containsKey(layer.key())) {
                throw new InvalidDesignException("レイヤー " + layer.key() + " の画像がありません");
            }
        }
        if (layers.size() != design.layers().size()) {
            throw new InvalidDesignException("余分なレイヤー画像があります");
        }
        // 変換に失敗するデザインで保存済みの内容を上書きしない
        new PackBuilder().add(design, layers::get);
        store.write(id, raw, layers);
        reload();
    }

    public synchronized void delete(final String id) throws IOException {
        store.delete(id);
        reload();
    }

    private static Snapshot snapshot(final PackBuilder builder, final Map<String, CompiledDialog> dialogs) {
        final byte[] pack = builder.build();
        try {
            final String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(pack));
            return new Snapshot(Map.copyOf(dialogs), pack, hash);
        } catch (final NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
