package me.f0reach.magicaldialog.bedrock;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.stream.Stream;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.bedrock.BedrockForm;
import me.f0reach.magicaldialog.core.bedrock.BedrockPack;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.dialog.BedrockScreen;
import me.f0reach.magicaldialog.dialog.OpenedInventory;
import me.f0reach.magicaldialog.dialog.Session;
import me.f0reach.magicaldialog.placeholder.PlayerContext;
import me.f0reach.magicaldialog.web.HostedImages;
import me.f0reach.magicaldialog.web.PublicAddress;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryView;
import org.bukkit.plugin.Plugin;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.connection.GeyserConnection;
import org.geysermc.geyser.api.event.EventRegistrar;
import org.geysermc.geyser.api.event.bedrock.SessionLoadResourcePacksEvent;
import org.geysermc.geyser.api.pack.PackCodec;
import org.geysermc.geyser.api.pack.ResourcePack;

/** 同じサーバーで動く Geyser を通じて、統合版用のパックとフォームを送る。 */
public final class GeyserScreen implements BedrockScreen, EventRegistrar {
    /**
     * 開きかけのフォームに次のフォームや「閉じる」を送ると、統合版のクライアントでは前のフォームが下に残る。
     * 開き終わるまでの時間は分からないので、長めに取る。
     */
    private static final Duration OPENING = Duration.ofSeconds(1);
    private static final long NANOS_PER_TICK = 50_000_000;

    private final Plugin plugin;
    private final DialogLibrary library;
    private final Path directory;
    private final FormSender forms = new FormSender();
    private final FigureImages figures;
    private final PublicAddress address;
    /** まだ返事のないフォームと、送った時刻。 */
    private final Cache<UUID, Long> unanswered = CacheBuilder.newBuilder().expireAfterWrite(OPENING.multipliedBy(3)).build();
    private volatile Clicks clicks;
    private Prepared prepared;

    /** フォームを送ると決めた時点で出ていた画面。 */
    private record Front(boolean form, InventoryView inventory) {
        static Front of(final GeyserConnection connection, final Player player) {
            return new Front(connection.hasFormOpen(), player.getOpenInventory());
        }

        /** その後に、コマンドや他のプラグインが別の画面を開いたか。 */
        boolean isCovered(final GeyserConnection connection, final Player player) {
            return !form && connection.hasFormOpen() || OpenedInventory.since(player, inventory);
        }
    }

    private record Prepared(String hash, ResourcePack pack) {
    }

    public GeyserScreen(
        final Plugin plugin, final DialogLibrary library, final HostedImages images, final PublicAddress address
    ) {
        this.figures = new FigureImages(images, plugin.getLogger());
        this.address = address;
        this.plugin = plugin;
        this.library = library;
        this.directory = plugin.getDataPath().resolve("bedrock-pack");
        deleteOldPacks();
        GeyserApi.api().eventBus().subscribe(this, SessionLoadResourcePacksEvent.class, this::onLoadPacks);
    }

