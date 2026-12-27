package me.f0reach.magicaldialog.action;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import me.f0reach.magicaldialog.api.DialogClick;
import me.f0reach.magicaldialog.api.OpenResult;
import me.f0reach.magicaldialog.dialog.DialogService;
import me.f0reach.magicaldialog.dialog.Session;
import org.bukkit.entity.Player;

/**
 * 他のプラグインの処理に渡す、1 回のクリック。
 *
 * @param deferred 処理が後から終わるので、まだ描き直さない
 */
record Click(
    DialogService service, Session session, Player player, String action, Map<String, String> inputs,
    AtomicBoolean deferred
) implements DialogClick {
    @Override
    public String dialogId() {
        return session.dialogId();
    }

    @Override
    public Map<String, String> args() {
        return session.args();
    }

    @Override
    public void defer() {
        deferred.set(true);
    }

    @Override
    public void refresh() {
        service.onPlayerThread(player, () -> service.refresh(player, session), () -> { });
    }

    @Override
    public void close() {
        service.onPlayerThread(player, () -> service.close(player, session), () -> { });
    }

    @Override
    public CompletableFuture<OpenResult> open(final String dialogId, final Map<String, String> args) {
        return service.request(player, dialogId, args,
            dialogId.equals(session.dialogId()) ? session.bound() : null).copy();
    }
}
