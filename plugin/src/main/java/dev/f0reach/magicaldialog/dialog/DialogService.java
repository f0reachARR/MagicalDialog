package dev.f0reach.magicaldialog.dialog;

import dev.f0reach.magicaldialog.core.DialogLibrary;
import dev.f0reach.magicaldialog.core.pack.CompiledDialog;
import dev.f0reach.magicaldialog.pack.PackSender;
import dev.f0reach.magicaldialog.placeholder.PlayerContext;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/** ダイアログを開く・閉じる。どちらもプレイヤーのスレッドから呼ぶこと。 */
public final class DialogService {
    private final DialogLibrary library;
    private final DialogFactory factory;
    private final PackSender packs;
    private final PlayerContext.Factory contexts;
    private final boolean hoverEffects;
    private final SessionStore sessions = new SessionStore();

    public DialogService(
        final DialogLibrary library, final DialogFactory factory, final PackSender packs,
        final PlayerContext.Factory contexts, final boolean hoverEffects
    ) {
        this.library = library;
        this.factory = factory;
        this.packs = packs;
        this.contexts = contexts;
        this.hoverEffects = hoverEffects;
    }

    public boolean has(final String id) {
        return library.snapshot().dialogs().containsKey(id);
    }

    /** @return ダイアログが存在しなければ false */
    public boolean open(final Player player, final String id, final Map<String, String> args) {
        if (!has(id)) {
            return false;
        }
        packs.ensure(player, () -> show(player, id, args), () -> player.sendMessage(Component.text(
            "リソースパックを適用できなかったため、ダイアログを表示できません", NamedTextColor.RED)));
        return true;
    }

    public void close(final Player player, final Session session) {
        sessions.remove(player.getUniqueId(), session);
        player.closeDialog();
    }

    SessionStore sessions() {
        return sessions;
    }

    private void show(final Player player, final String id, final Map<String, String> args) {
        final CompiledDialog dialog = library.snapshot().dialogs().get(id);
        if (dialog == null) {
            return;
        }
        final Session session = sessions.create(dialog, args);
        player.showDialog(factory.create(session, contexts.create(player, session.args(), Map.of()),
            hoverEffects ? HoverOverlay.forPlayer(player) : null));
        sessions.put(player.getUniqueId(), session);
    }
}
