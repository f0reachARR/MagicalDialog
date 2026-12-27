package me.f0reach.magicaldialog.dialog;

import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import java.util.Map;
import me.f0reach.magicaldialog.action.ActionExecutor;
import me.f0reach.magicaldialog.core.canvas.Conditions;
import me.f0reach.magicaldialog.core.design.ActionType;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.text.Template;
import me.f0reach.magicaldialog.placeholder.PlayerContext;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/** クリックを検証し、対応するアクションを実行する。 */
public final class DialogListener implements Listener, BedrockScreen.Clicks {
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
            final PlayerContext context = contexts.create(player, session.contents(), ClickPayload.inputs(design, view));
            if (payload.isButton()) {
                final Design.Action action = payload.buttonAction(design);
                if (action != null) {
                    actions.run(player, session, action, null, context);
                }
            } else {
                run(player, session, payload.target(), context);
            }
        });
    }

    @Override
    public boolean isCurrent(final Player player, final Session session) {
        return service.isShown(player, session);
    }

    /** 統合版の画面で要素が押されたとき。Java 版と同じく、最後に表示した画面からのものだけを受け付ける。 */
    @Override
    public void click(final Player player, final Session shown, final String element) {
        service.sessions().find(player.getUniqueId(), shown.token()).ifPresent(session -> {
            run(player, session, element, contexts.create(player, session.contents(), Map.of()));
        });
    }

    /** 見えている要素なら、アクションを実行する。 */
    private void run(final Player player, final Session session, final String id, final PlayerContext context) {
        final Design.Element element = session.dialog().design().element(id).orElse(null);
        if (element == null || !element.hasAction()
            || !(Conditions.scope(element, context) instanceof PlayerContext scope)) {
            return;
        }
        if (element.action().type().isClientSide()) {
            sendAsChat(player, element.action(), scope);
        } else {
            actions.run(player, session, element.action(), element.cell(), scope);
        }
    }

    /** 統合版のフォームからはリンクもコピーも使えないので、チャットに出す。 */
    private static void sendAsChat(final Player player, final Design.Action action, final PlayerContext context) {
        final String url = action.type() == ActionType.URL ? Template.url(action.value(), context) : null;
        final String value = url == null ? Template.plain(action.value(), context) : url;
        player.sendMessage(Component.text(value).clickEvent(ClickEvent.copyToClipboard(value)));
    }

    @EventHandler
    public void onQuit(final PlayerQuitEvent event) {
        service.forget(event.getPlayer());
    }
}
