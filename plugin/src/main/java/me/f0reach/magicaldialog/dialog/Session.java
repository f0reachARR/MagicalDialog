package me.f0reach.magicaldialog.dialog;

import java.util.Map;
import me.f0reach.magicaldialog.core.pack.CompiledDialog;

/**
 * プレイヤーに表示中のダイアログ。
 *
 * @param token 表示のたびに変わる値。古い画面からのクリックを見分ける
 * @param args  開くときに渡された引数
 */
public record Session(String token, CompiledDialog dialog, Map<String, String> args) {
    public Session {
        args = Map.copyOf(args);
    }

    public String dialogId() {
        return dialog.design().id();
    }
}
