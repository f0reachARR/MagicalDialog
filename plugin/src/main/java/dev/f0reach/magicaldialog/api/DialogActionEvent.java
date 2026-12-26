package dev.f0reach.magicaldialog.api;

import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** 「イベントを発火」アクションが押されたときに、プレイヤーのスレッドで呼ばれる。 */
public final class DialogActionEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final String dialogId;
    private final String action;
    private final Map<String, String> args;
    private final Map<String, String> inputs;

    public DialogActionEvent(
        final Player player, final String dialogId, final String action,
        final Map<String, String> args, final Map<String, String> inputs
    ) {
        super(player);
        this.dialogId = dialogId;
        this.action = action;
        this.args = Map.copyOf(args);
        this.inputs = Map.copyOf(inputs);
    }

    public String getDialogId() {
        return dialogId;
    }

    /** デザイナーで指定した値。 */
    public String getAction() {
        return action;
    }

    /** ダイアログを開くときに渡した引数。 */
    public Map<String, String> getArgs() {
        return args;
    }

    /** 標準ボタンから送られた入力値。プレイヤーが送る値なので、必ず検証すること。 */
    public Map<String, String> getInputs() {
        return inputs;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
