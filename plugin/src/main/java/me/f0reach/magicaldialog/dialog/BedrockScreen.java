package me.f0reach.magicaldialog.dialog;

import me.f0reach.magicaldialog.core.bedrock.BedrockForm;
import me.f0reach.magicaldialog.placeholder.PlayerContext;
import org.bukkit.entity.Player;

/** 統合版のプレイヤーに、Java 版のダイアログの代わりに出す画面。 */
public interface BedrockScreen {
    BedrockScreen NONE = new BedrockScreen() {
        @Override
        public boolean isBedrock(final Player player) {
            return false;
        }

        @Override
        public void show(
            final Player player, final Session session, final BedrockForm form, final PlayerContext context
        ) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void close(final Player player) {
        }

        @Override
        public void onClick(final Clicks clicks) {
        }
    };

    /** 要素が押されたときの処理。プレイヤーのスレッドで呼ばれる。 */
    interface Clicks {
        /** 最後に表示した画面か。 */
        boolean isCurrent(Player player, Session session);

        /** 表示条件を確かめたうえで、要素のアクションを実行する。 */
        void click(Player player, Session session, String element);
    }

    boolean isBedrock(Player player);

    /** @param form session のダイアログと同じ版のもの */
    void show(Player player, Session session, BedrockForm form, PlayerContext context);

    /** 出ている画面を閉じる。統合版でなければ何もしない。 */
    void close(Player player);

    void onClick(Clicks clicks);
}
