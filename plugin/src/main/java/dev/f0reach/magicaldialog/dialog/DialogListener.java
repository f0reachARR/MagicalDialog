package dev.f0reach.magicaldialog.dialog;

import dev.f0reach.magicaldialog.action.ActionExecutor;
import dev.f0reach.magicaldialog.core.canvas.Conditions;
import dev.f0reach.magicaldialog.core.design.Design;
import dev.f0reach.magicaldialog.placeholder.PlayerContext;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/** クリックを検証し、対応するアクションを実行する。 */
public final class DialogListener implements Listener {
    private final Plugin plugin;
    private final DialogService service;
    private final ActionExecutor actions;
    private final PlayerContext.Factory contexts;

    public DialogListener(
        final Plugin plugin, final DialogService service, final ActionExecutor actions,
        final PlayerContext.Factory contexts
    ) {
        this.plugin = plugin;
        this.service = service;
        this.actions = actions;
        this.contexts = contexts;
    }

    @EventHandler
    public void onClick(final PlayerCustomClickEvent event) {
        if (!event.getIdentifier().equals(ClickPayload.ID)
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

    private void handle(final Player player, final DialogResponseView view) {
        final ClickPayload payload = ClickPayload.read(view);
        if (!payload.isComplete()) {
            return;
        }
        service.sessions().find(player.getUniqueId(), payload.session()).ifPresent(session -> {
            final Design design = session.dialog().design();
            final PlayerContext context = contexts.create(player, session.args(), ClickPayload.inputs(design, view));
            final Design.Action action = payload.isButton()
                ? payload.buttonAction(design)
                : design.element(payload.target())
                    .filter(e -> Conditions.test(e.when(), context))
                    .map(Design.Element::action)
                    .orElse(null);
            if (action != null) {
                actions.run(player, session, action, context);
            }
        });
    }

    @EventHandler
    public void onQuit(final PlayerQuitEvent event) {
        service.sessions().remove(event.getPlayer().getUniqueId());
    }
}
