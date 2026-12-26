package dev.f0reach.magicaldialog.dialog;

import dev.f0reach.magicaldialog.placeholder.PlayerContext;
import org.bukkit.entity.Player;

/** 統合版のプレイヤーに、Java 版のダイアログの代わりに出す画面。 */
public interface BedrockScreen {
    BedrockScreen NONE = new BedrockScreen() {
        @Override
        public boolean isBedrock(final Player player) {
            return false;
        }

        @Override
        public boolean supports(final String dialog) {
            return false;
        }

        @Override
        public void show(final Player player, final Session session, final PlayerContext context) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void onClick(final ClickHandler handler) {
        }
    };

    /** 要素が押されたとき、プレイヤーのスレッドで呼ばれる。 */
    @FunctionalInterface
    interface ClickHandler {
        void click(Player player, Session session, String element);
    }

    boolean isBedrock(Player player);

    /** 専用の画面を持つダイアログか。false のものは、入力欄とボタンだけを Geyser に変換してもらう。 */
    boolean supports(String dialog);

    void show(Player player, Session session, PlayerContext context);

    void onClick(ClickHandler handler);
}
