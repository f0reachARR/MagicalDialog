package me.f0reach.magicaldialog.dialog;

import io.papermc.paper.dialog.Dialog;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.logging.Level;
import me.f0reach.magicaldialog.api.OpenResult;
import me.f0reach.magicaldialog.core.DialogLibrary;
import me.f0reach.magicaldialog.core.bedrock.BedrockForm;
import me.f0reach.magicaldialog.core.message.Text;
import me.f0reach.magicaldialog.core.pack.CompiledDialog;
import me.f0reach.magicaldialog.integration.Bound;
import me.f0reach.magicaldialog.pack.PackSender;
import me.f0reach.magicaldialog.placeholder.PlayerContext;
import net.kyori.adventure.resource.ResourcePackStatus;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** ダイアログを開く・閉じる。request 以外は、プレイヤーのスレッドから呼ぶこと。 */
public final class DialogService {
    private final Plugin plugin;
    private final DialogLibrary library;
    private final DialogFactory factory;
    private final PackSender packs;
    private final PlayerContext.Factory contexts;
    private final boolean hoverEffects;
    private final BedrockScreen bedrock;
    private final Function<String, Bound> behaviors;
    private final SessionStore sessions = new SessionStore();
    /** パックの適用を待っている、最後の要求。 */
    private final Map<UUID, Waiting> waiting = new ConcurrentHashMap<>();

    /** @param behaviors ダイアログの ID から、他のプラグインが渡した値と処理を引く。なければ null を返す */
    public DialogService(
        final Plugin plugin, final DialogLibrary library, final DialogFactory factory, final PackSender packs,
        final PlayerContext.Factory contexts, final boolean hoverEffects, final BedrockScreen bedrock,
        final Function<String, Bound> behaviors
    ) {
        this.plugin = plugin;
        this.library = library;
        this.factory = factory;
        this.packs = packs;
        this.contexts = contexts;
        this.hoverEffects = hoverEffects;
        this.bedrock = bedrock;
        this.behaviors = behaviors;
    }

    /**
     * 開こうとしている画面。
     *
     * @param bound 値と処理。なければ null
     * @param pages 一覧の名前ごとの、出したいページ
     */
    private record Request(
        Object screen, CompiledDialog dialog, Map<String, String> args, Bound bound, Map<String, Integer> pages
    ) {
    }

    private record Waiting(Object screen, CompletableFuture<OpenResult> result) {
    }

    public boolean has(final String id) {
        return library.snapshot().dialogs().containsKey(id);
    }

    /** @return ダイアログが存在しなければ false */
    public boolean open(final Player player, final String id, final Map<String, String> args) {
        if (!has(id)) {
            return false;
        }
        open(player, id, args, null);
        return true;
    }

    /**
     * どのスレッドからでも呼べる。
     *
     * @param bound 登録された値と処理の代わりに使うもの。なければ null
     */
    public CompletableFuture<OpenResult> request(
        final Player player, final String id, final Map<String, String> args, final Bound bound
    ) {
        final Map<String, String> passed = Map.copyOf(args);
        final CompletableFuture<OpenResult> result = new CompletableFuture<>();
        onPlayerThread(player, () -> open(player, id, passed, bound).thenAccept(result::complete),
            () -> result.complete(OpenResult.LEFT));
        return result;
    }

    /** 動作「別のダイアログを開く」。自分自身を開き直すときは、値と処理を引き継ぐ。 */
    public boolean follow(
        final Player player, final Session from, final String id, final Map<String, String> args
    ) {
        if (!has(id)) {
            return false;
        }
        open(player, id, args, id.equals(from.dialogId()) ? from.bound() : null);
        return true;
    }

    /** 同じ画面を、新しい値で描き直す。 */
    public void redraw(final Player player, final Session session) {
        redraw(player, session, session.contents().pages());
    }

    /** 一覧のページを移る。 */
    public void turn(final Player player, final Session session, final String list, final int by) {
        final Map<String, Integer> pages = new HashMap<>(session.contents().pages());
        pages.computeIfPresent(list, (name, page) -> page + by);
        redraw(player, session, pages);
    }

    private void redraw(final Player player, final Session session, final Map<String, Integer> pages) {
        final DialogLibrary.Snapshot snapshot = library.snapshot();
        final CompiledDialog dialog = snapshot.dialogs().get(session.dialogId());
        if (dialog != null) {
            show(player, snapshot, new Request(session.screen(), dialog, session.args(), session.bound(), pages));
        }
    }

    private CompletableFuture<OpenResult> open(
        final Player player, final String id, final Map<String, String> args, final Bound bound
    ) {
        // パックの適用を待つ間に保存されても、絵と画面の版がずれないよう、最初に見た版を最後まで使う
        final DialogLibrary.Snapshot snapshot = library.snapshot();
        final CompiledDialog dialog = snapshot.dialogs().get(id);
        if (dialog == null) {
            return CompletableFuture.completedFuture(OpenResult.NOT_FOUND);
        }
        return show(player, snapshot,
            new Request(new Object(), dialog,
            Contents.withoutPages(dialog.design(), args), bound != null ? bound : behaviors.apply(id),
            Contents.startPages(dialog.design(), args)));
    }