    /** 起動した時点では、前回までのファイルをダウンロードしている人はいない。 */
    private void deleteOldPacks() {
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, "*.mcpack")) {
            for (final Path file : files) {
                Files.delete(file);
            }
        } catch (final IOException e) {
            plugin.getLogger().log(Level.WARNING, Text.OLD_PACK_NOT_DELETED.of().toString(), e);
        }
    }

    /** 統合版では接続時にしかパックを送れない。以降に変わったダイアログは、入り直すまで標準の見た目になる。 */
    private void onLoadPacks(final SessionLoadResourcePacksEvent event) {
        final BedrockPack pack = library.snapshot().bedrock();
        if (pack.forms().isEmpty()) {
            return;
        }
        try {
            event.register(prepare(pack));
        } catch (final IOException | RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, Text.BEDROCK_PACK_NOT_SENT.of().toString(), e);
        }
    }

    private synchronized ResourcePack prepare(final BedrockPack pack) throws IOException {
        if (prepared == null || !prepared.hash().equals(pack.hash())) {
            // 古いファイルは、ダウンロード中の人がいるかもしれないので残す
            Files.createDirectories(directory);
            final Path file = directory.resolve(pack.hash() + ".mcpack");
            Files.write(file, pack.zip());
            prepared = new Prepared(pack.hash(), ResourcePack.create(PackCodec.path(file)));
        }
        return prepared.pack();
    }

    @Override
    public boolean isBedrock(final Player player) {
        return GeyserApi.api().isBedrockPlayer(player.getUniqueId());
    }

    @Override
    public void onClick(final Clicks clicks) {
        this.clicks = clicks;
    }

    /** Player の closeDialog は、Geyser が変換したダイアログにしか効かない。 */
    @Override
    public void close(final Player player) {
        final Long sent = unanswered.getIfPresent(player.getUniqueId());
        final long wait = ticksToOpen(sent);
        if (wait == 0) {
            closeForm(player);
            return;
        }
        player.getScheduler().runDelayed(plugin, task -> {
            // 待つ間に、プレイヤーが閉じたり別の画面が出たりしていることがある
            if (sent.equals(unanswered.getIfPresent(player.getUniqueId()))) {
                closeForm(player);
            }
        }, null, wait);
    }

    private static void closeForm(final Player player) {
        final GeyserConnection connection = GeyserApi.api().connectionByUuid(player.getUniqueId());
        if (connection != null) {
            connection.closeForm();
        }
    }

    /** 最後に送ったフォームが開き終わるまでの時間。 */
    private static long ticksToOpen(final Long sent) {
        final long rest = sent == null ? 0 : OPENING.toNanos() - (System.nanoTime() - sent);
        return Math.max(0, Math.ceilDiv(rest, NANOS_PER_TICK));
    }

    @Override
    public void show(
        final Player player, final Session session, final BedrockForm form, final PlayerContext context
    ) {
        show(player, session, form, context, null);
    }

    private void show(
        final Player player, final Session session, final BedrockForm form, final PlayerContext context,
        final String selected
    ) {
        final GeyserConnection connection = GeyserApi.api().connectionByUuid(player.getUniqueId());
        if (connection == null) {
            return;
        }
        final Front front = Front.of(connection, player);
        final List<FormSender.Image> pictures = form.pictures(context).stream().map(FormSender.Image::inPack).toList();
        if (form.figures().isEmpty()) {
            send(connection, player, session, form, context, selected, pictures, front);
            return;
        }
        final String host = address.urlFor(connection.joinAddress());
        figures.paths(player, form, context).thenAccept(paths -> player.getScheduler().run(plugin, task -> {
            send(connection, player, session, form, context, selected,
                Stream.concat(paths.stream().map(path -> FormSender.Image.at(path.isEmpty() ? "" : host + path)),
                    pictures.stream()).toList(), front);
        }, null));
    }

    /** 続けて描き直したときに画面が重ならないよう、少し待って、最後のものだけを送る。 */
    private void send(
        final GeyserConnection connection, final Player player, final Session session, final BedrockForm form,
        final PlayerContext context, final String selected, final List<FormSender.Image> images,
        final Front front
    ) {
        final UUID id = player.getUniqueId();
        player.getScheduler().runDelayed(plugin, sending -> {
            // 待つ間に、別の画面を開いたり閉じたりしていることがある
            if (!clicks.isCurrent(player, session) || front.isCovered(connection, player)) {
                return;
            }
            final Long sent = System.nanoTime();
            unanswered.put(id, sent);
            forms.send(connection, form.title(context, selected), form.entries(context), images, index -> {
                unanswered.asMap().remove(id, sent);
                player.getScheduler().run(plugin,
                    task -> clicked(player, session, form, context, selected, index), null);
            }, () -> unanswered.asMap().remove(id, sent));
        }, null, Math.max(1, ticksToOpen(unanswered.getIfPresent(id))));
    }

    private void clicked(
        final Player player, final Session session, final BedrockForm form, final PlayerContext context,
        final String selected, final int index
    ) {
        final Design.Element element = index < form.buttons().size() ? form.buttons().get(index) : null;
        if (element != null && element.hasAction()) {
            clicks.click(player, session, element.id());
        } else if (clicks.isCurrent(player, session)) {
            // 説明を見せるだけの要素か、標準の見た目でボタンとして並ぶ動的テキスト。
            // 押すとフォームが閉じるので、説明を出したまま開き直す
            show(player, session, form, context, element == null ? selected : element.id());
        }
    }
}
