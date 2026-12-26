package dev.f0reach.magicaldialog.bedrock;

import dev.f0reach.magicaldialog.core.DialogLibrary;
import dev.f0reach.magicaldialog.core.bedrock.BedrockForm;
import dev.f0reach.magicaldialog.core.bedrock.BedrockPack;
import dev.f0reach.magicaldialog.core.design.Design;
import dev.f0reach.magicaldialog.core.text.Template;
import dev.f0reach.magicaldialog.dialog.BedrockScreen;
import dev.f0reach.magicaldialog.dialog.Session;
import dev.f0reach.magicaldialog.placeholder.PlayerContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.geysermc.api.util.InputMode;
import org.geysermc.cumulus.form.SimpleForm;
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
    private volatile ClickHandler handler = (player, session, element) -> { };
    private Prepared prepared;

    private record Prepared(String hash, ResourcePack pack) {
    }

    public GeyserScreen(final Plugin plugin, final DialogLibrary library) {
        this.plugin = plugin;
        this.library = library;
        this.directory = plugin.getDataPath().resolve("bedrock-pack");
        GeyserApi.api().eventBus().subscribe(this, SessionLoadResourcePacksEvent.class, this::onLoadPacks);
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
            plugin.getLogger().log(Level.WARNING, "統合版用のリソースパックを送れません", e);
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
    public boolean supports(final String dialog) {
        return library.snapshot().bedrock().forms().containsKey(dialog);
    }

    @Override
    public void onClick(final ClickHandler handler) {
        this.handler = handler;
    }

    @Override
    public void show(final Player player, final Session session, final PlayerContext context) {
        show(player, session, context, null);
    }

    private void show(
        final Player player, final Session session, final PlayerContext context, final String selected
    ) {
        final GeyserConnection connection = GeyserApi.api().connectionByUuid(player.getUniqueId());
        final BedrockForm form = library.snapshot().bedrock().forms().get(session.dialogId());
        if (connection == null || form == null) {
            return;
        }
        final SimpleForm.Builder builder = SimpleForm.builder().title(form.title(context, selected)).content("");
        form.entries(context).forEach(builder::button);
        builder.validResultHandler(response -> player.getScheduler().run(plugin,
            task -> clicked(player, session, context, form, selected, response.clickedButtonId()), null));
        connection.sendForm(builder);
    }

    private void clicked(
        final Player player, final Session session, final PlayerContext context,
        final BedrockForm form, final String selected, final int index
    ) {
        if (index >= form.buttons().size()) {
            // 標準の見た目では、動的テキストもボタンとして並ぶ
            show(player, session, context, selected);
            return;
        }
        final Design.Element element = form.buttons().get(index);
        final boolean touch = GeyserApi.api().connectionByUuid(player.getUniqueId()) instanceof GeyserConnection c
            && c.inputMode() == InputMode.TOUCH;
        final boolean describe = touch && form.described().contains(element.id()) && !element.id().equals(selected);
        if (describe || !element.hasAction()) {
            show(player, session, context, element.id());
            return;
        }
        if (element.action().type().isClientSide()) {
            // フォームからはリンクもコピーも使えないので、チャットに出す
            final String value = Template.plain(element.action().value(), context);
            player.sendMessage(Component.text(value).clickEvent(ClickEvent.copyToClipboard(value)));
            return;
        }
        handler.click(player, session, element.id());
    }
}