    private CompletableFuture<OpenResult> show(
        final Player player, final DialogLibrary.Snapshot snapshot, final Request request
    ) {
        final CompletableFuture<OpenResult> result = new CompletableFuture<>();
        final Waiting self = new Waiting(request.screen(), result);
        final Waiting previous = waiting.put(player.getUniqueId(), self);
        if (previous != null) {
            previous.result().complete(OpenResult.REPLACED);
        }
        result.whenComplete((value, error) -> waiting.remove(player.getUniqueId(), self));
        if (bedrock.isBedrock(player)) {
            result.complete(display(player, request, snapshot.bedrock().forms().get(request.dialog().design().id()), true));
            return result;
        }
        packs.ensure(player, snapshot.hash(), () -> {
            // 待つ間に、別の画面が開かれていることがある
            if (!result.isDone()) {
                result.complete(display(player, request, null, false));
            }
        }, status -> {
            if (result.complete(status == ResourcePackStatus.DECLINED ? OpenResult.PACK_DECLINED : OpenResult.PACK_FAILED)) {
                player.sendMessage(Component.text(Text.PACK_REQUIRED.of().in(player.locale()), NamedTextColor.RED));
            }
        });
        return result;
    }

    /** @param form 統合版専用の画面。入力欄か標準のボタンを使うダイアログにはなく、null */
    private OpenResult display(
        final Player player, final Request request, final BedrockForm form, final boolean isBedrock
    ) {
        // 止まったプラグインの処理は呼べない
        final Bound bound =
            request.bound() != null && request.bound().owner().isEnabled() ? request.bound() : null;
        final Contents contents;
        try {
            contents = Contents.of(player, request.dialog().design(), request.args(), bound, request.pages());
        } catch (final RuntimeException | LinkageError e) {
            plugin.getLogger().log(Level.WARNING, Text.BEHAVIOR_FAILED.of(
                bound == null ? "?" : bound.owner().getName(), request.dialog().design().id()).toString(), e);
            return OpenResult.FAILED;
        }
        final Session session = new Session(
            sessions.newToken(), request.screen(), request.dialog(), request.args(), bound, contents);
        try {
            send(player, session, form, isBedrock);
            return OpenResult.SHOWN;
        } catch (final RuntimeException | LinkageError e) {
            // PlaceholderAPI の拡張や Geyser など、他のプラグインの例外も通る
            plugin.getLogger().log(Level.WARNING, Text.DISPLAY_FAILED.of(session.dialogId()).toString(), e);
            return OpenResult.FAILED;
        }
    }

    private void send(final Player player, final Session session, final BedrockForm form, final boolean isBedrock) {
        final PlayerContext context = contexts.create(player, session.contents(), Map.of());
        if (form != null) {
            // 絵の用意を待ってから今の画面かどうかを確かめるので、先に覚える
            sessions.put(player.getUniqueId(), session);
            bedrock.show(player, session, form, context);
            return;
        }
        // 統合版では Java 版のパックが使えず絵は文字化けするので、入力欄とボタンだけを Geyser に変換してもらう
        final Component canvas = isBedrock ? Component.empty() : factory.canvas(session, context, player,
            hoverEffects ? HoverOverlay.forPlayer(player) : null);
        final Dialog dialog = factory.create(session, context, canvas);
        sessions.put(player.getUniqueId(), session);
        player.showDialog(dialog);
    }

    /** 今の値で描き直す。何かがパックの適用を待っていれば、それを邪魔しない。同じ画面なら、出るときに新しい値になる。 */
    public void refresh(final Player player, final Session session) {
        if (!isOpening(player)) {
            sessions.findScreen(player.getUniqueId(), session.screen()).ifPresent(now -> redraw(player, now));
        }
    }

    /**
     * 描き直した後のものも含めて、同じ画面が出ていれば閉じる。
     *
     * @param session 押されたときの表示
     */
    public void close(final Player player, final Session session) {
        final Waiting next = waiting.get(player.getUniqueId());
        if (next != null && next.screen() == session.screen()) {
            next.result().complete(OpenResult.REPLACED);
        }
        sessions.findScreen(player.getUniqueId(), session.screen()).ifPresent(now -> {
            sessions.remove(player.getUniqueId());
            player.closeDialog();
            // 統合版では、押した時点で画面が閉じている。閉じる必要があるのは、その後に描き直したものだけ
            if (!now.token().equals(session.token())) {
                bedrock.close(player);
            }
        });
    }

    /** このプラグインが止まるとき。 */
    public void stop() {
        waiting.values().forEach(next -> next.result().complete(OpenResult.FAILED));
    }

    /** プレイヤーが抜けたとき。 */
    void forget(final Player player) {
        sessions.remove(player.getUniqueId());
        final Waiting next = waiting.get(player.getUniqueId());
        if (next != null) {
            next.result().complete(OpenResult.LEFT);
        }
    }

    /** @param retired 実行する前にプレイヤーが抜けたとき */
    public void onPlayerThread(final Player player, final Runnable run, final Runnable retired) {
        // isOnline は、入り直した後の古い Player でも true になる
        if (player.isConnected() && Bukkit.isOwnedByCurrentRegion(player)) {
            run.run();
        } else if (player.getScheduler().run(plugin, task -> run.run(), retired) == null) {
            retired.run();
        }
    }

    /** パックの適用を待っている画面があるか。 */
    public boolean isOpening(final Player player) {
        return waiting.containsKey(player.getUniqueId());
    }

    /** この表示が、まだ最後のものか。 */
    public boolean isShown(final Player player, final Session session) {
        return sessions.find(player.getUniqueId(), session.token()).isPresent();
    }

    SessionStore sessions() {
        return sessions;
    }
}
