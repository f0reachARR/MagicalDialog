package me.f0reach.magicaldialog;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import me.f0reach.magicaldialog.action.ActionExecutor;
import me.f0reach.magicaldialog.api.MagicalDialog;
import me.f0reach.magicaldialog.bedrock.GeyserScreen;
import me.f0reach.magicaldialog.command.DialogCommand;
import me.f0reach.magicaldialog.config.PluginConfig;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.canvas.CanvasComposer;
import me.f0reach.magicaldialog.core.design.DesignStore;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.core.text.FontMetrics;
import me.f0reach.magicaldialog.core.text.LiveTextLayout;
import me.f0reach.magicaldialog.dialog.BedrockScreen;
import me.f0reach.magicaldialog.dialog.DialogFactory;
import me.f0reach.magicaldialog.dialog.DialogListener;
import me.f0reach.magicaldialog.dialog.DialogService;
import me.f0reach.magicaldialog.integration.ApiService;
import me.f0reach.magicaldialog.integration.LibraryLoader;
import me.f0reach.magicaldialog.integration.Registrations;
import me.f0reach.magicaldialog.pack.PackExporter;
import me.f0reach.magicaldialog.pack.PackSender;
import me.f0reach.magicaldialog.placeholder.PlayerContext;
import me.f0reach.magicaldialog.web.HostedImages;
import me.f0reach.magicaldialog.web.PlayerGateway;
import me.f0reach.magicaldialog.web.PublicAddress;
import me.f0reach.magicaldialog.web.TokenStore;
import me.f0reach.magicaldialog.web.WebServer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/** 部品の組み立てと起動だけを行う。 */
public final class MagicalDialogPlugin extends JavaPlugin {
    private WebServer web;
    private DialogService service;
    private LibraryLoader loader;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        final PluginConfig requested;
        try {
            requested = PluginConfig.from(getConfig());
        } catch (final IllegalArgumentException e) {
            getLogger().severe(e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        final PluginConfig config = requested.withBedrock(
            requested.bedrock() && getServer().getPluginManager().isPluginEnabled("Geyser-Spigot"));
        final DialogLibrary library = new DialogLibrary(new DesignStore(getDataPath().resolve("dialogs")),
            config.consoleActions(), config.hoverEffects(), config.bedrock(), getLogger());
        final TokenStore tokens = config.web().enabled() ? new TokenStore(config.web().tokenLifetime()) : null;
        final HostedImages images = config.web().enabled() ? new HostedImages() : null;
        try {
            web = !config.web().enabled() ? null : new WebServer(config, library, tokens, new Gateway(), images, getLogger());
        } catch (final IOException e) {
            getLogger().log(Level.SEVERE, Text.CANNOT_START.of().toString(), e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        final PublicAddress address = new PublicAddress(
            config.web().publicUrl(), web == null ? config.web().port() : web.port());
        final PackExporter exporter = new PackExporter(library, getDataPath().resolve("export").resolve("MagicalDialog.zip"));
        if (config.pack().delivery() != PluginConfig.Delivery.BUILT_IN) {
            library.onReload(() -> export(exporter));
        }
        final BedrockScreen bedrock = config.bedrock() ? connectGeyser(library, images, address) : BedrockScreen.NONE;
        final PackSender packs = new PackSender(this, library, address, config.pack(), bedrock::isBedrock);
        final PlayerContext.Factory contexts = PlayerContext.Factory.detect();
        final CanvasComposer composer = new CanvasComposer(new LiveTextLayout(FontMetrics.load()));
        final Registrations registrations = new Registrations();
        service = new DialogService(this, library, new DialogFactory(composer), packs, contexts,
            config.hoverEffects(), bedrock, registrations::behavior);
        final ActionExecutor actions = new ActionExecutor(this, service, config.consoleActions());
        getServer().getPluginManager().registerEvents(packs, this);
        loader = new LibraryLoader(this, library, registrations, () -> getLogger().info((web == null
            ? Text.STARTED_WITHOUT_WEB.of(library.snapshot().dialogs().size())
            : Text.STARTED.of(library.snapshot().dialogs().size(), web.port())).toString()));
        getServer().getPluginManager().registerEvents(loader, this);
        final ApiService api = new ApiService(library, registrations, loader, service);
        getServer().getPluginManager().registerEvents(api, this);
        getServer().getServicesManager().register(MagicalDialog.class, api, this, ServicePriority.Normal);
        final DialogListener listener = new DialogListener(this, service, actions, contexts);
        bedrock.onClick(listener);
        getServer().getPluginManager().registerEvents(listener, this);
        final DialogCommand command = new DialogCommand(this, library, loader, service, address, tokens, exporter);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
            event.registrar().register(command.node(), "MagicalDialog", List.of("mdialog")));
        if (web != null) {
            web.start();
        }
        loader.start();
    }

    /** 配るのは管理者なので、内容が変わったときは知らせる。 */
    private void export(final PackExporter exporter) {
        try {
            final PackExporter.Result result = exporter.write();
            if (result.changed()) {
                getLogger().info(Text.PACK_EXPORTED.of(exporter.file(), result.hash()).toString());
            }
        } catch (final IOException e) {
            getLogger().log(Level.WARNING, Text.PACK_NOT_EXPORTED.of().toString(), e);
        }
    }

    /** Geyser が無いときは、その API を参照するクラスを読み込まないよう、呼ばないこと。 */
    private BedrockScreen connectGeyser(
        final DialogLibrary library, final HostedImages images, final PublicAddress address
    ) {
        try {
            return new GeyserScreen(this, library, images, address);
        } catch (final RuntimeException | LinkageError e) {
            // Geyser の更新で API が変わっても、Java 版の表示まで止めない
            getLogger().log(Level.WARNING, Text.GEYSER_UNSUPPORTED.of().toString(), e);
            return BedrockScreen.NONE;
        }
    }

    @Override
    public void onDisable() {
        if (service != null) {
            service.stop();
        }
        if (loader != null) {
            loader.stop();
        }
        if (web != null) {
            web.stop();
        }
    }

    /**
     * 他のプラグインからダイアログを開く。プレイヤーのスレッドから呼ぶこと。
     *
     * @param args テンプレート中の {@code {arg:名前}} に入る値
     * @return ダイアログが存在しなければ false
     * @deprecated {@link MagicalDialog#open(Player, String, Map)} を使う。開けたかどうかも分かる
     */
    @Deprecated(since = "0.2.0")
    public boolean openDialog(final Player player, final String id, final Map<String, String> args) {
        return service.open(player, id, args);
    }

    private final class Gateway implements PlayerGateway {
        @Override
        public Iterable<String> names() {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).sorted().toList();
        }

        @Override
        public boolean show(final String name, final String dialog) {
            final Player player = Bukkit.getPlayerExact(name);
            return player != null && service.has(dialog)
                && player.getScheduler().run(MagicalDialogPlugin.this,
                    task -> service.open(player, dialog, Map.of()), null) != null;
        }
    }
}
