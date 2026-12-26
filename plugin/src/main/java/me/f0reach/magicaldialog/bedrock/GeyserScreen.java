package me.f0reach.magicaldialog.bedrock;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.bedrock.BedrockForm;
import me.f0reach.magicaldialog.core.bedrock.BedrockPack;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.dialog.BedrockScreen;
import me.f0reach.magicaldialog.dialog.Session;
import me.f0reach.magicaldialog.placeholder.PlayerContext;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.connection.GeyserConnection;
import org.geysermc.geyser.api.event.EventRegistrar;
import org.geysermc.geyser.api.event.bedrock.SessionLoadResourcePacksEvent;
import org.geysermc.geyser.api.pack.PackCodec;
import org.geysermc.geyser.api.pack.ResourcePack;

/** 同じサーバーで動く Geyser を通じて、統合版用のパックとフォームを送る。 */
public final class GeyserScreen implements BedrockScreen, EventRegistrar {
    private final Plugin plugin;
    private final DialogLibrary library;
    private final Path directory;
    private final FormSender forms = new FormSender();
    private volatile Clicks clicks;
    private Prepared prepared;

    private record Prepared(String hash, ResourcePack pack) {
    }

    public GeyserScreen(final Plugin plugin, final DialogLibrary library) {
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
        forms.send(connection, form.title(context, selected), form.entries(context),
            index -> player.getScheduler().run(plugin,
                task -> clicked(player, session, form, context, selected, index), null));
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
