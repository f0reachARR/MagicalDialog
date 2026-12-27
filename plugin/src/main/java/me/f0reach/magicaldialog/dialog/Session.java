package me.f0reach.magicaldialog.dialog;

import java.util.Map;
import java.util.function.Consumer;
import me.f0reach.magicaldialog.api.DialogClick;
import me.f0reach.magicaldialog.core.design.Design;
import me.f0reach.magicaldialog.core.pack.CompiledDialog;
import me.f0reach.magicaldialog.integration.Bound;

/**
 * プレイヤーに表示中のダイアログ。
 *
 * @param token    表示のたびに変わる値。古い画面からのクリックを見分ける
 * @param screen   描き直しやページ送りでは変わらない、画面の目印
 * @param args     開くときに渡された引数
 * @param bound    値と処理を渡したプラグイン。なければ null
 * @param contents 表示している値
 */
public record Session(
    String token, Object screen, CompiledDialog dialog, Map<String, String> args, Bound bound, Contents contents
) {
    public Session {
        args = Map.copyOf(args);
    }

    public String dialogId() {
        return dialog.design().id();
    }

    /** 押された要素の処理。なければ null */
    public Consumer<DialogClick> handler(final Design.Cell cell, final String action) {
        if (bound == null || !bound.owner().isEnabled()) {
            return null;
        }
        final Consumer<DialogClick> item = contents.itemHandler(cell, action);
        return item != null ? item : bound.behavior().handler(action);
    }
}
