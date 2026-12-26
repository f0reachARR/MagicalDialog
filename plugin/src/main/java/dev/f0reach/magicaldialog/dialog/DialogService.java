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
        if (!has(id)) {
            return false;
        }
        if (bedrock.isBedrock(player)) {
            show(player, id, args, true);
            return true;
        }
        packs.ensure(player, () -> show(player, id, args, false), () -> player.sendMessage(Component.text(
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

    private void show(
        final Player player, final String id, final Map<String, String> args, final boolean onBedrock
    ) {
        final CompiledDialog dialog = library.snapshot().dialogs().get(id);
        if (dialog == null) {
            return;
        }
        final Session session = sessions.create(dialog, args);
        final PlayerContext context = contexts.create(player, session.args(), Map.of());
        if (onBedrock && bedrock.supports(id)) {
            bedrock.show(player, session, context);
        } else if (onBedrock) {
            // Java 版のパックが使えず絵は文字化けするので、入力欄とボタンだけを Geyser に変換してもらう
            player.showDialog(factory.create(session, context, Component.empty()));
        } else {
            player.showDialog(factory.create(session, context, factory.canvas(session, context,
                hoverEffects ? HoverOverlay.forPlayer(player) : null)));
        }
        sessions.put(player.getUniqueId(), session);
    }
}
