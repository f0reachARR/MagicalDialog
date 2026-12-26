package dev.f0reach.magicaldialog;

import dev.f0reach.magicaldialog.design.DesignStore;
import dev.f0reach.magicaldialog.render.CanvasComposer;
import dev.f0reach.magicaldialog.render.DialogFactory;
import dev.f0reach.magicaldialog.render.FontMetrics;
import dev.f0reach.magicaldialog.render.LiveTextLayout;
import dev.f0reach.magicaldialog.web.TokenStore;
import dev.f0reach.magicaldialog.web.WebServer;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.logging.Level;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class MagicalDialogPlugin extends JavaPlugin {
    private WebServer web;
    private DialogService service;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        final FileConfiguration config = getConfig();
        final boolean allowConsole = config.getBoolean("console-actions", false);
        final DialogRegistry registry = new DialogRegistry(
            new DesignStore(getDataPath().resolve("dialogs")), allowConsole, getLogger());
        final TokenStore tokens = new TokenStore(Duration.ofHours(Math.max(1, config.getLong("web.token-hours", 12))));
        try {
            registry.reload();
            web = new WebServer(
                config.getString("web.bind", "0.0.0.0"), config.getInt("web.port", 8123),
                config.getString("web.public-url", ""), allowConsole,
                registry, tokens, new Gateway(), getLogger());
        } catch (final IOException e) {
            getLogger().log(Level.SEVERE, "起動できません。web.port が他のプロセスと重複していないか確認してください", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        final PackSender packs = new PackSender(this, registry, web,
            config.getBoolean("pack.required", false),
            MiniMessage.miniMessage().deserialize(config.getString("pack.prompt", "")));
        service = new DialogService(this, registry,
            new DialogFactory(new CanvasComposer(new LiveTextLayout(FontMetrics.load()))), packs,
            config.getBoolean("pack.send-on-join", true), allowConsole, placeholders());
        getServer().getPluginManager().registerEvents(service, this);
        final DialogCommand command = new DialogCommand(this, registry, service, web, tokens);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
            event.registrar().register(command.node(), "MagicalDialog", List.of("mdialog")));
        web.start();
        getLogger().info(registry.snapshot().dialogs().size() + " 個のダイアログを読み込みました。HTTP ポート: " + web.port());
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

    private BiFunction<Player, String, String> placeholders() {
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") == null) {
            return (player, token) -> token;
        }
        return PlaceholderAPI::setPlaceholders;
    }

    private final class Gateway implements WebServer.PlayerGateway {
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
