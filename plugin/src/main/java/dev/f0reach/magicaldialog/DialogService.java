package dev.f0reach.magicaldialog;

import dev.f0reach.magicaldialog.api.DialogActionEvent;
import dev.f0reach.magicaldialog.design.Design;
import dev.f0reach.magicaldialog.pack.CompiledDialog;
import dev.f0reach.magicaldialog.render.Conditions;
import dev.f0reach.magicaldialog.render.DialogFactory;
import dev.f0reach.magicaldialog.render.Template;
import dev.f0reach.magicaldialog.render.Values;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/** ダイアログの表示と、クリックの検証・実行。 */
public final class DialogService implements Listener {
    private record Session(String token, CompiledDialog dialog, Map<String, String> args) {
    }

    private final Plugin plugin;
    private final DialogRegistry registry;
    private final DialogFactory factory;
    private final PackSender packs;
    private final boolean sendOnJoin;
    private final boolean allowConsole;
    private final BiFunction<Player, String, String> papi;
    private final SecureRandom random = new SecureRandom();
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    public DialogService(
        final Plugin plugin, final DialogRegistry registry, final DialogFactory factory, final PackSender packs,
        final boolean sendOnJoin, final boolean allowConsole, final BiFunction<Player, String, String> papi
    ) {
        this.plugin = plugin;
        this.registry = registry;
        this.factory = factory;
        this.packs = packs;
        this.sendOnJoin = sendOnJoin;
        this.allowConsole = allowConsole;
        this.papi = papi;
    }

    public boolean has(final String id) {
        return registry.snapshot().dialogs().containsKey(id);
    }

    /**
     * プレイヤーのスレッドから呼ぶこと。
     *
     * @return ダイアログが存在しなければ false
     */
    public boolean open(final Player player, final String id, final Map<String, String> args) {
        if (!has(id)) {
            return false;
        }
        packs.ensure(player, () -> show(player, id, args), () -> player.sendMessage(Component.text(
            "リソースパックを適用できなかったため、ダイアログを表示できません", NamedTextColor.RED)));
        return true;
    }

    private void show(final Player player, final String id, final Map<String, String> args) {
        final CompiledDialog dialog = registry.snapshot().dialogs().get(id);
        if (dialog == null) {
            return;
        }
        final byte[] bytes = new byte[12];
        random.nextBytes(bytes);
        final Session session = new Session(HexFormat.of().formatHex(bytes), dialog, Map.copyOf(args));
        player.showDialog(factory.create(dialog, session.token(), values(player, session, Map.of())));
        sessions.put(player.getUniqueId(), session);
    }

    private Values values(final Player player, final Session session, final Map<String, String> inputs) {
        return new Values(player, session.args(), inputs, papi);
    }

    @EventHandler
    public void onClick(final PlayerCustomClickEvent event) {
        if (!event.getIdentifier().equals(DialogFactory.CLICK)
            || !(event.getCommonConnection() instanceof PlayerGameConnection connection)) {
            return;
        }
        final DialogResponseView view = event.getDialogResponseView();
        if (view == null) {
            return;
        }
        final Player player = connection.getPlayer();
        player.getScheduler().run(plugin, task -> handle(player, view), null);
    }

    /** 送られてくるのは対象の ID だけとし、実行内容は必ずサーバー側の定義から引く。 */
    private void handle(final Player player, final DialogResponseView view) {
        final Session session = sessions.get(player.getUniqueId());
        final String target = view.getText(DialogFactory.TARGET_KEY);
        if (session == null || target == null || !session.token().equals(view.getText(DialogFactory.SESSION_KEY))) {
            return;
        }
        final Design design = session.dialog().design();
        final Map<String, String> inputs = inputs(design, view);
        final Values values = values(player, session, inputs);
        final Design.Action action;
        if (target.startsWith(DialogFactory.BUTTON_PREFIX)) {
            action = button(design, target);
        } else {
            action = design.element(target)
                .filter(e -> Conditions.test(e.when(), values))
                .map(Design.Element::action)
                .orElse(null);
        }
        if (action != null) {
            run(player, session, action, values);
        }
    }

    private static Design.Action button(final Design design, final String target) {
        try {
            final int index = Integer.parseInt(target.substring(DialogFactory.BUTTON_PREFIX.length()));
            return index >= 0 && index < design.buttons().size() ? design.buttons().get(index).action() : null;
        } catch (final NumberFormatException e) {
            return null;
        }
    }

    private static Map<String, String> inputs(final Design design, final DialogResponseView view) {
        final Map<String, String> out = new HashMap<>();
        for (final Design.Input input : design.inputs()) {
            final String value = switch (input.type()) {
                case "boolean" -> {
                    final Boolean v = view.getBoolean(input.key());
                    yield v == null ? null : v.toString();
                }
                case "number" -> {
                    final Float v = view.getFloat(input.key());
                    yield v == null || !Float.isFinite(v) || v < input.min() || v > input.max() ? null
                        : v == Math.rint(v) ? String.valueOf(v.longValue()) : v.toString();
                }
                case "option" -> {
                    final String v = view.getText(input.key());
                    yield input.options().contains(v) ? v : null;
                }
                default -> {
                    final String v = view.getText(input.key());
                    final int max = input.maxLength() <= 0 ? 32 : input.maxLength();
                    yield v == null || v.length() > max ? null : v;
                }
            };
            if (value != null) {
                out.put(input.key(), value);
            }
        }
        return out;
    }

    private void run(final Player player, final Session session, final Design.Action action, final Values values) {
        // 次のダイアログを開く場合に閉じてしまわないよう、閉じるのは実行の前
        if (action.close() || action.type().equals("close")) {
            sessions.remove(player.getUniqueId(), session);
            player.closeDialog();
        } else if (session.dialog().design().inputs().isEmpty()
            && (action.type().equals("command") || action.type().equals("console") || action.type().equals("event"))) {
            // クリックするとキャンバスの外周に白いフォーカス枠が付くので、開き直して消す。
            // 実行後に開き直すと、コマンドなどが開いた画面を上書きしてしまう。入力欄があると値が消えるため行わない。
            open(player, session.dialog().design().id(), session.args());
        }
        switch (action.type()) {
            case "command" -> player.performCommand(command(action.value(), values));
            case "console" -> {
                if (allowConsole) {
                    final String command = command(action.value(), values);
                    Bukkit.getGlobalRegionScheduler().execute(plugin,
                        () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
                }
            }
            case "open" -> {
                if (!open(player, action.value(), session.args())) {
                    plugin.getLogger().warning("ダイアログ " + session.dialog().design().id()
                        + " の移動先がありません: " + action.value());
                }
            }
            case "event" -> new DialogActionEvent(player, session.dialog().design().id(), action.value(),
                values.args(), values.inputs()).callEvent();
            default -> {
            }
        }
    }

    private static String command(final String template, final Values values) {
        final String command = Template.plain(template, values).replaceAll("\\p{Cntrl}", " ").strip();
        return command.startsWith("/") ? command.substring(1) : command;
    }

    @EventHandler
    public void onJoin(final PlayerJoinEvent event) {
        if (sendOnJoin && !registry.snapshot().dialogs().isEmpty()) {
            packs.ensure(event.getPlayer(), () -> { }, () -> { });
        }
    }

    @EventHandler
    public void onQuit(final PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
        packs.forget(event.getPlayer());
    }
}
