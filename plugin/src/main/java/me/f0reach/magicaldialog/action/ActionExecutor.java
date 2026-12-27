package me.f0reach.magicaldialog.action;

import java.util.function.Consumer;
import java.util.logging.Level;
import me.f0reach.magicaldialog.api.DialogActionEvent;
import me.f0reach.magicaldialog.api.DialogClick;
import me.f0reach.magicaldialog.core.design.ActionType;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.core.text.Template;
import me.f0reach.magicaldialog.dialog.DialogService;
import me.f0reach.magicaldialog.dialog.Session;
import me.f0reach.magicaldialog.placeholder.PlayerContext;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryView;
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
        final Player player, final Session session, final Design.Action action, final Design.Cell cell,
        final PlayerContext context
    ) {
        final Consumer<DialogClick> handler =
            action.type() == ActionType.EVENT ? session.handler(cell, action.value()) : null;
        if (handler != null) {
            handle(player, session, action, handler, context);
            return;
        }
        prepareScreen(player, session, action);
        switch (action.type()) {
            case COMMAND -> player.performCommand(command(action.value(), context));
            case CONSOLE -> console(command(action.value(), context));
            case OPEN -> {
                if (!service.follow(
                    player, session, action.value(), action.passedArgs(session.args(), context))) {
                    plugin.getLogger().warning(
                        Text.MISSING_TARGET.of(session.dialogId(), action.value()).toString());
                }
            }
            case EVENT -> fire(player, session, action, context);
            case NEXT -> service.turn(player, session, action.value(), 1);
            case PREVIOUS -> service.turn(player, session, action.value(), -1);
            case NONE, CLOSE, URL, COPY -> {
            }
        }
    }

    private static void fire(
        final Player player, final Session session, final Design.Action action, final PlayerContext context
    ) {
        new DialogActionEvent(
            player, session.dialogId(), action.value(), session.args(), context.inputs()).callEvent();
    }

    /** 他のプラグインの処理を呼び、その結果を画面に反映する。 */
    private void handle(
        final Player player, final Session session, final Design.Action action, final Consumer<DialogClick> handler,
        final PlayerContext context
    ) {
        if (action.close()) {
            service.close(player, session);
        }
        fire(player, session, action, context);
        final InventoryView before = player.getOpenInventory();
        try {
            handler.accept(new Click(service, session, player, action.value(), context.inputs()));
        } catch (final RuntimeException | LinkageError e) {
            plugin.getLogger().log(Level.WARNING, Text.BEHAVIOR_FAILED.of(
                session.bound().owner().getName(), session.dialogId()).toString(), e);
        }
        // 別の画面を開いたり閉じたりしていなければ描き直す。統合版では、押した時点で画面が閉じている
        if (session.dialog().design().inputs().isEmpty() && !hasOpenedInventory(player, before)
            && service.isShown(player, session) && !service.isOpening(player)) {
            service.redraw(player, session);
        }
    }

    /** チェスト型のメニューからダイアログを開くと、サーバーではそのメニューが開いたままなので、変わったかどうかで見分ける。 */
    private static boolean hasOpenedInventory(final Player player, final InventoryView before) {
        final InventoryView now = player.getOpenInventory();
        return switch (now.getType()) {
            case CRAFTING, CREATIVE -> false;
            default -> now != before;
        };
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
            service.redraw(player, session);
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
