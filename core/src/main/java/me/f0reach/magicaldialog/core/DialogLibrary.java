package me.f0reach.magicaldialog.core;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import me.f0reach.magicaldialog.core.bedrock.BedrockPack;
import me.f0reach.magicaldialog.core.bedrock.BedrockPackBuilder;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.design.DesignStore;
import me.f0reach.magicaldialog.core.design.DesignValidator;
import me.f0reach.magicaldialog.core.design.InvalidDesignException;
import me.f0reach.magicaldialog.core.design.StaleDesignException;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.core.pack.CompiledDialog;
import me.f0reach.magicaldialog.core.pack.PackBuilder;
import me.f0reach.magicaldialog.core.pack.PictureSets;

/** 保存済みダイアログと、そこから作ったリソースパック。両者は常に同じ版の組で公開する。 */
public final class DialogLibrary {
    public record Snapshot(Map<String, CompiledDialog> dialogs, byte[] pack, String hash, BedrockPack bedrock) {
    }

    /** @param version 保存するときに、他の人の変更を上書きしないか確かめるための値 */
    public record Stored(JsonObject raw, String version) {
    }

    /** @param images design.json の layers と skin が指す PNG */
    public record Provided(JsonObject raw, Map<String, byte[]> images) {
    }

    /** 保存されている内容にかかわらず上書きする。 */
    public static final String ANY_VERSION = "*";

    private final DesignStore store;
    private final boolean allowConsole;
    private final boolean hoverEffects;
    private final boolean bedrock;
    private final Logger logger;
    private volatile Snapshot snapshot;
    private volatile Snapshot previous;
    /** 他のプラグインが渡したダイアログ。同じ ID で保存されたものがあれば、そちらを使う。 */
    private volatile Map<String, Provided> provided = Map.of();
    private volatile PictureSets pictures = PictureSets.EMPTY;
    private volatile Runnable reloaded = () -> { };
    /** 統合版向けに描いた立体のコマ */
    private Map<String, byte[]> figureStrips = Map.of();

    /** @param bedrock 統合版用のパックも作るか */
    public DialogLibrary(
        final DesignStore store, final boolean allowConsole, final boolean hoverEffects, final boolean bedrock,
        final Logger logger
    ) {
        this.store = store;
        this.allowConsole = allowConsole;
        this.hoverEffects = hoverEffects;
        this.bedrock = bedrock;
        this.logger = logger;
        this.snapshot = snapshot(new PackBuilder(hoverEffects), new BedrockPackBuilder(), Map.of());
    }

    public Snapshot snapshot() {
        return snapshot;
    }

