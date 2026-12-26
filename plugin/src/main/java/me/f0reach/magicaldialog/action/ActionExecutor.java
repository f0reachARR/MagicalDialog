package me.f0reach.magicaldialog.action;

import me.f0reach.magicaldialog.api.DialogActionEvent;
import me.f0reach.magicaldialog.core.design.ActionType;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.core.text.Template;
import me.f0reach.magicaldialog.dialog.DialogService;
import me.f0reach.magicaldialog.dialog.Session;
import me.f0reach.magicaldialog.placeholder.PlayerContext;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** 検証済みのアクションを実行する。 */
public final class ActionExecutor {
    private final Plugin plugin;
    private final DialogService service;
    private final boolean allowConsole;

    public ActionExecutor(final Plugin plugin, final DialogService service, final boolean allowConsole) {
        this.plugin = plugin;
        this.service = service;
        this.allowConsole = allowConsole;
    }

    public void run(
        final Player player, final Session session, final Design.Action action, final PlayerContext context
    ) {
        prepareScreen(player, session, action);
        switch (action.type()) {
            case COMMAND -> player.performCommand(command(action.value(), context));
            case CONSOLE -> console(command(action.value(), context));
            case OPEN -> {
                if (!service.open(player, action.value(), action.passedArgs(session.args(), context))) {
                    plugin.getLogger().warning(
                        Text.MISSING_TARGET.of(session.dialogId(), action.value()).toString());
                }
            }
            case EVENT -> new DialogActionEvent(
                player, session.dialogId(), action.value(), context.args(), context.inputs()).callEvent();
            case NONE, CLOSE, URL, COPY -> {
            }
        }
    }

    /** コマンドなどが開いた画面を上書きしないよう、画面の操作は実行の前に済ませる。 */
    private void prepareScreen(final Player player, final Session session, final Design.Action action) {
        if (action.close() || action.type() == ActionType.CLOSE) {
            service.close(player, session);
            return;
        }
        final boolean staysOpen = switch (action.type()) {
            case COMMAND, CONSOLE, EVENT -> true;
            default -> false;
        };
        // クリックするとキャンバスの外周に白いフォーカス枠が付くので、開き直して消す。入力欄があると値が消えるため行わない。
        if (staysOpen && session.dialog().design().inputs().isEmpty()) {
            service.open(player, session.dialogId(), session.args());
        }
    }

    private void console(final String command) {
        if (allowConsole) {
            Bukkit.getGlobalRegionScheduler().execute(plugin,
                () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
        }
    }

    private static String command(final String template, final PlayerContext context) {
        final String command = Template.plain(template, context).replaceAll("\\p{Cntrl}", " ").strip();
        return command.startsWith("/") ? command.substring(1) : command;
    }
}
