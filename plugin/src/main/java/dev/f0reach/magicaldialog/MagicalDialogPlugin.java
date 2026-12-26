package dev.f0reach.magicaldialog;

import dev.f0reach.magicaldialog.action.ActionExecutor;
import dev.f0reach.magicaldialog.bedrock.GeyserScreen;
import dev.f0reach.magicaldialog.command.DialogCommand;
import dev.f0reach.magicaldialog.config.PluginConfig;
import dev.f0reach.magicaldialog.core.DialogLibrary;
import dev.f0reach.magicaldialog.core.canvas.CanvasComposer;
import dev.f0reach.magicaldialog.core.design.DesignStore;
import dev.f0reach.magicaldialog.core.text.FontMetrics;
import dev.f0reach.magicaldialog.core.text.LiveTextLayout;
import dev.f0reach.magicaldialog.dialog.BedrockScreen;
import dev.f0reach.magicaldialog.dialog.DialogFactory;
import dev.f0reach.magicaldialog.dialog.DialogListener;
import dev.f0reach.magicaldialog.dialog.DialogService;
import dev.f0reach.magicaldialog.pack.PackSender;
import dev.f0reach.magicaldialog.placeholder.PlayerContext;
import dev.f0reach.magicaldialog.web.PlayerGateway;
import dev.f0reach.magicaldialog.web.PublicAddress;
import dev.f0reach.magicaldialog.web.TokenStore;
import dev.f0reach.magicaldialog.web.WebServer;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** 部品の組み立てと起動だけを行う。 */
public final class MagicalDialogPlugin extends JavaPlugin {
    private WebServer web;
    private DialogService service;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        final PluginConfig requested = PluginConfig.from(getConfig());
        final PluginConfig config = requested.withBedrock(
            requested.bedrock() && getServer().getPluginManager().isPluginEnabled("Geyser-Spigot"));
        final DialogLibrary library = new DialogLibrary(new DesignStore(getDataPath().resolve("dialogs")),
            config.consoleActions(), config.hoverEffects(), config.bedrock(), getLogger());
        final TokenStore tokens = new TokenStore(config.web().tokenLifetime());
        try {
            library.reload();
            web = new WebServer(config, library, tokens, new Gateway(), getLogger());
        } catch (final IOException e) {
            getLogger().log(Level.SEVERE, "起動できません。web.port が他のプロセスと重複していないか確認してください", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        final BedrockScreen bedrock = config.bedrock() ? connectGeyser(library) : BedrockScreen.NONE;
        final PublicAddress address = new PublicAddress(config.web().publicUrl(), web.port());
        final PackSender packs = new PackSender(this, library, address, config.pack(), bedrock::isBedrock);
        final PlayerContext.Factory contexts = PlayerContext.Factory.detect();
        final CanvasComposer composer = new CanvasComposer(new LiveTextLayout(FontMetrics.load()));
        service = new DialogService(library, new DialogFactory(composer), packs, contexts, config.hoverEffects(), bedrock);
        final ActionExecutor actions = new ActionExecutor(this, service, config.consoleActions());
        getServer().getPluginManager().registerEvents(packs, this);
        final DialogListener listener = new DialogListener(this, service, actions, contexts);
        bedrock.onClick(listener);
        getServer().getPluginManager().registerEvents(listener, this);
        final DialogCommand command = new DialogCommand(this, library, service, address, tokens);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
            event.registrar().register(command.node(), "MagicalDialog", List.of("mdialog")));
        web.start();
        getLogger().info(library.snapshot().dialogs().size() + " 個のダイアログを読み込みました。HTTP ポート: " + web.port());
    }

    /** Geyser が無いときは、その API を参照するクラスを読み込まないよう、呼ばないこと。 */
    private BedrockScreen connectGeyser(final DialogLibrary library) {
        try {
            return new GeyserScreen(this, library);
        } catch (final RuntimeException | LinkageError e) {
            // Geyser の更新で API が変わっても、Java 版の表示まで止めない
            getLogger().log(Level.WARNING, "この版の Geyser とは連携できないため、統合版の専用画面を無効にします", e);
            return BedrockScreen.NONE;
        }
    }

    @Override
    public void onDisable() {
        if (web != null) {
            web.stop();
        }
    }

    /**
     * 他のプラグインからダイアログを開く。プレイヤーのスレッドから呼ぶこと。
     *
     * @param args テンプレート中の {@code {arg:名前}} に入る値
     * @return ダイアログが存在しなければ false
     */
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