    /** @param listener 読み込みや保存で {@link #snapshot()} が変わった後に呼ばれる */
    public void onReload(final Runnable listener) {
        reloaded = listener;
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

    /** 他のプラグインが渡したものを入れ替える。次の {@link #reload()} で反映される。 */
    public void provide(final Map<String, Provided> dialogs, final Map<String, Map<String, byte[]>> pictureSets) {
        provided = Map.copyOf(dialogs);
        pictures = new PictureSets(pictureSets);
    }

    /** 渡す前に、読み込めるデザインかを確かめる。画像の組は、まだ登録されていないことがあるので見ない。 */
    public void check(final Provided dialog) throws IOException, InvalidDesignException {
        final Design design = DesignStore.parse(dialog.raw());
        DesignValidator.validate(design, allowConsole);
        new PackBuilder(hoverEffects).add(design, key -> image(dialog, key));
    }

    public boolean isProvided(final String id) {
        return provided.containsKey(id);
    }

    public Set<String> pictureSets() {
        return pictures.sets();
    }

    /** 保存されたものと、他のプラグインが渡したもの。 */
    public SortedSet<String> ids() throws IOException {
        final SortedSet<String> ids = new TreeSet<>(provided.keySet());
        ids.addAll(store.ids());
        return ids;
    }

    /** 保存した時刻。まだ保存されていなければ 0 */
    public long modified(final String id) throws IOException {
        return store.version(id).isEmpty() ? 0 : store.modified(id);
    }

    /** まだ保存されていなければ、他のプラグインが渡したもの。その version は空なので、そのまま保存できる。 */
    public synchronized Stored read(final String id) throws IOException {
        final Provided dialog = provided.get(id);
        if (dialog != null && store.version(id).isEmpty()) {
            return new Stored(dialog.raw(), "");
        }
        return new Stored(store.readRaw(id), store.version(id));
    }

    public synchronized void reload() throws IOException {
        store.recover();
        final PictureSets images = pictures;
        final Map<String, Provided> others = new HashMap<>(provided);
        final List<String> saved = store.ids();
        saved.forEach(others::remove);
        final PackBuilder pack = new PackBuilder(hoverEffects, images);
        final BedrockPackBuilder bedrockPack = new BedrockPackBuilder(figureStrips, images);
        final Map<String, CompiledDialog> dialogs = new TreeMap<>();
        final SortedSet<String> ids = new TreeSet<>(others.keySet());
        ids.addAll(saved);
        for (final String id : ids) {
            try {
                final Provided other = others.get(id);
                final PackBuilder.LayerSource source =
                    other == null ? key -> store.readLayer(id, key) : key -> image(other, key);
                final Design design = DesignStore.parse(other == null ? store.readRaw(id) : other.raw());
                DesignValidator.validate(design, allowConsole);
                if (!id.equals(design.id())) {
                    throw new InvalidDesignException(Text.DIRECTORY_MISMATCH.of(design.id()));
                }
                dialogs.put(id, pack.add(design, source));
                if (bedrock && BedrockPackBuilder.supports(design)) {
                    bedrockPack.add(design, source);
                }
            } catch (final InvalidDesignException | IOException | RuntimeException e) {
                logger.log(Level.WARNING, Text.DIALOG_NOT_LOADED.of(id, e.getMessage()).toString());
            }
        }
        images.trim();
        figureStrips = bedrockPack.strips();
        final Snapshot next = snapshot(pack, bedrockPack, dialogs);
        if (!next.hash().equals(snapshot.hash())) {
            previous = snapshot;
        }
        snapshot = next;
        reloaded.run();
    }

    private static byte[] image(final Provided dialog, final String key) throws IOException {
        final byte[] png = dialog.images().get(key);
        if (png == null) {
            throw new IOException(Text.MISSING_LAYER_IMAGE.of(key).toString());
        }
        return png;
    }

    /**
     * @param expected 編集を始めたときの version。新規なら空文字列
     * @return 保存後の version
     */
    public synchronized String save(
        final String id, final JsonObject raw, final Map<String, byte[]> layers, final String expected
    ) throws IOException, InvalidDesignException, StaleDesignException {
        final Design design = DesignStore.parse(raw);
        DesignValidator.validate(design, allowConsole);
        if (!id.equals(design.id())) {
            throw new InvalidDesignException(Text.URL_MISMATCH.of());
        }
        for (final Design.Layer layer : design.layers()) {
            if (!layers.containsKey(layer.key())) {
                throw new InvalidDesignException(Text.MISSING_LAYER_IMAGE.of(layer.key()));
            }
        }
        for (final String skin : design.skins()) {
            if (!layers.containsKey(skin)) {
                throw new InvalidDesignException(Text.MISSING_LAYER_IMAGE.of(skin));
            }
        }
        if (layers.size() != design.layers().size() + design.skins().size()) {
            throw new InvalidDesignException(Text.EXTRA_LAYER_IMAGE.of());
        }
        if (!expected.equals(ANY_VERSION) && !expected.equals(store.version(id))) {
            throw new StaleDesignException();
        }
        // 変換に失敗するデザインで保存済みの内容を上書きしない
        new PackBuilder(hoverEffects, pictures).add(design, layers::get);
        store.write(id, raw, layers);
        reload();
        return store.version(id);
    }

    public synchronized void delete(final String id) throws IOException {
        store.delete(id);
        reload();
    }

    private static Snapshot snapshot(
        final PackBuilder builder, final BedrockPackBuilder bedrock, final Map<String, CompiledDialog> dialogs
    ) {
        final byte[] pack = builder.build();
        try {
            final String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(pack));
            return new Snapshot(Map.copyOf(dialogs), pack, hash, bedrock.build());
        } catch (final NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
