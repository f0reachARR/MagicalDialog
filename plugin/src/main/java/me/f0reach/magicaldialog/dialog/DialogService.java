package me.f0reach.magicaldialog.dialog;

import java.util.Map;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.bedrock.BedrockForm;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.core.pack.CompiledDialog;
import me.f0reach.magicaldialog.pack.PackSender;
import me.f0reach.magicaldialog.placeholder.PlayerContext;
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
    private final BedrockScreen bedrock;
    private final SessionStore sessions = new SessionStore();

    public DialogService(
        final DialogLibrary library, final DialogFactory factory, final PackSender packs,
        final PlayerContext.Factory contexts, final boolean hoverEffects, final BedrockScreen bedrock
    ) {
        this.library = library;
        this.factory = factory;
        this.packs = packs;
        this.contexts = contexts;
        this.hoverEffects = hoverEffects;
        this.bedrock = bedrock;
    }

    public boolean has(final String id) {
        return library.snapshot().dialogs().containsKey(id);
    }

    /** @return ダイアログが存在しなければ false */
    public boolean open(final Player player, final String id, final Map<String, String> args) {
        // パックの適用を待つ間に保存されても、絵と画面の版がずれないよう、最初に見た版を最後まで使う
        final DialogLibrary.Snapshot snapshot = library.snapshot();
        final CompiledDialog dialog = snapshot.dialogs().get(id);
        if (dialog == null) {
            return false;
        }
        if (bedrock.isBedrock(player)) {
            showOnBedrock(player, dialog, snapshot.bedrock().forms().get(id), args);
            return true;
        }
        packs.ensure(player, snapshot.hash(), () -> show(player, dialog, args), () -> player.sendMessage(
            Component.text(Text.PACK_REQUIRED.of().in(player.locale()), NamedTextColor.RED)));
        return true;
    }

    public void close(final Player player, final Session session) {
        sessions.remove(player.getUniqueId(), session);
        player.closeDialog();
    }

    SessionStore sessions() {
        return sessions;
    }

    private void show(final Player player, final CompiledDialog dialog, final Map<String, String> args) {
        final Session session = sessions.create(dialog, args);
        final PlayerContext context = contexts.create(player, session.args(), Map.of());
        player.showDialog(factory.create(session, context, factory.canvas(session, context, player,
            hoverEffects ? HoverOverlay.forPlayer(player) : null)));
        sessions.put(player.getUniqueId(), session);
    }

    /** @param form 専用の画面。入力欄か標準のボタンを使うダイアログにはなく、null */
    private void showOnBedrock(
        final Player player, final CompiledDialog dialog, final BedrockForm form, final Map<String, String> args
    ) {
        final Session session = sessions.create(dialog, args);
        final PlayerContext context = contexts.create(player, session.args(), Map.of());
        if (form != null) {
            bedrock.show(player, session, form, context);
        } else {
            // Java 版のパックが使えず絵は文字化けするので、入力欄とボタンだけを Geyser に変換してもらう
            player.showDialog(factory.create(session, context, Component.empty()));
        }
        sessions.put(player.getUniqueId(), session);
    }
}
